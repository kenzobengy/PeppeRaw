package it.pepperaw;

import android.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.webkit.MimeTypeMap;
import java.io.*;
import java.util.*;

/** Le foto del telefono viste dall'app, e la copia di quelle nuove nella memoria del telefono. */
final class Libreria {
    private Libreria(){}
    static final String SCATTI="DCIM/PeppeRaw/",IMPORTATE="Pictures/PeppeRaw/Importate/",SVILUPPATE="Pictures/PeppeRaw/";
    static final String[] ALBUM={"Tutte","Scattate","Importate","Sviluppate"},ORDINI={"Più recenti","Più vecchie","Nome","Dimensione"},TIPI={"Tutti i tipi","Solo RAW","Solo JPEG e simili","Solo video"};

    static String[] permessi(){ return Build.VERSION.SDK_INT>=34?new String[]{Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VIDEO,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED}:Build.VERSION.SDK_INT>=33?new String[]{Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VIDEO}:new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}; }
    private static boolean ha(Context c,String p){ return c.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED; }
    static boolean tutto(Context c){ return ha(c,Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_IMAGES:Manifest.permission.READ_EXTERNAL_STORAGE); }
    static boolean inParte(Context c){ return tutto(c)||Build.VERSION.SDK_INT>=34&&ha(c,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED); }

    /** Tutte le foto che so aprire. Fuori dal filo dell'interfaccia. */
    static ArrayList<Archivio.Voce> elenco(Context c){ ArrayList<Archivio.Voce> l=new ArrayList<>(); cerca(c,MediaStore.Images.Media.EXTERNAL_CONTENT_URI,null,l); cerca(c,MediaStore.Downloads.EXTERNAL_CONTENT_URI,MediaStore.MediaColumns.RELATIVE_PATH+" LIKE 'Download/PeppeRaw/%'",l); return l; }
    /** Foto e video, per scegliere cosa mettere in un catalogo. */
    static ArrayList<Archivio.Voce> conVideo(Context c){ ArrayList<Archivio.Voce> l=elenco(c); if(Build.VERSION.SDK_INT<33||ha(c,Manifest.permission.READ_MEDIA_VIDEO)||inParte(c)) cerca(c,MediaStore.Video.Media.EXTERNAL_CONTENT_URI,null,l); return l; }
    static boolean videoPermesso(Context c){ return Build.VERSION.SDK_INT<33||ha(c,Manifest.permission.READ_MEDIA_VIDEO); }
    /** Arrivate sul telefono da quel momento in poi, in secondi. */
    static ArrayList<Archivio.Voce> arrivate(Context c,long da){ ArrayList<Archivio.Voce> l=new ArrayList<>(); cerca(c,MediaStore.Images.Media.EXTERNAL_CONTENT_URI,MediaStore.MediaColumns.DATE_ADDED+">="+da,l); return l; }
    private static void cerca(Context c,Uri t,String dove,ArrayList<Archivio.Voce> l){ String[] q={MediaStore.MediaColumns._ID,MediaStore.MediaColumns.DISPLAY_NAME,MediaStore.MediaColumns.DATE_MODIFIED,MediaStore.MediaColumns.SIZE,MediaStore.MediaColumns.RELATIVE_PATH,MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,MediaStore.MediaColumns.DATE_TAKEN,MediaStore.MediaColumns.DATE_ADDED}; try(Cursor k=c.getContentResolver().query(t,q,dove,null,null)){ while(k!=null&&k.moveToNext()){ String n=k.getString(1); if(n==null||!Archivio.buono(n)) continue; Archivio.Voce v=new Archivio.Voce(); v.uri=ContentUris.withAppendedId(t,k.getLong(0)); v.nome=n; long mo=k.getLong(2)*1000,pr=k.getLong(6); v.data=pr>0?pr:mo; v.arrivo=k.getLong(7); v.dim=k.getLong(3); v.dove=k.getString(4)==null?"":k.getString(4); v.cartella=k.getString(5)==null?"":k.getString(5); if(v.dove.startsWith("Download/PeppeRaw/")||v.dove.startsWith("Movies/PeppeRaw/Importate/")) v.dove=IMPORTATE; Archivio.leggiVoce(c,v); l.add(v); } }catch(RuntimeException e){ android.util.Log.w("PeppeRaw","libreria",e); } }
    static boolean inAlbum(Archivio.Voce v,int a){ return a==0||a==1&&v.dove.equals(SCATTI)||a==2&&v.dove.equals(IMPORTATE)||a==3&&v.dove.equals(SVILUPPATE); }
    static boolean diTipo(Archivio.Voce v,int t){ boolean d=Archivio.video(v.nome); return t==0||t==3&&d||t==1&&Archivio.raw(v.nome)||t==2&&!d&&!Archivio.raw(v.nome); }
    static Comparator<Archivio.Voce> ordine(int o){ Comparator<Archivio.Voce> n=(a,b)->a.nome.compareToIgnoreCase(b.nome); switch(o){ case 0: return Comparator.comparingLong((Archivio.Voce v)->-v.data).thenComparing(n); case 1: return Comparator.comparingLong((Archivio.Voce v)->v.data).thenComparing(n); case 2: return n; default: return Comparator.comparingLong((Archivio.Voce v)->-v.dim).thenComparing(n); } }

    interface Scrivi { void a(OutputStream o) throws IOException; }
    static String mime(String n){ String m=MimeTypeMap.getSingleton().getMimeTypeFromExtension(Archivio.est(n)); return m!=null&&(m.startsWith("image/")||m.startsWith("video/"))?m:null; }
    /** Crea una foto nella memoria del telefono. Se il telefono non riconosce il formato come immagine la mette in Download/PeppeRaw. */
    static Uri nuova(Context c,String nome,String dove,Scrivi s) throws IOException { String m=mime(nome); IOException e=null; if(m!=null) try{ boolean d=m.startsWith("video/"); return metti(c,d?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Images.Media.EXTERNAL_CONTENT_URI,nome,m,d?dove.replace("Pictures/","Movies/"):dove,s); }catch(IllegalArgumentException x){ e=new IOException(x.getMessage()); } return metti(c,MediaStore.Downloads.EXTERNAL_CONTENT_URI,nome,"application/octet-stream","Download/PeppeRaw/",s); }
    private static Uri metti(Context c,Uri t,String nome,String mime,String dove,Scrivi s) throws IOException { ContentResolver r=c.getContentResolver(); ContentValues v=new ContentValues(); v.put(MediaStore.MediaColumns.DISPLAY_NAME,nome); v.put(MediaStore.MediaColumns.MIME_TYPE,mime); v.put(MediaStore.MediaColumns.RELATIVE_PATH,dove); v.put(MediaStore.MediaColumns.IS_PENDING,1); Uri u=r.insert(t,v); if(u==null) throw new IOException("Non riesco a creare il file"); boolean ok=false; try{ try(OutputStream o=r.openOutputStream(u,"w")){ if(o==null) throw new IOException("File non scrivibile"); BufferedOutputStream b=new BufferedOutputStream(o,1<<16); s.a(b); b.flush(); } v.clear(); v.put(MediaStore.MediaColumns.IS_PENDING,0); r.update(u,v,null,null); ok=true; return u; } finally { if(!ok) r.delete(u,null,null); } }
    /** Un file vuoto da riempire in Download/PeppeRaw. */
    static Uri vuotoInDownload(Context c,String nome){ ContentValues v=new ContentValues(); v.put(MediaStore.MediaColumns.DISPLAY_NAME,nome); v.put(MediaStore.MediaColumns.MIME_TYPE,"application/octet-stream"); v.put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/PeppeRaw/"); return c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v); }
    static void copia(InputStream i,OutputStream o) throws IOException { byte[] b=new byte[1<<16]; int k; while((k=i.read(b))>0) o.write(b,0,k); }
}
