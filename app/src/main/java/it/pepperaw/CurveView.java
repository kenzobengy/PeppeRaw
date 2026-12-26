package it.pepperaw;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;

/** Editor della curva. Un tocco secco aggiunge un punto, si trascina solo prendendo un punto, doppio tocco sul punto lo toglie. */
public class CurveView extends View {
    public interface A { void cambiata(boolean fine); }
    private List<float[]> l=Regola.dritta(); private int col=-1,can,att=-1; private boolean preso,secco; private final A a; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final Path q=new Path(); private long ultimo; private float ux,uy; private int[] ist; private final int slop;
    /** Altezza massima in pixel (0 = la forma normale); grande = semitrasparente, sopra la foto. */
    public int alta; public boolean grande;
    public CurveView(Context c,A a){ super(c); this.a=a; slop=ViewConfiguration.get(c).getScaledTouchSlop(); setContentDescription("Curva dei toni"); }
    public void set(List<float[]> l,int col,int canale){ this.l=l; this.col=col; can=canale; att=-1; invalidate(); }
    public void istogramma(int[] i){ ist=i; invalidate(); }
    @Override protected void onMeasure(int w,int h){ if(grande){ setMeasuredDimension(MeasureSpec.getSize(w),MeasureSpec.getSize(h)); return; } int s=MeasureSpec.getSize(w); int k=(int)(Math.min(s,Ui.dp(getContext(),340))*.72f); if(alta>0) k=Math.min(k,alta); setMeasuredDimension(alta>0?s:Math.min(s,Ui.dp(getContext(),340)),k); }
    private float m(){ return Ui.dp(getContext(),12); } private float X(float x){ return m()+x*(getWidth()-2*m()); } private float Y(float y){ return getHeight()-m()-y*(getHeight()-2*m()); }
    @Override protected void onDraw(Canvas c){ p.setStyle(Paint.Style.FILL); p.setColor(grande?0x7014171A:0xFF181B1F); c.drawRect(X(0),Y(1),X(1),Y(0),p);
        int o=can>=2?(can-2)*256:768; if(ist!=null){ int mx=1; for(int i=4;i<252;i++) mx=Math.max(mx,ist[o+i]); q.reset(); q.moveTo(X(0),Y(0)); for(int i=0;i<256;i++) q.lineTo(X(i/255f),Y(Math.min(1,.85f*ist[o+i]/mx))); q.lineTo(X(1),Y(0)); q.close(); p.setColor(can>=2?(col&0xFFFFFF)|(grande?0x40000000:0x33000000):grande?0x60788490:0xFF2E343B); c.drawPath(q,p); }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(grande?0x70FFFFFF:0xFF353B42); for(int i=0;i<=4;i++){ c.drawLine(X(i/4f),Y(0),X(i/4f),Y(1),p); c.drawLine(X(0),Y(i/4f),X(1),Y(i/4f),p); } c.drawLine(X(0),Y(0),X(1),Y(1),p);
        float[] t=Regola.tabella(l,129); q.reset(); q.moveTo(X(0),Y(t[0])); for(int i=1;i<129;i++) q.lineTo(X(i/128f),Y(t[i])); if(grande){ p.setColor(0xA0000000); p.setStrokeWidth(Ui.dp(getContext(),4)); c.drawPath(q,p); } p.setColor(col); p.setStrokeWidth(Ui.dp(getContext(),2)); c.drawPath(q,p);
        // arancione dove la curva torna indietro: lì i toni si invertono
        p.setColor(0xFFFF9A2E); p.setStrokeWidth(Ui.dp(getContext(),3.5f)); for(int i=1;i<129;i++) if(t[i]<t[i-1]-.0004f) c.drawLine(X((i-1)/128f),Y(t[i-1]),X(i/128f),Y(t[i]),p);
        p.setStyle(Paint.Style.FILL); for(int i=0;i<l.size();i++){ float x=X(l.get(i)[0]),y=Y(l.get(i)[1]); p.setColor(0xFF14171A); c.drawCircle(x,y,Ui.dp(getContext(),i==att?10:8),p); p.setColor(i==att?Ui.ACC:col); c.drawCircle(x,y,Ui.dp(getContext(),i==att?8:6),p); } }
    /** La curva torna indietro da qualche parte? */
    public boolean inversa(){ float[] t=Regola.tabella(l,129); for(int i=1;i<129;i++) if(t[i]<t[i-1]-.0004f) return true; return false; }
    private int vicino(MotionEvent e){ int v=-1; float d=Ui.dp(getContext(),28); for(int i=0;i<l.size();i++){ float z=(float)Math.hypot(X(l.get(i)[0])-e.getX(),Y(l.get(i)[1])-e.getY()); if(z<d){ d=z; v=i; } } return v; }
    @Override public boolean onTouchEvent(MotionEvent e){ float x=(e.getX()-m())/(getWidth()-2*m()),y=1-(e.getY()-m())/(getHeight()-2*m()); x=Math.max(0,Math.min(1,x)); y=Math.max(0,Math.min(1,y));
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN: int v=vicino(e); boolean dop=e.getEventTime()-ultimo<340&&Math.hypot(e.getX()-ux,e.getY()-uy)<Ui.dp(getContext(),30); ultimo=dop?0:e.getEventTime(); ux=e.getX(); uy=e.getY(); preso=v>=0; secco=v<0;
                if(dop&&v>0&&v<l.size()-1){ l.remove(v); att=-1; preso=secco=false; a.cambiata(true); invalidate(); return false; }
                if(preso){ getParent().requestDisallowInterceptTouchEvent(true); att=v; invalidate(); } return true;
            case MotionEvent.ACTION_MOVE: if(secco&&Math.hypot(e.getX()-ux,e.getY()-uy)>slop) secco=false; if(!preso||Math.hypot(e.getX()-ux,e.getY()-uy)<slop*.5f&&ultimo>0) return true; ultimo=0; float lo=att==0?0:l.get(att-1)[0]+.02f,hi=att==l.size()-1?1:l.get(att+1)[0]-.02f; l.get(att)[0]=Math.max(lo,Math.min(hi,x)); l.get(att)[1]=y; a.cambiata(false); invalidate(); return true;
            case MotionEvent.ACTION_UP: performClick(); if(secco&&e.getEventTime()-e.getDownTime()<450&&l.size()<12){ int i=0; while(i<l.size()&&l.get(i)[0]<x) i++; if(i>0&&i<l.size()&&x-l.get(i-1)[0]>.015f&&l.get(i)[0]-x>.015f){ float[] t=Regola.tabella(l,257); l.add(i,new float[]{x,t[Math.round(x*256)]}); att=i; } secco=false; a.cambiata(true); invalidate(); } else if(preso){ preso=false; a.cambiata(true); } return true;
            case MotionEvent.ACTION_CANCEL: secco=false; if(preso){ preso=false; a.cambiata(true); } return true; default: return true; } }
    @Override public boolean performClick(){ return super.performClick(); }
}
