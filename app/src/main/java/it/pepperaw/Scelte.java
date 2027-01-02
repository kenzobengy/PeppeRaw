package it.pepperaw;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.Base64;
import android.util.Base64OutputStream;
import android.util.Log;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.regex.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import org.json.*;

/** Le foto da far scegliere a chi ha posato: anteprime in un file solo, e i cuori che tornano indietro. La pagina è docs/index.html. */
final class Scelte {
    private Scelte(){}
    static final String PAGINA="https://kenzobengy.github.io/Download/scelta/"; static final int LATO=1600,MINI=360; /** Qualità della copia leggera dei video. */ static final float LEGGERO=.42f;
    /** Quante foto al massimo in un file: la pagina web è più pesante da aprire. */
    static final int PEZZO_WEB=100,PEZZO_DRIVE=200;

    // ----- cuori: per ogni foto (nome e dimensione) chi l'ha scelta -----
    private static HashMap<String,TreeSet<String>> cuori;
    private static HashMap<String,TreeSet<String>> tutti(Context c){ if(cuori==null){ cuori=new HashMap<>(); try{ String s=Archivio.leggi(file(c)); if(s!=null){ JSONObject o=new JSONObject(s); for(Iterator<String> i=o.keys();i.hasNext();){ String k=i.next(); JSONArray a=o.getJSONArray(k); TreeSet<String> t=new TreeSet<>(String.CASE_INSENSITIVE_ORDER); for(int j=0;j<a.length();j++) t.add(a.getString(j)); cuori.put(k,t); } } }catch(JSONException e){ Log.w("PeppeRaw","cuori",e); } } return cuori; }
    private static File file(Context c){ return new File(c.getFilesDir(),"cuori.json"); }
    static synchronized void scorda(){ cuori=null; }
    private static void salva(Context c){ try{ JSONObject o=new JSONObject(); for(Map.Entry<String,TreeSet<String>> e:tutti(c).entrySet()) if(!e.getValue().isEmpty()) o.put(e.getKey(),new JSONArray(e.getValue())); Archivio.scrivi(file(c),o.toString()); }catch(JSONException e){ Log.w("PeppeRaw","cuori",e); } }
    static synchronized List<String> di(Context c,String nome,long dim){ TreeSet<String> t=tutti(c).get(nome+"|"+dim); return t==null?Collections.emptyList():new ArrayList<>(t); }
    /** Una scelta nuova prende il posto di quella di prima della stessa persona, ma solo fra le foto che ha visto. */
    static synchronized void metti(Context c,String chi,Collection<String> viste,Collection<String> si){ HashMap<String,TreeSet<String>> m=tutti(c); for(String b:viste){ TreeSet<String> t=m.get(b); if(t!=null) t.remove(chi); } for(String b:si) m.computeIfAbsent(b,x->new TreeSet<>(String.CASE_INSENSITIVE_ORDER)).add(chi); m.values().removeIf(Set::isEmpty); salva(c); }
    /** Chi ha scelto fra queste foto, e quante. */
    static synchronized TreeMap<String,Integer> chi(Context c,Collection<Cataloghi.Foto> l){ TreeMap<String,Integer> r=new TreeMap<>(String.CASE_INSENSITIVE_ORDER); HashSet<String> viste=new HashSet<>(); for(Cataloghi.Foto f:l) if(viste.add(f.base())){ TreeSet<String> t=tutti(c).get(f.base()); if(t!=null) for(String n:t) r.merge(n,1,Integer::sum); } return r; }

