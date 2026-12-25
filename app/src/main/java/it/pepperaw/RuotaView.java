package it.pepperaw;

import android.content.Context;
import android.graphics.*;
import android.view.*;

/** Ruota dei colori: direzione = tonalità, distanza dal centro = forza. Doppio tocco: torna al centro. */
public class RuotaView extends View {
    public interface A { void a(float h,float s,boolean fine); }
    private float h,s; private final A a; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private Shader sw,rg; private long ultimo; private final String nome;
    public RuotaView(Context c,String nome,float h,float s,A a){ super(c); this.a=a; this.h=h; this.s=s; this.nome=nome; setContentDescription("Ruota "+nome); }
    @Override protected void onMeasure(int w,int hh){ int q=Math.min(MeasureSpec.getSize(w),Ui.dp(getContext(),190)); setMeasuredDimension(q,q); }
    private float R(){ return getWidth()/2f-Ui.dp(getContext(),14); }
    static int col(float h){ return Color.HSVToColor(new float[]{gradi(h),.75f,1}); }
    /** Dall'angolo del motore (Oklab) alla tinta mostrata a schermo. */
    static float gradi(float h){ float[] k={0,25,55,105,142,195,258,300,345,360},v={-14,0,30,58,120,185,218,272,325,346}; h=((h%360)+360)%360; for(int i=0;i<9;i++) if(h<=k[i+1]){ float g=v[i]+(v[i+1]-v[i])*(h-k[i])/(k[i+1]-k[i]); return (g+360)%360; } return 0; }
    @Override protected void onSizeChanged(int w,int hh,int a1,int b1){ int[] c=new int[25]; for(int i=0;i<25;i++) c[24-i]=col(i*15); sw=new SweepGradient(w/2f,hh/2f,c,null); rg=new RadialGradient(w/2f,hh/2f,Math.max(1,R()),new int[]{0xFF23272C,0xB023272C,0x0023272C},new float[]{0,.55f,1},Shader.TileMode.CLAMP); }
    @Override protected void onDraw(Canvas c){ float x=getWidth()/2f,y=getHeight()/2f,r=R(); p.setStyle(Paint.Style.FILL); p.setShader(sw); c.drawCircle(x,y,r,p); p.setShader(rg); c.drawCircle(x,y,r,p); p.setShader(null); double q=Math.toRadians(h); float px=(float)(x+Math.cos(q)*r*s/100),py=(float)(y-Math.sin(q)*r*s/100); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Ui.dp(getContext(),1)); p.setColor(0x66FFFFFF); c.drawLine(x,y,px,py,p); p.setStrokeWidth(Ui.dp(getContext(),2.5f)); p.setColor(-1); c.drawCircle(px,py,Ui.dp(getContext(),8),p); }
    @Override public boolean onTouchEvent(MotionEvent e){ int m=e.getActionMasked(); if(m==MotionEvent.ACTION_DOWN){ getParent().requestDisallowInterceptTouchEvent(true); if(e.getEventTime()-ultimo<320){ s=0; h=0; invalidate(); a.a(0,0,true); ultimo=0; return false; } ultimo=e.getEventTime(); }
        float x=e.getX()-getWidth()/2f,y=getHeight()/2f-e.getY(); if(m!=MotionEvent.ACTION_CANCEL){ s=(float)Math.min(100,Math.hypot(x,y)/R()*100); h=(float)((Math.toDegrees(Math.atan2(y,x))+360)%360); if(s<3) s=0; } invalidate(); boolean f=m==MotionEvent.ACTION_UP||m==MotionEvent.ACTION_CANCEL; if(m==MotionEvent.ACTION_UP) performClick(); a.a(h,s,f); return true; }
    @Override public boolean performClick(){ return super.performClick(); }
}
