package it.pepperaw;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.SystemClock;
import android.widget.*;
import java.util.*;

/** Il catalogo delle foto fatte col telefono, che si riempie da solo, e il ritorno dalla fotocamera del telefono. */
final class Rullino {
    private Rullino(){}
    private static SharedPreferences pr(Context c){ return c.getSharedPreferences("rullino",0); }
    static String id(Context c){ return pr(c).getString("id",""); }
    /** Nasce col primo scatto e raccoglie anche quelli già fatti con FotoLuce. */
    private static Cataloghi.Cat prendi(Context c){ synchronized(Cataloghi.class){ Cataloghi.Cat k=Cataloghi.uno(c,id(c)); if(k!=null) return k; k=Cataloghi.nuovo(c,"Rullino"); pr(c).edit().putString("id",k.id).apply(); for(Archivio.Voce v:Libreria.elenco(c)) if(v.dove.equals(Libreria.SCATTI)) Cataloghi.metti(c,k,"",v); Cataloghi.salva(c,k); return k; } }
    // ----- dove vanno le foto nuove -----
    /** Il posto scelto; null = il Rullino, che nasce quando serve. */
    static CataloghiUI.Posto posto(Context c){ Cataloghi.Cat k=Cataloghi.uno(c,pr(c).getString("cat","")); String a=pr(c).getString("album",""); if(k!=null&&(a.isEmpty()||k.album(a)!=null)) return new CataloghiUI.Posto(k.id,a); k=Cataloghi.uno(c,id(c)); return k==null?null:new CataloghiUI.Posto(k.id,""); }
    private static void posto(Context c,CataloghiUI.Posto p){ pr(c).edit().putString("cat",p.cat).putString("album",p.album).apply(); }
    private static CataloghiUI.Posto certo(Context c){ CataloghiUI.Posto p=posto(c); return p!=null?p:new CataloghiUI.Posto(prendi(c).id,""); }
    /** Il nome del posto; dentro un album riservato, finché è chiuso, non si legge. */
    private static String nome(Context c){ CataloghiUI.Posto p=posto(c); if(p==null) return "Rullino"; Cataloghi.Cat k=Cataloghi.uno(c,p.cat); return CataloghiUI.chiuso(k,p.album)?k.riservato?k.nome:k.nome+" › album riservato":k.percorso(p.album); }
    static boolean daSolo(Context c){ return pr(c).getBoolean("solo",false); } private static boolean ante(Context c){ return pr(c).getBoolean("ante",true); }
    /** Restituisce la foto com'è ora: se il posto è riservato, quelle fatte da FotoLuce escono dalla Galleria. */
    static Archivio.Voce metti(Context c,Archivio.Voce v){ CataloghiUI.Posto p=certo(c); Cataloghi.Cat k=Cataloghi.uno(c,p.cat); Cataloghi.Foto f; synchronized(Cataloghi.class){ f=Cataloghi.metti(c,k,p.album,v); Cataloghi.salva(c,k); } if(k.segreto(p.album)){ String e=Cataloghi.nascondi(c,List.of(f),new ArrayList<>(),(i,n,s)->true); if(e!=null) android.util.Log.w("PeppeRaw","rullino: "+e); } return Cataloghi.voce(c,f); }

    // ----- esposizione di partenza: il RAW come si vedeva sullo schermo -----
    /** Luminosità di mezzo, 0..255. */
    static int mezzo(Bitmap b){ int[] is=FotoView.isto(b); long s=0,t=0; for(int i=0;i<256;i++) t+=is[768+i]; for(int i=0;i<256;i++){ s+=is[768+i]; if(s*2>=t) return i; } return 255; }
    /** Il telefono schiarisce l'immagine dal vivo, non il RAW: trova l'esposizione che li fa somigliare. */
    static float esposizione(long h,int voluta){ if(voluta<4||voluta>250) return 0; Regola r=new Regola(); float[] p=r.motore(); int[] m=Motore.misure(h,p); double s=Math.min(1,200.0/Math.max(m[0],m[1])); int w=Math.max(1,(int)(m[0]*s)),k=Math.max(1,(int)(m[1]*s)); Bitmap b=Bitmap.createBitmap(w,k,Bitmap.Config.ARGB_8888); float lo=-2,hi=4; for(int i=0;i<9;i++){ float e=(lo+hi)/2; r.p[Regola.ESP]=e; if(!Motore.rendi(h,r.motore(),new float[0],s,0,0,w,k,b,0,-1)) return 0; if(mezzo(b)<voluta) lo=e; else hi=e; } float e=Math.round((lo+hi)/2*20)/20f; return Math.abs(e)<.1f?0:e; }

