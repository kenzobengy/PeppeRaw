package it.pepperaw;

import android.content.Context;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** Legge gli ZIP, anche divisi in pezzi (.zip.001 .002 … oppure .z01 .z02 … .zip), senza scompattarli prima. */
final class Zip implements Closeable {
    static final class Dentro { String nome; int metodo,disco,flag; long comp,vero,inizio,crc; }
    final ArrayList<Dentro> foto=new ArrayList<>(); int altri; /** Dentro c'è qualcosa chiuso con la password. */ boolean protetto;
    private final ArrayList<ParcelFileDescriptor> fd=new ArrayList<>(); private final ArrayList<FileChannel> ch=new ArrayList<>(); private long[] base; private long tot;

    static boolean zip(String n){ n=n.toLowerCase(Locale.ROOT); return n.endsWith(".zip")||n.matches(".*\\.zip\\.\\d{3}")||n.matches(".*\\.z\\d{2}"); }
    static boolean nonSo(String n){ n=n.toLowerCase(Locale.ROOT); return n.endsWith(".rar")||n.endsWith(".7z")||n.matches(".*\\.7z\\.\\d{3}")||n.matches(".*\\.r\\d{2}"); }
    /** Raggruppa i pezzi per archivio. Chiave: nome dell'archivio; valore: posizioni nella lista, in ordine. */
    static LinkedHashMap<String,ArrayList<Integer>> gruppi(List<String> n) throws IOException { LinkedHashMap<String,TreeMap<Integer,Integer>> g=new LinkedHashMap<>(); Pattern a=Pattern.compile("(.*\\.zip)\\.(\\d{3})",Pattern.CASE_INSENSITIVE),b=Pattern.compile("(.*)\\.z(\\d{2})",Pattern.CASE_INSENSITIVE); HashMap<String,Integer> tipo=new HashMap<>();
        for(int i=0;i<n.size();i++){ String s=n.get(i); Matcher m=a.matcher(s); String k; int p; if(m.matches()){ k=m.group(1); p=Integer.parseInt(m.group(2)); tipo.put(k,1); } else if((m=b.matcher(s)).matches()){ k=m.group(1)+".zip"; p=Integer.parseInt(m.group(2)); tipo.put(k,2); } else { k=s; p=100000; } g.computeIfAbsent(k,x->new TreeMap<>()).put(p,i); }
        LinkedHashMap<String,ArrayList<Integer>> o=new LinkedHashMap<>(); for(Map.Entry<String,TreeMap<Integer,Integer>> e:g.entrySet()){ int t=tipo.getOrDefault(e.getKey(),0); TreeMap<Integer,Integer> m=e.getValue(); if(t>0){ int q=1; for(int p:m.keySet()){ if(p==100000&&t==2) break; if(p!=q) throw new IOException("Manca il pezzo "+q+" di "+e.getKey()+". Scegli tutti i pezzi insieme."); q++; } if(t==2&&!m.containsKey(100000)) throw new IOException("Manca il pezzo finale, quello che finisce con .zip. Scegli tutti i pezzi insieme."); } o.put(e.getKey(),new ArrayList<>(m.values())); } return o; }