    // ----- album mandati: serve a sapere quale foto è la numero tot -----
    static final class Mandato { String id,titolo,cat,album; final ArrayList<String> basi=new ArrayList<>(); }
    private static File fileMandati(Context c){ return new File(c.getFilesDir(),"mandati.json"); }
    static synchronized void segna(Context c,Mandato m){ try{ String s=Archivio.leggi(fileMandati(c)); JSONArray v=s==null?new JSONArray():new JSONArray(s),n=new JSONArray(); n.put(new JSONObject().put("id",m.id).put("t",m.titolo).put("c",m.cat).put("a",m.album).put("q",System.currentTimeMillis()).put("f",new JSONArray(m.basi))); for(int i=0;i<v.length()&&n.length()<300;i++) n.put(v.get(i)); Archivio.scrivi(fileMandati(c),n.toString()); }catch(JSONException e){ Log.w("PeppeRaw","mandati",e); } }
    static synchronized Mandato mandato(Context c,String id){ try{ String s=Archivio.leggi(fileMandati(c)); JSONArray v=s==null?new JSONArray():new JSONArray(s); for(int i=0;i<v.length();i++){ JSONObject o=v.getJSONObject(i); if(!o.getString("id").equals(id)) continue; Mandato m=new Mandato(); m.id=id; m.titolo=o.getString("t"); m.cat=o.optString("c"); m.album=o.optString("a"); JSONArray f=o.getJSONArray("f"); for(int j=0;j<f.length();j++) m.basi.add(f.getString(j)); return m; } }catch(JSONException e){ Log.w("PeppeRaw","mandati",e); } return null; }

