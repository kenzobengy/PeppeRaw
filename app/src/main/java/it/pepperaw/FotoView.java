package it.pepperaw;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.util.*;
import java.util.concurrent.*;

/** La foto sullo schermo: zoom, spostamento, disegno in secondo piano e maniglie degli strumenti. */
public class FotoView extends View {
    public static final int GUARDA=0,RITAGLIO=1,LIVELLO=2,PENNELLO=3,CEROTTO=4,CONTAGOCCE=5;
    public interface Fonte { float[] p(); float[] l(); int vista(); void punto(float u,float v); void cambiato(boolean fine); void istogramma(int[] d); void tratto(float[] xy,boolean fine); }
    private final ExecutorService ex; private final Fonte f; private final Handler ui=new Handler(Looper.getMainLooper()); private long h; private volatile boolean sporco,bozza,inCorso; private volatile long chiuso;
    private int OW=1,OH=1; private float z=1,cx,cy; private boolean adatta=true; private Bitmap nitida,intera; private final RectF rn=new RectF(),dst=new RectF(); private final Paint pb=new Paint(Paint.FILTER_BITMAP_FLAG),p=new Paint(Paint.ANTI_ALIAS_FLAG); public Bitmap segnaposto; public int modo=GUARDA; public boolean avvisi; public String attesa;
    public final RectF taglio=new RectF(0,0,1,1); public float rapporto; public Regola.Livello liv; public float raggio=.02f; private int presa=-1; private float lx,ly; private final ArrayList<Float> tr=new ArrayList<>(); private float dx0,dy0; private boolean due; private Bitmap ultimaIntera;
    private final ScaleGestureDetector sc; private final GestureDetector gd; private final float d;
    public FotoView(Context c,ExecutorService ex,Fonte f){ super(c); this.ex=ex; this.f=f; d=c.getResources().getDisplayMetrics().density; setContentDescription("Foto aperta");
        sc=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){ @Override public boolean onScale(ScaleGestureDetector s){ zooma(s.getScaleFactor(),s.getFocusX(),s.getFocusY()); return true; } @Override public void onScaleEnd(ScaleGestureDetector s){ richiedi(false); } });
        gd=new GestureDetector(c,new GestureDetector.SimpleOnGestureListener(){ @Override public boolean onDown(MotionEvent e){ return true; }
            @Override public boolean onDoubleTap(MotionEvent e){ if(modo!=GUARDA) return false; if(adatta){ float k=Math.max(1,zAdatta()*1.01f); zooma(k/z,e.getX(),e.getY()); } else { adatta=true; centra(); } richiedi(false); return true; }
            @Override public boolean onSingleTapUp(MotionEvent e){ if(modo==CEROTTO||modo==CONTAGOCCE){ float u=U(e.getX()),v=V(e.getY()); if(u>=0&&v>=0&&u<=1&&v<=1) f.punto(u,v); return true; } return false; } }); }
    public void foto(long h){ this.h=h; nitida=null; intera=null; adatta=true; if(h!=0){ segnaposto=null; misura(); centra(); richiedi(false); } invalidate(); }
    public boolean pronta(){ return h!=0; } public int larg(){ return OW; } public int alt(){ return OH; } public float zoom(){ return z; }
    /** Centro dello schermo sulla foto, 0..1 */
    public float[] centro(){ return new float[]{cx/OW,cy/OH}; }
    public void ricalcola(){ int a=OW,b=OH; misura(); if(a!=OW||b!=OH){ adatta=true; centra(); } richiedi(false); }
    private void misura(){ if(h==0) return; int[] m=Motore.misure(h,f.p()); OW=Math.max(1,m[0]); OH=Math.max(1,m[1]); }
    private float zAdatta(){ float m=modo==RITAGLIO?20*d:4*d; return Math.max(.001f,Math.min((getWidth()-2*m)/OW,(getHeight()-2*m)/OH)); }
    private void centra(){ if(adatta){ z=zAdatta(); cx=OW/2f; cy=OH/2f; } }
    public void adatta(){ adatta=true; centra(); richiedi(false); }
    private void zooma(float k,float fx,float fy){ float a=zAdatta(),nz=Math.max(a,Math.min(Math.max(4,a*2),z*k)); float px=(fx-getWidth()/2f)/z+cx,py=(fy-getHeight()/2f)/z+cy; z=nz; cx=px-(fx-getWidth()/2f)/z; cy=py-(fy-getHeight()/2f)/z; adatta=z<=a*1.005f; limita(); invalidate(); }
    private void limita(){ if(adatta){ centra(); return; } float w=getWidth()/z/2,hh=getHeight()/z/2; cx=OW<2*w?OW/2f:Math.max(w*.6f,Math.min(OW-w*.6f,cx)); cy=OH<2*hh?OH/2f:Math.max(hh*.6f,Math.min(OH-hh*.6f,cy)); }
    @Override protected void onSizeChanged(int w,int hh,int a,int b){ limita(); richiedi(false); }
    float U(float x){ return ((x-getWidth()/2f)/z+cx)/OW; } float V(float y){ return ((y-getHeight()/2f)/z+cy)/OH; } float X(float u){ return (u*OW-cx)*z+getWidth()/2f; } float Y(float v){ return (v*OH-cy)*z+getHeight()/2f; }

    /** Chiede un nuovo sviluppo di ciò che si vede. In bozza va a metà definizione, per seguire il dito. */
    public void richiedi(boolean boz){ if(h==0||getWidth()==0) return; bozza=boz; sporco=true; if(!inCorso){ inCorso=true; ex.execute(this::giro); } }
    public boolean ferma(){ return !inCorso&&!sporco; }
    private void giro(){ while(sporco){ sporco=false; final long hh=h; if(hh==0) break; final boolean b=bozza; float zz=z,x=cx,y=cy; int vw=getWidth(),vh=getHeight(),ow=OW,oh=OH; float[] P=f.p(),L=f.l(); double s=Math.min(1,zz); if(b) s*=s<.7?.55:.7; if(s*Math.max(ow,oh)<64) break;
            int W=(int)Math.max(1,Math.floor(ow*s)),H=(int)Math.max(1,Math.floor(oh*s)); int x0=(int)Math.max(0,Math.floor((x-vw/2f/zz)*s)),y0=(int)Math.max(0,Math.floor((y-vh/2f/zz)*s)),x1=(int)Math.min(W,Math.ceil((x+vw/2f/zz)*s)+1),y1=(int)Math.min(H,Math.ceil((y+vh/2f/zz)*s)+1); if(x1<=x0||y1<=y0) break;
            Bitmap o; try{ o=Bitmap.createBitmap(x1-x0,y1-y0,Bitmap.Config.ARGB_8888); }catch(OutOfMemoryError e){ break; } if(!Motore.rendi(hh,P,L,s,x0,y0,x1-x0,y1-y0,o,0,f.vista())) break; boolean tutta=x0==0&&y0==0&&x1==W&&y1==H; int[] is=isto(o); if(avvisi&&!b) bruciati(o); RectF r=new RectF((float)(x0/s),(float)(y0/s),(float)(x1/s),(float)(y1/s));
            ui.post(()->{ if(h!=hh) return; nitida=o; rn.set(r); if(tutta){ intera=o; if(!b) ultimaIntera=o; } f.istogramma(is); invalidate(); }); }
        inCorso=false; if(sporco&&h!=0) ui.post(()->richiedi(bozza)); }
    /** Ultima foto intera disegnata, per la miniatura. */
    public Bitmap intera(){ return ultimaIntera; } public void scordaIntera(){ ultimaIntera=null; }
    static int[] isto(Bitmap b){ int[] d=new int[1024]; int w=b.getWidth(),h=b.getHeight(),st=Math.max(1,(int)Math.sqrt(w*(double)h/90000)); int[] r=new int[w]; for(int y=0;y<h;y+=st){ b.getPixels(r,0,w,0,y,w,1); for(int x=0;x<w;x+=st){ int c=r[x],R=c>>16&255,G=c>>8&255,B=c&255; d[R]++; d[256+G]++; d[512+B]++; d[768+(R*3+G*6+B)/10]++; } } return d; }
    private static void bruciati(Bitmap b){ int w=b.getWidth(),h=b.getHeight(); int[] r=new int[w]; for(int y=0;y<h;y++){ b.getPixels(r,0,w,0,y,w,1); boolean k=false; for(int x=0;x<w;x++){ int c=r[x],R=c>>16&255,G=c>>8&255,B=c&255; if(R>=253&&G>=253&&B>=253){ r[x]=0xFFFF3B30; k=true; } else if(R<=2&&G<=2&&B<=2){ r[x]=0xFF2F6BFF; k=true; } } if(k) b.setPixels(r,0,w,0,y,w,1); } }

    // ----- dalla foto finita alla foto originale e ritorno (per maschere e cerotti) -----
    private float[] aff(){ float[] P=f.p(),a=Motore.contagocce(h,P,0,0,2),b=Motore.contagocce(h,P,1,0,2),c=Motore.contagocce(h,P,0,1,2); return new float[]{a[0],a[1],b[0]-a[0],b[1]-a[1],c[0]-a[0],c[1]-a[1]}; }
    float[] sorg(float x,float y){ float[] m=aff(); float u=U(x),v=V(y); return new float[]{m[0]+m[2]*u+m[4]*v,m[1]+m[3]*u+m[5]*v}; }
    private PointF scher(float[] m,float su,float sv){ float D=m[2]*m[5]-m[3]*m[4],a=su-m[0],b=sv-m[1]; float u=(a*m[5]-b*m[4])/D,v=(m[2]*b-m[3]*a)/D; return new PointF(X(u),Y(v)); }

    @Override protected void onDraw(Canvas c){ if(h==0){ if(segnaposto!=null){ float k=Math.min(getWidth()/(float)segnaposto.getWidth(),getHeight()/(float)segnaposto.getHeight()),w=segnaposto.getWidth()*k,hh=segnaposto.getHeight()*k; dst.set((getWidth()-w)/2,(getHeight()-hh)/2,(getWidth()+w)/2,(getHeight()+hh)/2); pb.setAlpha(130); c.drawBitmap(segnaposto,null,dst,pb); pb.setAlpha(255); } scritta(c); return; }
        if(intera!=null&&intera!=nitida){ dst.set(X(0),Y(0),X(1),Y(1)); c.drawBitmap(intera,null,dst,pb); } if(nitida!=null){ dst.set((rn.left-cx)*z+getWidth()/2f,(rn.top-cy)*z+getHeight()/2f,(rn.right-cx)*z+getWidth()/2f,(rn.bottom-cy)*z+getHeight()/2f); pb.setFilterBitmap(z<2.5f||z*nitida.getWidth()<getWidth()); c.drawBitmap(nitida,null,dst,pb); }
        if(modo==RITAGLIO) disTaglio(c); else if(modo==LIVELLO&&liv!=null) disLivello(c); else if(modo==PENNELLO||modo==CEROTTO){ if(presa==9){ p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f*d); p.setColor(-1); c.drawCircle(lx,ly,rag(),p); } } scritta(c); }
    private float rag(){ float[] q=Motore.dati(h); return raggio*Math.max(q[0],q[1])*z*Math.max(1,1); }
    private void scritta(Canvas c){ if(attesa==null) return; p.setTextSize(15*d); p.setTextAlign(Paint.Align.CENTER); float w=p.measureText(attesa)/2+16*d,x=getWidth()/2f,y=getHeight()/2f; p.setStyle(Paint.Style.FILL); p.setColor(0xD0121518); c.drawRoundRect(x-w,y-22*d,x+w,y+16*d,12*d,12*d,p); p.setColor(Ui.TESTO); c.drawText(attesa,x,y+2*d,p); }
    private void disTaglio(Canvas c){ float a=X(taglio.left),b=Y(taglio.top),e=X(taglio.right),g=Y(taglio.bottom); p.setStyle(Paint.Style.FILL); p.setColor(0xA0101215); c.drawRect(0,0,getWidth(),b,p); c.drawRect(0,g,getWidth(),getHeight(),p); c.drawRect(0,b,a,g,p); c.drawRect(e,b,getWidth(),g,p); p.setStyle(Paint.Style.STROKE); p.setColor(0x80FFFFFF); p.setStrokeWidth(d*.8f); for(int i=1;i<3;i++){ c.drawLine(a+(e-a)*i/3,b,a+(e-a)*i/3,g,p); c.drawLine(a,b+(g-b)*i/3,e,b+(g-b)*i/3,p); } p.setColor(-1); p.setStrokeWidth(1.6f*d); c.drawRect(a,b,e,g,p); p.setStrokeWidth(4*d); float l=18*d; float[][] k={{a,b,1,1},{e,b,-1,1},{a,g,1,-1},{e,g,-1,-1}}; for(float[] q:k){ c.drawLine(q[0],q[1],q[0]+q[2]*l,q[1],p); c.drawLine(q[0],q[1],q[0],q[1]+q[3]*l,p); } }
    private void disLivello(Canvas c){ int t=(int)liv.v[0]; if(t!=1&&t!=2) return; float[] m=aff(); PointF a=scher(m,liv.v[3],liv.v[4]),b=scher(m,liv.v[5],liv.v[6]); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f*d); p.setColor(-1);
        if(t==1){ c.drawLine(a.x,a.y,b.x,b.y,p); float vx=b.x-a.x,vy=b.y-a.y,n=Math.max(1,(float)Math.hypot(vx,vy)),k=3000/n; p.setColor(0x90FFFFFF); c.drawLine(a.x-vy*k,a.y+vx*k,a.x+vy*k,a.y-vx*k,p); c.drawLine(b.x-vy*k,b.y+vx*k,b.x+vy*k,b.y-vx*k,p); }
        else { Path q=new Path(); for(int i=0;i<=48;i++){ double an=i*Math.PI/24; PointF o=scher(m,liv.v[3]+(float)Math.cos(an)*(liv.v[5]-liv.v[3]),liv.v[4]+(float)Math.sin(an)*(liv.v[6]-liv.v[4])); if(i==0) q.moveTo(o.x,o.y); else q.lineTo(o.x,o.y); } c.drawPath(q,p); }
        p.setStyle(Paint.Style.FILL); p.setColor(Ui.ACC); c.drawCircle(a.x,a.y,9*d,p); p.setColor(-1); c.drawCircle(b.x,b.y,9*d,p); }

    @Override public boolean onTouchEvent(MotionEvent e){ if(h==0) return true; sc.onTouchEvent(e); if(e.getPointerCount()==1) gd.onTouchEvent(e); int a=e.getActionMasked(); float x=e.getX(),y=e.getY();
        if(a==MotionEvent.ACTION_POINTER_DOWN){ due=true; if(presa==9&&modo==PENNELLO){ tr.clear(); f.tratto(null,true); } presa=-1; media(e); return true; }
        if(due){ if(a==MotionEvent.ACTION_MOVE&&e.getPointerCount()>1){ float ox=dx0,oy=dy0; media(e); cx-=(dx0-ox)/z; cy-=(dy0-oy)/z; if(adatta) centra(); limita(); invalidate(); richiedi(true); } if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){ due=false; richiedi(false); } return true; }
        switch(a){
            case MotionEvent.ACTION_DOWN: lx=x; ly=y; presa=prendi(x,y); if(modo==PENNELLO){ presa=9; tr.clear(); agg(x,y); } else if(modo==CEROTTO) presa=9; invalidate(); return true;
            case MotionEvent.ACTION_MOVE: float dx=x-lx,dy=y-ly; if(modo==RITAGLIO&&presa>=0) muoviTaglio(dx,dy); else if(modo==LIVELLO&&presa>=0){ float[] s=sorg(x,y); if(presa==0){ float ax=s[0]-liv.v[3],ay=s[1]-liv.v[4]; liv.v[3]+=ax; liv.v[4]+=ay; liv.v[5]+=ax; liv.v[6]+=ay; } else { liv.v[5]=s[0]; liv.v[6]=s[1]; } f.cambiato(false); } else if(modo==PENNELLO&&presa==9){ if(Math.hypot(dx,dy)<3*d) return true; agg(x,y); } else if(!adatta&&modo!=RITAGLIO){ cx-=dx/z; cy-=dy/z; limita(); richiedi(true); } lx=x; ly=y; invalidate(); return true;
            case MotionEvent.ACTION_UP: performClick(); 
            case MotionEvent.ACTION_CANCEL: int k=presa; presa=-1; if(modo==PENNELLO&&k==9){ float[] v=new float[tr.size()]; for(int i=0;i<v.length;i++) v[i]=tr.get(i); f.tratto(v,true); } else if((modo==LIVELLO||modo==RITAGLIO)&&k>=0) f.cambiato(true); else if(!adatta) richiedi(false); invalidate(); return true; default: return true; } }
    @Override public boolean performClick(){ return super.performClick(); }
    private void media(MotionEvent e){ dx0=(e.getX(0)+e.getX(1))/2; dy0=(e.getY(0)+e.getY(1))/2; }
    private long ultT; private void agg(float x,float y){ float[] s=sorg(x,y); tr.add(s[0]); tr.add(s[1]); long t=SystemClock.uptimeMillis(); if(t-ultT>90){ ultT=t; float[] v=new float[tr.size()]; for(int i=0;i<v.length;i++) v[i]=tr.get(i); f.tratto(v,false); } }
    private int prendi(float x,float y){ float R=34*d; if(modo==RITAGLIO){ float a=X(taglio.left),b=Y(taglio.top),e=X(taglio.right),g=Y(taglio.bottom); boolean l=Math.abs(x-a)<R,r=Math.abs(x-e)<R,t=Math.abs(y-b)<R,q=Math.abs(y-g)<R; int k=(l?1:0)|(r&&!l?2:0)|(t?4:0)|(q&&!t?8:0); if(k!=0&&x>a-R&&x<e+R&&y>b-R&&y<g+R) return k; return x>a&&x<e&&y>b&&y<g?16:-1; }
        if(modo==LIVELLO&&liv!=null){ int t=(int)liv.v[0]; if(t!=1&&t!=2) return -1; float[] m=aff(); PointF a=scher(m,liv.v[3],liv.v[4]),b=scher(m,liv.v[5],liv.v[6]); if(Math.hypot(x-b.x,y-b.y)<R) return 1; if(Math.hypot(x-a.x,y-a.y)<R*1.3) return 0; } return -1; }
    private void muoviTaglio(float dx,float dy){ float u=dx/z/OW,v=dy/z/OH; RectF t=taglio; float mn=.05f; if(presa==16){ u=Math.max(-t.left,Math.min(1-t.right,u)); v=Math.max(-t.top,Math.min(1-t.bottom,v)); t.offset(u,v); return; }
        if((presa&1)!=0) t.left=Math.max(0,Math.min(t.right-mn,t.left+u)); if((presa&2)!=0) t.right=Math.min(1,Math.max(t.left+mn,t.right+u)); if((presa&4)!=0) t.top=Math.max(0,Math.min(t.bottom-mn,t.top+v)); if((presa&8)!=0) t.bottom=Math.min(1,Math.max(t.top+mn,t.bottom+v));
        if(rapporto>0){ float W=t.width()*OW,H=t.height()*OH; boolean oriz=(presa&3)!=0; if(oriz) H=W/rapporto; else W=H*rapporto; float w=W/OW,hh=H/OH; boolean dx1=(presa&1)!=0,su=(presa&4)!=0; float ax=dx1?t.right:t.left,ay=su?t.bottom:t.top; float k=Math.min(1,Math.min((dx1?ax:1-ax)/w,(su?ay:1-ay)/hh)); w*=k; hh*=k; t.set(dx1?ax-w:ax,su?ay-hh:ay,dx1?ax:ax+w,su?ay:ay+hh); } }
    /** Riquadro più grande possibile con il rapporto scelto, tenendo il centro. */
    public void applicaRapporto(){ if(rapporto<=0) return; RectF t=taglio; float mx=t.centerX(),my=t.centerY(),W=t.width()*OW,H=t.height()*OH; if(W/H>rapporto) W=H*rapporto; else H=W/rapporto; float w=W/OW,hh=H/OH; t.set(mx-w/2,my-hh/2,mx+w/2,my+hh/2); if(t.left<0) t.offset(-t.left,0); if(t.top<0) t.offset(0,-t.top); if(t.right>1) t.offset(1-t.right,0); if(t.bottom>1) t.offset(0,1-t.bottom); invalidate(); }
}
