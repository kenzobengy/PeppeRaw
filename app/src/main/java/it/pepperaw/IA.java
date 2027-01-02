package it.pepperaw;

import android.app.ActivityManager;
import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;

/** Riconoscimento di persona e visi, tutto sul dispositivo. Il risultato resta salvato, così la seconda volta è immediato. */
final class IA {
    private IA(){}
    static int fili(){ return Math.max(1,Math.min(6,Runtime.getRuntime().availableProcessors()-1)); }
    static ByteBuffer apri(Context c,String n) throws IOException { try(AssetFileDescriptor f=c.getAssets().openFd(n);FileInputStream i=new FileInputStream(f.getFileDescriptor())){ return i.getChannel().map(FileChannel.MapMode.READ_ONLY,f.getStartOffset(),f.getDeclaredLength()); } }
    /** Da chiamare fuori dal filo dell'interfaccia. Restituisce null se tutto bene, altrimenti il motivo. */
    static synchronized String assicura(Context c,Uri u,long h){ if(Motore.visi(h)!=null) return null; File f=Archivio.fileIA(c,u); if(f.exists()) try(FileInputStream i=new FileInputStream(f)){ byte[] b=new byte[(int)f.length()]; int n=0,k; while(n<b.length&&(k=i.read(b,n,b.length-n))>0) n+=k; if(n==b.length&&Motore.mettiPersona(h,b)) return null; }catch(IOException ignored){}
        try{ System.loadLibrary("onnxruntime"); ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo(); c.getSystemService(ActivityManager.class).getMemoryInfo(m); SharedPreferences sp=c.getSharedPreferences("ia",0); int mx=sp.getInt("massimo",1024); if(sp.getBoolean("incorso",false)) mx=Math.max(512,mx-256); /* l'ultima volta si è interrotta: si riprova più leggera */ int lato=Math.min(mx,m.availMem>2_300_000_000L&&android.os.Process.is64Bit()?1024:m.availMem>1_300_000_000L?768:512); sp.edit().putInt("massimo",mx).putBoolean("incorso",true).commit(); String e=Motore.analizza(h,apri(c,"persona.onnx"),apri(c,"face_detection_short_range.onnx"),apri(c,"face_landmark.onnx"),apri(c,"iris_landmark.onnx"),lato); sp.edit().putBoolean("incorso",false).commit(); android.util.Log.i("PeppeRaw","riconoscimento a "+lato); if(e!=null) return "Non riesco a riconoscere la persona. "+e; byte[] d=Motore.persona(h); if(d!=null) try(FileOutputStream o=new FileOutputStream(f)){ o.write(d); }catch(IOException ignored){} return null; }catch(Throwable e){ android.util.Log.w("PeppeRaw","riconoscimento",e); return "Il riconoscimento non è partito su questo dispositivo."; } }
    private static ByteBuffer rifa;
    /** Toglie dalla foto quello che è selezionato e ricostruisce lo sfondo. null se è andata bene. */
    static synchronized String togli(Context c,long h,int w,int hh,byte[] d,int variante,float forza){ try{ System.loadLibrary("onnxruntime"); if(rifa==null) rifa=apri(c,"ricostruisci.onnx"); return Motore.togli(h,rifa,w,hh,d,variante,forza); }catch(Throwable e){ android.util.Log.w("PeppeRaw","togli",e); return "Non riesco a ricostruire lo sfondo su questo dispositivo."; } }
    private static ByteBuffer rete;
    /** Che cosa c'è nell'inquadratura. Da chiamare fuori dal filo dell'interfaccia; null se il riconoscimento qui non va. */
    static synchronized float[] scena(Context c,int[] q,int w,int h){ try{ System.loadLibrary("onnxruntime"); if(rete==null) rete=apri(c,"scena.onnx"); return Motore.scena(rete,q,w,h); }catch(Throwable e){ android.util.Log.w("PeppeRaw","scena",e); return null; } }
    /** Quanti visi ha trovato; -1 se non ha ancora guardato. */
    static int visi(long h){ float[] v=h==0?null:Motore.visi(h); return v==null?-1:(v.length-1)/940; }
}
