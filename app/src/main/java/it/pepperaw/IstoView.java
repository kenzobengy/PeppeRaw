package it.pepperaw;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.function.Consumer;

/** Istogramma dei tre colori, con un triangolino negli angoli quando neri (sinistra) o luci (destra) vanno fuori. */
public class IstoView extends View {
    private int[] d; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final Path q=new Path(); private int neri,luci; private float quantiN,quanteL; boolean onN,onL; Consumer<Boolean> tocco;
    public IstoView(Context c){ super(c); setContentDescription("Istogramma"); }
    public void set(int[] v){ d=v; neri=fuori(v,false); luci=fuori(v,true); quantiN=quota(v,false); quanteL=quota(v,true); invalidate(); }
    /** Canali che sforano su più dell'uno per mille della foto: 1 rosso, 2 verde, 4 blu. */
    static int fuori(int[] v,boolean alto){ long n=0; for(int i=768;i<1024;i++) n+=v[i]; int o=0; for(int k=0;k<3;k++){ int c=alto?v[k*256+255]+v[k*256+254]:v[k*256]+v[k*256+1]; if(c>n*.001) o|=1<<k; } return o; }
    private static float quota(int[] v,boolean alto){ long n=1; int m=0; for(int i=768;i<1024;i++) n+=v[i]; for(int k=0;k<3;k++) m=Math.max(m,alto?v[k*256+255]+v[k*256+254]:v[k*256]+v[k*256+1]); return 100f*m/n; }
    int neri(){ return neri; } int luci(){ return luci; }
    static int colore(int k){ return k==7?0xFFFFFFFF:0xFF000000|((k&1)!=0?0xFF5A50:0)|((k&2)!=0?0x00E060:0)|((k&4)!=0?0x5A8CFF:0)|((k&3)==3?0x00D000:0)|(k==6?0x00F0FF:0); }
    @Override protected void onDraw(Canvas c){ float w=getWidth(),h=getHeight(); p.setStyle(Paint.Style.FILL); p.setColor(0xA0121518); c.drawRoundRect(0,0,w,h,Ui.dp(getContext(),6),Ui.dp(getContext(),6),p); if(d==null) return; int mx=1; for(int k=0;k<3;k++) for(int i=3;i<253;i++) mx=Math.max(mx,d[k*256+i]); int[] col={0xFFFF6B60,0xFF6FD37A,0xFF6AA8FF}; p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Ui.dp(getContext(),1.2f)); for(int k=0;k<3;k++){ q.reset(); for(int i=0;i<256;i+=2){ float x=w*(.02f+.96f*i/255),y=h*(1-.88f*(float)Math.sqrt(Math.min(1f,d[k*256+i]/(float)mx)))-2; if(i==0) q.moveTo(x,y); else q.lineTo(x,y); } p.setColor(col[k]); c.drawPath(q,p); }
        tri(c,false,neri,onN); tri(c,true,luci,onL); }
    private void tri(Canvas c,boolean destra,int k,boolean on){ float w=getWidth(),m=Ui.dp(getContext(),3),s=Ui.dp(getContext(),15); q.reset(); if(destra){ q.moveTo(w-m,m); q.lineTo(w-m-s,m); q.lineTo(w-m,m+s); } else { q.moveTo(m,m); q.lineTo(m+s,m); q.lineTo(m,m+s); } q.close(); p.setStyle(Paint.Style.FILL); p.setColor(k==0?0xFF2A3037:colore(k)); c.drawPath(q,p); if(on||k==0){ p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Ui.dp(getContext(),on?2:1)); p.setColor(on?Ui.ACC:0xFF555D66); c.drawPath(q,p); } }
    /** Percentuale di foto fuori, da dire a parole quando si tocca il triangolo. */
    String detto(boolean l){ int k=l?luci:neri; String z=l?"Luci":"Neri"; if(k==0) return z+": niente fuori"; String[] n={"","rosso","verde","rosso e verde","blu","rosso e blu","verde e blu","tutti i colori"}; return z+" fuori: "+n[k]+", fino al "+String.format(java.util.Locale.ITALY,"%.1f",l?quanteL:quantiN)+"% della foto"; }
    @Override public boolean onTouchEvent(MotionEvent e){ if(e.getActionMasked()==MotionEvent.ACTION_UP){ float x=e.getX(); if(tocco!=null&&(x<getWidth()*.4f||x>getWidth()*.6f)) tocco.accept(x>getWidth()*.5f); performClick(); } return true; }
    @Override public boolean performClick(){ return super.performClick(); }
}
