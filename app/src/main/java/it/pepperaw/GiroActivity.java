package it.pepperaw;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Riproduzione automatica: le foto dell'album una dopo l'altra, a schermo intero e già sviluppate. Non cambia niente. */
public class GiroActivity extends Base {
    private static List<Archivio.Voce> scelte; private static int da;
    static void apri(Activity a,List<Archivio.Voce> l,int qui){ scelte=new ArrayList<>(l); da=qui; a.startActivity(new Intent(a,GiroActivity.class)); }
    private List<Archivio.Voce> foto; private int qui=-1,voluta; private float ogni; private boolean ferma,riservata; private volatile boolean chiuso; private long mostrata; private final Handler ui=new Handler(Looper.getMainLooper()); private final HashMap<Integer,Bitmap> pronte=new HashMap<>(); private final HashSet<Integer> inCorso=new HashSet<>(),no=new HashSet<>();
    private ImageView sotto,sopra; private LinearLayout comandi; private ImageView pausa; private TextView conta,attesa; private int lato; private float x0,y0;
    @Override protected void onCreate(Bundle b){ super.onCreate(b); foto=scelte; if(foto==null||foto.isEmpty()){ finish(); return; } Set<Uri> seg=Cataloghi.riservate(this,null); for(Archivio.Voce v:foto) riservata|=seg.contains(Cataloghi.vero(v.uri)); if(riservata&&Build.VERSION.SDK_INT>=33) setRecentsScreenshotEnabled(false); ogni=getSharedPreferences("aspetto",0).getFloat("giro",3); android.util.DisplayMetrics m=getResources().getDisplayMetrics(); lato=Math.min(2400,Math.max(m.widthPixels,m.heightPixels)); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); crea(); voluta=Math.max(0,Math.min(foto.size()-1,da)); prepara(voluta); ui.post(passo); }
    private void crea(){ FrameLayout t=new FrameLayout(this); t.setBackgroundColor(0xFF000000); sotto=immagine(t); sopra=immagine(t); attesa=Ui.testo(this,"Preparo le foto…",15,Ui.TENUE); t.addView(attesa,new FrameLayout.LayoutParams(Ui.WC,Ui.WC,Gravity.CENTER));
        comandi=Ui.col(this); comandi.setBackgroundColor(0xD814171A); comandi.setClickable(true); int m=Ui.dp(this,14); comandi.setPadding(m,Ui.dp(this,6),m,Ui.dp(this,10)); LinearLayout r=Ui.riga(this); r.addView(Ui.icona(this,R.drawable.ic_indietro,"Foto precedente",()->vai(-1))); pausa=Ui.icona(this,R.drawable.ic_pausa,"Pausa",this::pausa); r.addView(pausa); r.addView(Ui.icona(this,R.drawable.ic_avanti,"Foto successiva",()->vai(1))); conta=Ui.testo(this,"",14,Ui.TENUE); conta.setGravity(Gravity.CENTER); r.addView(conta,Ui.lp(0,Ui.WC,1)); r.addView(Ui.icona(this,R.drawable.ic_chiudi,"Chiudi la riproduzione",this::finish)); comandi.addView(r); comandi.addView(new Cursore(this,"Secondi per foto",1,10,ogni,3,1,0,0,(x,f)->{ ogni=x; if(f) getSharedPreferences("aspetto",0).edit().putFloat("giro",x).apply(); })); comandi.setVisibility(View.GONE); t.addView(comandi,new FrameLayout.LayoutParams(Ui.MP,Ui.WC,Gravity.BOTTOM));
        t.setContentDescription("Riproduzione automatica"); t.setOnTouchListener((w,e)->{ int a=e.getActionMasked(); if(a==MotionEvent.ACTION_DOWN){ x0=e.getX(); y0=e.getY(); } else if(a==MotionEvent.ACTION_UP){ float dx=e.getX()-x0,dy=e.getY()-y0,k=Ui.dp(this,50); if(Math.abs(dx)>k&&Math.abs(dx)>1.5f*Math.abs(dy)) vai(dx<0?1:-1); else if(Math.hypot(dx,dy)<k/3){ w.performClick(); mostraComandi(comandi.getVisibility()!=View.VISIBLE); } } return true; }); setContentView(t); intero(); }
    private ImageView immagine(FrameLayout t){ ImageView i=new ImageView(this); i.setScaleType(ImageView.ScaleType.FIT_CENTER); t.addView(i,new FrameLayout.LayoutParams(Ui.MP,Ui.MP)); return i; }
    @SuppressWarnings("deprecation") private void intero(){ getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION); }
    @Override public void onWindowFocusChanged(boolean f){ super.onWindowFocusChanged(f); if(f&&sopra!=null) intero(); }
    @Override public void onConfigurationChanged(Configuration c){ super.onConfigurationChanged(c); }
    @Override protected void onResume(){ super.onResume(); if(riservata&&!Blocco.aperto()) finish(); }
    @Override protected void onPause(){ super.onPause(); if(sopra!=null&&!ferma) pausa(); }
    @Override protected void onDestroy(){ chiuso=true; ui.removeCallbacksAndMessages(null); super.onDestroy(); }
    void mostraComandi(boolean si){ comandi.setVisibility(si?View.VISIBLE:View.GONE); }
    private void pausa(){ ferma=!ferma; pausa.setImageResource(ferma?R.drawable.ic_riproduci:R.drawable.ic_pausa); pausa.setContentDescription(ferma?"Riprendi":"Pausa"); mostrata=SystemClock.uptimeMillis(); if(ferma) mostraComandi(true); }
    int numero(){ return qui; } boolean inPausa(){ return ferma; }
    private int altra(int i,int d){ int n=foto.size(); return ((i+d)%n+n)%n; }
    private void vai(int d){ int k=altra(voluta,d); for(int g=0;g<foto.size()&&no.contains(k);g++) k=altra(k,d); voluta=k; prepara(k); }
    /** Ogni decimo di secondo: cambia foto quando è ora, ma solo se la prossima è pronta. */
    private final Runnable passo=new Runnable(){ @Override public void run(){ if(chiuso) return; if(no.size()==foto.size()){ Ui.toast(GiroActivity.this,"Non riesco ad aprire queste foto"); finish(); return; } if(no.contains(voluta)) vai(1); if(voluta==qui&&!ferma&&foto.size()>1&&SystemClock.uptimeMillis()-mostrata>=ogni*1000) vai(1); if(voluta!=qui&&pronte.containsKey(voluta)) cambia(); ui.postDelayed(this,100); } };
    private void cambia(){ attesa.setVisibility(View.GONE); boolean prima=qui<0; qui=voluta; mostrata=SystemClock.uptimeMillis(); sotto.setImageDrawable(sopra.getDrawable()); sopra.setImageBitmap(pronte.get(qui)); sopra.animate().cancel(); sotto.animate().cancel(); sotto.setAlpha(1f); if(!prima){ sopra.setAlpha(0f); sopra.animate().alpha(1).setDuration(350); sotto.animate().alpha(0).setDuration(350); } conta.setText((qui+1)+" di "+foto.size()); int a=altra(qui,1),z=altra(qui,-1); pronte.keySet().removeIf(k->k!=qui&&k!=a&&k!=z); prepara(a); }
    private void prepara(int i){ if(pronte.containsKey(i)||no.contains(i)||!inCorso.add(i)) return; Fili.SVILUPPO.execute(()->{ Bitmap b=null; if(!chiuso) try{ b=sviluppa(this,foto.get(i),lato); }catch(Throwable e){ android.util.Log.w("PeppeRaw","riproduzione",e); } final Bitmap r=b; ui.post(()->{ inCorso.remove(i); if(chiuso) return; if(r==null) no.add(i); else pronte.put(i,r); }); }); }
    /** La foto con le sue regolazioni, alla misura dello schermo. */
    static Bitmap sviluppa(Context c,Archivio.Voce v,int lato) throws java.io.IOException { Regola r=Archivio.regola(c,v.uri); long h=Anteprime.apri(c,v.uri,v.nome,Rumore.cod(c,v.uri,v.nome,r)); try{ Archivio.prepara(c,v.uri,h,r,0); float[] p=r.motore(); int[] m=Motore.misure(h,p); double s=Math.min(1,lato/(double)Math.max(m[0],m[1])); int w=Math.max(1,(int)(m[0]*s)),k=Math.max(1,(int)(m[1]*s)); Bitmap b=Bitmap.createBitmap(w,k,Bitmap.Config.ARGB_8888); return Motore.rendi(h,p,r.motoreLivelli(),s,0,0,w,k,b,0,-1)?b:null; } finally { Motore.chiudi(h); } }
}
