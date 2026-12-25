package it.pepperaw;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Istogramma dei tre colori. */
public class IstoView extends View {
    private int[] d; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final Path q=new Path();
    public IstoView(Context c){ super(c); setContentDescription("Istogramma"); }
    public void set(int[] v){ d=v; invalidate(); }
    @Override protected void onDraw(Canvas c){ float w=getWidth(),h=getHeight(); p.setStyle(Paint.Style.FILL); p.setColor(0xA0121518); c.drawRoundRect(0,0,w,h,Ui.dp(getContext(),6),Ui.dp(getContext(),6),p); if(d==null) return; int mx=1; for(int k=0;k<3;k++) for(int i=3;i<253;i++) mx=Math.max(mx,d[k*256+i]); int[] col={0xFFFF6B60,0xFF6FD37A,0xFF6AA8FF}; p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Ui.dp(getContext(),1.2f)); for(int k=0;k<3;k++){ q.reset(); for(int i=0;i<256;i+=2){ float x=w*(.02f+.96f*i/255),y=h*(1-.92f*(float)Math.sqrt(Math.min(1f,d[k*256+i]/(float)mx)))-2; if(i==0) q.moveTo(x,y); else q.lineTo(x,y); } p.setColor(col[k]); c.drawPath(q,p); } }
}
