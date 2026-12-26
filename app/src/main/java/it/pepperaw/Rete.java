package it.pepperaw;

/** La foto che si piega sotto il dito: per ogni nodo dello schermo, da che punto dell'immagine già sviluppata prendere il colore. */
final class Rete {
    private Rete(){}
    /** s: da dove veniva ogni nodo quando l'immagine è stata sviluppata; n: da dove viene adesso; prima: il risultato precedente, da cui ripartire. Risultato in nodi. */
    static float[] cerca(int X,int Y,float[] s,float[] n,float[] prima){ float[] o=new float[X*Y*2]; double passo=Math.max(1e-6,(Math.abs(s[(X-1)*2]-s[0])+Math.abs(s[(X-1)*2+1]-s[1]))/(X-1)),tol=passo*passo*1e-4; double[] q=new double[6];
        for(int j=0;j<Y;j++) for(int i=0;i<X;i++){ int k=(j*X+i)*2; double U=n[k],V=n[k+1],bx=i,by=j,be=err(X,Y,s,i,j,U,V,q); if(be<tol){ o[k]=i; o[k+1]=j; continue; }
            for(int c=0;c<3;c++){ double x,y; if(c==0){ if(prima==null) continue; x=prima[k]; y=prima[k+1]; } else if(c==1){ if(i==0) continue; x=o[k-2]+1; y=o[k-1]; } else { if(j==0) continue; x=o[k-X*2]; y=o[k-X*2+1]+1; } x=lim(x,X-1); y=lim(y,Y-1); double e=err(X,Y,s,x,y,U,V,q); if(e<be){ be=e; bx=x; by=y; } }
            double x=bx,y=by; for(int t=0;t<14&&be>tol;t++){ err(X,Y,s,x,y,U,V,q); double D=q[2]*q[5]-q[4]*q[3]; if(Math.abs(D)<passo*passo*1e-3) D=D<0?-passo*passo*1e-3:passo*passo*1e-3; double dx=(q[0]*q[5]-q[1]*q[4])/D,dy=(q[1]*q[2]-q[0]*q[3])/D,l=Math.hypot(dx,dy); if(l>2){ dx*=2/l; dy*=2/l; } double f=1; boolean ok=false; for(int g=0;g<4;g++,f*=.5){ double a=lim(x+dx*f,X-1),b=lim(y+dy*f,Y-1),e=err(X,Y,s,a,b,U,V,q); if(e<be){ be=e; x=bx=a; y=by=b; ok=true; break; } } if(!ok) break; }
            o[k]=(float)bx; o[k+1]=(float)by; } return o; }
    private static double lim(double v,int m){ return v<0?0:v>m?m:v; }
    /** Distanza al quadrato fra s(x,y) e il punto voluto; in q lo scarto e la pendenza locale. */
    private static double err(int X,int Y,float[] s,double x,double y,double U,double V,double[] q){ int a=Math.min(X-2,(int)x),c=Math.min(Y-2,(int)y),k=(c*X+a)*2,w=k+X*2; double fx=x-a,fy=y-c; q[0]=U-((s[k]*(1-fx)+s[k+2]*fx)*(1-fy)+(s[w]*(1-fx)+s[w+2]*fx)*fy); q[1]=V-((s[k+1]*(1-fx)+s[k+3]*fx)*(1-fy)+(s[w+1]*(1-fx)+s[w+3]*fx)*fy); q[2]=(s[k+2]-s[k])*(1-fy)+(s[w+2]-s[w])*fy; q[3]=(s[k+3]-s[k+1])*(1-fy)+(s[w+3]-s[w+1])*fy; q[4]=(s[w]-s[k])*(1-fx)+(s[w+2]-s[k+2])*fx; q[5]=(s[w+1]-s[k+1])*(1-fx)+(s[w+3]-s[k+3])*fx; return q[0]*q[0]+q[1]*q[1]; }
}
