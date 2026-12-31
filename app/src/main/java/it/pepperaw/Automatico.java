package it.pepperaw;

import android.graphics.Bitmap;
import java.util.Arrays;
import static it.pepperaw.Regola.*;

/** La regolazione automatica della luce. L'esposizione viene dal motore, che se c'è un viso guarda la sua pelle; bianchi, neri e contrasto si misurano sulla foto già sviluppata, in piccolo. */
final class Automatico {
    private Automatico(){}
    /** Le voci che cambia, tutte e solo queste. */
    static final int[] VOCI={ESP,ALTE,OMBRE,BIANCO,NERO,CON};
    /** Fuori dal filo dell'interfaccia. Torna i valori nell'ordine di VOCI. */
    static float[] calcola(long h,Regola r){ Regola c=r.copia(); for(int i:VOCI) c.p[i]=0; float[] o=Motore.contagocce(h,c.motore(),0,0,3); c.p[ESP]=o[0]; c.p[ALTE]=o[1]; c.p[OMBRE]=o[2];
        // i punti più chiari arrivano vicino al bianco senza toccarlo, i più scuri vicino al nero senza chiudersi
        c.p[BIANCO]=cerca(h,c,BIANCO,-30,20,.995f,246,true); c.p[NERO]=cerca(h,c,NERO,-20,10,.005f,7,false);
        int[] d=misura(h,c,false); if(d!=null){ int campo=quanto(d,.9f)-quanto(d,.1f); c.p[CON]=Math.max(0,Math.min(15,Math.round((120-campo)*.3f))); if(c.p[CON]>0) c.p[NERO]=cerca(h,c,NERO,-20,10,.005f,7,false); }
        float[] v=new float[VOCI.length]; for(int i=0;i<v.length;i++) v[i]=c.p[VOCI[i]]; return v; }
    /** Il valore del cursore che porta quel punto della foto alla luce voluta; se basta 0 resta 0. */
    private static float cerca(long h,Regola c,int k,float a,float b,float punto,int meta,boolean chiaro){ c.p[k]=0; int[] d=misura(h,c,chiaro); if(d==null) return 0; int q=quanto(d,punto); if(Math.abs(q-meta)<=3) return 0; if(q<meta) a=0; else b=0; for(int i=0;i<5;i++){ float m=(a+b)/2; c.p[k]=m; d=misura(h,c,chiaro); if(d==null) return 0; if(quanto(d,punto)<meta) a=m; else b=m; } return Math.round((a+b)/2); }
    private static int quanto(int[] d,float p){ long n=0,s=0; for(int x:d) n+=x; for(int i=0;i<256;i++){ s+=d[i]; if(s>=n*p) return i; } return 255; }
    /** Quanti punti ci sono per ogni luce: del canale più chiaro, oppure della luminosità. */
    private static int[] misura(long h,Regola c,boolean massimo){ float[] m=c.motore(); int[] g=Motore.misure(h,m); double s=Math.min(1,360.0/Math.max(g[0],g[1])); int w=Math.max(1,(int)(g[0]*s)),q=Math.max(1,(int)(g[1]*s)); Bitmap b=Bitmap.createBitmap(w,q,Bitmap.Config.ARGB_8888); if(!Motore.rendi(h,m,c.motoreLivelli(),s,0,0,w,q,b,0,-1)) return null; int[] x=new int[w*q],d=new int[256]; b.getPixels(x,0,w,0,0,w,q); b.recycle(); for(int i:x){ int R=i>>16&255,G=i>>8&255,B=i&255; d[massimo?Math.max(R,Math.max(G,B)):(R*3+G*6+B)/10]++; } return d; }
}
