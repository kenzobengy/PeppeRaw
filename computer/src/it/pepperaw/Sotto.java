package it.pepperaw;
import android.app.Activity; import android.view.*; import android.widget.*; import java.util.*; import java.util.function.Consumer;
/** I lavori che non fermano niente: uno alla volta, in fila, con una striscia in basso in ogni schermata. Tutto dal filo dell'interfaccia, tranne il lavoro vero. */
final class Sotto { private Sotto(){}
    private static final class Uno { String titolo; Runnable ferma,corpo; boolean fermo; volatile int i,n; volatile String detto=""; }
    private static final class Esito { String testo,tasto; Runnable fa; boolean resta; }
    private static final java.util.concurrent.ExecutorService FILO=java.util.concurrent.Executors.newSingleThreadExecutor(r->{ Thread t=new Thread(r,"in sottofondo, a richiesta"); t.setDaemon(true); t.setPriority(4); return t; });
    private static final ArrayDeque<Uno> coda=new ArrayDeque<>(); private static volatile Uno adesso; private static final ArrayList<Esito> esiti=new ArrayList<>(); private static final WeakHashMap<Activity,LinearLayout> strisce=new WeakHashMap<>(); private static String scritto="";
    static boolean libero(){ return adesso==null; }
    /** Cosa sta facendo, per la domanda prima di chiudere. */
    static String cosa(){ Uno u=adesso; return u==null?null:riga(u); }
    static String ultimo(){ return esiti.isEmpty()?null:esiti.get(esiti.size()-1).testo; }
    /** corpo gira sul suo filo e alla fine rimanda all'interfaccia quello che serve. */
    static void metti(String titolo,Runnable ferma,Runnable corpo){ Uno u=new Uno(); u.titolo=titolo; u.ferma=ferma; u.corpo=corpo; coda.add(u); if(adesso==null) parte(); else rifai(); }
    private static void parte(){ Uno u=coda.poll(); adesso=u; rifai(); if(u==null) return; FILO.execute(()->{ try{ u.corpo.run(); }catch(Throwable e){ android.util.Log.w("FotoLuce",u.titolo,e); String m=Cataloghi.motivo(e); javax.swing.SwingUtilities.invokeLater(()->esito(u.titolo+": non riuscito",m,true)); } javax.swing.SwingUtilities.invokeLater(Sotto::parte); }); }
    /** Da qualunque filo, solo da dentro il lavoro. */
    static void passo(int i,int n,String s){ Uno u=adesso; if(u==null) return; u.i=i; u.n=n; u.detto=s==null?"":s; }
    static void lavoro(String titolo,CataloghiUI.Fai f,Consumer<String> fine){ boolean[] stop={false}; metti(titolo,()->stop[0]=true,()->{ String er=null; try{ if(stop[0]) throw new java.io.IOException("Fermato"); f.a((i,n,s)->{ if(stop[0]) return false; passo(i,n,s!=null&&s.endsWith("%")?s:""); return true; }); }catch(Throwable e){ er=Cataloghi.motivo(e); android.util.Log.w("FotoLuce",titolo,e); } final String e=er; javax.swing.SwingUtilities.invokeLater(()->fine.accept(e)); }); }
    // ----- com'è andata -----
    static void esito(String testo,String dettagli,boolean resta){ esito(testo,"Dettagli",dettagli==null||dettagli.isEmpty()?null:()->Ui.avviso(Activity.qui(),testo,dettagli),resta); }
    /** resta: c'è qualcosa da guardare, si toglie solo a mano. */
    static void esito(String testo,String tasto,Runnable fa,boolean resta){ Esito e=new Esito(); e.testo=testo; e.tasto=tasto; e.fa=fa; e.resta=resta; esiti.add(e); while(esiti.size()>3) esiti.remove(0); if(!Computer.davanti()) java.awt.Toolkit.getDefaultToolkit().beep(); rifai(); if(!resta){ javax.swing.Timer t=new javax.swing.Timer(15_000,x->{ if(esiti.remove(e)) rifai(); }); t.setRepeats(false); t.start(); } }
    // ----- la striscia -----
    private static String riga(Uno u){ return !u.detto.isEmpty()?u.detto:u.n>1?u.titolo+"  ·  "+Math.min(u.n,u.i+1)+" di "+u.n:u.titolo+"…"; }
    private static String scritta(Uno u){ int q=coda.size(); return (u.fermo?"Mi fermo…":riga(u))+(q==0?"":q==1?"   ·   poi: "+coda.peek().titolo:"   ·   altri "+q+" in attesa"); }
    private static final class Barra extends View { Barra(android.content.Context c){ super(c); } @Override protected void onDraw(android.graphics.Canvas c){ Uno u=adesso; if(u==null) return; android.graphics.Paint p=new android.graphics.Paint(); p.setColor(Ui.velo(0x40)); c.drawRect(0,0,getWidth(),getHeight(),p); p.setColor(Ui.ACC); c.drawRect(0,0,getWidth()*(u.n>1?Math.min(1f,u.i/(float)u.n):0),getHeight(),p); } }
    /** La schermata con la striscia sotto: quando non c'è niente da dire non occupa posto. */
    static View veste(Activity a,View v){ LinearLayout l=new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL); l.addView(v,new LinearLayout.LayoutParams(-1,0,1)); LinearLayout s=Ui.col(a); s.setContentDescription("Lavori in sottofondo"); l.addView(s,new LinearLayout.LayoutParams(-1,-2)); strisce.put(a,s); riempi(a,s); return l; }
    private static void rifai(){ for(Map.Entry<Activity,LinearLayout> e:new ArrayList<>(strisce.entrySet())) if(!e.getKey().isDestroyed()) riempi(e.getKey(),e.getValue()); if(adesso!=null&&!orologio.isRunning()) orologio.start(); }
    private static final javax.swing.Timer orologio=new javax.swing.Timer(300,x->batti()); private static void batti(){ Uno u=adesso; if(u==null){ orologio.stop(); return; } String t=scritta(u); if(t.equals(scritto)) return; scritto=t; for(LinearLayout s:strisce.values()){ View w=s.findViewWithTag("testo"),b=s.findViewWithTag("barra"); if(w!=null) ((TextView)w).setText(t); if(b!=null) b.invalidate(); } }
    private static void riempi(Activity a,LinearLayout s){ s.removeAllViews(); Uno u=adesso; String le=Dischi.stato(); s.setVisibility(u==null&&esiti.isEmpty()&&le==null?View.GONE:View.VISIBLE); s.setBackgroundColor(Ui.PIANO);
        for(Esito e:esiti){ LinearLayout r=fila(a,s,e.testo,e.resta?Ui.ACC:Ui.TESTO); if(e.fa!=null) tasto(a,r,e.tasto,()->{ esiti.remove(e); rifai(); e.fa.run(); }); ImageView x=Ui.icona(a,R.drawable.ic_chiudi,"Togli l'avviso",()->{ esiti.remove(e); rifai(); }); int p=Ui.dp(a,7); x.setPadding(p,p,p,p); r.addView(x,new LinearLayout.LayoutParams(Ui.dp(a,32),Ui.dp(a,32))); }
        if(u!=null){ Barra b=new Barra(a); b.setTag("barra"); s.addView(b,new LinearLayout.LayoutParams(-1,Ui.dp(a,2))); scritto=scritta(u); LinearLayout r=fila(a,s,scritto,Ui.TESTO); r.getChildAt(0).setTag("testo"); if(!u.fermo) tasto(a,r,"Ferma",()->{ u.fermo=true; if(u.ferma!=null) u.ferma.run(); rifai(); }); }
        if(le!=null){ LinearLayout r=fila(a,s,le,Ui.TENUE); r.getChildAt(0).setTag("lento"); tasto(a,r,"Ferma",()->{ Dischi.Fonte f=Dischi.legge(); if(f!=null) Dischi.ferma(f); }); } }
    private static boolean lenta; private static final javax.swing.Timer passo=new javax.swing.Timer(1000,x->{ String t=Dischi.stato(); if(t!=null) for(LinearLayout s:strisce.values()){ View w=s.findViewWithTag("lento"); if(w!=null) ((TextView)w).setText(t); } });
    /** La lettura dei dischi ha una riga sua: può durare ore e non mette in fila gli altri lavori. */
    static void lento(){ boolean si=Dischi.stato()!=null; if(si&&!passo.isRunning()) passo.start(); else if(!si) passo.stop(); if(si!=lenta){ lenta=si; rifai(); } }
    private static LinearLayout fila(Activity a,LinearLayout s,String t,int colore){ LinearLayout r=Ui.riga(a); r.setMinimumHeight(Ui.dp(a,34)); r.setPadding(Ui.dp(a,14),0,Ui.dp(a,6),0); TextView x=Ui.testo(a,t,13,colore); Ui.ellissi(x); r.addView(x,Ui.lp(0,Ui.WC,1)); s.addView(r); return r; }
    private static void tasto(Activity a,LinearLayout r,String n,Runnable f){ TextView t=Ui.testo(a,n,13,Ui.ACC); t.setPadding(Ui.dp(a,12),Ui.dp(a,7),Ui.dp(a,12),Ui.dp(a,7)); t.setContentDescription(n); t.setBackground(Ui.liscio()); t.setOnClickListener(x->f.run()); r.addView(t); }
}
