package it.pepperaw;

/** Dalla luce e dai colori dell'inquadratura propone uno stile. È solo un consiglio: decide sempre chi fotografa. */
final class Suggeritore {
    private Suggeritore(){}
    /** che: che cosa si vede, da Scena, o vuoto. q: colori dell'inquadratura, dritta. ev: luce della scena (15 pieno sole, 5 una stanza di sera). caldo: guadagno del blu diviso quello del rosso. */
    static String di(int[] q,int w,int h,boolean viso,double ev,double caldo,int ora,String che){ int n=q.length; double lum=0,verde=0,cielo=0,foglie=0,vivi=0,buio=0,oro=0,altoN=0; for(int i=0;i<n;i++){ int c=q[i],r=c>>16&255,g=c>>8&255,b=c&255,mx=Math.max(r,Math.max(g,b)),mn=Math.min(r,Math.min(g,b)); float s=mx==0?0:(mx-mn)/(float)mx,t=mx==mn?0:mx==r?60f*(g-b)/(mx-mn):mx==g?120+60f*(b-r)/(mx-mn):240+60f*(r-g)/(mx-mn); if(t<0) t+=360; boolean su=i/w<h*.45; if(su) altoN++; lum+=(r*3+g*6+b)/10.; if(mx<45) buio++; if(s>.18f&&mx>40&&t>62&&t<170) verde++; if(su&&(s>.12f&&mx>95&&t>185&&t<250||s<.12f&&mx>205)) cielo++; if(s>.38f&&mx>50&&mx<235&&t>=12&&t<=48) foglie++; if(s>.55f&&mx>120) vivi++; if(su&&s>.28f&&mx>150&&t>=10&&t<52) oro++; }
        lum/=n; verde/=n; cielo/=Math.max(1,altoN); foglie/=n; vivi/=n; buio/=n; oro/=Math.max(1,altoN); boolean sera=ora>=16&&ora<=21||ora>=5&&ora<=8;
        if(buio>.5&&vivi>.03&&ev<8) return viso?"Concerto":"Notte neon"; if(viso) return "Ritratto morbido"; if(che.equals("palco")) return "Concerto"; if(che.equals("cibo")) return ev<8&&caldo>1.9?"Interni caldi":"Colori pieni"; if(che.equals("animale")) return "Ritratto morbido"; if(ev>=6&&sera&&oro>.3) return "Tramonto"; if(ev<8&&(caldo>1.9||foglie>.35&&lum>50)) return "Interni caldi"; if(ev>=8&&foglie>.22&&foglie>verde*.8) return "Autunno"; if(ev>=8&&(verde>.22||verde>.08&&cielo>.25||cielo>.5)) return "Paesaggio";
        /* qui i colori non dicono niente di preciso: conta che cosa si vede */ if(che.equals("natura")) return "Paesaggio"; if(che.equals("fiori")) return "Colori pieni"; if(che.equals("strada")) return "Cinema"; if(che.equals("edificio")) return "Pellicola calda"; if(che.equals("casa")) return "Aria chiara"; if(che.equals("oggetto")) return "Istantanea"; if(lum<12) return null; return ev<8?"Aria chiara":"Pellicola calda"; }
    /** Impronta della scena, per capire quando è cambiata. */
    static int[] impronta(int[] q,int w,int h){ int[] s=new int[48],n=new int[16]; for(int i=0;i<q.length;i++){ int k=i/w*4/h*4+i%w*4/w; n[k]++; s[k*3]+=q[i]>>16&255; s[k*3+1]+=q[i]>>8&255; s[k*3+2]+=q[i]&255; } for(int i=0;i<48;i++) s[i]/=Math.max(1,n[i/3]); return s; }
    /** Quanto sono lontane due impronte, in media, da 0 a 255. */
    static int scarto(int[] a,int[] b){ int d=0; for(int i=0;i<48;i++) d+=Math.abs(a[i]-b[i]); return d/48; }
    static boolean diversa(int[] a,int[] b){ if(a==null||b==null) return true; int d=0; for(int i=0;i<48;i++) d+=Math.abs(a[i]-b[i]); return d>48*30; }
}
