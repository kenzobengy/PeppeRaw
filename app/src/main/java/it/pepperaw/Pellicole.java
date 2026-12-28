package it.pepperaw;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.List;

/** La striscia delle pellicole: ognuna mostra in piccolo la tua inquadratura con i suoi colori. */
final class Pellicole extends HorizontalScrollView {
    final List<String> nomi; private final ImageView[] im; private final TextView[] tx; private final LinearLayout l; private int scelta=-1; private float forma=.75f; private int alta;
    Pellicole(Context c,List<String> nomi,Ui.Scelta r){ super(c); this.nomi=nomi; alta=Ui.dp(c,92); setHorizontalScrollBarEnabled(false); l=Ui.riga(c); l.setPadding(0,Ui.dp(c,6),0,Ui.dp(c,2)); im=new ImageView[nomi.size()]; tx=new TextView[im.length]; for(int i=0;i<im.length;i++){ final int k=i; LinearLayout q=Ui.col(c); ImageView v=new ImageView(c); int b=Ui.dp(c,3); v.setPadding(b,b,b,b); v.setScaleType(ImageView.ScaleType.CENTER_CROP); v.setCropToPadding(true); v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); im[i]=v; q.addView(v,Ui.lp(largo(),alta,0)); TextView t=Ui.testo(c,nomi.get(i),12,Ui.TESTO); t.setGravity(Gravity.CENTER); t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END); t.setPadding(0,Ui.dp(c,3),0,Ui.dp(c,3)); t.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); tx[i]=t; q.addView(t,Ui.lp(largo(),Ui.WC,0)); q.setContentDescription(nomi.get(i)); q.setOnClickListener(x->r.a(k)); l.addView(q,Ui.m(c,Ui.lp(Ui.WC,Ui.WC,0),0,0,8,0)); } addView(l); }
    private int largo(){ return Math.max(Ui.dp(getContext(),76),Math.round(alta*forma)); }
    /** Alte quanto lo spazio libero sotto la foto. */
    void alta(int px){ if(px==alta) return; alta=px; for(int k=0;k<im.length;k++){ im[k].getLayoutParams().height=px; im[k].getLayoutParams().width=largo(); tx[k].getLayoutParams().width=largo(); } l.requestLayout(); }
    void scelta(int k){ if(k==scelta) return; boolean prima=scelta<0; scelta=k; for(int i=0;i<im.length;i++){ boolean on=i==k; GradientDrawable g=new GradientDrawable(); g.setColor(on?Ui.ACC:0xFF22272C); im[i].setBackground(g); tx[i].setTextColor(on?Ui.ACC:Ui.TESTO); l.getChildAt(i).setSelected(on); } if(prima&&k>1) post(()->scrollTo(Math.max(0,l.getChildAt(k).getLeft()-Ui.dp(getContext(),60)),0)); }
    /** Le miniature prendono la forma dell'inquadratura, in piedi o sdraiata. */
    void metti(int i,Bitmap b){ float f=b.getWidth()/(float)b.getHeight(); if(Math.abs(f-forma)>.05f){ forma=f; for(int k=0;k<im.length;k++){ im[k].getLayoutParams().width=largo(); tx[k].getLayoutParams().width=largo(); } l.requestLayout(); } im[i].setImageBitmap(b); }
    /** Quante miniature si vedono già. */ int piene(){ int n=0; for(ImageView v:im) if(v.getDrawable()!=null) n++; return n; }
    Bitmap immagine(int i){ return im[i].getDrawable() instanceof android.graphics.drawable.BitmapDrawable d?d.getBitmap():null; }
}