    // ----- fotocamera del telefono: ci si ricorda di essere usciti anche se l'app viene chiusa -----
    static void esce(Context c){ pr(c).edit().putLong("fuori",System.currentTimeMillis()-1500).commit(); }
    static void resta(Context c){ pr(c).edit().remove("fuori").commit(); }
    // ----- RAW nuovi: anche quelli fatti con la fotocamera aperta dalla Home del telefono -----
    interface Fatto { void a(CataloghiUI.Posto p,ArrayList<Archivio.Voce> l); }
    /** Una foto può comparire in Galleria un po' dopo le altre: si riguarda sempre anche l'ultimo pezzo. */
    private static final long CODA=900;
    /** I RAW arrivati sul telefono dall'ultima volta e non ancora in un catalogo. Fuori dal filo dell'interfaccia. */
    static ArrayList<Archivio.Voce> nuovi(Context c){ long da=pr(c).getLong("visto",0); if(da==0) try{ da=c.getPackageManager().getPackageInfo(c.getPackageName(),0).firstInstallTime/1000; }catch(android.content.pm.PackageManager.NameNotFoundException e){ da=System.currentTimeMillis()/1000; } else da-=CODA; Set<String> gia=pr(c).getStringSet("viste",Set.of()); HashSet<Uri> cat=new HashSet<>(); HashSet<String> basi=new HashSet<>(); synchronized(Cataloghi.class){ for(Cataloghi.Cat k:Cataloghi.elenco(c)) for(Cataloghi.Foto f:k.foto.values()){ cat.add(Cataloghi.vero(f.uri)); basi.add(f.base()); } }
        ArrayList<Archivio.Voce> l=Libreria.arrivate(c,da); l.removeIf(v->!Archivio.raw(v.nome)||v.dove.startsWith(Libreria.SVILUPPATE)||v.dove.equals(Libreria.SCATTI)||gia.contains(v.arrivo+" "+v.uri)||cat.contains(v.uri)||basi.contains(v.nome+"|"+v.dim)); l.sort(Libreria.ordine(1)); return l; }
    /** Di queste si è già deciso: non si propongono più. */
    static void segna(Context c,List<Archivio.Voce> l){ long m=pr(c).getLong("visto",0); for(Archivio.Voce v:l) m=Math.max(m,v.arrivo); HashSet<String> g=new HashSet<>(pr(c).getStringSet("viste",Set.of())); for(Archivio.Voce v:l) g.add(v.arrivo+" "+v.uri); final long q=m-CODA; g.removeIf(s->Long.parseLong(s.substring(0,s.indexOf(' ')))<q); pr(c).edit().putLong("visto",m).putStringSet("viste",g).apply(); }
    private static boolean cerco; private static java.lang.ref.WeakReference<Activity> chiede; private static final HashSet<Uri> rimandate=new HashSet<>();
    /** A ogni ritorno in FotoLuce. fine: dopo averle messe a posto. */
    static void rientra(Activity a,Fatto fine){ long da=pr(a).getLong("fuori",0); if(da!=0) resta(a); boolean torna=da!=0&&System.currentTimeMillis()-da<=86_400_000L; if(!Libreria.inParte(a)){ if(torna) Ui.avviso(a,"Foto nuove","Per trovare le foto fatte con la fotocamera del telefono serve il permesso sulle foto: tocca «Tutte le foto del telefono» e dallo lì."); return; } cerca(a,torna?da:0,false,fine); }
    private static void cerca(Activity a,long da,boolean voluto,Fatto fine){ Activity q=chiede==null?null:chiede.get(); if(cerco||q!=null&&!q.isDestroyed()) return; cerco=true; if(voluto) rimandate.clear();
        Fili.ESPORTA.execute(()->{ ArrayList<Archivio.Voce> l=new ArrayList<>(),jp=new ArrayList<>(); try{ for(int g=0;g<(da>0?4:1)&&l.isEmpty();g++){ if(g>0) SystemClock.sleep(900); l=nuovi(a); } if(l.isEmpty()&&da>0) for(Archivio.Voce v:Libreria.arrivate(a,da/1000)) if(!Archivio.raw(v.nome)&&!v.dove.startsWith(Libreria.SVILUPPATE)) jp.add(v); }catch(RuntimeException e){ android.util.Log.w("PeppeRaw","rullino",e); } final ArrayList<Archivio.Voce> n=l;
            a.runOnUiThread(()->{ cerco=false; if(a.isDestroyed()||a.isFinishing()) return; if(!jp.isEmpty()){ Ui.avviso(a,jp.size()==1?"C'è 1 foto nuova, ma non è un RAW":"Ci sono "+jp.size()+" foto nuove, ma non sono RAW","Per avere i RAW, nella fotocamera del telefono scegli la modalità Pro e il formato RAW. Quelle che hai fatto sono in «Tutte le foto del telefono»."); return; } boolean altre=false; for(Archivio.Voce v:n) altre|=!rimandate.contains(v.uri); if(!altre){ if(voluto) Ui.toast(a,"Nessun RAW nuovo"); return; } for(Archivio.Voce v:n) rimandate.add(v.uri); if(daSolo(a)) dentro(a,n,fine); else chiedi(a,n,fine); }); }); }
    private static void dentro(Activity a,List<Archivio.Voce> l,Fatto fine){ Fili.ESPORTA.execute(()->{ CataloghiUI.Posto p=certo(a); a.runOnUiThread(()->{ if(a.isDestroyed()) return; CataloghiUI.metti(a,l,p,()->{ segna(a,l); Cataloghi.Cat k=Cataloghi.uno(a,p.cat); ArrayList<Archivio.Voce> n=new ArrayList<>(); if(k!=null) for(Archivio.Voce v:l){ Cataloghi.Foto f=k.foto.get(v.nome+"|"+v.dim); if(f!=null) n.add(Cataloghi.voce(a,f)); } Runnable poi=()->fine.a(p,n); if(ante(a)&&Anteprime.daSole(a)&&!n.isEmpty()){ Anteprime.tutteInSottofondo(a,n); poi.run(); } else if(ante(a)&&Anteprime.lato(a)>0&&!n.isEmpty()) Anteprime.prepara(a,n,poi); else poi.run(); }); }); }); }
    /** Le scelte su dove metterle, uguali nella domanda e nelle impostazioni. */
    private static LinearLayout scelte(Activity a,String sopra,String solo){ LinearLayout l=Ui.col(a); int m=Ui.dp(a,20); l.setPadding(m,Ui.dp(a,6),m,0); l.addView(Ui.nota(a,sopra)); l.addView(Ui.sezione(a,"Dove")); TextView[] b={null}; b[0]=Ui.conIcona(Ui.bottone(a,nome(a),false,()->CataloghiUI.scegli(a,"Dove metto le foto nuove?","Qui",posto(a),false,p->{ posto(a,p); b[0].setText(nome(a)); })),R.drawable.ic_cartella); l.addView(b[0],Ui.m(a,Ui.lp(Ui.MP,Ui.WC,0),0,4,0,8)); l.addView(Ui.interruttore(a,"Prepara le anteprime, così si aprono subito",ante(a),x->pr(a).edit().putBoolean("ante",x).apply())); l.addView(Ui.interruttore(a,solo,daSolo(a),x->pr(a).edit().putBoolean("solo",x).apply())); return l; }
    private static void chiedi(Activity a,List<Archivio.Voce> l,Fatto fine){ boolean u=l.size()==1; ScrollView z=new ScrollView(a); z.addView(scelte(a,(u?"È arrivato":"Sono arrivati")+" sul telefono dall'ultima volta. "+(u?"Lo metto nell'album che scegli: il file resta":"Li metto nell'album che scegli: i file restano")+" dove "+(u?"è.":"sono."),"La prossima volta fallo da solo")); chiede=new java.lang.ref.WeakReference<>(a); AlertDialog d=new AlertDialog.Builder(a).setTitle(u?"C'è 1 RAW nuovo":"Ci sono "+l.size()+" RAW nuovi").setView(z).setPositiveButton(u?"Mettilo":"Mettili",(x,i)->dentro(a,l,fine)).setNegativeButton("Dopo",null).setNeutralButton("Ignora",(x,i)->segna(a,l)).create(); d.setOnDismissListener(x->chiede=null); d.show(); }
    static void menu(HomeActivity a,Fatto fine){ AlertDialog[] d={null}; LinearLayout l=scelte(a,"Quando torni in FotoLuce cerco i RAW fatti con la fotocamera del telefono, anche se l'hai aperta senza passare da qui. Nello stesso posto vanno le foto che scatti con FotoLuce.","Mettili a posto da solo, senza chiedere"); if(!Libreria.tutto(a)){ l.addView(Ui.nota(a,Libreria.inParte(a)?"Hai dato il permesso solo per alcune foto: quelle nuove non le vedo.":"Per trovarle mi serve il permesso sulle foto.")); l.addView(Ui.bottone(a,"Dai il permesso su tutte le foto",true,()->{ d[0].dismiss(); a.permessoNuove(); }),Ui.m(a,Ui.lp(Ui.MP,Ui.WC,0),0,6,0,0)); } else l.addView(Ui.bottone(a,"Cerca adesso",false,()->{ d[0].dismiss(); cerca(a,0,true,fine); }),Ui.m(a,Ui.lp(Ui.MP,Ui.WC,0),0,8,0,0)); ScrollView z=new ScrollView(a); z.addView(l); d[0]=new AlertDialog.Builder(a).setTitle("Foto nuove del telefono").setView(z).setPositiveButton("Fatto",null).show(); }
}
