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
    public static class Voce { public Uri uri; public String nome=""; public long data; public int stelle,tag; public boolean lavorata; }
    private static final Set<String> RAW=new HashSet<>(Arrays.asList("nef","nrw","raf","dng","arw","sr2","cr2","cr3","crw","rw2","orf","pef","srw","3fr","iiq","rwl","erf","mrw","x3f","gpr"));
    public static String est(String n){ int i=n.lastIndexOf('.'); return i<0?"":n.substring(i+1).toLowerCase(Locale.ROOT); }
    public static boolean raw(String n){ return RAW.contains(est(n)); }
    public static boolean tiff(String n){ return est(n).equals("tif")||est(n).equals("tiff"); }
    public static boolean foto(String n){ String e=est(n); return raw(n)||tiff(n)||e.equals("jpg")||e.equals("jpeg")||e.equals("png")||e.equals("heic")||e.equals("webp"); }

    private static String chiave(Uri u){ try{ StringBuilder s=new StringBuilder(); for(byte b:java.security.MessageDigest.getInstance("SHA-1").digest(u.toString().getBytes(StandardCharsets.UTF_8))) s.append(String.format("%02x",b)); return s.toString(); }catch(Exception e){ throw new IllegalStateException(e); } }
    private static File dir(Context c,String n){ File f=new File(c.getFilesDir(),n); if(!f.isDirectory()&&!f.mkdirs()) android.util.Log.w("PeppeRaw","cartella "+n); return f; }
    static String leggi(File f){ try(InputStream i=new FileInputStream(f)){ ByteArrayOutputStream o=new ByteArrayOutputStream(); byte[] b=new byte[8192]; int k; while((k=i.read(b))>0) o.write(b,0,k); return o.toString("UTF-8"); }catch(IOException e){ return null; } }
    static synchronized void scrivi(File f,String s){ File t=new File(f.getPath()+".tmp"); try(OutputStream o=new FileOutputStream(t)){ o.write(s.getBytes(StandardCharsets.UTF_8)); }catch(IOException e){ android.util.Log.w("PeppeRaw","salvataggio",e); return; } if(!t.renameTo(f)) android.util.Log.w("PeppeRaw","rinomina "+f); }

    public static Regola regola(Context c,Uri u){ return Regola.da(leggi(new File(dir(c,"regole"),chiave(u)+".json"))); }
    public static void salva(Context c,Uri u,Regola r){ File f=new File(dir(c,"regole"),chiave(u)+".json"); if(!r.toccata()){ if(f.exists()&&!f.delete()) android.util.Log.w("PeppeRaw","pulizia"); } else scrivi(f,r.json()); new File(dir(c,"anteprime"),chiave(u)+".jpg").delete(); }
    public static void leggiVoce(Context c,Voce v){ String k=chiave(v.uri); int s=c.getSharedPreferences("stelle",0).getInt(k,0); v.stelle=s&15; v.tag=s>>4; v.lavorata=new File(dir(c,"regole"),k+".json").exists(); }
    public static void salvaVoce(Context c,Voce v){ c.getSharedPreferences("stelle",0).edit().putInt(chiave(v.uri),v.stelle|v.tag<<4).apply(); }
    /** Anteprima della foto sviluppata, per la griglia. */
    public static void salvaAnteprima(Context c,Uri u,Bitmap b){ float k=360f/Math.max(b.getWidth(),b.getHeight()); Bitmap m=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*k)),Math.max(1,Math.round(b.getHeight()*k)),true); try(OutputStream o=new FileOutputStream(new File(dir(c,"anteprime"),chiave(u)+".jpg"))){ m.compress(Bitmap.CompressFormat.JPEG,86,o); }catch(IOException ignored){} }

    /** Apre la foto nel motore. Va chiamato fuori dal filo dell'interfaccia. */
    public static long apri(Context c,Uri u,String nome,int resa) throws IOException {
        if(raw(nome)||tiff(nome)) try(ParcelFileDescriptor f=c.getContentResolver().openFileDescriptor(u,"r")){ if(f==null) throw new IOException("File non raggiungibile"); return Motore.apri(f.getFd(),resa,tiff(nome)); }
        Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(),u),(d,i,s)->{ d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.DISPLAY_P3)); });
        if(b.getConfig()!=Bitmap.Config.ARGB_8888) b=b.copy(Bitmap.Config.ARGB_8888,false); return Motore.daBitmap(b,1);
    }
    /** Porta nel motore maschere a pennello e cerotti salvati. */
    public static void prepara(long h,Regola r){ for(float[] x:r.cerotti) Motore.cerotto(h,x[0],x[1],x[2]); for(int i=0;i<r.livelli.size();i++) if(r.livelli.get(i).v[Regola.L_TIPO]==3) maschera(h,i,r.livelli.get(i)); }
    public static void maschera(long h,int i,Regola.Livello l){ float[] d=Motore.dati(h); float k=1024/Math.max(d[0],d[1]); int w=Math.max(2,Math.round(d[0]*k)),hh=Math.max(2,Math.round(d[1]*k)); Bitmap b=Bitmap.createBitmap(w,hh,Bitmap.Config.ALPHA_8); Canvas q=new Canvas(b); for(Regola.Tratto t:l.tratti) disegna(q,t,w,hh);
        java.nio.ByteBuffer o=java.nio.ByteBuffer.allocate(b.getRowBytes()*hh); b.copyPixelsToBuffer(o); byte[] a=o.array(); if(b.getRowBytes()!=w){ byte[] z=new byte[w*hh]; for(int y=0;y<hh;y++) System.arraycopy(a,y*b.getRowBytes(),z,y*w,w); a=z; } Motore.maschera(h,i,w,hh,a); }
    static void disegna(Canvas q,Regola.Tratto t,int w,int h){ Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(0xFF000000); float r=t.raggio*Math.max(w,h),m=r*t.morbido/100; p.setStrokeWidth(Math.max(1.5f,2*(r-m*.7f))); if(m>1) p.setMaskFilter(new BlurMaskFilter(m*.7f,BlurMaskFilter.Blur.NORMAL)); if(t.gomma) p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT)); Path k=new Path(); if(t.xy.length<2) return; k.moveTo(t.xy[0]*w,t.xy[1]*h); if(t.xy.length==2) k.lineTo(t.xy[0]*w+.1f,t.xy[1]*h); for(int i=2;i+1<t.xy.length;i+=2) k.lineTo(t.xy[i]*w,t.xy[i+1]*h); q.drawPath(k,p); }

    public static Bitmap miniatura(Context c,Voce v,int lato){
        File f=new File(dir(c,"anteprime"),chiave(v.uri)+".jpg"); if(f.exists()){ Bitmap b=BitmapFactory.decodeFile(f.getPath()); if(b!=null) return b; }
        try{ if(raw(v.nome)) try(ParcelFileDescriptor d=c.getContentResolver().openFileDescriptor(v.uri,"r")){ int[] g={0}; byte[] j=d==null?null:Motore.miniatura(d.getFd(),g); if(j==null) return null; BitmapFactory.Options o=new BitmapFactory.Options(); o.inJustDecodeBounds=true; BitmapFactory.decodeByteArray(j,0,j.length,o); o.inSampleSize=Math.max(1,Integer.highestOneBit(Math.max(o.outWidth,o.outHeight)/lato)); o.inJustDecodeBounds=false; o.inPreferredConfig=Bitmap.Config.RGB_565; Bitmap b=BitmapFactory.decodeByteArray(j,0,j.length,o); if(b==null) return null; int a=g[0]==3?180:g[0]==5?270:g[0]==6?90:0; if(a!=0&&b.getWidth()>b.getHeight()||a==180){ Matrix m=new Matrix(); m.postRotate(a); b=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true); } return b; }
            if(tiff(v.nome)) return null; return c.getContentResolver().loadThumbnail(v.uri,new android.util.Size(lato,lato),null); }catch(Exception e){ return null; }
    }

    // ----- stili -----
    public static LinkedHashMap<String,Regola> pronti(){ LinkedHashMap<String,Regola> m=new LinkedHashMap<>();
        m.put("Studio chiaro",s(Regola.ESP,.8f,Regola.SAT,19,Regola.BIANCO,15,Regola.NERO,-15,Regola.CHI,8,Regola.STR,8));
        m.put("Fondale nero",s(Regola.ESP,1.3f,Regola.NERO,-30,Regola.ALTE,-15,Regola.CHI,8,Regola.STR,6,Regola.SAT,8,Regola.PROT_PELLE,1));
        m.put("Ritratto morbido",s(Regola.CON,-8,Regola.LUM,5,Regola.OMBRE,12,Regola.CHI,-8,Regola.PELLE,30,Regola.SAT,8,Regola.PROT_PELLE,1));
        m.put("Interni caldi",s(Regola.OMBRE,22,Regola.ALTE,-30,Regola.LUM,4,Regola.CHI,6,Regola.SAT,10,Regola.PROT_PELLE,1));
        m.put("Concerto",s(Regola.ALTE,-45,Regola.OMBRE,18,Regola.NERO,-20,Regola.CON,8,Regola.CHI,12,Regola.RUM_L,70,Regola.RUM_C,75));
        m.put("Paesaggio",s(Regola.ALTE,-35,Regola.OMBRE,20,Regola.CHI,16,Regola.STR,14,Regola.SAT,22,Regola.FOSCHIA,12));
        m.put("Pellicola calda",s(Regola.CON,6,Regola.NERO,20,Regola.SAT,-10,Regola.RUOTE+2,215,Regola.RUOTE+3,18,Regola.RUOTE+8,62,Regola.RUOTE+9,22,Regola.GRANA,18));
        m.put("Bianco e nero",s(Regola.BN,1,Regola.BN_R,12,Regola.BN_R+1,8,Regola.BN_R+4,-20,Regola.CON,8,Regola.CHI,8));
        m.put("Bianco e nero deciso",s(Regola.BN,1,Regola.BN_R,20,Regola.BN_R+4,-35,Regola.CON,20,Regola.NERO,-25,Regola.CHI,18,Regola.STR,12,Regola.GRANA,22)); return m; }
    private static Regola s(float... v){ Regola r=new Regola(); for(int i=0;i<v.length;i+=2) r.p[(int)v[i]]=v[i+1]; return r; }
    public static LinkedHashMap<String,Regola> miei(Context c){ LinkedHashMap<String,Regola> m=new LinkedHashMap<>(); try{ String t=leggi(new File(c.getFilesDir(),"stili.json")); if(t!=null){ JSONArray a=new JSONArray(t); for(int i=0;i<a.length();i++) m.put(a.getJSONObject(i).getString("nome"),Regola.da(a.getJSONObject(i).getString("r"))); } }catch(JSONException ignored){} return m; }
    public static void salvaMiei(Context c,LinkedHashMap<String,Regola> m){ try{ JSONArray a=new JSONArray(); for(Map.Entry<String,Regola> e:m.entrySet()) a.put(new JSONObject().put("nome",e.getKey()).put("r",e.getValue().json())); scrivi(new File(c.getFilesDir(),"stili.json"),a.toString()); }catch(JSONException ignored){} }
    public static Regola appunti(Context c){ String t=leggi(new File(c.getFilesDir(),"appunti.json")); return t==null?null:Regola.da(t); }
    public static void copia(Context c,Regola r){ scrivi(new File(c.getFilesDir(),"appunti.json"),r.json()); }
}
