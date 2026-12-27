package it.pepperaw;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Regolazioni, stelline, stili e apertura dei file. */
public class Archivio {
    public static class Voce { public Uri uri; public String nome="",dove="",cartella=""; public long data,dim,arrivo; Zip zip; Zip.Dentro dentro; public int stelle,tag; public boolean lavorata; }
    private static final Set<String> RAW=new HashSet<>(Arrays.asList("nef","nrw","raf","dng","arw","sr2","cr2","cr3","crw","rw2","orf","pef","srw","3fr","iiq","rwl","erf","mrw","x3f","gpr"));
    public static String est(String n){ int i=n.lastIndexOf('.'); return i<0?"":n.substring(i+1).toLowerCase(Locale.ROOT); }
    public static boolean raw(String n){ return RAW.contains(est(n)); }
    public static boolean tiff(String n){ return est(n).equals("tif")||est(n).equals("tiff"); }
    public static boolean foto(String n){ String e=est(n); return raw(n)||tiff(n)||e.equals("jpg")||e.equals("jpeg")||e.equals("png")||e.equals("heic")||e.equals("webp"); }

    static String chiave(Uri u){ return impronta(u.toString()); }
    static String impronta(String x){ try{ StringBuilder s=new StringBuilder(); for(byte b:java.security.MessageDigest.getInstance("SHA-1").digest(x.getBytes(StandardCharsets.UTF_8))) s.append(String.format("%02x",b)); return s.toString(); }catch(Exception e){ throw new IllegalStateException(e); } }
    private static File dir(Context c,String n){ File f=new File(c.getFilesDir(),n); if(!f.isDirectory()&&!f.mkdirs()) android.util.Log.w("PeppeRaw","cartella "+n); return f; }
    static String leggi(File f){ try(InputStream i=new FileInputStream(f)){ ByteArrayOutputStream o=new ByteArrayOutputStream(); byte[] b=new byte[8192]; int k; while((k=i.read(b))>0) o.write(b,0,k); return o.toString("UTF-8"); }catch(IOException e){ return null; } }
    static synchronized void scrivi(File f,String s){ File t=new File(f.getPath()+".tmp"); try(OutputStream o=new FileOutputStream(t)){ o.write(s.getBytes(StandardCharsets.UTF_8)); }catch(IOException e){ android.util.Log.w("PeppeRaw","salvataggio",e); return; } if(!t.renameTo(f)) android.util.Log.w("PeppeRaw","rinomina "+f); }

