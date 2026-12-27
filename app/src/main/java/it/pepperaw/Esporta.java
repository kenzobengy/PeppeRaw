package it.pepperaw;

import android.content.*;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.IntConsumer;

/** Sviluppo a piena risoluzione e salvataggio in Immagini/PeppeRaw. */
public class Esporta {
    public static class Opzioni { public boolean tiff; /** Il file resta dentro FotoLuce. */ public boolean privata; /** Misura per Instagram: 1080 di larghezza se è verticale, 1440 se è orizzontale. */ public boolean insta; public int qualita=95,lato=0,spazio=0;
        public static Opzioni leggi(Context c){ SharedPreferences s=c.getSharedPreferences("esporta",0); Opzioni o=new Opzioni(); o.tiff=s.getBoolean("tiff",false); o.qualita=s.getInt("qualita",95); o.lato=s.getInt("lato",0); o.spazio=s.getInt("spazio",0); return o; }
        public void salva(Context c){ c.getSharedPreferences("esporta",0).edit().putBoolean("tiff",tiff).putInt("qualita",qualita).putInt("lato",lato).putInt("spazio",spazio).apply(); } }
    static int perInstagram(int w,int h){ return w>=h?1440:Math.min(1920,Math.round(1080f*h/w)); }
    public static final String[] SPAZI={"sRGB (web e telefono)","Display P3","Adobe RGB (stampa)"};
    private static final ColorSpace.Named[] CS={ColorSpace.Named.SRGB,ColorSpace.Named.DISPLAY_P3,ColorSpace.Named.ADOBE_RGB};

    public static Uri una(Context c,long h,Regola r,String nome,Opzioni o,IntConsumer passo) throws IOException {
        float[] p=r.motore(),l=r.motoreLivelli(); p[Regola.SPAZIO]=o.spazio; int[] m=Motore.misure(h,p); int lato=o.insta?perInstagram(m[0],m[1]):o.lato; double s=lato>0?Math.min(1,lato/(double)Math.max(m[0],m[1])):1; int rd=Motore.ridotta(h); if(rd>0){ float[] d=Motore.dati(h); s=Math.min(s,rd/(double)Math.max(d[0],d[1])); } int w=Math.max(1,(int)(m[0]*s)),hh=Math.max(1,(int)(m[1]*s)); int i=nome.lastIndexOf('.'); String base=(i>0?nome.substring(0,i):nome)+"_FotoLuce";
        ContentValues v=new ContentValues(); v.put(MediaStore.Images.Media.DISPLAY_NAME,base+(o.tiff?".tif":".jpg")); v.put(MediaStore.Images.Media.MIME_TYPE,o.tiff?"image/tiff":"image/jpeg"); v.put(MediaStore.Images.Media.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/PeppeRaw"); v.put(MediaStore.Images.Media.IS_PENDING,1); ContentResolver cr=c.getContentResolver(); Uri u=o.privata?Uri.fromFile(Cataloghi.posto(c,base+(o.tiff?".tif":".jpg"))):cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v); if(u==null) throw new IOException("Non riesco a creare il file");
        boolean ok=false; File tmp=new File(c.getCacheDir(),"esporta.jpg"); try{
            if(o.tiff){ passo.accept(10); try(ParcelFileDescriptor f=o.privata?ParcelFileDescriptor.open(new File(u.getPath()),ParcelFileDescriptor.MODE_READ_WRITE|ParcelFileDescriptor.MODE_CREATE):cr.openFileDescriptor(u,"rw")){ if(f==null||!Motore.tiff(h,p,l,s,f.getFd())) throw new IOException("Scrittura non riuscita: controlla lo spazio libero"); } }
            else { Bitmap b; try{ b=Bitmap.createBitmap(w,hh,Bitmap.Config.ARGB_8888,false,ColorSpace.get(CS[o.spazio])); }catch(OutOfMemoryError e){ throw new IOException("Memoria insufficiente: scegli una dimensione più piccola"); }
                int R=512; for(int y=0;y<hh;y+=R){ int q=Math.min(R,hh-y); if(!Motore.rendi(h,p,l,s,0,y,w,q,b,y,-1)) throw new IOException("Sviluppo non riuscito"); passo.accept(5+85*(y+q)/hh); }
                try(OutputStream f=new BufferedOutputStream(new FileOutputStream(tmp))){ if(!b.compress(Bitmap.CompressFormat.JPEG,o.qualita,f)) throw new IOException("JPEG non riuscito"); } b.recycle(); dati(tmp,Motore.info(h));
                try(InputStream a=new FileInputStream(tmp);OutputStream f=o.privata?new FileOutputStream(u.getPath()):cr.openOutputStream(u,"w")){ if(f==null) throw new IOException("File non scrivibile"); byte[] z=new byte[65536]; int k; while((k=a.read(z))>0) f.write(z,0,k); } }
            if(!o.privata){ v.clear(); v.put(MediaStore.Images.Media.IS_PENDING,0); cr.update(u,v,null,null); } ok=true; passo.accept(100); return u;
        } finally { if(!ok){ if(o.privata) Cataloghi.butta(u); else cr.delete(u,null,null); } if(tmp.exists()&&!tmp.delete()) tmp.deleteOnExit(); } }
    private static void dati(File f,String info){ try{ ExifInterface x=new ExifInterface(f.getPath()); x.setAttribute(ExifInterface.TAG_SOFTWARE,"FotoLuce"); String[] a=info.split("\\|",-1); if(a.length>=9){ x.setAttribute(ExifInterface.TAG_MAKE,a[0]); x.setAttribute(ExifInterface.TAG_MODEL,a[1]); x.setAttribute("ISOSpeedRatings",a[3]); String t=a[4]; double e=t.startsWith("1/")?1/Double.parseDouble(t.substring(2)):Double.parseDouble(t); if(e>0) x.setAttribute(ExifInterface.TAG_EXPOSURE_TIME,String.valueOf(e)); x.setAttribute(ExifInterface.TAG_F_NUMBER,a[5]); x.setAttribute(ExifInterface.TAG_FOCAL_LENGTH,a[6]+"/1"); long s=Long.parseLong(a[7]); if(s>0){ SimpleDateFormat d=new SimpleDateFormat("yyyy:MM:dd HH:mm:ss",Locale.ROOT); d.setTimeZone(TimeZone.getTimeZone("UTC")); String g=d.format(new Date(s*1000)); x.setAttribute(ExifInterface.TAG_DATETIME,g); x.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL,g); } if(!a[8].trim().isEmpty()) x.setAttribute(ExifInterface.TAG_ARTIST,a[8].trim()); } x.saveAttributes(); }catch(Exception e){ android.util.Log.w("PeppeRaw","dati di scatto",e); } }
}
