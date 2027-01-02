package it.pepperaw;

import android.content.Context;
import android.view.*;
import android.widget.GridView;
import java.util.function.*;

/** Griglia che seleziona scorrendo: si tiene premuta una foto e, senza staccare il dito, si passa sulle altre. Tornando indietro si tolgono; vicino ai bordi scorre da sola. */
class Griglia extends GridView {
    /** Riceve il punto di partenza e quello di arrivo, tutti e due compresi. */
    interface Tratto { void a(int da,int a); }
    private int da=-1,ultimo=-1; private float x,y; private Tratto f; private final Runnable corri=new Runnable(){ @Override public void run(){ if(da<0) return; int b=Ui.dp(getContext(),72),v=y<b?-(int)(b-y):y>getHeight()-b?(int)(y-getHeight()+b):0; if(v!=0){ scrollListBy(Math.max(-b,Math.min(b,v))/3); passa(); } postDelayed(this,16); } };
    Griglia(Context c){ super(c); }
    /** Da chiamare alla pressione lunga: da qui in poi il dito seleziona. */
    void scorri(int i,Tratto t){ da=ultimo=i; f=t; getParent().requestDisallowInterceptTouchEvent(true); removeCallbacks(corri); post(corri); }
    /** Sul computer: trascinando subito una foto la si porta su un album. Riceve la posizione e dove sta il mouse. */ interface Via { boolean a(int i,float x); } Via via; private int preso=-1; private float gx,gy;
    boolean inCorso(){ return da>=0; }
    private void passa(){ int i=pointToPosition((int)Math.max(1,Math.min(getWidth()-2,x)),(int)Math.max(1,Math.min(getHeight()-2,y))); if(i==INVALID_POSITION||i==ultimo) return; ultimo=i; f.a(da,i); }
    @Override public boolean dispatchTouchEvent(MotionEvent e){ x=e.getX(); y=e.getY(); int a=e.getActionMasked(); if(da>=0){ if(a==MotionEvent.ACTION_MOVE) passa(); else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){ da=-1; removeCallbacks(corri); MotionEvent c=MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); super.dispatchTouchEvent(c); c.recycle(); } return true; } if(via!=null){ if(a==MotionEvent.ACTION_DOWN){ gx=x; gy=y; preso=pointToPosition((int)x,(int)y); } else if(a==MotionEvent.ACTION_MOVE&&preso>=0&&Math.hypot(x-gx,y-gy)>Ui.dp(getContext(),8)){ int i=preso; preso=-1; int[] o=new int[2]; getLocationOnScreen(o); if(via.a(i,o[0]+x)) return true; } else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL) preso=-1; } return super.dispatchTouchEvent(e); }
    @Override protected void onDetachedFromWindow(){ da=-1; removeCallbacks(corri); super.onDetachedFromWindow(); }
}
