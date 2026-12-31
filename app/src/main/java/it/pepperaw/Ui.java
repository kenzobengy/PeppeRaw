package it.pepperaw;

import android.app.*;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

import java.util.*;

/** Mattoncini comuni dell'interfaccia. */
public class Ui {
    public static final int SFONDO=0xFF14171A,PIANO=0xFF1F2328,PIANO2=0xFF2B3036,TESTO=0xFFF2EDE4,TENUE=0xFF9BA3AB,INCHIOSTRO=0xFF12161A,LINEA=0xFF3C434B,FILO=0xFF262B31,VIDEO=0xFF3E5C76,AUDIO=0xFF3F6B57,TIT=0xFF6A5480,ROSSO=0xFFE0685C,TRANS=0xFFC24D86;
    /** Colore scelto in Aspetto: pulsanti, selezioni, cursori. Quelli della timeline restano fissi, perché servono a riconoscere le righe. */
    public static int ACC=0xFF4FB3F0; public static final String[] NOMI_ACC={"Azzurro","Ambra","Turchese","Verde","Corallo","Viola","Grigio"}; public static final int[] COLORI_ACC={0xFF4FB3F0,0xFFE9A13B,0xFF2CC7BC,0xFF7CCB5E,0xFFFF7F66,0xFFB08CF5,0xFFAEBBC9}; private static final int[] STILI={R.style.Acc_azzurro,R.style.Acc_ambra,R.style.Acc_turchese,R.style.Acc_verde,R.style.Acc_corallo,R.style.Acc_viola,R.style.Acc_grigio};
    public static int accento(Context c){ String n=c.getSharedPreferences("aspetto",0).getString("colore",NOMI_ACC[0]); return Math.max(0,Arrays.asList(NOMI_ACC).indexOf(n)); }
    public static void caricaAccento(Context c){ ACC=COLORI_ACC[accento(c)]; }
    public static void setAccento(Activity a,int i){ a.getSharedPreferences("aspetto",0).edit().putString("colore",NOMI_ACC[i]).apply(); ACC=COLORI_ACC[i]; tema(a); }
    /** Porta lo stesso colore anche in finestre di dialogo, interruttori e campi di testo. */
    public static void tema(Activity a){ a.getTheme().applyStyle(STILI[accento(a)],true); }
    public static int velo(int alfa){ return ACC&0xFFFFFF|alfa<<24; }
    public static int dp(Context c,float v){ return Math.round(v*c.getResources().getDisplayMetrics().density); }
    public static GradientDrawable sf(Context c,int col,float r){ GradientDrawable g=new GradientDrawable(); g.setColor(col); g.setCornerRadius(dp(c,r)); return g; }
    public static Drawable tocco(Context c,int col,float r){ return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF),sf(c,col,r),sf(c,-1,r)); }
    /** Fondo trasparente con bordo sottile: la forma di base di pulsanti e riquadri. */
    public static Drawable bordato(Context c,int bordo,float r){ GradientDrawable g=sf(c,0,r); g.setStroke(Math.max(1,dp(c,1.2f)),bordo); return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF),g,sf(c,-1,r)); }
    /** Solo per i tocchi, senza forma propria. */
    public static Drawable liscio(){ return new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF),null,new ColorDrawable(-1)); }
    /** Fondo pulito con una linea sottile sopra. */
    public static Drawable lineaSopra(Context c){ LayerDrawable l=new LayerDrawable(new Drawable[]{new ColorDrawable(LINEA),new ColorDrawable(SFONDO)}); l.setLayerInset(1,0,Math.max(1,dp(c,.8f)),0,0); return l; }
    public static View filo(Context c){ View v=new View(c); v.setBackgroundColor(FILO); v.setLayoutParams(new LinearLayout.LayoutParams(MP,Math.max(1,dp(c,.8f)))); return v; }
    /** Riquadro con icona sopra e testo sotto. */
    public static View riquadro(Context c,int res,String nome,boolean icona,boolean bordo,Runnable r){ LinearLayout l=col(c); l.setGravity(Gravity.CENTER); l.setMinimumHeight(dp(c,92)); int q=dp(c,10); l.setPadding(q,q,q,q); ImageView i=new ImageView(c); i.setImageResource(res); i.setColorFilter(icona?ACC:TESTO); l.addView(i,new LinearLayout.LayoutParams(dp(c,28),dp(c,28))); TextView t=testo(c,nome,14,TESTO); t.setGravity(Gravity.CENTER); l.addView(t,m(c,lp(WC,WC,0),0,8,0,0)); l.setBackground(bordato(c,bordo?ACC:LINEA,14)); l.setContentDescription(nome); l.setSelected(bordo); l.setOnClickListener(v->r.run()); return l; }
    /** Icona nel colore scelto davanti al testo di un pulsante. */
    public static TextView conIcona(TextView t,int res){ Context c=t.getContext(); Drawable d=c.getDrawable(res).mutate(); int s=dp(c,18); d.setBounds(0,0,s,s); d.setTint(ACC); t.setCompoundDrawablesRelative(d,null,null,null); t.setCompoundDrawablePadding(dp(c,6)); return t; }
    /** Pulsante che fa da opzione: pieno quando è quella attiva. */
    public static TextView opzione(Context c,String s,boolean on,Runnable r){ TextView t=bottone(c,s,false,r); if(on){ t.setBackground(tocco(c,ACC,10)); t.setTextColor(INCHIOSTRO); } t.setSelected(on); return t; }
    public static TextView testo(Context c,String s,float sp,int col){ TextView t=new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(col); return t; }
    public static LinearLayout col(Context c){ LinearLayout l=new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    public static LinearLayout riga(Context c){ LinearLayout l=new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    public static LinearLayout.LayoutParams lp(int w,int h,float p){ return new LinearLayout.LayoutParams(w,h,p); }
    public static LinearLayout.LayoutParams m(Context c,LinearLayout.LayoutParams l,int s,int t,int e,int b){ l.setMargins(dp(c,s),dp(c,t),dp(c,e),dp(c,b)); return l; }
    public static final int MP=ViewGroup.LayoutParams.MATCH_PARENT,WC=ViewGroup.LayoutParams.WRAP_CONTENT;

    public static TextView bottone(Context c,String s,boolean pieno,Runnable r){ TextView t=testo(c,s,15,TESTO); t.setGravity(Gravity.CENTER); t.setTypeface(Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)); t.setMinHeight(dp(c,46)); t.setPadding(dp(c,16),dp(c,8),dp(c,16),dp(c,8)); t.setBackground(bordato(c,pieno?ACC:LINEA,10)); t.setOnClickListener(v->r.run()); return t; }
    public static ImageView icona(Context c,int res,String desc,Runnable r){ ImageView i=new ImageView(c); i.setImageResource(res); i.setColorFilter(TESTO); int p=dp(c,12); i.setPadding(p,p,p,p); i.setContentDescription(desc); i.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF),null,null)); i.setOnClickListener(v->r.run()); i.setLayoutParams(new LinearLayout.LayoutParams(dp(c,48),dp(c,48))); return i; }
    public static View strumento(Context c,int res,String nome,Runnable r){ LinearLayout l=col(c); l.setGravity(Gravity.CENTER); ImageView i=new ImageView(c); i.setImageResource(res); i.setDuplicateParentStateEnabled(true); i.setImageTintList(new ColorStateList(new int[][]{{android.R.attr.state_selected},{android.R.attr.state_pressed},{}},new int[]{ACC,ACC,TESTO})); l.addView(i,new LinearLayout.LayoutParams(dp(c,24),dp(c,24))); TextView t=testo(c,nome,12,TENUE); t.setGravity(Gravity.CENTER); t.setMaxLines(1); l.addView(t,m(c,lp(WC,WC,0),0,4,0,0)); l.setMinimumWidth(dp(c,68)); l.setPadding(dp(c,8),0,dp(c,8),0); l.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF),null,null)); l.setOnClickListener(v->r.run()); l.setContentDescription(nome); return l; }

    public interface Val { void a(float v,boolean fine); } public interface Fmt { String f(float v); }
    public static final Fmt INT=v->String.valueOf(Math.round(v)),SEGNO=v->(v>0.5f?"+":"")+Math.round(v),PERC=v->Math.round(v)+"%",SEC=v->String.format(Locale.ITALY,"%.1f s",v);
    /** Cursore con nome e valore. Doppio tocco sul nome: torna al valore di partenza. */
    public static View cursore(Context c,String nome,float min,float max,float val,float def,Fmt f,Val r){
        LinearLayout l=col(c); LinearLayout h=riga(c); TextView n=testo(c,nome,14,TESTO),v=testo(c,f.f(val),14,TENUE); h.addView(n,lp(0,WC,1)); h.addView(v); h.setPadding(dp(c,4),dp(c,6),dp(c,4),0); l.addView(h,lp(MP,WC,0));
        SeekBar s=new SeekBar(c){ @Override protected void onDraw(Canvas k){ if(min<0&&max>0){ float x=getPaddingLeft()+(getWidth()-getPaddingLeft()-getPaddingRight())*(def-min)/(max-min); Paint p=new Paint(); p.setColor(0xFF6B737B); k.drawRect(x-dp(c,1),getHeight()/2f-dp(c,6),x+dp(c,1),getHeight()/2f+dp(c,6),p); } super.onDraw(k); } };
        int st=1000; s.setMax(st); s.setProgress(Math.round((val-min)/(max-min)*st)); s.setContentDescription(nome); s.setMinimumHeight(dp(c,36)); s.setProgressTintList(ColorStateList.valueOf(ACC)); s.setThumbTintList(ColorStateList.valueOf(ACC));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){ public void onProgressChanged(SeekBar b,int p,boolean u){ float x=min+(max-min)*p/st; if(Math.abs(x-def)<(max-min)*.008f) x=def; v.setText(f.f(x)); if(u) r.a(x,false); } public void onStartTrackingTouch(SeekBar b){ b.getParent().requestDisallowInterceptTouchEvent(true); } public void onStopTrackingTouch(SeekBar b){ float x=min+(max-min)*b.getProgress()/st; if(Math.abs(x-def)<(max-min)*.008f) x=def; r.a(x,true); } });
        GestureDetector g=new GestureDetector(c,new GestureDetector.SimpleOnGestureListener(){ public boolean onDown(MotionEvent e){ return true; } public boolean onDoubleTap(MotionEvent e){ s.setProgress(Math.round((def-min)/(max-min)*st)); v.setText(f.f(def)); r.a(def,true); return true; } }); h.setOnTouchListener((x,e)->g.onTouchEvent(e));
        l.addView(s,lp(MP,WC,0)); return l;
    }
    public interface Scelta { void a(int i); }
    /** Fila di opzioni, una sola attiva. */
    public static View opzioni(Context c,String[] nomi,int sel,Scelta r){ HorizontalScrollView h=new HorizontalScrollView(c); h.setHorizontalScrollBarEnabled(false); LinearLayout l=riga(c); l.setPadding(0,dp(c,6),0,dp(c,6)); TextView[] t=new TextView[nomi.length];
        for(int i=0;i<nomi.length;i++){ final int k=i; t[i]=testo(c,nomi[i],14,TESTO); t[i].setGravity(Gravity.CENTER); t[i].setMinHeight(dp(c,40)); t[i].setPadding(dp(c,14),0,dp(c,14),0); t[i].setOnClickListener(v->{ for(int j=0;j<t.length;j++) colora(c,t[j],j==k); r.a(k); }); colora(c,t[i],i==sel); l.addView(t[i],m(c,lp(WC,WC,0),0,0,8,0)); }
        h.addView(l); if(sel>2) h.post(()->h.scrollTo(Math.max(0,t[sel].getLeft()-dp(c,60)),0)); return h; }
    /** Come opzioni, con un'icona davanti a ogni nome. */
    public static View opzioniIc(Context c,String[] nomi,int[] ic,int sel,Scelta r){ HorizontalScrollView h=(HorizontalScrollView)opzioni(c,nomi,sel,r); LinearLayout l=(LinearLayout)h.getChildAt(0); for(int i=0;i<ic.length&&i<l.getChildCount();i++){ TextView t=(TextView)l.getChildAt(i); Drawable d=c.getDrawable(ic[i]).mutate(); int s=dp(c,24); d.setBounds(0,0,s,s); t.setCompoundDrawablesRelative(d,null,null,null); t.setCompoundDrawablePadding(dp(c,7)); t.setPadding(dp(c,10),0,dp(c,13),0); colora(c,t,i==sel); } return h; }
    private static void colora(Context c,TextView t,boolean on){ t.setBackground(on?tocco(c,ACC,20):bordato(c,LINEA,20)); t.setTextColor(on?INCHIOSTRO:TESTO); Drawable d=t.getCompoundDrawablesRelative()[0]; if(d!=null) d.setTint(on?INCHIOSTRO:TESTO); }
    /** Tastierino per scrivere il valore di un cursore: solo numeri, con virgola e meno dove servono. Il primo tasto sostituisce il valore che c'era. */
    public static AlertDialog numero(Activity a,String nome,String limiti,String val,boolean virgola,boolean meno,java.util.function.Consumer<Float> r){ LinearLayout l=col(a); int m=dp(a,16); l.setPadding(m,dp(a,4),m,0); l.addView(nota(a,limiti)); TextView t=testo(a,val,30,TESTO); t.setGravity(Gravity.CENTER); t.setBackground(sf(a,PIANO2,8)); t.setPadding(0,dp(a,8),0,dp(a,8)); t.setContentDescription("Valore"); l.addView(t,m(a,lp(MP,WC,0),0,2,0,8)); boolean[] nuovo={true}; String[] k={"1","2","3","4","5","6","7","8","9",virgola?",":meno?"−":"","0","⌫"}; AlertDialog[] d={null};
        java.util.function.Consumer<String> premi=x->{ String s=t.getText().toString(); if(x.equals("⌫")){ s=nuovo[0]||s.length()<2?"0":s.substring(0,s.length()-1); if(s.equals("-")) s="0"; } else if(x.equals("−")) s=s.startsWith("-")?s.substring(1):"-"+s; else if(x.equals(",")){ if(nuovo[0]) s="0,"; else if(!s.contains(",")) s+=","; } else { if(nuovo[0]) s=s.startsWith("-")&&s.length()==1?"-"+x:x; else if(s.length()<8) s=s.equals("0")?x:s.equals("-0")?"-"+x:s+x; } nuovo[0]=false; t.setText(s); };
        for(int i=0;i<4;i++){ LinearLayout q=riga(a); for(int j=0;j<3;j++){ final String x=k[3*i+j]; TextView b=testo(a,x,22,TESTO); b.setGravity(Gravity.CENTER); if(!x.isEmpty()){ b.setBackground(tocco(a,PIANO,8)); b.setContentDescription(x.equals("⌫")?"Cancella":x.equals("−")?"Meno":x.equals(",")?"Virgola":x); b.setOnClickListener(v->premi.accept(x)); } q.addView(b,m(a,lp(0,dp(a,50),1),3,3,3,3)); } l.addView(q); }
        if(virgola&&meno){ TextView b=testo(a,"+ / −",18,TESTO); b.setGravity(Gravity.CENTER); b.setBackground(tocco(a,PIANO,8)); b.setContentDescription("Meno"); b.setOnClickListener(v->premi.accept("−")); l.addView(b,m(a,lp(MP,dp(a,46),0),3,3,3,3)); }
        ScrollView z=new ScrollView(a); z.addView(l); d[0]=new AlertDialog.Builder(a).setTitle(nome).setView(z).setPositiveButton("OK",(x,y)->{ try{ r.accept(Float.parseFloat(t.getText().toString().replace(',','.'))); }catch(NumberFormatException e){ toast(a,"Scrivi un numero"); } }).setNegativeButton("Annulla",null).show(); return d[0]; }
    public static View interruttore(Context c,String nome,boolean on,java.util.function.Consumer<Boolean> r){ Switch s=new Switch(c); s.setText(nome); s.setTextSize(14); s.setTextColor(TESTO); s.setChecked(on); s.setMinHeight(dp(c,46)); s.setPadding(dp(c,4),0,dp(c,4),0); s.setOnCheckedChangeListener((b,x)->r.accept(x)); return s; }
    public static TextView nota(Context c,String s){ TextView t=testo(c,s,13,TENUE); t.setPadding(dp(c,4),dp(c,6),dp(c,4),dp(c,6)); t.setLineSpacing(0,1.15f); return t; }
    public static TextView sezione(Context c,String s){ TextView t=testo(c,s,15,TESTO); t.setTypeface(Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)); t.setPadding(dp(c,4),dp(c,14),dp(c,4),dp(c,2)); return t; }
    public static void avviso(Activity a,String t,String m){ if(a.isFinishing()||a.isDestroyed()) return; new AlertDialog.Builder(a).setTitle(t).setMessage(m).setPositiveButton("OK",null).show(); }
    public static void toast(Context c,String s){ Toast.makeText(c,s,Toast.LENGTH_SHORT).show(); }
    public static String tempo(long us){ long d=Math.max(0,us)/100_000; return String.format(Locale.ITALY,"%d:%02d,%d",d/600,d/10%60,d%10); }
    public static void chiedi(Activity a,String tit,String val,boolean piuRighe,java.util.function.Consumer<String> r){ EditText e=new EditText(a); e.setText(val); e.setTextColor(TESTO); e.setSelectAllOnFocus(true); if(piuRighe){ e.setMinLines(2); e.setMaxLines(5); } else e.setSingleLine(); FrameLayout f=new FrameLayout(a); f.setPadding(dp(a,20),dp(a,8),dp(a,20),0); f.addView(e); AlertDialog d=new AlertDialog.Builder(a).setTitle(tit).setView(f).setPositiveButton("OK",(x,y)->r.accept(e.getText().toString())).setNegativeButton("Annulla",null).create(); d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE); d.show(); e.requestFocus(); }
    public static void ellissi(TextView t){ t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); }
    public static <T extends View> T m2(Context c,T v,int sopra){ LinearLayout.LayoutParams l=lp(MP,WC,0); v.setLayoutParams(m(c,l,0,sopra,0,0)); return v; }
}