    // ----- immagini -----
    /** Miniatura e foto grande. Se non l'hai ancora toccata si usa il JPEG che la fotocamera ha messo nel RAW: è immediato. */
    static byte[][] immagini(Context c,Archivio.Voce v,int[] mis) throws IOException { Bitmap b=null; if(Archivio.video(v.nome)){ b=Video.miniatura(c,v,LATO); if(b==null) throw new IOException("video non leggibile"); } if(b==null&&!v.lavorata&&!"peppe".equals(v.uri.getScheme())) try{ b=Archivio.raw(v.nome)?dentroRaw(c,v):Archivio.tiff(v.nome)?null:ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(),Cataloghi.vero(v.uri)),(d,i,s)->{ d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB)); float k=LATO/(float)Math.max(i.getSize().getWidth(),i.getSize().getHeight()); if(k<1) d.setTargetSize(Math.max(1,Math.round(i.getSize().getWidth()*k)),Math.max(1,Math.round(i.getSize().getHeight()*k))); }); }catch(Exception e){ Log.w("PeppeRaw","anteprima "+v.nome,e); }
        if(b==null) b=sviluppata(c,v); try{ b=ridotta(b,LATO); mis[0]=b.getWidth(); mis[1]=b.getHeight(); byte[] g=jpeg(b,82); Bitmap m=ridotta(b,MINI); byte[] p=jpeg(m,72); if(m!=b) m.recycle(); return new byte[][]{p,g}; } finally { b.recycle(); } }
    private static Bitmap ridotta(Bitmap b,int lato){ float k=lato/(float)Math.max(b.getWidth(),b.getHeight()); if(k>=1) return b; Bitmap m=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*k)),Math.max(1,Math.round(b.getHeight()*k)),true); return m; }
    private static byte[] jpeg(Bitmap b,int q) throws IOException { ByteArrayOutputStream o=new ByteArrayOutputStream(1<<18); if(!b.compress(Bitmap.CompressFormat.JPEG,q,o)) throw new IOException("Immagine non salvata"); return o.toByteArray(); }
    private static Bitmap dentroRaw(Context c,Archivio.Voce v) throws IOException { try(ParcelFileDescriptor d=c.getContentResolver().openFileDescriptor(Cataloghi.vero(v.uri),"r")){ int[] g={0}; byte[] j=d==null?null:Motore.miniatura(d.getFd(),g); if(j==null) return null; BitmapFactory.Options o=new BitmapFactory.Options(); o.inJustDecodeBounds=true; BitmapFactory.decodeByteArray(j,0,j.length,o); int l=Math.max(o.outWidth,o.outHeight); if(l<1200) return null; o.inSampleSize=Math.max(1,Integer.highestOneBit(l/LATO)); o.inJustDecodeBounds=false; o.inPreferredColorSpace=ColorSpace.get(ColorSpace.Named.SRGB); Bitmap b=BitmapFactory.decodeByteArray(j,0,j.length,o); if(b==null) return null; int a=g[0]==3?180:g[0]==5?270:g[0]==6?90:0; if(a!=0&&b.getWidth()>b.getHeight()||a==180){ Matrix m=new Matrix(); m.postRotate(a); Bitmap r=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true); if(r!=b) b.recycle(); b=r; } return b; } }
    private static Bitmap sviluppata(Context c,Archivio.Voce v) throws IOException { Regola r=Archivio.regola(c,v.uri); long h=Anteprime.apri(c,v.uri,v.nome,Rumore.cod(c,v.uri,v.nome,r)); try{ Archivio.prepara(c,v.uri,h,r,0); float[] p=r.motore(),l=r.motoreLivelli(); p[Regola.SPAZIO]=0; int[] m=Motore.misure(h,p); double s=Math.min(1,LATO/(double)Math.max(m[0],m[1])); int w=Math.max(1,(int)(m[0]*s)),k=Math.max(1,(int)(m[1]*s)); Bitmap b=Bitmap.createBitmap(w,k,Bitmap.Config.ARGB_8888); if(!Motore.rendi(h,p,l,s,0,0,w,k,b,0,-1)) throw new IOException("Sviluppo non riuscito"); return b; } finally { Motore.chiudi(h); } }

    // ----- il file da mandare -----
    /** Un file pronto. chiave: solo per Drive, sta nel link e mai nel file. */
    static final class Pronto { File file; Mandato m; String chiave; int foto; }
    static File cartella(Context c) throws IOException { File d=new File(c.getCacheDir(),"manda"); if(!d.isDirectory()&&!d.mkdirs()) throw new IOException("Cartella non creata"); return d; }
    static ArrayList<Pronto> prepara(Context c,Cataloghi.Cat k,String album,List<Cataloghi.Foto> quali,String titolo,boolean drive,Cataloghi.Passo p) throws IOException { File[] v=cartella(c).listFiles(); if(v!=null) for(File x:v) if(!x.delete()) x.deleteOnExit();
        LinkedHashMap<String,Cataloghi.Foto> u=new LinkedHashMap<>(); for(Cataloghi.Foto f:quali) if(!f.variante()) u.putIfAbsent(f.base(),f); ArrayList<Cataloghi.Foto> l=new ArrayList<>(u.values()); l.sort((a,b)->a.data!=b.data?Long.compare(a.data,b.data):a.nome.compareToIgnoreCase(b.nome)); int q=drive?PEZZO_DRIVE:PEZZO_WEB,n=(l.size()+q-1)/q; ArrayList<Pronto> o=new ArrayList<>();
        for(int i=0;i<n;i++){ int da=i*l.size()/n,a=(i+1)*l.size()/n; Pronto x=uno(c,k,album,l,da,a,titolo+(n>1?" ("+(i+1)+" di "+n+")":""),drive,p); if(x==null) return null; if(x.foto>0) o.add(x); } for(Pronto x:o) segna(c,x.m); return o; }
    private static Pronto uno(Context c,Cataloghi.Cat k,String album,List<Cataloghi.Foto> l,int da,int a,String titolo,boolean drive,Cataloghi.Passo p) throws IOException { Pronto r=new Pronto(); Mandato m=r.m=new Mandato(); m.id=Cataloghi.id(); m.titolo=titolo; m.cat=k.id; m.album=album; File t=File.createTempFile("scelta",".tmp",cartella(c)); try{ JSONArray f=new JSONArray(); long dove=0;
            try(OutputStream o=new BufferedOutputStream(new FileOutputStream(t))){ for(int i=da;i<a;i++){ Cataloghi.Foto x=l.get(i); if(!p.a(i,l.size(),x.nome)) return null; int[] s=new int[2]; byte[][] g; try{ g=immagini(c,Cataloghi.voce(c,x),s); }catch(IOException e){ if(Cataloghi.pieno(e)) throw e; Log.w("PeppeRaw","salto "+x.nome,e); continue; } ArrayList<Object> q=new ArrayList<>(Arrays.asList(x.nome,s[0],s[1],dove,g[0].length,dove+g[0].length,g[1].length)); File vd=null; try{ if(Archivio.video(x.nome)){ vd=File.createTempFile("video",".mp4",cartella(c)); boolean[] st={false}; final int n0=i; try{ VideoCopia.fai(c,x.uri,Video.colori(c,Archivio.regola(c,x.uri)),1280,LEGGERO,vd,()->st[0],w->{ if(!p.a(n0,l.size(),x.nome+": "+w+"%")) st[0]=true; }); }catch(Exception e){ if(st[0]) return null; if(Cataloghi.pieno(e)) throw new IOException(e.getMessage()); Log.w("PeppeRaw","video "+x.nome,e); continue; } q.add(dove+g[0].length+g[1].length); q.add(vd.length()); } f.put(new JSONArray(q)); o.write(g[0]); o.write(g[1]); dove+=g[0].length+g[1].length; if(vd!=null){ try(InputStream z=new FileInputStream(vd)){ Libreria.copia(z,o); } dove+=vd.length(); } } finally { if(vd!=null&&vd.exists()&&!vd.delete()) vd.deleteOnExit(); } m.basi.add(x.base()); } }
            r.foto=f.length(); if(r.foto==0) return r; byte[] e=new JSONObject().put("id",m.id).put("t",titolo).put("f",f).toString().getBytes(StandardCharsets.UTF_8); ByteArrayOutputStream z=new ByteArrayOutputStream(); DataOutputStream d=new DataOutputStream(z); d.write("PEPPESC1".getBytes(StandardCharsets.US_ASCII)); d.writeInt(e.length); d.write(e); byte[] testa=z.toByteArray();
            if(drive){ byte[] ch=new byte[32],iv=new byte[12]; SecureRandom s=new SecureRandom(); s.nextBytes(ch); s.nextBytes(iv); r.chiave=Base64.encodeToString(ch,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING); r.file=new File(cartella(c),m.id+".foto"); byte[] tt=new byte[testa.length+(int)t.length()]; System.arraycopy(testa,0,tt,0,testa.length); try(DataInputStream i=new DataInputStream(new FileInputStream(t))){ i.readFully(tt,testa.length,(int)t.length()); } Cipher y=Cipher.getInstance("AES/GCM/NoPadding"); y.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(ch,"AES"),new GCMParameterSpec(128,iv)); byte[] cz=y.doFinal(tt); try(OutputStream o=new FileOutputStream(r.file)){ o.write("PEPPESC2".getBytes(StandardCharsets.US_ASCII)); o.write(iv); o.write(cz); } }
            else { String pg; try(InputStream i=c.getAssets().open("index.html")){ ByteArrayOutputStream b=new ByteArrayOutputStream(); Libreria.copia(i,b); pg=b.toString("UTF-8"); } int q=pg.lastIndexOf("<!--FOTO-->"); if(q<0) throw new IOException("Pagina rovinata"); r.file=new File(cartella(c),"Scegli "+pulito(titolo)+".html"); try(OutputStream o=new BufferedOutputStream(new FileOutputStream(r.file))){ o.write((pg.substring(0,q)+"<script id=\"dati\" type=\"text/plain\">").getBytes(StandardCharsets.UTF_8)); try(Base64OutputStream b=new Base64OutputStream(new FilterOutputStream(o){ @Override public void write(byte[] w,int i,int n) throws IOException { out.write(w,i,n); } @Override public void close(){} },Base64.NO_WRAP); InputStream i=new FileInputStream(t)){ b.write(testa); Libreria.copia(i,b); } o.write(("</script>"+pg.substring(q+11)).getBytes(StandardCharsets.UTF_8)); } } return r;
        }catch(java.security.GeneralSecurityException|JSONException e){ throw new IOException(e.getMessage()); } finally { if(!t.delete()) t.deleteOnExit(); } }
    static String pulito(String s){ s=s.replaceAll("[^\\p{L}\\p{N} ._()-]","").trim(); return s.isEmpty()?"album":s.length()>60?s.substring(0,60).trim():s; }
    static String link(Pronto p,String cartella,String chiave){ return PAGINA+"#d="+cartella+"&n="+p.m.id+".foto&k="+chiave+"&c="+p.chiave; }

    // ----- il messaggio che torna -----
    static final class Ricevuta { String id,chi; byte[] si; final ArrayList<String> nomi=new ArrayList<>(); }
    private static final Pattern CODICE=Pattern.compile("pr1\\.([a-z0-9]{4,40})\\.([a-z2-7]+)\\.([a-z2-7]+)\\.fine",Pattern.CASE_INSENSITIVE),ELENCO=Pattern.compile("(?m)^\\d+ foto: (.+)$");
    /** Tutte le scelte dentro un testo: può essere una conversazione intera. */
    static ArrayList<Ricevuta> leggi(String s){ ArrayList<Ricevuta> l=new ArrayList<>(); Matcher m=CODICE.matcher(s); int da=0; while(m.find()){ Ricevuta r=new Ricevuta(); r.id=m.group(1).toLowerCase(Locale.ROOT); r.chi=new String(b32(m.group(2)),StandardCharsets.UTF_8).trim(); r.si=b32(m.group(3)); Matcher e=ELENCO.matcher(s.substring(da,m.start())); String z=null; while(e.find()) z=e.group(1); if(z!=null) for(String n:z.split(", ")) if(!n.trim().isEmpty()) r.nomi.add(n.trim()); da=m.end(); if(!r.chi.isEmpty()) l.add(r); } return l; }
    static byte[] b32(String s){ ByteArrayOutputStream o=new ByteArrayOutputStream(); int v=0,n=0; for(char c:s.toLowerCase(Locale.ROOT).toCharArray()){ v=v<<5|(c>='a'?c-'a':c-'2'+26); n+=5; if(n>=8){ o.write(v>>n-8); n-=8; v&=(1<<n)-1; } } return o.toByteArray(); }
    /** Mette i cuori. Restituisce quante foto, o -1 se l'album non l'ha mandato questo dispositivo. */
    static int applica(Context c,Ricevuta r){ Mandato m=mandato(c,r.id); if(m==null) return -1; ArrayList<String> si=new ArrayList<>(); for(int i=0;i<m.basi.size();i++) if(i/8<r.si.length&&(r.si[i/8]&(128>>(i&7)))!=0) si.add(m.basi.get(i)); metti(c,r.chi,m.basi,si); return si.size(); }

    // ----- nomi di file, per esempio i JPEG esportati da un altro programma -----
    static String senza(String n){ n=n.substring(n.lastIndexOf('/')+1); int i=n.lastIndexOf('.'); return (i>0?n.substring(0,i):n).toLowerCase(Locale.ROOT); }
    private static final Pattern CODA=Pattern.compile("( ?\\(\\d{1,3}\\)|[-_ ](modifica(to)?|edit(ed)?|copia|copy|migliorat\\p{L}*|enhanced|hdr|fotoluce|pepperaw|\\d{1,2}))$");
    /** Le foto con questi nomi: [trovate, senza riscontro]. Due foto con lo stesso nome prendono il cuore tutte e due. */
    static ArrayList<?>[] cerca(Collection<Cataloghi.Foto> dove,Collection<String> nomi){ HashMap<String,LinkedHashSet<String>> per=new HashMap<>(); for(Cataloghi.Foto f:dove) if(!f.variante()) per.computeIfAbsent(senza(f.nome),x->new LinkedHashSet<>()).add(f.base()); LinkedHashSet<String> si=new LinkedHashSet<>(); ArrayList<String> no=new ArrayList<>(); for(String n:nomi){ String s=senza(n); LinkedHashSet<String> t=per.get(s); for(int i=0;i<4&&t==null;i++){ Matcher m=CODA.matcher(s); if(!m.find()||m.start()==0) break; s=s.substring(0,m.start()); t=per.get(s); } if(t==null) no.add(n.substring(n.lastIndexOf('/')+1)); else si.addAll(t); } return new ArrayList<?>[]{new ArrayList<>(si),no}; }
}
