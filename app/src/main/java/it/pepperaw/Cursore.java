package it.pepperaw;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.Locale;

/** Cursore a tacche luminose. Si muove trascinando in orizzontale da qualsiasi punto, senza saltare dove tocchi; − e + spostano di un passo, un tocco sulla barra di cinque. */
public class Cursore extends View {
    public interface A { void a(float v,boolean fine); }
    public static final int AMBRA=0xFFFFB02E,ROSSO=0xFFFF5147; private static final int PIENE=45; /** Più bassi: ce ne stanno di più. */ static boolean sottile; private float k(float n,float s){ return !stretto&&sottile?s:n; }
    private final String nome; private final float min,max,def,s1,s2; private final int dec; private final A f; private float val; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF q=new RectF(); private float x0,y0,ux; private double pos; private int zona; private boolean trascina; private long ultimo; private final int slop; private final Handler h=new Handler(Looper.getMainLooper()); public Runnable inizio,fine; private final Runnable ripeti=new Runnable(){ @Override public void run(){ passo(zona==1?-1:1,false); h.postDelayed(this,70); ripetuto=true; } }; private boolean ripetuto;
    /** s1 e s2: da che valore (assoluto) le tacche diventano ambra e poi rosse; 0 = mai. */
    public Cursore(Context c,String nome,float min,float max,float val,float def,int dec,float s1,float s2,A f){ super(c); this.nome=nome; this.min=min; this.max=max; this.val=val; this.def=def; this.dec=dec; this.s1=s1; this.s2=s2; this.f=f; slop=ViewConfiguration.get(c).getScaledTouchSlop(); setContentDescription(nome); setFocusable(true); }
    private int dp(float v){ return Ui.dp(getContext(),v); }
    public float valore(){ return val; } public String nome(){ return nome; }
    private boolean bi(){ return min<0&&max>0&&def==0; }
    private double aPos(float v){ if(!bi()) return (v-min)/(max-min); double k=v>0?v/max:-v/min; return .5+Math.signum(v)*Math.pow(Math.abs(k),1/1.4)/2; }
    private float daPos(double t){ t=Math.max(0,Math.min(1,t)); float v; if(!bi()) v=(float)(min+(max-min)*t); else { double k=(t-.5)*2; if(Math.abs(k)<.018) return 0; double w=Math.pow(Math.abs(k),1.4); v=(float)(k>0?w*max:w*min); } return tondo(v); }
    private float tondo(float v){ float k=dec==0?1:dec==1?10:100; return Math.round(v*k)/k; }
    public String testo(){ return testo(val); } private String testo(float v){ return (bi()&&v>0?"+":"")+(dec==0?String.valueOf(Math.round(v)):String.format(Locale.ITALY,"%."+dec+"f",v)); }
    /** Imposta il valore come se lo avesse fatto l'utente. */
    public void metti(float v,boolean fine){ val=Math.max(min,Math.min(max,tondo(v))); invalidate(); f.a(val,fine); }
    private void passo(int d,boolean fine){ float s=dec==0?1:dec==1?.1f:.05f; if(dec==0&&max-min>1500) s=50; metti(val+d*s,fine); }
    @Override protected void onMeasure(int w,int hh){ int l=MeasureSpec.getSize(w); stretto=l<dp(220); setMeasuredDimension(l,dp(stretto?88:k(62,45))); }
    /** In una colonna stretta le tacche prendono tutta la larghezza e − valore + vanno sotto. */
    private boolean stretto;
    private float L(){ return dp(stretto?12:46); } private float R(){ return getWidth()-dp(stretto?12:46); }
    private int colore(float v){ float a=Math.abs(v-(bi()?0:Math.max(min,Math.min(max,def)))); if(s2>0&&a>=s2) return ROSSO; if(s1>0&&a>=s1) return AMBRA; return Ui.ACC; }
    @Override protected void onDraw(Canvas c){ p.setStyle(Paint.Style.FILL); p.setTextSize(dp(stretto?12.5f:k(14,13))); p.setTextAlign(Paint.Align.LEFT); p.setColor(Ui.TESTO); c.drawText(stretto?android.text.TextUtils.ellipsize(nome,new android.text.TextPaint(p),getWidth()-dp(6),android.text.TextUtils.TruncateAt.END).toString():nome,dp(4),dp(k(18,14)),p); p.setColor(val==def?Ui.TENUE:colore(val)); if(stretto){ p.setTextSize(dp(14)); p.setTextAlign(Paint.Align.CENTER); c.drawText(testo(val),getWidth()/2f,dp(75),p); } else { p.setTextAlign(Paint.Align.RIGHT); c.drawText(testo(val),getWidth()-dp(4),dp(k(18,14)),p); }
        int TACCHE=stretto?22:PIENE; float l=L(),r=R(),y=dp(k(42,31)),w=(r-l)/TACCHE; double pv=aPos(val),pz=bi()?.5:aPos(Math.max(min,Math.min(max,def))); for(int i=0;i<TACCHE;i++){ double t=(i+.5)/TACCHE; boolean on=t>=Math.min(pv,pz)&&t<=Math.max(pv,pz); boolean z=Math.abs(t-pz)<.5/TACCHE+1e-6; float a=dp(z?k(9,6):k(6.5f,3.8f)); int col=on||z&&val==def?colore(daPos(t)):z?0xFF7A838C:0xFF363D45; if(on){ p.setColor(col&0xFFFFFF|0x38000000); q.set(l+i*w-dp(1),y-a-dp(2),l+(i+1)*w+dp(1),y+a+dp(2)); c.drawRoundRect(q,dp(3),dp(3),p); } p.setColor(col); q.set(l+i*w+w*.22f,y-a,l+(i+1)*w-w*.22f,y+a); c.drawRoundRect(q,dp(1.5f),dp(1.5f),p); }
        float x=(float)(l+pv*(r-l)); p.setColor(0x66000000); c.drawCircle(x,y+dp(1),dp(k(12,8.5f)),p); p.setColor(0xFFF2F4F6); c.drawCircle(x,y,dp(k(11,7.5f)),p); p.setColor(colore(val)); c.drawCircle(x,y,dp(k(6,4)),p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(zona==1?Ui.ACC:Ui.TENUE); if(stretto) y=dp(70); c.drawLine(dp(14),y,dp(26),y,p); p.setColor(zona==2?Ui.ACC:Ui.TENUE); float k=getWidth()-dp(20); c.drawLine(k-dp(6),y,k+dp(6),y,p); c.drawLine(k,y-dp(6),k,y+dp(6),p); }
    @Override public boolean onTouchEvent(MotionEvent e){ float x=e.getX(),y=e.getY(); switch(e.getActionMasked()){
        case MotionEvent.ACTION_DOWN: x0=ux=x; y0=y; pos=aPos(val); trascina=false; ripetuto=false; zona=y>dp(stretto?56:k(24,18))?(x<dp(42)?1:x>getWidth()-dp(42)?2:0):0; if(zona>0) h.postDelayed(ripeti,420); invalidate(); return true;
        case MotionEvent.ACTION_MOVE: if(!trascina){ if(Math.abs(x-x0)>slop&&Math.abs(x-x0)>Math.abs(y-y0)*1.2f){ trascina=true; h.removeCallbacks(ripeti); zona=0; ux=x; getParent().requestDisallowInterceptTouchEvent(true); if(inizio!=null) inizio.run(); } else return true; }
            pos=Math.max(0,Math.min(1,pos+(x-ux)/(stretto?dp(170):R()-L()))); ux=x; float v=daPos(pos); if(v!=val){ val=v; invalidate(); f.a(v,false); } return true;
        case MotionEvent.ACTION_CANCEL: case MotionEvent.ACTION_UP: h.removeCallbacks(ripeti); boolean su=e.getActionMasked()==MotionEvent.ACTION_UP; if(trascina){ trascina=false; f.a(val,true); if(fine!=null) fine.run(); } else if(zona>0){ int z=zona; zona=0; if(ripetuto) f.a(val,true); else if(su) passo(z==1?-1:1,true); } else if(su){ if(stretto?y>dp(56):y<dp(k(26,18))&&x>getWidth()-dp(90)) scrivi(); else tocco(x,y,e.getEventTime()); performClick(); } zona=0; invalidate(); return true; default: return true; } }
    @Override public boolean performClick(){ return super.performClick(); }
    private boolean sulNome;
    /** Un tocco sulla barra, a destra o a sinistra del pallino, sposta di cinque (in proporzione, dove la scala è piccola). Doppio tocco sul nome o sul pallino: valore di partenza. */
    private void tocco(float x,float y,long t){ float px=(float)(L()+aPos(val)*(R()-L())); boolean barra=y>dp(k(26,18))&&y<=dp(stretto?56:62)&&Math.abs(x-px)>dp(15); if(barra){ ultimo=0; metti(val+(x>px?1:-1)*salto(),true); return; } boolean n=y<=dp(k(26,18)); if(t-ultimo<320&&n==sulNome){ ultimo=0; metti(def,true); } else { ultimo=t; sulNome=n; } }
    float salto(){ float a=max-min; if(dec==0) return a>1500?100:a>=60?5:Math.max(1,Math.round(a/20)); float k=dec==1?10:100; return Math.max(1,Math.round(a/40*k))/k; }
    private void scrivi(){ if(!(getContext() instanceof android.app.Activity)) return; Ui.numero((android.app.Activity)getContext(),nome,"Da "+testo(min).replace("+","")+" a "+testo(max).replace("+",""),testo(val).replace("+",""),dec>0,min<0,v->metti(v,true)); }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i){ super.onInitializeAccessibilityNodeInfo(i); i.setClassName("android.widget.SeekBar"); i.setText(testo(val)); i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD); i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD); }
    @Override public boolean performAccessibilityAction(int a,Bundle b){ if(a==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD||a==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD){ passo(a==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD?1:-1,true); return true; } return super.performAccessibilityAction(a,b); }
    @Override protected void onDetachedFromWindow(){ h.removeCallbacks(ripeti); super.onDetachedFromWindow(); }
}
