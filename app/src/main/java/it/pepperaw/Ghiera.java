package it.pepperaw;

import android.animation.*;
import android.content.Context;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.view.accessibility.*;
import android.view.animation.DecelerateInterpolator;

/** Una riga di tacche che scorre col dito, come la ghiera di una reflex: vale quella sotto il segno. In automatico segue quello che misura il telefono, e appena la si tocca parte da lì. */
public final class Ghiera extends View {
    public interface Cambia { void a(int i); }
    private final String nome; private final String[] v; private final Cambia r; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final float passo; private final int slop; private float pos,x0,p0; private int qui; private boolean auto,trascina; private ValueAnimator va; private VelocityTracker vt;
    public Ghiera(Context c,String nome,String[] v,int qui,boolean auto,Cambia r){ super(c); this.nome=nome; this.v=v; this.qui=qui; this.pos=qui; this.auto=auto; this.r=r; passo=Ui.dp(c,54); slop=ViewConfiguration.get(c).getScaledTouchSlop(); p.setTextAlign(Paint.Align.CENTER); setFocusable(true); dillo(); }
    public boolean automatica(){ return auto; } public int scelta(){ return qui; }
    /** Il valore misurato in automatico: la ghiera lo segue finché nessuno la tocca. */
    public void misurato(int i){ if(!auto||trascina||va!=null||i==qui||i<0||i>=v.length) return; qui=i; pos=i; dillo(); invalidate(); }
    public void auto(){ ferma(); auto=true; pos=qui; dillo(); invalidate(); }
    private void dillo(){ setContentDescription("Ghiera "+nome+": "+(auto?"automatico, ":"")+v[qui]); }
    private void metti(float x){ pos=Math.max(0,Math.min(v.length-1,x)); int k=Math.round(pos); if(k!=qui||auto){ boolean altro=k!=qui; qui=k; auto=false; if(altro) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); dillo(); r.a(k); } invalidate(); }
    private void ferma(){ if(va!=null){ ValueAnimator a=va; va=null; a.cancel(); } }
    private void vai(int k){ ferma(); k=Math.max(0,Math.min(v.length-1,k)); if(pos==k){ metti(k); return; } ValueAnimator a=ValueAnimator.ofFloat(pos,k); va=a; a.setDuration(Math.min(450,140+(long)(40*Math.abs(k-pos)))); a.setInterpolator(new DecelerateInterpolator()); a.addUpdateListener(q->{ if(va==a) metti((float)q.getAnimatedValue()); }); a.addListener(new AnimatorListenerAdapter(){ @Override public void onAnimationEnd(Animator q){ if(va==a) va=null; } }); a.start(); }
    @Override protected void onDetachedFromWindow(){ ferma(); super.onDetachedFromWindow(); }
    @Override protected void onMeasure(int a,int b){ setMeasuredDimension(MeasureSpec.getSize(a),Ui.dp(getContext(),78)); }
    @Override protected void onDraw(Canvas c){ float w=getWidth(),m=w/2,d=Ui.dp(getContext(),1); p.setStyle(Paint.Style.FILL); p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); p.setTextSize(22*d); p.setColor(auto?Ui.TESTO:Ui.ACC); c.drawText(v[qui],m,24*d,p);
        p.setTypeface(Typeface.DEFAULT); for(int i=Math.max(0,(int)(pos-m/passo)-1);i<v.length&&(i-pos)*passo<m+passo;i++){ float x=m+(i-pos)*passo,q=Math.max(0,1-Math.abs(x-m)/m); int al=(int)(60+195*q); boolean su=i==qui; p.setColor(su?Ui.ACC:Ui.TESTO); p.setAlpha(su?255:al); p.setStrokeWidth(su?2.5f*d:1.5f*d); c.drawLine(x,36*d,x,50*d,p); if(i<v.length-1){ p.setColor(Ui.TESTO); p.setAlpha(al/2); p.setStrokeWidth(d); for(int k=1;k<4;k++) c.drawLine(x+passo*k/4,40*d,x+passo*k/4,46*d,p); } p.setColor(su?Ui.ACC:Ui.TESTO); p.setAlpha(su?255:al); p.setTextSize(12*d); c.drawText(v[i],x,68*d,p); }
        p.setAlpha(255); p.setColor(Ui.ACC); Path t=new Path(); t.moveTo(m-5*d,29*d); t.lineTo(m+5*d,29*d); t.lineTo(m,35*d); t.close(); c.drawPath(t,p); }
    @Override public boolean onTouchEvent(MotionEvent e){ if(vt==null) vt=VelocityTracker.obtain(); vt.addMovement(e); switch(e.getActionMasked()){
        case MotionEvent.ACTION_DOWN: ferma(); x0=e.getX(); p0=pos; trascina=false; getParent().requestDisallowInterceptTouchEvent(true); return true;
        case MotionEvent.ACTION_MOVE: if(!trascina&&Math.abs(e.getX()-x0)>slop){ trascina=true; x0=e.getX(); p0=pos; } if(trascina) metti(p0-(e.getX()-x0)/passo); return true;
        case MotionEvent.ACTION_UP: vt.computeCurrentVelocity(1000); float s=vt.getXVelocity(); vt.recycle(); vt=null; if(trascina){ trascina=false; vai(Math.round(pos-(Math.abs(s)>passo*4?s*.14f/passo:0))); } else { performClick(); vai(Math.round(pos+(e.getX()-getWidth()/2f)/passo)); } return true;
        case MotionEvent.ACTION_CANCEL: vt.recycle(); vt=null; if(trascina){ trascina=false; vai(Math.round(pos)); } return true; default: return true; } }
    @Override public boolean performClick(){ return super.performClick(); }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo n){ super.onInitializeAccessibilityNodeInfo(n); n.setClassName("android.widget.SeekBar"); n.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT,0,v.length-1,qui)); n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD); n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD); }
    @Override public boolean performAccessibilityAction(int a,Bundle b){ if(a==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD||a==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD){ ferma(); metti(qui+(a==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD?1:-1)); return true; } return super.performAccessibilityAction(a,b); }
}
