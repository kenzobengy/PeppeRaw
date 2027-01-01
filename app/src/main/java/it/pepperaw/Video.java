package it.pepperaw;

import android.content.*;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.util.Size;
import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Quello che serve dei video: miniatura, durata, un fotogramma, i colori. */
final class Video {
    private Video(){}
    private static final ConcurrentHashMap<String,Long> DURATE=new ConcurrentHashMap<>();
    static String durata(Uri u){ Long d=DURATE.get(Cataloghi.vero(u).toString()); return d==null?"":tempo(d); }
    static String tempo(long ms){ long s=Math.round(ms/1000.0); return s>=3600?String.format(Locale.ITALY,"%d:%02d:%02d",s/3600,s/60%60,s%60):String.format(Locale.ITALY,"%d:%02d",s/60,s%60); }
    /** I colori scelti come tabella; null se il video resta com'è. */
    static byte[] colori(Context c,Regola r) throws IOException { return neutro(r)?null:Tabelle.di(c,r); }
    static boolean neutro(Regola r){ Regola n=new Regola(); for(int i=0;i<Regola.NPAR;i++) if(r.p[i]!=n.p[i]&&!(i==Regola.PROF&&r.p[i]==0)) return false; for(int i=0;i<5;i++) if(!Regola.dritta(r.curve.get(i))) return false; return true; }
    private static MediaMetadataRetriever apri(Context c,Uri u) throws IOException { MediaMetadataRetriever m=new MediaMetadataRetriever(); boolean ok=false; try{ m.setDataSource(c,Cataloghi.vero(u)); ok=true; return m; }catch(RuntimeException e){ throw new IOException("video non leggibile"); } finally { if(!ok) chiudi(m); } }
    private static void chiudi(MediaMetadataRetriever m){ try{ m.release(); }catch(Exception ignored){} }
    static Bitmap miniatura(Context c,Archivio.Voce v,int lato){ MediaMetadataRetriever m=null; try{ m=apri(c,v.uri); String d=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION); long ms=d==null?0:Long.parseLong(d); DURATE.put(Cataloghi.vero(v.uri).toString(),ms); int[] q=misura(m); float k=Math.min(1,lato/(float)Math.max(q[0],q[1])); Bitmap b=m.getScaledFrameAtTime(Math.min(1_000_000,ms*100),MediaMetadataRetriever.OPTION_CLOSEST_SYNC,Math.max(2,Math.round(q[0]*k)),Math.max(2,Math.round(q[1]*k))); if(b==null) b=m.getFrameAtTime(); return b!=null&&v.lavorata?conColori(b,colori(c,Archivio.regola(c,v.uri))):b; }catch(Exception e){ return null; } finally { if(m!=null) chiudi(m); } }
    /** Larghezza e altezza come si vede, già girato. */
    static int[] misura(MediaMetadataRetriever m){ int w=num(m,MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,1920),h=num(m,MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,1080),r=num(m,MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION,0); return r==90||r==270?new int[]{h,w}:new int[]{w,h}; }
    private static int num(MediaMetadataRetriever m,int k,int d){ try{ return Integer.parseInt(m.extractMetadata(k)); }catch(RuntimeException e){ return d; } }
    static Bitmap conColori(Bitmap b,byte[] t){ if(t==null) return b; if(b.getConfig()!=Bitmap.Config.ARGB_8888) b=b.copy(Bitmap.Config.ARGB_8888,false); int w=b.getWidth(),h=b.getHeight(); int[] q=new int[w*h]; b.getPixels(q,0,w,0,0,w,h); return Tabelle.applica(t,q,w,h); }
    /** Il fotogramma esatto, a piena grandezza e coi colori scelti. */
    static Bitmap fotogramma(Context c,Uri u,long ms,Regola r) throws IOException { MediaMetadataRetriever m=apri(c,u); try{ Bitmap b=m.getFrameAtTime(ms*1000,MediaMetadataRetriever.OPTION_CLOSEST); if(b==null) throw new IOException("fotogramma non letto"); return conColori(b,colori(c,r)); } finally { chiudi(m); } }
    /** Mette un file nuovo accanto al video da cui viene: stessi album, e fuori dalla Galleria se è riservato. Restituisce dove si trova. */
    static String accanto(Context c,Uri da,String nome,Libreria.Scrivi s) throws IOException { boolean ris=Cataloghi.riservata(c,da); Uri n=ris?Cataloghi.nascondi(c,nome,0,s):Libreria.nuova(c,nome,Libreria.SVILUPPATE,s); Archivio.Voce v=new Archivio.Voce(); v.uri=n; v.nome=nome; v.data=System.currentTimeMillis(); v.dim=Cataloghi.lunga(c,n); String dove=null; synchronized(Cataloghi.class){ for(Cataloghi.Cat k:Cataloghi.elenco(c)){ Cataloghi.Foto f=Cataloghi.trova(k,da); if(f==null) continue; if(f.album.isEmpty()) Cataloghi.metti(c,k,"",v); for(String a:f.album) if(!a.startsWith(Cataloghi.CFR)) Cataloghi.metti(c,k,a,v); Cataloghi.salva(c,k); if(dove==null) dove=k.percorso(f.album.isEmpty()?"":f.album.first()); } } return dove==null?"Galleria, cartella PeppeRaw":ris?"«"+dove+"», dentro FotoLuce":"«"+dove+"» e in Galleria"; }
}