    Zip(Context c,List<Uri> pezzi) throws IOException { try{ base=new long[pezzi.size()]; for(int i=0;i<pezzi.size();i++){ ParcelFileDescriptor f=c.getContentResolver().openFileDescriptor(pezzi.get(i),"r"); if(f==null) throw new IOException("File non raggiungibile"); fd.add(f); FileChannel k=new FileInputStream(f.getFileDescriptor()).getChannel(); ch.add(k); base[i]=tot; tot+=k.size(); } leggi(); }catch(IOException|RuntimeException e){ close(); throw e instanceof IOException?(IOException)e:new IOException("Lo ZIP è rovinato o incompleto"); } }
    private int leggi(long pos,byte[] b,int off,int n) throws IOException { int fatti=0; while(fatti<n&&pos<tot){ int i=base.length-1; while(base[i]>pos) i--; ByteBuffer q=ByteBuffer.wrap(b,off+fatti,n-fatti); int k=ch.get(i).read(q,pos-base[i]); if(k<=0) break; fatti+=k; pos+=k; } return fatti; }
    private byte[] pezzo(long pos,int n) throws IOException { byte[] b=new byte[n]; if(leggi(pos,b,0,n)<n) throw new IOException("Lo ZIP è incompleto: manca un pezzo"); return b; }
    private static int u2(byte[] b,int i){ return b[i]&255|(b[i+1]&255)<<8; } private static long u4(byte[] b,int i){ return u2(b,i)|(long)u2(b,i+2)<<16; } private static long u8(byte[] b,int i){ return u4(b,i)|u4(b,i+4)<<32; }
    private void leggi() throws IOException { int n=(int)Math.min(tot,65557); if(n<22) throw new IOException("Non è uno ZIP"); byte[] b=pezzo(tot-n,n); int e=n-22; while(e>=0&&u4(b,e)!=0x06054b50L) e--; if(e<0) throw new IOException("Lo ZIP è incompleto: manca l'ultimo pezzo, oppure il file è rovinato");
        int dischi=u2(b,e+4)+1,dd=u2(b,e+6); long num=u2(b,e+10),dir=u4(b,e+12),pos=u4(b,e+16); if(e>=20&&u4(b,e-20)==0x07064b50L){ int d64=(int)u4(b,e-16); long p64=u8(b,e-12); dischi=(int)u4(b,e-4); byte[] z=pezzo(da(d64,p64),56); if(u4(z,0)!=0x06064b50L) throw new IOException("Lo ZIP è rovinato"); dd=(int)u4(z,20); num=u8(z,32); dir=u8(z,40); pos=u8(z,48); }
        if(dischi>1&&dischi!=base.length) throw new IOException("Questo ZIP è diviso in "+dischi+" pezzi e ne hai scelti "+base.length+". Scegli tutti i pezzi insieme."); if(dir>200_000_000L) throw new IOException("ZIP troppo grande"); byte[] d=pezzo(da(dischi>1?dd:0,pos),(int)dir); int i=0;
        for(long k=0;k<num&&i+46<=d.length;k++){ if(u4(d,i)!=0x02014b50L) throw new IOException("Lo ZIP è rovinato"); Dentro x=new Dentro(); x.flag=u2(d,i+8); x.metodo=u2(d,i+10); x.crc=u4(d,i+16); x.comp=u4(d,i+20); x.vero=u4(d,i+24); int ln=u2(d,i+28),le=u2(d,i+30),lc=u2(d,i+32); x.disco=u2(d,i+34); x.inizio=u4(d,i+42); x.nome=nome(d,i+46,ln,(x.flag&2048)!=0); for(int j=i+46+ln;j+4<=i+46+ln+le;){ int id=u2(d,j),l=u2(d,j+2); if(id==1){ int q=j+4; if(x.vero==0xFFFFFFFFL){ x.vero=u8(d,q); q+=8; } if(x.comp==0xFFFFFFFFL){ x.comp=u8(d,q); q+=8; } if(x.inizio==0xFFFFFFFFL){ x.inizio=u8(d,q); q+=8; } if(x.disco==0xFFFF) x.disco=(int)u4(d,q); } j+=4+l; } i+=46+ln+le+lc;
            if(x.nome.endsWith("/")||x.nome.startsWith("__MACOSX")||corto(x.nome).startsWith(".")) continue; if((x.flag&1)!=0) protetto=true; else if(Archivio.foto(x.nome)&&(x.metodo==0||x.metodo==8)) foto.add(x); else altri++; }
        if(foto.isEmpty()&&protetto) throw new IOException("Questo ZIP è protetto da password: aprilo con un'altra app e poi importa le foto."); foto.sort((p,q)->p.nome.compareToIgnoreCase(q.nome)); }
    private long da(int disco,long pos){ return base[Math.max(0,Math.min(base.length-1,disco))]+pos; }
    static String corto(String n){ return n.substring(n.lastIndexOf('/')+1); }
    private static String nome(byte[] b,int i,int n,boolean utf){ try{ return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b,i,n)).toString(); }catch(CharacterCodingException e){ return new String(b,i,n,StandardCharsets.ISO_8859_1); } }
    /** Scrive il contenuto vero di un file e controlla che sia intero. */
    synchronized void estrai(Dentro x,OutputStream o) throws IOException { long p=da(base.length>1&&x.disco<base.length?x.disco:0,x.inizio); byte[] h=pezzo(p,30); if(u4(h,0)!=0x04034b50L) throw new IOException("Lo ZIP è rovinato"); p+=30+u2(h,26)+u2(h,28); long resta=x.comp; byte[] a=new byte[65536],b=new byte[65536]; CRC32 crc=new CRC32(); Inflater f=x.metodo==8?new Inflater(true):null; try{ while(resta>0){ int k=leggi(p,a,0,(int)Math.min(a.length,resta)); if(k<=0) throw new IOException("Lo ZIP è incompleto: manca un pezzo"); p+=k; resta-=k; if(f==null){ crc.update(a,0,k); o.write(a,0,k); } else { f.setInput(a,0,k); int m; while((m=f.inflate(b))>0){ crc.update(b,0,m); o.write(b,0,m); } if(f.finished()) break; } } }catch(DataFormatException e){ throw new IOException("«"+corto(x.nome)+"» è rovinata dentro lo ZIP"); } finally { if(f!=null) f.end(); } if(crc.getValue()!=x.crc) throw new IOException("«"+corto(x.nome)+"» è rovinata dentro lo ZIP"); }
    @Override public void close(){ for(FileChannel k:ch) try{ k.close(); }catch(IOException ignored){} for(ParcelFileDescriptor f:fd) try{ f.close(); }catch(IOException ignored){} }
}
