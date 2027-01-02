package it.pepperaw;
import android.app.*; import android.content.*; import java.util.*;
/** Touch ID sul Mac: apre i riservati al posto del PIN, che resta sempre valido. Si accende da «PIN e avvisi». */
final class Dito { private Dito(){} /** Per le prove. */ static String finto; static int risposta=1;
    private static native String stato(); private static native int chiedi(String testo);
    private static SharedPreferences pr(){ return Context.app.getSharedPreferences("dito",0); }
    private static String segno(){ if(finto!=null) return finto; if(!System.getProperty("os.name").startsWith("Mac")) return null; try{ return stato(); }catch(LinkageError e){ return null; } }
    /** Questo computer ha il lettore, e adesso si può usare. */ static boolean possibile(){ return segno()!=null; }
    static boolean acceso(){ return !pr().getString("segno","").isEmpty(); } static void spegni(){ pr().edit().remove("segno").apply(); }
    /** Aggiungere un'impronta al Mac non basta per entrare: allora torna il PIN finché non lo si riaccende. */ static boolean pronto(){ String s=segno(); return s!=null&&s.equals(pr().getString("segno","")); }
    static void accendi(Activity a,Runnable poi){ domanda(a,"accendere Touch ID per le foto riservate",()->{ String s=segno(); if(s!=null) pr().edit().putString("segno",s).apply(); poi.run(); }); }
    static void apri(Activity a,String testo,Runnable fatto){ if(!pronto()){ Ui.toast(a,"Le impronte del Mac sono cambiate: serve il PIN"); return; } domanda(a,testo,fatto); }
    private static boolean aperta; private static void domanda(Activity a,String testo,Runnable fatto){ if(aperta) return; aperta=true; Thread t=new Thread(()->{ int r=3; try{ r=finto!=null?risposta:chiedi(testo); }catch(LinkageError e){ android.util.Log.w("FotoLuce","Touch ID",e); } final int q=r; javax.swing.SwingUtilities.invokeLater(()->{ aperta=false; if(a.isDestroyed()) return; if(q==1) fatto.run(); else if(q==3) Ui.toast(a,"Impronta non riconosciuta: usa il PIN"); }); },"Touch ID"); t.setDaemon(true); t.start(); }
}
