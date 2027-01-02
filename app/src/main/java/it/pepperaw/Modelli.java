package it.pepperaw;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.security.MessageDigest;
import java.util.*;

/** Le reti più grosse non stanno nell'app: si scaricano una volta sola, quando si accende la funzione che le usa, e poi funziona tutto senza internet. */
final class Modelli { private Modelli(){}
    private static final String DA="https://raw.githubusercontent.com/kenzobengy/PeppeRaw/modelli/";
    /** Nome, byte, impronta. */ static final Object[][] TUTTI={{"scene.onnx",94013508L,"e73bca48ac6ec3a4768080d6f20afc4be07456d9f5c3a3b7bd646358bfec86e7"},{"visi.onnx",65667989L,"51eee5f4b2301481040fe5749ef43a2818bd1bf6ad749669cf86bb5f57fb3f65"},{"grande.onnx",33710615L,"f2999907933d59229cd155564564dd21537eeecec71d71f19822eeb57003f51a"}};
    static File dir(Context c){ File f=new File(Qui.comune(c),"modelli"); if(!f.isDirectory()&&!f.mkdirs()) android.util.Log.w("FotoLuce","cartella modelli"); return f; }
    private static Object[] uno(String n){ for(Object[] m:TUTTI) if(m[0].equals(n)) return m; throw new IllegalArgumentException(n); }
    static boolean ce(Context c,String n){ return new File(dir(c),n).length()==(Long)uno(n)[1]; }
    static long manca(Context c,String... n){ long s=0; for(String x:n) if(!ce(c,x)) s+=(Long)uno(x)[1]; return s; }
    static void scarica(Context c,Cataloghi.Passo p,String... nn) throws Exception { long tot=manca(c,nn),fa=0; for(String n:nn){ if(ce(c,n)) continue; File t=new File(dir(c),n+".parte"); if(dir(c).getUsableSpace()<(Long)uno(n)[1]+(100L<<20)) throw new IOException("Non c'è abbastanza spazio per scaricarlo"); MessageDigest m=MessageDigest.getInstance("SHA-256"); HttpURLConnection h=(HttpURLConnection)new URL(DA+n).openConnection(); h.setConnectTimeout(15000); h.setReadTimeout(30000); try{ if(h.getResponseCode()!=200) throw new IOException("Il file non risponde ("+h.getResponseCode()+")"); try(InputStream i=h.getInputStream(); OutputStream o=new FileOutputStream(t)){ byte[] b=new byte[1<<16]; int k; while((k=i.read(b))>0){ o.write(b,0,k); m.update(b,0,k); fa+=k; if(!p.a((int)(fa>>20),(int)(tot>>20)+1,"scarico")) throw new IOException("Fermato"); } } }catch(UnknownHostException|SocketTimeoutException|ConnectException e){ throw new IOException("Internet adesso non risponde: riprova quando c'è rete."); }finally{ h.disconnect(); }
            StringBuilder s=new StringBuilder(); for(byte b:m.digest()) s.append(String.format("%02x",b)); if(!s.toString().equals(uno(n)[2])){ t.delete(); throw new IOException("Il file è arrivato rovinato: riprova."); } if(!Archivio.rinomina(t,new File(dir(c),n))) throw new IOException("Non salvato"); } }
    static ByteBuffer apri(Context c,String n) throws IOException { try(FileInputStream i=new FileInputStream(new File(dir(c),n))){ FileChannel k=i.getChannel(); return k.map(FileChannel.MapMode.READ_ONLY,0,k.size()); } }
    static int fili(){ return Math.max(1,Math.min(6,Runtime.getRuntime().availableProcessors()-1)); }
}
