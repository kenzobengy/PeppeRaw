package it.pepperaw;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.SystemClock;
import java.util.*;

/** Il catalogo delle foto fatte col telefono, che si riempie da solo, e il ritorno dalla fotocamera del telefono. */
final class Rullino {
    private Rullino(){}
    private static SharedPreferences pr(Context c){ return c.getSharedPreferences("rullino",0); }
    static String id(Context c){ return pr(c).getString("id",""); }
    /** Nasce col primo scatto e raccoglie anche quelli già fatti con PeppeRaw. */
    private static Cataloghi.Cat prendi(Context c){ synchronized(Cataloghi.class){ Cataloghi.Cat k=Cataloghi.uno(c,id(c)); if(k!=null) return k; k=Cataloghi.nuovo(c,"Rullino"); pr(c).edit().putString("id",k.id).apply(); for(Archivio.Voce v:Libreria.elenco(c)) if(v.dove.equals(Libreria.SCATTI)) Cataloghi.metti(c,k,"",v); Cataloghi.salva(c,k); return k; } }
    /** Restituisce la foto com'è ora: se il Rullino è riservato, quelle fatte da PeppeRaw escono dalla Galleria. */
    static Archivio.Voce metti(Context c,Archivio.Voce v){ Cataloghi.Cat k=prendi(c); Cataloghi.Foto f; synchronized(Cataloghi.class){ f=Cataloghi.metti(c,k,"",v); Cataloghi.salva(c,k); } if(k.riservato){ String e=Cataloghi.nascondi(c,List.of(f),new ArrayList<>(),(i,n,s)->true); if(e!=null) android.util.Log.w("PeppeRaw","rullino: "+e); } return Cataloghi.voce(c,f); }

    // ----- esposizione di partenza: il RAW come si vedeva sullo schermo -----
    /** Luminosità di mezzo, 0..255. */
    static int mezzo(Bitmap b){ int[] is=FotoView.isto(b); long s=0,t=0; for(int i=0;i<256;i++) t+=is[768+i]; for(int i=0;i<256;i++){ s+=is[768+i]; if(s*2>=t) return i; } return 255; }
    /** Il telefono schiarisce l'immagine dal vivo, non il RAW: trova l'esposizione che li fa somigliare. */
    static float esposizione(long h,int voluta){ if(voluta<4||voluta>250) return 0; Regola r=new Regola(); float[] p=r.motore(); int[] m=Motore.misure(h,p); double s=Math.min(1,200.0/Math.max(m[0],m[1])); int w=Math.max(1,(int)(m[0]*s)),k=Math.max(1,(int)(m[1]*s)); Bitmap b=Bitmap.createBitmap(w,k,Bitmap.Config.ARGB_8888); float lo=-2,hi=4; for(int i=0;i<9;i++){ float e=(lo+hi)/2; r.p[Regola.ESP]=e; if(!Motore.rendi(h,r.motore(),new float[0],s,0,0,w,k,b,0,-1)) return 0; if(mezzo(b)<voluta) lo=e; else hi=e; } float e=Math.round((lo+hi)/2*20)/20f; return Math.abs(e)<.1f?0:e; }

    // ----- fotocamera del telefono: ci si ricorda di essere usciti anche se l'app viene chiusa -----
    static void esce(Context c){ pr(c).edit().putLong("fuori",System.currentTimeMillis()-1500).commit(); }
    static void resta(Context c){ pr(c).edit().remove("fuori").commit(); }
    static void rientra(Activity a){ long da=pr(a).getLong("fuori",0); if(da==0) return; resta(a); if(System.currentTimeMillis()-da>86_400_000L) return; if(!Libreria.inParte(a)){ Ui.avviso(a,"Foto nuove","Per trovare le foto fatte con la fotocamera del telefono serve il permesso sulle foto: tocca «Tutte le foto del telefono» e dallo lì."); return; }
        Fili.ESPORTA.execute(()->{ ArrayList<Archivio.Voce> l=new ArrayList<>(),jp=new ArrayList<>(); for(int g=0;g<4&&l.isEmpty();g++){ if(g>0) SystemClock.sleep(900); jp.clear(); for(Archivio.Voce v:Libreria.elenco(a)) if(v.data>=da&&!v.dove.equals(Libreria.SVILUPPATE)) (Archivio.raw(v.nome)?l:jp).add(v); } boolean raw=!l.isEmpty(); if(!raw) l=jp; l.sort(Libreria.ordine(0)); ArrayList<Archivio.Voce> n=new ArrayList<>(); if(!l.isEmpty()){ Cataloghi.Cat k=prendi(a); if(!k.riservato) for(Archivio.Voce v:l) n.add(metti(a,v)); else n.addAll(l); }
            a.runOnUiThread(()->{ if(a.isDestroyed()) return; if(n.isEmpty()) return; new AlertDialog.Builder(a).setTitle(raw?(n.size()==1?"C'è 1 RAW nuovo":"Ci sono "+n.size()+" RAW nuovi"):(n.size()==1?"C'è 1 foto nuova":"Ci sono "+n.size()+" foto nuove")).setMessage((raw?"":"Non "+(n.size()==1?"è un RAW":"sono RAW")+": per averli, nella fotocamera del telefono scegli la modalità Pro e il formato RAW.\n\n")+(Cataloghi.uno(a,id(a)).riservato?"Il Rullino è riservato: per portarle dentro aprile da «Tutte le foto del telefono» e scegli «Metti in un album».":(n.size()==1?"La trovi":"Le trovi")+" nel catalogo «"+Cataloghi.uno(a,id(a)).nome+"».")).setPositiveButton("Sviluppa",(d,i)->{ EditorActivity.elenco=n; EditorActivity.qui=0; a.startActivity(new Intent(a,EditorActivity.class)); }).setNegativeButton("Dopo",null).show(); }); }); }
}