    public static Regola regola(Context c,Uri u){ return Regola.da(leggi(new File(dir(c,"regole"),chiave(u)+".json"))); }
    public static void salva(Context c,Uri u,Regola r){ File f=new File(dir(c,"regole"),chiave(u)+".json"); if(!r.toccata()){ if(f.exists()&&!f.delete()) android.util.Log.w("PeppeRaw","pulizia"); } else scrivi(f,r.json()); new File(dir(c,"anteprime"),chiave(u)+".jpg").delete(); }
    public static void leggiVoce(Context c,Voce v){ String k=chiave(v.uri); int s=c.getSharedPreferences("stelle",0).getInt(k,0); v.stelle=s&15; v.tag=s>>4; v.lavorata=new File(dir(c,"regole"),k+".json").exists(); }
    public static void salvaVoce(Context c,Voce v){ c.getSharedPreferences("stelle",0).edit().putInt(chiave(v.uri),v.stelle|v.tag<<4).apply(); }
    static int stelle(Context c,Uri u){ return c.getSharedPreferences("stelle",0).getInt(chiave(u),0); }
    static void stelle(Context c,Uri u,int s){ if(s!=stelle(c,u)) c.getSharedPreferences("stelle",0).edit().putInt(chiave(u),s).apply(); }
    /** La foto ha un indirizzo nuovo: la seguono regolazioni, stelle, miniatura e riconoscimento. */
    static void scorda(Context c,Uri u){ c.getSharedPreferences("stelle",0).edit().remove(chiave(u)).apply(); for(String[] q:new String[][]{{"regole",".json"},{"anteprime",".jpg"}}){ File f=new File(dir(c,q[0]),chiave(u)+q[1]); if(f.exists()&&!f.delete()) f.deleteOnExit(); } }
    static void sposta(Context c,Uri da,Uri a){ stelle(c,a,stelle(c,da)); c.getSharedPreferences("stelle",0).edit().remove(chiave(da)).apply(); for(String[] q:new String[][]{{"regole",".json"},{"anteprime",".jpg"},{"ia",".bin"}}){ File f=new File(dir(c,q[0]),chiave(da)+q[1]),g=new File(dir(c,q[0]),chiave(a)+q[1]); if(f.exists()&&!f.renameTo(g)) android.util.Log.w("PeppeRaw","non spostato "+f); } Anteprime.sposta(c,da,a); }
    /** Anteprima della foto sviluppata, per la griglia. */
    public static void salvaAnteprima(Context c,Uri u,Bitmap b){ float k=360f/Math.max(b.getWidth(),b.getHeight()); Bitmap m=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*k)),Math.max(1,Math.round(b.getHeight()*k)),true); try(OutputStream o=new FileOutputStream(new File(dir(c,"anteprime"),chiave(u)+".jpg"))){ m.compress(Bitmap.CompressFormat.JPEG,86,o); }catch(IOException ignored){} }

    /** Apre la foto nel motore. Va chiamato fuori dal filo dell'interfaccia. */
    public static long apri(Context c,Uri u,String nome,int resa) throws IOException { u=Cataloghi.vero(u); final Uri z=u;
        if("peppe".equals(u.getScheme())) try(ParcelFileDescriptor f=ParcelFileDescriptor.open(Cataloghi.ricevuta(c,u),ParcelFileDescriptor.MODE_READ_ONLY)){ long h=Motore.apriAnteprima(f.getFd(),-1,0); if(h==0) throw new IOException("L'anteprima è rovinata"); return h; }
        if(raw(nome)||tiff(nome)) try(ParcelFileDescriptor f=c.getContentResolver().openFileDescriptor(u,"r")){ if(f==null) throw new IOException("File non raggiungibile"); return Motore.apri(f.getFd(),resa,tiff(nome)); }
        Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(),z),(d,i,s)->{ d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.DISPLAY_P3)); });
        if(b.getConfig()!=Bitmap.Config.ARGB_8888) b=b.copy(Bitmap.Config.ARGB_8888,false); return Motore.daBitmap(b,1);
    }
    /** Porta nel motore tutto ciò che non è un cursore: correzioni, maschere, forme, sfondo. Restituisce un avviso, oppure null. */
    public static String prepara(Context c,Uri u,long h,Regola r,int daTogliere){ correzioni(h,r,daTogliere); String e=null; if(r.serveIA()) e=IA.assicura(c,u,h); for(int i=0;i<r.livelli.size();i++) if(!maschera(h,i,r.livelli.get(i))&&e==null) e="In questa foto non trovo: "+r.livelli.get(i).nome.toLowerCase(Locale.ITALY); fluido(h,r); protezione(h,r); finitura(h,r); scontorno(h,r); sfondo(c,h,r); return e; }
    public static int quante(Regola r){ int n=0; for(Regola.Livello l:r.livelli) if(l.ritocco()&&l.acceso&&l.v[Regola.L_OPAC]>0) n+=l.corr.size(); return n; }
    /** Rifà cerotti e timbri nell'ordine dei livelli. */
    static void correzioni(long h,Regola r,int daTogliere){ if(daTogliere>0) Motore.togliCerotti(h,1<<20); for(Regola.Livello l:r.livelli) if(l.ritocco()&&l.acceso&&l.v[Regola.L_OPAC]>0) for(Regola.Corr x:l.corr) correggi(h,l,x); }
    static boolean correggi(long h,Regola.Livello l,Regola.Corr x){ float[] d=Motore.correggi(h,l.tipo()==Regola.TIMBRO?1:0,x.xy,x.raggio,x.morbido,l.v[Regola.L_OPAC]/100,x.trova,x.dx,x.dy); if(d==null) return false; x.dx=d[0]; x.dy=d[1]; x.trova=false; return true; }
    private static int[] mis(long h){ float[] d=Motore.dati(h); float k=1024/Math.max(d[0],d[1]); return new int[]{Math.max(2,Math.round(d[0]*k)),Math.max(2,Math.round(d[1]*k))}; }
    private static byte[] piano(Bitmap b){ int w=b.getWidth(),hh=b.getHeight(); java.nio.ByteBuffer o=java.nio.ByteBuffer.allocate(b.getRowBytes()*hh); b.copyPixelsToBuffer(o); byte[] a=o.array(); if(b.getRowBytes()==w) return a; byte[] z=new byte[w*hh]; for(int y=0;y<hh;y++) System.arraycopy(a,y*b.getRowBytes(),z,y*w,w); return z; }
    private static byte[] unisci(byte[]... a){ int n=0; for(byte[] x:a) n+=x.length; byte[] o=new byte[n]; n=0; for(byte[] x:a){ System.arraycopy(x,0,o,n,x.length); n+=x.length; } return o; }
    public static boolean maschera(long h,int i,Regola.Livello l){ int t=l.tipo(); if(l.ritocco()) return true; int[] m=mis(h); boolean ok=true;
        if(t==Regola.PENNELLO||t==Regola.AUTO){ Bitmap b; if(t==Regola.AUTO){ int[] q=new int[3]; byte[] d=Motore.maschAuto(h,(int)l.v[Regola.L_AUTO],(int)l.v[Regola.L_VISO],q); ok=d!=null; if(d!=null){ m=new int[]{q[0],q[1]}; if(l.tratti.isEmpty()){ Motore.maschera(h,i,m[0],m[1],d); return true; } } b=Bitmap.createBitmap(m[0],m[1],Bitmap.Config.ALPHA_8); if(d!=null){ byte[] z=d; if(b.getRowBytes()!=m[0]){ z=new byte[b.getRowBytes()*m[1]]; for(int y=0;y<m[1];y++) System.arraycopy(d,y*m[0],z,y*b.getRowBytes(),m[0]); } b.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(z)); } } else b=Bitmap.createBitmap(m[0],m[1],Bitmap.Config.ALPHA_8);
            Canvas q=new Canvas(b); for(Regola.Tratto x:l.tratti) disegna(q,x,x.gomma,m[0],m[1]); Motore.maschera(h,i,m[0],m[1],piano(b)); return ok; }
        if(t==Regola.OGGETTO){ boolean c=false; for(Regola.Tratto x:l.tratti) c|=!x.gomma; byte[] d=c?Motore.selezione(h,2*m[0],2*m[1],dueParti(l.tratti,2*m[0],2*m[1],0),false):null; if(d==null) Motore.maschera(h,i,0,0,null); else Motore.maschera(h,i,2*m[0],2*m[1],d); return true; }
        if(l.tratti.isEmpty()){ Motore.maschera(h,i,0,0,null); return true; } Bitmap a=Bitmap.createBitmap(m[0],m[1],Bitmap.Config.ALPHA_8),g=Bitmap.createBitmap(m[0],m[1],Bitmap.Config.ALPHA_8); Canvas ca=new Canvas(a),cg=new Canvas(g); for(Regola.Tratto x:l.tratti){ disegna(ca,x,x.gomma,m[0],m[1]); disegna(cg,x,!x.gomma,m[0],m[1]); } Motore.maschera(h,i,m[0],m[1],unisci(piano(a),piano(g))); return true; }
    /** Prendi e lascia fuori. da=0: tratti di un livello; da=4: segni dello scontorno 4 e 5. */
    private static byte[] dueParti(List<Regola.Tratto> l,int w,int hh,int da){ byte[][] z=new byte[2][]; for(int k=0;k<2;k++){ Bitmap b=Bitmap.createBitmap(w,hh,Bitmap.Config.ALPHA_8); Canvas q=new Canvas(b); for(Regola.Tratto x:l){ if(da>0&&x.modo<da) continue; int s=da>0?x.modo-da:x.gomma?1:0; disegna(q,x,s!=k,w,hh); } z[k]=piano(b); b.recycle(); } return unisci(z); }
    /** I pennelli della Finitura: 0 falso profilo, 1 ritocco, 2 schiarisci, 3 scurisci, 4 togli il D&B, 5 e 6 mappa sfumata sì e no, 7 il Colore della Separazione frequenze; i segni tolti sul Dettaglio (8) vanno al motore uno per uno. L'ultimo tratto vince. */
    static void finitura(long h,Regola r){ int[] m=null; { ArrayList<Float> s=new ArrayList<>(); for(Regola.Tratto x:r.finiti) if(x.modo==8){ s.add(x.raggio); s.add(x.morbido); s.add(x.xy.length/2f); for(float q:x.xy) s.add(q); } float[] v=new float[s.size()]; for(int i=0;i<v.length;i++) v[i]=s.get(i); Motore.segni(h,v); } for(int k=0;k<8;k++){ boolean c=false; for(Regola.Tratto x:r.finiti) c|=x.modo==k&&!x.gomma; if(!c){ Motore.maschera(h,-10-k,0,0,null); continue; } if(m==null) m=mis(h); Bitmap b=Bitmap.createBitmap(m[0],m[1],Bitmap.Config.ALPHA_8); Canvas q=new Canvas(b); for(Regola.Tratto x:r.finiti){ boolean db=k>=2&&k<=4&&x.modo>=2&&x.modo<=4,mp=k>=5&&k<=6&&x.modo>=5&&x.modo<=6; if(x.modo==k) disegna(q,x,x.gomma,m[0],m[1]); else if(db||mp) disegna(q,x,true,m[0],m[1]); } Motore.maschera(h,-10-k,m[0],m[1],piano(b)); b.recycle(); } }
    static void protezione(long h,Regola r){ if(r.protetti.isEmpty()){ Motore.maschera(h,-1,0,0,null); return; } int[] m=mis(h); Bitmap b=Bitmap.createBitmap(m[0],m[1],Bitmap.Config.ALPHA_8); Canvas q=new Canvas(b); for(Regola.Tratto x:r.protetti) disegna(q,x,x.gomma,m[0],m[1]); Motore.maschera(h,-1,m[0],m[1],piano(b)); }
    /** Segni sullo scontorno: 0 togli, 1 tieni, 2 capelli, 3 netto. L'ultimo passato vince. */
    static void segni(long h,Regola r){ if(r.scontorno.isEmpty()){ Motore.ritoccaScontorno(h,0,0,null); return; } int[] m=mis(h); boolean og=false; for(Regola.Tratto x:r.scontorno) og|=x.modo==4; byte[] ob=null; if(og){ m=new int[]{2*m[0],2*m[1]}; ob=Motore.selezione(h,m[0],m[1],dueParti(r.scontorno,m[0],m[1],4),true); } byte[][] z=new byte[4][]; for(int k=0;k<4;k++){ Bitmap b=Bitmap.createBitmap(m[0],m[1],Bitmap.Config.ALPHA_8); Canvas q=new Canvas(b); for(Regola.Tratto x:r.scontorno) if(x.modo<4) disegna(q,x,x.modo!=k&&(x.modo<2)==(k<2),m[0],m[1],x.modo==k||(x.modo<2)==(k<2)); z[k]=piano(b); } if(ob!=null) for(int i=0;i<ob.length;i++){ int v=Math.min(ob[i]&255,255-(z[0][i]&255)); if(v>(z[1][i]&255)) z[1][i]=(byte)v; } Motore.ritoccaScontorno(h,m[0],m[1],unisci(z)); }
    static void scontorno(long h,Regola r){ segni(h,r); if(r.p[Regola.SF]>0||r.luci()) Motore.scontorna(h); }
    static void fluido(long h,Regola r){ Motore.fluido(h,-1,null,0,0); Motore.bloccaSfondo(h,r.blocca); for(Regola.Tratto x:r.fluidi) Motore.fluido(h,x.modo,x.xy,x.raggio,x.forza); if(!r.zone.isEmpty()){ float[] z=new float[r.zone.size()*6]; for(int i=0;i<r.zone.size();i++) System.arraycopy(r.zone.get(i),0,z,i*6,6); Motore.fluido(h,9,z,0,0); } }
    private static synchronized void murale(Context c,int n){ if(Motore.haMurale(n)) return; try(InputStream i=c.getAssets().open(n==0?"murale.webp":"finestra"+n+".webp")){ BitmapFactory.Options o=new BitmapFactory.Options(); o.inPremultiplied=false; Bitmap b=BitmapFactory.decodeStream(i,null,o); if(b!=null){ Motore.murale(n,b); b.recycle(); } }catch(IOException|OutOfMemoryError e){ android.util.Log.w("PeppeRaw","murale",e); } }
    static void sfondo(Context c,long h,Regola r){ if(r.disegno()>=0) murale(c,r.disegno()); if(r.p[Regola.SF]!=99||r.sfondo.isEmpty()){ return; } try{ File f=new File(dir(c,"sfondi"),r.sfondo); Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(f),(d,i,s)->{ d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.DISPLAY_P3)); }); if(b.getConfig()!=Bitmap.Config.ARGB_8888) b=b.copy(Bitmap.Config.ARGB_8888,false); Motore.sfondo(h,b,1); b.recycle(); }catch(Exception e){ android.util.Log.w("PeppeRaw","sfondo",e); } }
    /** Copia una foto fra gli sfondi personali, al massimo a 3000 punti. */
    static String aggiungiSfondo(Context c,Uri u) throws IOException { Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(),u),(d,i,s)->{ d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); float k=3000f/Math.max(i.getSize().getWidth(),i.getSize().getHeight()); if(k<1) d.setTargetSize(Math.max(1,Math.round(i.getSize().getWidth()*k)),Math.max(1,Math.round(i.getSize().getHeight()*k))); }); String n="s"+System.currentTimeMillis()+".jpg"; try(OutputStream o=new FileOutputStream(new File(dir(c,"sfondi"),n))){ if(!b.compress(Bitmap.CompressFormat.JPEG,94,o)) throw new IOException("Immagine non salvata"); } return n; }
    static String[] sfondi(Context c){ String[] n=dir(c,"sfondi").list(); if(n==null) return new String[0]; Arrays.sort(n); return n; }
    static File fileSfondo(Context c,String n){ return new File(dir(c,"sfondi"),n); }
    static File fileIA(Context c,Uri u){ return new File(dir(c,"ia"),chiave(Cataloghi.vero(u))+".bin"); }
    static void disegna(Canvas q,Regola.Tratto t,boolean gomma,int w,int h){ disegna(q,t,gomma,w,h,true); }
    static void disegna(Canvas q,Regola.Tratto t,boolean gomma,int w,int h,boolean si){ if(!si) return; Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(0xFF000000); float r=t.raggio*Math.max(w,h),m=r*t.morbido/100; p.setStrokeWidth(Math.max(1.5f,2*(r-m*.7f))); if(m>1) p.setMaskFilter(new BlurMaskFilter(m*.7f,BlurMaskFilter.Blur.NORMAL)); if(gomma) p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT)); Path k=new Path(); if(t.xy.length<2) return; k.moveTo(t.xy[0]*w,t.xy[1]*h); if(t.xy.length==2) k.lineTo(t.xy[0]*w+.1f,t.xy[1]*h); for(int i=2;i+1<t.xy.length;i+=2) k.lineTo(t.xy[i]*w,t.xy[i+1]*h); q.drawPath(k,p); }

    /** RAW senza anteprima dentro (come quelli scattati qui): si sviluppa una volta e si tiene la miniatura. */
    private static synchronized Bitmap sviluppata(Context c,Voce v,int lato) throws IOException { Regola r=regola(c,v.uri); long h=Anteprime.file(c,v.uri,r.resa).exists()?Anteprime.apri(c,v.uri,v.nome,r.resa):apri(c,v.uri,v.nome,1); try{ float[] p=r.motore(); int[] m=Motore.misure(h,p); double s=Math.min(1,Math.max(360,lato)/(double)Math.max(m[0],m[1])); int w=Math.max(1,(int)(m[0]*s)),k=Math.max(1,(int)(m[1]*s)); Bitmap b=Bitmap.createBitmap(w,k,Bitmap.Config.ARGB_8888); if(!Motore.rendi(h,p,new float[0],s,0,0,w,k,b,0,-1)) return null; if(!"file".equals(v.uri.getScheme())||Cataloghi.dentro(c,v.uri)) salvaAnteprima(c,v.uri,b); return b; } finally { Motore.chiudi(h); } }
    /** Dentro uno ZIP: si estrae in un file di passaggio, si guarda e si butta. */
    private static Bitmap daZip(Context c,Voce v,int lato){ File f=null; try{ f=File.createTempFile("zip","."+est(v.nome),c.getCacheDir()); try(OutputStream o=new BufferedOutputStream(new FileOutputStream(f))){ v.zip.estrai(v.dentro,o); } Voce w=new Voce(); w.uri=Uri.fromFile(f); w.nome=v.nome; if(raw(v.nome)) return miniatura(c,w,lato); if(tiff(v.nome)) return null; return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f),(d,i,s)->{ d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); int g=Math.max(i.getSize().getWidth(),i.getSize().getHeight())/lato; if(g>1) d.setTargetSampleSize(g); }); }catch(Exception e){ return null; } finally { if(f!=null&&!f.delete()) f.deleteOnExit(); } }
    public static Bitmap miniatura(Context c,Voce v,int lato){
        if(v.zip!=null) return daZip(c,v,lato);
        File f=new File(dir(c,"anteprime"),chiave(v.uri)+".jpg"); if(f.exists()){ Bitmap b=BitmapFactory.decodeFile(f.getPath()); if(b!=null) return b; }
        final Uri vu=Cataloghi.vero(v.uri); try{ if("peppe".equals(v.uri.getScheme())||!vu.equals(v.uri)||raw(v.nome)&&v.lavorata&&Anteprime.file(c,v.uri,regola(c,v.uri).resa).exists()) return sviluppata(c,v,lato); if(raw(v.nome)) try(ParcelFileDescriptor d=c.getContentResolver().openFileDescriptor(v.uri,"r")){ int[] g={0}; byte[] j=d==null?null:Motore.miniatura(d.getFd(),g); if(j==null) return d==null?null:sviluppata(c,v,lato); BitmapFactory.Options o=new BitmapFactory.Options(); o.inJustDecodeBounds=true; BitmapFactory.decodeByteArray(j,0,j.length,o); o.inSampleSize=Math.max(1,Integer.highestOneBit(Math.max(o.outWidth,o.outHeight)/lato)); o.inJustDecodeBounds=false; o.inPreferredConfig=Bitmap.Config.RGB_565; Bitmap b=BitmapFactory.decodeByteArray(j,0,j.length,o); if(b==null) return null; int a=g[0]==3?180:g[0]==5?270:g[0]==6?90:0; if(a!=0&&b.getWidth()>b.getHeight()||a==180){ Matrix m=new Matrix(); m.postRotate(a); b=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true); } return b; }
            if(tiff(v.nome)) return null; if("file".equals(v.uri.getScheme())) return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(),v.uri),(d,i,s)->{ d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); int g=Math.max(i.getSize().getWidth(),i.getSize().getHeight())/lato; if(g>1) d.setTargetSampleSize(g); }); return c.getContentResolver().loadThumbnail(v.uri,new android.util.Size(lato,lato),null); }catch(Exception e){ return null; }
    }

    // ----- stili -----
    public static LinkedHashMap<String,Regola> pronti(){ LinkedHashMap<String,Regola> m=new LinkedHashMap<>();
        m.put("Studio chiaro",s(Regola.ESP,.8f,Regola.SAT,19,Regola.BIANCO,15,Regola.NERO,-15,Regola.CHI,8,Regola.STR,8));
        m.put("Studio chiaro con ritocco viso",s(Regola.ESP,.8f,Regola.SAT,19,Regola.BIANCO,15,Regola.NERO,-15,Regola.CHI,8,Regola.STR,8,Regola.VIS+Regola.R_BORSE,30,Regola.VIS+Regola.R_OMBRA,15,Regola.VIS+Regola.R_MACCHIE,19,Regola.VIS+Regola.R_IR_S,8,Regola.VIS+Regola.R_IR_D,8,Regola.VIS+Regola.R_SC_S,17,Regola.VIS+Regola.R_SC_D,17));
        m.put("Fondale nero",s(Regola.ESP,1.3f,Regola.NERO,-30,Regola.ALTE,-15,Regola.CHI,8,Regola.STR,6,Regola.SAT,8,Regola.PROT_PELLE,1));
        m.put("Ritratto morbido",s(Regola.CON,-8,Regola.LUM,5,Regola.OMBRE,12,Regola.CHI,-8,Regola.PELLE,30,Regola.SAT,8,Regola.PROT_PELLE,1));
        m.put("Interni caldi",s(Regola.OMBRE,22,Regola.ALTE,-30,Regola.LUM,4,Regola.CHI,6,Regola.SAT,10,Regola.PROT_PELLE,1,Regola.RUOTE+5,55,Regola.RUOTE+6,16,Regola.RUOTE+8,60,Regola.RUOTE+9,14));
        m.put("Concerto",s(Regola.ALTE,-45,Regola.OMBRE,18,Regola.NERO,-20,Regola.CON,8,Regola.CHI,12,Regola.RUM_L,70,Regola.RUM_C,75));
        m.put("Paesaggio",s(Regola.ALTE,-35,Regola.OMBRE,20,Regola.CHI,16,Regola.STR,14,Regola.SAT,22,Regola.FOSCHIA,12));
        m.put("Autunno",s(Regola.CON,8,Regola.ALTE,-20,Regola.OMBRE,10,Regola.CHI,6,Regola.SAT,10,Regola.PROT_PELLE,1,Regola.HSL+4,6,Regola.HSL+6,-60,Regola.HSL+7,22,Regola.HSL+9,-100,Regola.HSL+10,-15,Regola.HSL+16,-25,Regola.RUOTE+2,40,Regola.RUOTE+3,12,Regola.RUOTE+5,70,Regola.RUOTE+6,8,Regola.RUOTE+8,70,Regola.RUOTE+9,16));
        m.put("Pellicola calda",s(Regola.CON,6,Regola.NERO,20,Regola.SAT,-10,Regola.RUOTE+2,215,Regola.RUOTE+3,18,Regola.RUOTE+8,62,Regola.RUOTE+9,22,Regola.GRANA,18));
        m.put("Bianco e nero",s(Regola.BN,1,Regola.BN_R,12,Regola.BN_R+1,8,Regola.BN_R+4,-20,Regola.CON,8,Regola.CHI,8));
        m.put("Bianco e nero deciso",s(Regola.BN,1,Regola.BN_R,20,Regola.BN_R+4,-35,Regola.CON,20,Regola.NERO,-25,Regola.CHI,18,Regola.STR,12,Regola.GRANA,22)); return m; }
    /** Stili per le foto fatte al volo: vintage, pellicola, colori. I numeri sono indici di Regola e valori. */
    public static LinkedHashMap<String,Regola> veloci(){ LinkedHashMap<String,Regola> m=new LinkedHashMap<>();
        m.put("Estate '78",s(1,-10f,3,-12f,6,-15f,79,30f,80,242f,57,62f,58,14f,59,20f,60,12f,65,74f,66,26f,21,22f,14,-18f));
        m.put("Istantanea",s(1,6f,3,-14f,79,26f,80,238f,59,190f,60,22f,62,30f,63,8f,65,60f,66,24f,14,-22f,21,12f));
        m.put("Rosa sbiadito",s(1,-14f,3,-10f,5,14f,79,38f,80,248f,59,285f,60,16f,62,340f,63,12f,65,22f,66,18f,21,16f));
        m.put("Pellicola verde",s(1,8f,3,-16f,79,20f,59,165f,60,24f,62,80f,63,10f,65,60f,66,16f,21,26f,14,-14f));
        m.put("Cinema",s(1,12f,3,6f,79,8f,59,205f,60,34f,62,30f,63,8f,65,66f,66,20f,14,-16f));
        m.put("Notte neon",s(1,16f,3,26f,79,14f,59,265f,60,48f,62,310f,63,18f,65,190f,66,26f,14,-20f));
        m.put("Colori pieni",s(1,10f,3,38f,5,12f,4,-20f,8,10f,10,8f,23,1f));
        m.put("Tramonto",s(1,6f,3,16f,57,48f,58,20f,59,300f,60,16f,65,56f,66,36f,14,-12f));
        m.put("Aria chiara",s(1,-12f,2,12f,3,-6f,4,-15f,5,28f,79,14f,8,-8f,57,200f,58,5f,65,40f,66,8f));
        m.put("Seppia",s(26,1f,1,6f,79,22f,80,244f,57,62f,58,38f,21,20f,14,-20f));
        m.put("Bianco e nero sgranato",s(26,1f,1,26f,7,-20f,8,16f,10,12f,21,48f,22,30f,14,-22f,79,6f));
        return m; }
    private static Regola s(float... v){ Regola r=new Regola(); for(int i=0;i<v.length;i+=2) r.p[(int)v[i]]=v[i+1]; return r; }
    public static LinkedHashMap<String,Regola> miei(Context c){ LinkedHashMap<String,Regola> m=new LinkedHashMap<>(); try{ String t=leggi(new File(c.getFilesDir(),"stili.json")); if(t!=null){ JSONArray a=new JSONArray(t); for(int i=0;i<a.length();i++) m.put(a.getJSONObject(i).getString("nome"),Regola.da(a.getJSONObject(i).getString("r"))); } }catch(JSONException ignored){} return m; }
    /** Le silhouette salvate dall'utente: nome, numeri della silhouette (da Z_X), sfondo e bianco e nero. */
    public static LinkedHashMap<String,float[]> silhouette(Context c){ LinkedHashMap<String,float[]> m=new LinkedHashMap<>(); try{ String t=leggi(new File(c.getFilesDir(),"silhouette.json")); if(t!=null){ JSONArray a=new JSONArray(t); for(int i=0;i<a.length();i++){ JSONArray v=a.getJSONObject(i).getJSONArray("v"); float[] f=new float[v.length()]; for(int k=0;k<f.length;k++) f[k]=(float)v.getDouble(k); m.put(a.getJSONObject(i).getString("nome"),f); } } }catch(JSONException ignored){} return m; }
    public static void salvaSilhouette(Context c,LinkedHashMap<String,float[]> m){ try{ JSONArray a=new JSONArray(); for(Map.Entry<String,float[]> e:m.entrySet()){ JSONArray v=new JSONArray(); for(float x:e.getValue()) v.put(x); a.put(new JSONObject().put("nome",e.getKey()).put("v",v)); } scrivi(new File(c.getFilesDir(),"silhouette.json"),a.toString()); }catch(JSONException ignored){} }
    public static void salvaMiei(Context c,LinkedHashMap<String,Regola> m){ try{ JSONArray a=new JSONArray(); for(Map.Entry<String,Regola> e:m.entrySet()) a.put(new JSONObject().put("nome",e.getKey()).put("r",e.getValue().json())); scrivi(new File(c.getFilesDir(),"stili.json"),a.toString()); }catch(JSONException ignored){} }
    public static Regola appunti(Context c){ String t=leggi(new File(c.getFilesDir(),"appunti.json")); return t==null?null:Regola.da(t); }
    public static void copia(Context c,Regola r){ scrivi(new File(c.getFilesDir(),"appunti.json"),r.json()); }
}
