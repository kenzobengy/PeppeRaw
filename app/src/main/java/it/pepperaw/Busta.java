package it.pepperaw;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** L'involucro del catalogo: cifratura con password (AES-256-GCM a blocchi, chiave PBKDF2) e divisione in più file. */
final class Busta {
    private Busta(){}
    static final String SERVE="Serve la password",SBAGLIATA="Password sbagliata",MONCO="Il file è incompleto: manca un pezzo o la copia si è interrotta.";
    private static final byte[] CIFRA="PEPPECR1".getBytes(StandardCharsets.US_ASCII),PEZZO="PEPPEPT1".getBytes(StandardCharsets.US_ASCII); private static final int BLOCCO=1<<20,GIRI=200_000,TESTA=28;

    // ----- password -----
    private static SecretKey chiave(char[] pw,byte[] sale,int giri) throws GeneralSecurityException { return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(pw,sale,giri,256)).getEncoded(),"AES"); }
    private static Cipher cifra(int modo,SecretKey k,byte[] sale,long n,boolean ultimo) throws GeneralSecurityException { Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(modo,k,new GCMParameterSpec(128,ByteBuffer.allocate(12).put(sale,0,4).putLong(n).array())); c.updateAAD(new byte[]{(byte)(ultimo?1:0)}); return c; }
    static OutputStream chiudi(OutputStream o,char[] pw) throws IOException { if(pw==null||pw.length==0) return o; try{ byte[] sale=new byte[16]; new SecureRandom().nextBytes(sale); SecretKey k=chiave(pw,sale,GIRI); DataOutputStream d=new DataOutputStream(o); d.write(CIFRA); d.write(sale); d.writeInt(GIRI);
        return new OutputStream(){ final byte[] b=new byte[BLOCCO]; int q; long n; boolean fine;
            private void manda(boolean ultimo) throws IOException { try{ byte[] z=cifra(Cipher.ENCRYPT_MODE,k,sale,n++,ultimo).doFinal(b,0,q); d.writeInt(ultimo?-z.length:z.length); d.write(z); q=0; }catch(GeneralSecurityException e){ throw new IOException("Cifratura non riuscita"); } }
            @Override public void write(int x) throws IOException { write(new byte[]{(byte)x},0,1); }
            @Override public void write(byte[] a,int i,int l) throws IOException { while(l>0){ if(q==BLOCCO) manda(false); int m=Math.min(l,BLOCCO-q); System.arraycopy(a,i,b,q,m); q+=m; i+=m; l-=m; } }
            @Override public void close() throws IOException { if(fine) return; fine=true; manda(true); d.close(); } }; }catch(GeneralSecurityException e){ throw new IOException("Cifratura non riuscita"); } }
    /** Restituisce il contenuto in chiaro; se serve la password e non va bene lo dice subito. */
    static InputStream apri(InputStream i,char[] pw) throws IOException { PushbackInputStream p=new PushbackInputStream(new BufferedInputStream(i,1<<17),8); byte[] t=new byte[8]; int l=leggi(p,t); if(!Arrays.equals(t,CIFRA)){ p.unread(t,0,l); return p; } if(pw==null||pw.length==0) throw new IOException(SERVE); DataInputStream d=new DataInputStream(p); byte[] sale=new byte[16]; d.readFully(sale); int g=d.readInt(); if(g<1000||g>5_000_000) throw new IOException("Il file è rovinato."); SecretKey k; try{ k=chiave(pw,sale,g); }catch(GeneralSecurityException e){ throw new IOException("Cifratura non riuscita"); }
        InputStream r=new InputStream(){ byte[] b=new byte[0]; int q; long n; boolean ultimo;
            boolean altro() throws IOException { while(q>=b.length){ if(ultimo) return false; try{ int m=d.readInt(); ultimo=m<0; m=Math.abs(m); if(m<16||m>BLOCCO+16) throw new IOException("Il file è rovinato."); byte[] z=new byte[m]; d.readFully(z); b=cifra(Cipher.DECRYPT_MODE,k,sale,n++,ultimo).doFinal(z); q=0; }catch(EOFException e){ throw new IOException(MONCO); }catch(GeneralSecurityException e){ throw new IOException(n<=1?SBAGLIATA:"Il file è rovinato."); } } return true; }
            @Override public int read() throws IOException { return altro()?b[q++]&255:-1; }
            @Override public int read(byte[] a,int i,int l) throws IOException { if(l==0) return 0; if(!altro()) return -1; int m=Math.min(l,b.length-q); System.arraycopy(b,q,a,i,m); q+=m; return m; }
            @Override public int available() throws IOException { return b.length-q; }
            @Override public void close() throws IOException { d.close(); } }; r.available(); PushbackInputStream f=new PushbackInputStream(r,1); int x=f.read(); if(x>=0) f.unread(x); return f; }
    private static int leggi(InputStream i,byte[] t) throws IOException { int l=0,k; while(l<t.length&&(k=i.read(t,l,t.length-l))>0) l+=k; return l; }

    // ----- più file -----
    interface Nuovo { OutputStream a(int i) throws IOException; }
    /** Scrive in file da "limite" byte al massimo; con limite 0 è uno solo, senza intestazione. */
    static OutputStream dividi(long limite,Nuovo f) throws IOException { if(limite<=0) return f.a(0); byte[] id=new byte[16]; new SecureRandom().nextBytes(id); return new OutputStream(){ OutputStream o; int i; long resta;
        private void altro() throws IOException { if(o!=null) o.close(); o=null; o=f.a(i); o.write(PEZZO); o.write(id); o.write(ByteBuffer.allocate(4).putInt(i++).array()); resta=limite-TESTA; }
        @Override public void write(int x) throws IOException { write(new byte[]{(byte)x},0,1); }
        @Override public void write(byte[] a,int j,int l) throws IOException { while(l>0){ if(o==null||resta<=0) altro(); int m=(int)Math.min(l,resta); o.write(a,j,m); j+=m; l-=m; resta-=m; } }
        @Override public void close() throws IOException { if(o!=null) o.close(); } }; }
    /** Rimette in fila i pezzi, in qualunque ordine siano stati scelti. */
    static InputStream unisci(Context c,List<Uri> u) throws IOException { TreeMap<Integer,Uri> z=new TreeMap<>(); byte[] id=null; for(Uri x:u){ byte[] t=new byte[TESTA]; try(InputStream i=c.getContentResolver().openInputStream(x)){ if(i==null) throw new IOException("File non raggiungibile"); if(leggi(i,t)<TESTA||!Arrays.equals(Arrays.copyOf(t,8),PEZZO)){ if(u.size()==1){ InputStream s=c.getContentResolver().openInputStream(x); if(s==null) throw new IOException("File non raggiungibile"); return s; } throw new IOException("Fra i file scelti ce n'è uno che non è un pezzo di catalogo."); } } byte[] q=Arrays.copyOfRange(t,8,24); if(id!=null&&!Arrays.equals(id,q)) throw new IOException("I pezzi scelti sono di cataloghi diversi."); id=q; z.put(ByteBuffer.wrap(t,24,4).getInt(),x); }
        for(int i=0;i<=z.lastKey();i++) if(!z.containsKey(i)) throw new IOException("Manca il pezzo "+String.format(Locale.ROOT,"%03d",i+1)+": scegli tutti i file insieme."); Iterator<Uri> it=z.values().iterator(); return new SequenceInputStream(new Enumeration<InputStream>(){ @Override public boolean hasMoreElements(){ return it.hasNext(); } @Override public InputStream nextElement(){ try{ InputStream i=c.getContentResolver().openInputStream(it.next()); if(i==null) throw new IOException("File non raggiungibile"); if(leggi(i,new byte[TESTA])<TESTA) throw new IOException(MONCO); return i; }catch(IOException e){ return new InputStream(){ @Override public int read() throws IOException { throw e; } }; } } }); }
}
