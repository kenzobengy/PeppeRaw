package it.pepperaw;

import android.content.Context;
import android.graphics.*;
import android.util.LruCache;
import android.view.*;
import java.util.*;
import java.util.function.IntConsumer;

/** Sul computer: le foto in fila accanto a quella aperta, in basso o di lato. Disegna solo quelle in vista, quindi regge anche un catalogo intero. */
class Striscia extends View {
    private final boolean alta; private final IntConsumer vai; private int su,qui=-1; private float da,ult; private boolean tira,porta; private float lato; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private static final LruCache<String,Bitmap> MINI=new LruCache<String,Bitmap>(60_000){ @Override protected int sizeOf(String k,Bitmap b){ return b.getByteCount()/1024; } }; private final HashSet<String> chieste=new HashSet<>();
    /** alta: una sotto l'altra. vai: la foto cliccata. */
    Striscia(Context c,boolean alta,IntConsumer vai){ super(c); this.alta=alta; this.vai=vai; setBackgroundColor(Ui.SFONDO); setContentDescription("Striscia delle foto"); }
    /** Più foto per riga: l'album a griglia dello schermo largo. */ int perRiga=1; boolean inPiedi; /** Sul secondo schermo una foto non si può portare sugli album, che stanno di là. */ boolean ferma; private int riga(int i){ return i/perRiga; } private float cella(){ return (getWidth()-b())/(float)perRiga; }
    private int passo(){ if(perRiga>1) return Math.round((cella()-b())*(inPiedi?4/3f:3/4f))+b(); return alta?(getWidth()-2*b())*3/4+b():(getHeight()-2*b())*4/3+b(); } private int b(){ return Ui.dp(getContext(),6); } private int lungo(){ return alta?getHeight():getWidth(); }
    private int max(){ return Math.max(0,(EditorActivity.elenco.size()+perRiga-1)/perRiga*passo()+b()-lungo()); }
    /** La foto di riferimento, col bordo arancione. */ android.net.Uri rife; private int quale(float di,float k){ int r=((int)k+su)/passo(); return perRiga>1?r*perRiga+Math.max(0,Math.min(perRiga-1,(int)((di-b()/2f)/cella()))):r; }
    /** Porta la foto aperta in mezzo. */
    void mostra(int i){ qui=i; if(lungo()>0) metti(riga(i)*passo()+passo()/2-lungo()/2); invalidate(); }
    private void metti(int s){ su=Math.max(0,Math.min(max(),s)); invalidate(); }
    /** Sviluppo cambiato: la miniatura si rifà. */
    void cambiata(Archivio.Voce v){ Archivio.leggiVoce(getContext(),v); MINI.remove(v.uri.toString()); chieste.remove(v.uri.toString()); invalidate(); }
    @Override protected void onSizeChanged(int w,int h,int a,int c){ super.onSizeChanged(w,h,a,c); if(qui>=0) mostra(qui); }
    /** Quante miniature ci sono già. */ int pronte(){ int n=0; for(Archivio.Voce v:EditorActivity.elenco) if(MINI.get(v.uri.toString())!=null) n++; return n; }
    /** Il punto in mezzo alla foto numero i. */
    float[] centro(int i){ if(perRiga>1) return new float[]{b()+(i%perRiga+.5f)*cella()-b()/2f,riga(i)*passo()+b()+(passo()-b())/2f-su}; float k=i*passo()+b()+(passo()-b())/2f-su; return alta?new float[]{getWidth()/2f,k}:new float[]{k,getHeight()/2f}; }
    private Bitmap mini(Archivio.Voce v){ String k=v.uri.toString(); Bitmap m=MINI.get(k); if(m!=null||!chieste.add(k)) return m; Fili.MINIATURE.execute(()->{ if(!isAttachedToWindow()){ post(()->chieste.remove(k)); return; } Bitmap n=null; try{ n=Archivio.miniatura(getContext(),v,240); }catch(RuntimeException|OutOfMemoryError e){ android.util.Log.w("PeppeRaw","striscia",e); } final Bitmap q=n; if(q!=null) post(()->{ MINI.put(k,q); chieste.remove(k); invalidate(); }); }); return null; }
    @Override protected void onDraw(Canvas c){ int s=passo(),b=b(),n=EditorActivity.elenco.size(); float t=Ui.dp(getContext(),2); if(s<=b) return; for(int i=Math.max(0,su/s)*perRiga;i<n&&riga(i)*s-su<lungo();i++){ Archivio.Voce v=EditorActivity.elenco.get(i); float k=riga(i)*s+b-su; RectF r=perRiga>1?new RectF(b+i%perRiga*cella(),k,b+i%perRiga*cella()+cella()-b,k+s-b):alta?new RectF(b,k,getWidth()-b,k+s-b):new RectF(k,b,k+s-b,getHeight()-b); p.setStyle(Paint.Style.FILL); p.setColor(Ui.PIANO); c.drawRect(r,p); Bitmap m=mini(v); if(m!=null){ float z=Math.min(r.width()/m.getWidth(),r.height()/m.getHeight()),w=m.getWidth()*z,h=m.getHeight()*z,x=r.centerX()-w/2,y=r.centerY()-h/2; p.setColor(-1); c.drawBitmap(m,null,new RectF(x,y,x+w,y+h),p); }
            if(v.stelle>0||v.lavorata){ p.setTextSize(Ui.dp(getContext(),11)); p.setColor(0xFFFFD25A); String q="★".repeat(v.stelle)+(v.lavorata?" ✎":""); float w=p.measureText(q); p.setColor(0xA0121518); c.drawRect(r.left,r.bottom-Ui.dp(getContext(),15),r.left+w+3*t,r.bottom,p); p.setColor(0xFFFFD25A); c.drawText(q,r.left+t,r.bottom-2*t,p); }
            boolean ri=perRiga>1&&v.uri.equals(rife); if(i==qui||ri){ p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(t*1.5f); p.setColor(i==qui?Ui.ACC:0xFFFFA53A); c.drawRect(r,p); p.setStyle(Paint.Style.FILL); } }
        int x=max(); if(x>0){ float l=lungo(),a=Math.max(12*t,l*l/(l+x)),o=(l-a)*su/x; p.setColor(0x55FFFFFF); if(alta) c.drawRect(getWidth()-1.5f*t,o,getWidth()-t/2,o+a,p); else c.drawRect(o,getHeight()-1.5f*t,o+a,getHeight()-t/2,p); } }
    @Override public boolean onTouchEvent(MotionEvent e){ float k=alta?e.getY():e.getX(); switch(e.getActionMasked()){ case MotionEvent.ACTION_DOWN: da=ult=k; tira=porta=false; lato=alta?e.getX():e.getY(); return true; case MotionEvent.ACTION_MOVE: if(!ferma&&!tira&&!porta&&Math.abs(alta?e.getX()-lato:e.getY()-lato)>Ui.dp(getContext(),10)){ porta=true; int i=quale(lato,da); if(i>=0&&i<EditorActivity.elenco.size()&&getContext() instanceof android.app.Activity){ Archivio.Voce v=EditorActivity.elenco.get(i); int[] o=new int[2]; getLocationOnScreen(o); if(Qui.trascina((android.app.Activity)getContext(),List.of(v),null,MINI.get(v.uri.toString()),o[0]+e.getX(),()->{})) return true; } } if(!porta&&Math.abs(k-da)>Ui.dp(getContext(),6)) tira=true; if(tira){ metti(su+Math.round(ult-k)); ult=k; } return true; case MotionEvent.ACTION_UP: if(!tira&&!porta){ int i=quale(alta?e.getX():e.getY(),k); if(i>=0&&i<EditorActivity.elenco.size()) vai.accept(i); } } return true; }
    @Override public boolean onGenericMotionEvent(MotionEvent e){ float d=e.getAxisValue(MotionEvent.AXIS_VSCROLL); if(d==0) d=e.getAxisValue(MotionEvent.AXIS_HSCROLL); if(d==0) return false; metti(su-Math.round(d*passo()*.6f)); return true; }
}
