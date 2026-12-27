package it.pepperaw;

import java.nio.*;

/** Guarda il RAW appena scattato e dice i difetti che in sviluppo non si recuperano. Non tocca e non cancella niente. */
final class Difetti {
    private Difetti(){}
    /** Quota di verdi fuori scala, luminosità del decimo più chiaro, nitidezza in orizzontale e in verticale (-1 se non c'è niente da misurare). */
    static float[] misura(ShortBuffer d,int w,int h,int riga,int vx,int vy,float nero,float bianco,double s,double o){ int W=(w-vx)/2,H=(h-vy)/2,k=Math.max(1,Math.round(W/2016f)); W/=k; H/=k; final int B=48,P=4; float sc=1/(bianco-nero); int[] is=new int[1024]; long n=0,br=0; float[] t=new float[(B+P)*(B+P)]; float[][] v={new float[4096],new float[4096]}; int[] c=new int[2]; int px=Math.max(1,W/B/40),py=Math.max(1,H/B/40);
        for(int by=0;(by+1)*B+P<=H;by+=py) for(int bx=0;(bx+1)*B+P<=W;bx+=px){ double m=0; for(int y=0;y<B+P;y++) for(int x=0;x<B+P;x++){ float z=0; for(int j=0;j<k;j++) for(int i=0;i<k;i++){ int q=d.get((((by*B+y)*k+j)*2+vy)*riga+((bx*B+x)*k+i)*2+vx)&0xFFFF; float g=(q-nero)*sc; z+=g; if(y<B&&x<B){ n++; if(g>=.985f) br++; is[Math.max(0,Math.min(1023,(int)(Math.sqrt(Math.max(0,g))*1023)))]++; } } t[y*(B+P)+x]=z/k/k; if(y<B&&x<B) m+=z/k/k; }
            m/=B*B; double ru=2*(s*Math.max(m,0)+o)/(k*k); for(int a=0;a<2;a++){ int p=a==0?1:B+P; double e=0,f=0; for(int y=0;y<B;y++) for(int x=0;x<B;x++){ int i=y*(B+P)+x; float g=t[i+p]-t[i],l=t[i+P*p]-t[i]; e+=g*g; f+=l*l; } e=e/(B*B)-ru; f=f/(B*B)-ru; double so=.12*Math.max(m,1e-3); if(f>so*so&&f>1e-4&&f>6*ru&&c[a]<4096) v[a][c[a]++]=(float)(Math.max(e,0)/f); } }
        float[] r={n==0?0:br/(float)n,0,-1,-1}; long q=0; for(int i=1023;i>=0;i--){ q+=is[i]; if(q*10>=n){ r[1]=i/1023f*i/1023f; break; } } for(int a=0;a<2;a++) if(c[a]>9){ java.util.Arrays.sort(v[a],0,c[a]); r[2+a]=v[a][(int)(.95*(c[a]-1))]; } return r; }
    /** Il difetto più grave, o null. mossa: spostamento durante lo scatto in parti del lato lungo; oltre "limite" si vede. */
    static String giudizio(float[] m,double s,double o,float mossa,float limite){ double ru=Math.sqrt(s*m[1]+o); if(m[1]<.004f||ru>0&&m[1]/ru<3) return "Troppo buia"; float a=m[2],b=m[3]; boolean si=a>=0&&b>=0; float lo=Math.min(a,b),hi=Math.max(a,b); if(si&&lo<.115f&&hi>lo*1.8f||mossa>limite&&!(si&&lo>.3f)) return "Forse è mossa"; if(si&&hi<.11f) return "Forse è fuori fuoco"; return m[0]>.08f?"Luci bruciate":null; }
    /** Quanto si è spostata l'inquadratura mentre il sensore prendeva luce: campioni {tempo in ns, giri x, y, z in rad/s}. */
    static float spostata(java.util.List<double[]> l,double da,double a,double focale){ double x=0,y=0,mnx=0,mxx=0,mny=0,mxy=0,p=-1; for(double[] c:l){ if(c[0]<da) continue; double t=Math.min(c[0],a); if(p<0) p=da; double dt=(t-p)*1e-9; if(dt>0){ x+=c[1]*dt; y+=c[2]*dt; mnx=Math.min(mnx,x); mxx=Math.max(mxx,x); mny=Math.min(mny,y); mxy=Math.max(mxy,y); } p=t; if(c[0]>=a) break; } return (float)(Math.hypot(mxx-mnx,mxy-mny)*focale); }
}
