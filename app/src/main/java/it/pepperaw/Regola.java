package it.pepperaw;

import java.util.*;
import org.json.*;

/** Tutte le regolazioni di una foto. L'originale non viene mai toccato: si salva solo questo. */
public class Regola {
    // stessi indici di motore.h
    public static final int ESP=0,CON=1,LUM=2,SAT=3,ALTE=4,OMBRE=5,BIANCO=6,NERO=7,CHI=8,CHI_MET=9,STR=10,KELVIN=11,TINTA=12,FOSCHIA=13,VIGN=14,NIT=15,NIT_RAG=16,NIT_SOG=17,RUM_L=18,RUM_DET=19,RUM_C=20,GRANA=21,GRANA_DIM=22,PROT_PELLE=23,PELLE=24,PELLE_TRAMA=25,BN=26,BN_R=27,HSL=33,RUOTE=57,INC_H=68,INC_UH=69,INC_US=70,INC_UL=71,INC_DH=72,INC_DS=73,INC_DL=74,INC_ON=75,LIV_LO=76,LIV_G=77,LIV_HI=78,LIV_OLO=79,LIV_OHI=80,DIST=81,CA_R=82,CA_B=83,CAD_LUCE=84,ROT90=85,FLIP=86,ANGOLO=87,CROP=88,SPAZIO=92,ALONI=93,INC_S=94,CURVE=100,NCUR=33,VIS=265,VN=36,NVISI=4,FLU_FORZA=409,SF=410,LUCI=434,LUN=12,NLUCI=4,LSOG=482,GUN=10,NSOG=3,LDIE=512,DUN=12,NDIE=2,COL4=536,CN=10,NCOL=4,C_ON=0,C_H=1,C_AMP=2,C_SFU=3,C_DT=4,C_DS=5,C_DL=6,PROF=576,S_ILL=577,S_ISIL=578,MOSTRA_COL=579,SIL=580,Z_X=581,Z_Y=582,Z_FORZA=583,Z_ALONE=584,Z_DISCO=585,Z_BORDO=586,Z_FUMO=587,Z_RIFL=588,Z_RIEMP=589,Z_BUIOS=590,Z_BUIOF=591,Z_TINTA=592,Z_SAT=593,Z_SOLE=594,Z_FONTE=595,Z_MACC=596,Z_VELO=597,Z_VERA=598,LISCIA=599,Z_FASCI=600,Z_FUMOD=601,GF=602,GFN=3,NPAR=620;
    public static final int R_BORSE=0,R_OMBRA=1,R_MACCHIE=2,R_UNIF=3,R_TRAMA=4,R_CONT=5,R_IR_S=6,R_IR_D=7,R_SC_S=8,R_SC_D=9,R_DENTI=10,R_FORZA=11,O_GR_S=12,O_GR_D=16,O_DIST=20,N_AL=21,N_LA=22,B_SORR=23,B_LA=24,B_AL=25,B_SUP=26,B_INF=27,V_FRONTE=28,V_MENTO=29,V_MAND=30,V_LA=31,V_AL=32;
    public static final int S_TIPO=0,S_DIST=1,S_GRAND=2,S_X=3,S_Y=4,S_SFOC=5,S_TINTA=6,S_TSAT=7,S_LUM=8,S_CON=9,S_CAL=10,S_SAT=11,S_GRANA=12,S_AVV=13,S_FUS=14,S_OMBRA=15,S_CHIAZZE=16,S_BORDO=17,S_MORB=18,S_SPEC=19,S_ALONE=20,S_NOPIA=22;
    public static final int L_TIPO=0,L_INV=1,L_OPAC=2,L_X0=3,L_Y0=4,L_X1=5,L_Y1=6,L_SFUMA=7,L_LMIN=8,L_LMAX=9,L_MASK=10,L_CALDO=11,L_VERDE=12,L_COMB=13,L_CON=14,L_AUTO=15,L_VISO=16,L_COPRE=17,L_TINTA=18,L_UNIF=19,L_P=20,L_N=20+NPAR;
    public static final int SFUMATURA=1,CERCHIO=2,PENNELLO=3,TONO=4,INTERO=5,AUTO=6,CEROTTO=7,TIMBRO=8,COLORE=9,OGGETTO=10;
    public static final String[] TIPI={"","Sfumatura","Cerchio","Pennello","Tono","Intera foto","Automatica","Cerotto","Timbro","Colore","Oggetto"};
    public static final String[] AUTOM={"Soggetto","Sfondo","Viso","Pelle","Corpo","Capelli","Vestiti","Iridi","Bianco degli occhi","Labbra","Sopracciglia","Cielo"};
    private static final float[] DEF=neutro();
    private static float[] neutro(){ float[] p=new float[NPAR]; p[NIT]=100; p[NIT_RAG]=.8f; p[NIT_SOG]=1; p[RUM_L]=50; p[RUM_DET]=50; p[RUM_C]=50; p[LIV_HI]=255; p[LIV_OHI]=255; p[CROP+2]=1; p[CROP+3]=1; p[GRANA_DIM]=20; for(int c=0;c<5;c++) for(int i=0;i<NCUR;i++) p[CURVE+c*NCUR+i]=i/(float)(NCUR-1);
        for(int i=0;i<NVISI;i++) p[VIS+i*VN+R_FORZA]=100; p[FLU_FORZA]=100; p[SF+S_DIST]=2.5f; p[SF+S_GRAND]=100; p[SF+S_SFOC]=100; p[SF+S_AVV]=35; p[SF+S_FUS]=10; p[SF+S_CHIAZZE]=100; p[SF+S_ALONE]=50;
        float[] a={0,.7f,.35f,.6f,.4f,2,35,20,50,60,60,60},g={0,.8f,.6f,1.2f,35,10,40,60,50,0},d={0,.15f,.3f,40,12,60,40,30,30,1,35,0}; for(int i=0;i<NLUCI;i++) System.arraycopy(a,0,p,LUCI+i*LUN,LUN); for(int i=0;i<NSOG;i++) System.arraycopy(g,0,p,LSOG+i*GUN,GUN); for(int i=0;i<NDIE;i++) System.arraycopy(d,0,p,LDIE+i*DUN,DUN); for(int i=0;i<NCOL;i++){ p[COL4+i*CN+C_AMP]=18; p[COL4+i*CN+C_SFU]=18; } System.arraycopy(new float[]{0,.5f,.38f,60,45,0,50,20,0,0,90,75,5500,0,0,20},0,p,SIL,16); p[Z_FUMOD]=100; for(int i=0;i<NSOG;i++) p[GF+i*GFN]=APERTO; return p; }
    /** Gradi del fascio di una luce davanti: da qui in su è aperto, senza snoot né nido d'ape. */
    public static final int APERTO=120;
    public static float def(int i){ return DEF[i]; }
    private static boolean curvaP(int i){ return i>=CURVE&&i<VIS; }
    private static boolean salva(int i){ return !curvaP(i)&&i!=SPAZIO&&i!=MOSTRA_COL; }

    public static class Tratto { public float raggio,morbido,forza=1; public int modo; public boolean gomma; public float[] xy=new float[0]; }
    /** Una correzione di cerotto o timbro: il tratto e da dove copia. */
    public static class Corr { public float raggio,morbido,dx,dy; public boolean trova=true; public float[] xy=new float[0]; }
    public static class Livello { public String nome; public float[] v=new float[L_P]; public float[] p=DEF.clone(); public ArrayList<ArrayList<float[]>> curve=new ArrayList<>(); public ArrayList<Tratto> tratti=new ArrayList<>(); public ArrayList<Corr> corr=new ArrayList<>(); public boolean acceso=true;
        Livello(){ for(int i=0;i<5;i++) curve.add(dritta()); }
        public Livello(int tipo){ this(); nome=TIPI[tipo]; v[L_TIPO]=tipo; v[L_OPAC]=100; v[L_LMAX]=255; v[L_SFUMA]=50; v[L_CON]=-1; v[L_VISO]=-1; if(tipo==SFUMATURA){ v[L_X0]=.5f; v[L_Y0]=.15f; v[L_X1]=.5f; v[L_Y1]=.55f; } else if(tipo==CERCHIO){ v[L_X0]=.5f; v[L_Y0]=.45f; v[L_X1]=.7f; v[L_Y1]=.65f; } else if(tipo==TONO) v[L_LMIN]=170; else if(tipo==OGGETTO){ v[L_TINTA]=0x3F86C9; v[L_COPRE]=100; v[L_UNIF]=50; } }
        public static Livello auto(int quale){ Livello l=new Livello(AUTO); l.v[L_AUTO]=quale; l.nome=AUTOM[quale]; return l; }
        public int tipo(){ return (int)v[L_TIPO]; }
        public boolean ritocco(){ return tipo()==CEROTTO||tipo()==TIMBRO; } }

    public float[] p=DEF.clone(); public int resa=1; public ArrayList<ArrayList<float[]>> curve=new ArrayList<>(); public ArrayList<Livello> livelli=new ArrayList<>(); public ArrayList<Tratto> fluidi=new ArrayList<>(),protetti=new ArrayList<>(),scontorno=new ArrayList<>(); public ArrayList<float[]> zone=new ArrayList<>(); public boolean blocca; public String sfondo="",stileNome=""; private final ArrayList<float[]> stileVoci=new ArrayList<>(); private final ArrayList<String> stileLiv=new ArrayList<>();
    public Regola(){ for(int i=0;i<5;i++) curve.add(dritta()); }
    static ArrayList<float[]> dritta(){ ArrayList<float[]> l=new ArrayList<>(); l.add(new float[]{0,0}); l.add(new float[]{1,1}); return l; }
    public static boolean dritta(List<float[]> l){ return l.size()==2&&l.get(0)[0]==0&&l.get(0)[1]==0&&l.get(1)[0]==1&&l.get(1)[1]==1; }

    /** Curva morbida senza rimbalzi (Fritsch-Carlson). */
    public static float[] tabella(List<float[]> l,int N){ int n=l.size(); float[] m=new float[n],d=new float[n]; for(int i=0;i<n-1;i++) d[i]=(l.get(i+1)[1]-l.get(i)[1])/Math.max(1e-4f,l.get(i+1)[0]-l.get(i)[0]); m[0]=d[0]; m[n-1]=d[n-2]; for(int i=1;i<n-1;i++) m[i]=d[i-1]*d[i]<=0?0:(d[i-1]+d[i])/2;
        for(int i=0;i<n-1;i++){ if(d[i]==0){ m[i]=m[i+1]=0; continue; } float a=m[i]/d[i],b=m[i+1]/d[i],s=a*a+b*b; if(s>9){ s=3/(float)Math.sqrt(s); m[i]=s*a*d[i]; m[i+1]=s*b*d[i]; } }
        float[] t=new float[N]; int k=0; for(int i=0;i<N;i++){ float x=i/(float)(N-1); while(k<n-2&&x>l.get(k+1)[0]) k++; float x0=l.get(k)[0],x1=l.get(k+1)[0],h=Math.max(1e-4f,x1-x0),u=(x-x0)/h; if(u<=0){ t[i]=l.get(k)[1]; continue; } if(u>=1){ t[i]=l.get(k+1)[1]; continue; } float u2=u*u,u3=u2*u; t[i]=Math.max(0,Math.min(1,(2*u3-3*u2+1)*l.get(k)[1]+(u3-2*u2+u)*h*m[k]+(-2*u3+3*u2)*l.get(k+1)[1]+(u3-u2)*h*m[k+1])); } return t; }

    public float[] motore(){ float[] q=p.clone(); for(int c=0;c<5;c++) System.arraycopy(tabella(curve.get(c),NCUR),0,q,CURVE+c*NCUR,NCUR); return q; }
    public float[] motoreLivelli(){ float[] o=new float[livelli.size()*L_N]; for(int i=0;i<livelli.size();i++){ Livello l=livelli.get(i); System.arraycopy(l.v,0,o,i*L_N,L_P); o[i*L_N+L_MASK]=i; if(!l.acceso) o[i*L_N+L_OPAC]=0; if(!l.ritocco()) System.arraycopy(unisci(l),0,o,i*L_N+L_P,NPAR); } return o; }
    private static final int[] SOMMA={ESP,CON,LUM,SAT,ALTE,OMBRE,BIANCO,NERO,CHI,STR,FOSCHIA,NIT,PELLE,PELLE_TRAMA,ALONI}; private static final float[] LIM={8,75,75,100,100,100,100,100,100,100,100,500,100,50,100};
    /** Regolazioni di fondo più quelle del livello: il livello si aggiunge, non sostituisce. */
    private float[] unisci(Livello l){ float[] q=p.clone(),d=l.p; for(int k=0;k<SOMMA.length;k++){ int i=SOMMA[k]; q[i]=Math.max(-LIM[k],Math.min(LIM[k],p[i]+d[i]-DEF[i])); } q[NIT]=Math.max(0,q[NIT]); q[PELLE]=Math.max(0,q[PELLE]); if(d[CHI]!=0) q[CHI_MET]=d[CHI_MET]; if(d[PROT_PELLE]>0) q[PROT_PELLE]=1; for(int i=HSL;i<HSL+24;i++) q[i]=Math.max(-100,Math.min(100,p[i]+d[i]));
        for(int k:new int[]{0,2,5,8}){ int i=RUOTE+k; double a=Math.toRadians(p[i]),b=Math.toRadians(d[i]),x=Math.cos(a)*p[i+1]+Math.cos(b)*d[i+1],y=Math.sin(a)*p[i+1]+Math.sin(b)*d[i+1]; q[i]=(float)((Math.toDegrees(Math.atan2(y,x))+360)%360); q[i+1]=(float)Math.min(100,Math.hypot(x,y)); if(k>0) q[i+2]=p[i+2]+d[i+2]; }
        for(int k=0;k<NCOL;k++) if(d[COL4+k*CN]>0) System.arraycopy(d,COL4+k*CN,q,COL4+k*CN,CN);
        if(d[BN]>0){ q[BN]=1; System.arraycopy(d,BN_R,q,BN_R,6); } if(d[INC_ON]>0){ System.arraycopy(d,INC_H,q,INC_H,8); q[INC_S]=d[INC_S]; }
        boolean liv=false; for(int i=LIV_LO;i<=LIV_OHI;i++) liv|=d[i]!=DEF[i]; for(int c=0;c<5;c++){ float[] b=tabella(curve.get(c),NCUR); if(dritta(l.curve.get(c))&&!(liv&&c==0)){ System.arraycopy(b,0,q,CURVE+c*NCUR,NCUR); continue; } List<float[]> z=l.curve.get(c); float[] f=tabella(z,257); for(int i=0;i<NCUR;i++){ float y=b[i]; if(liv&&c==0) y=toni(d,toni(p,i/(float)(NCUR-1),b)); float t=Math.max(0,Math.min(1,y))*256; int j=Math.min(255,(int)t); q[CURVE+c*NCUR+i]=f[j]+(f[j+1]-f[j])*(t-j); } }
        if(liv) for(int i=LIV_LO;i<=LIV_OHI;i++) q[i]=DEF[i]; return q; }
    private static float toni(float[] p,float y){ float lo=p[LIV_LO]/255,hi=p[LIV_HI]/255; y=Math.max(0,Math.min(1,(y-lo)/Math.max(.01f,hi-lo))); y=(float)Math.pow(y,Math.pow(2,-p[LIV_G])); return (p[LIV_OLO]+y*(p[LIV_OHI]-p[LIV_OLO]))/255; }
    private static float toni(float[] p,float y,float[] curva){ float t=toni(p,y)*(NCUR-1); int j=Math.max(0,Math.min(NCUR-2,(int)t)); return curva[j]+(curva[j+1]-curva[j])*(t-j); }
    /** Le parti che non sono cursori, per sapere cosa rifare nel motore: correzioni, maschere, forma, protezione, scontorno, sfondo. */
    public String[] parti(){ try{ JSONObject o=new JSONObject(json()); JSONArray z=o.getJSONArray("livelli"),c=new JSONArray(),m=new JSONArray(); for(int i=0;i<z.length();i++){ JSONObject k=z.getJSONObject(i); Livello l=livelli.get(i); if(l.ritocco()){ if(l.acceso) c.put(new JSONArray().put(l.tipo()).put(l.v[L_OPAC]).put(k.getJSONArray("corr"))); } m.put(new JSONArray().put(l.tipo()).put(l.v[L_AUTO]).put(l.v[L_VISO]).put(k.getJSONArray("tratti"))); } return new String[]{c.toString(),m.toString(),""+o.getJSONArray("fluidi")+o.getJSONArray("zone")+blocca,o.getJSONArray("protetti").toString(),""+o.getJSONArray("scontorno"),p[SF]==99?sfondo:disegno()>=0?"disegno"+disegno():""}; }catch(JSONException e){ throw new IllegalStateException(e); } }
    /** Serve riconoscere la persona per queste regolazioni? */
    public boolean serveIA(){ for(Livello l:livelli) if(l.tipo()==AUTO) return true; if(p[SF]>0||bloccaSfondo()) return true; for(int k=0;k<NVISI;k++) for(int i=0;i<=V_AL;i++) if(i!=R_FORZA&&p[VIS+k*VN+i]!=0) return true; return luci(); }
    /** Lo sfondo è bloccato grazie al riconoscimento della persona? */
    public boolean bloccaSfondo(){ if(blocca) return true; for(Tratto t:fluidi) if(t.modo==6) return true; return false; }
    /** Disegno che serve allo sfondo scelto: 0 il murale, da 1 a 10 le finestre, -1 nessuno. */
    public int disegno(){ int t=(int)p[SF]; return (t==10||t==13)&&p[SF+S_NOPIA]<=0?0:t>=21&&t<=30?t-20:-1; }
    public boolean luci(){ if(p[SIL]>0||p[LISCIA]>0) return true; for(int i=0;i<NLUCI;i++) if(p[LUCI+i*LUN]>0) return true; for(int i=0;i<NSOG;i++) if(p[LSOG+i*GUN]>0) return true; for(int i=0;i<NDIE;i++) if(p[LDIE+i*DUN]>0) return true; return false; }

    public Regola copia(){ return da(json()); }
    public boolean toccata(){ return !json().equals(new Regola().json()); }

    private static JSONArray arr(float[] v) throws JSONException { JSONArray a=new JSONArray(); for(float x:v) a.put(Math.round(x*1e5)/1e5); return a; }
    private static float[] fl(JSONArray a){ float[] v=new float[a.length()]; for(int i=0;i<v.length;i++) v[i]=(float)a.optDouble(i,0); return v; }
    private static JSONObject par(float[] p) throws JSONException { JSONObject q=new JSONObject(); for(int i=0;i<NPAR;i++) if(p[i]!=DEF[i]&&salva(i)) q.put(""+i,Math.round(p[i]*1e5)/1e5); return q; }
    private static void leggiPar(JSONObject q,float[] p) throws JSONException { if(q!=null) for(Iterator<String> i=q.keys();i.hasNext();){ String k=i.next(); int n=Integer.parseInt(k); if(n>=0&&n<NPAR&&salva(n)) p[n]=(float)q.getDouble(k); } }
    private static JSONArray cur(List<ArrayList<float[]>> l) throws JSONException { JSONArray c=new JSONArray(); for(List<float[]> x:l){ JSONArray k=new JSONArray(); for(float[] y:x) k.put(arr(y)); c.put(k); } return c; }
    private static void leggiCur(JSONArray c,ArrayList<ArrayList<float[]>> o) throws JSONException { if(c!=null) for(int i=0;i<Math.min(5,c.length());i++){ ArrayList<float[]> l=new ArrayList<>(); JSONArray k=c.getJSONArray(i); for(int j=0;j<k.length();j++) l.add(fl(k.getJSONArray(j))); if(l.size()>=2) o.set(i,l); } }
    private static JSONArray tra(List<Tratto> l) throws JSONException { JSONArray t=new JSONArray(); for(Tratto r:l){ JSONObject w=new JSONObject(); w.put("r",r.raggio); w.put("m",r.morbido); w.put("g",r.gomma); if(r.modo!=0) w.put("k",r.modo); if(r.forza!=1) w.put("f",r.forza); w.put("xy",arr(r.xy)); t.put(w); } return t; }
    private static void leggiTra(JSONArray t,ArrayList<Tratto> l) throws JSONException { if(t!=null) for(int j=0;j<t.length();j++){ JSONObject w=t.getJSONObject(j); Tratto a=new Tratto(); a.raggio=(float)w.getDouble("r"); a.morbido=(float)w.optDouble("m",0); a.gomma=w.optBoolean("g"); a.modo=w.optInt("k"); a.forza=(float)w.optDouble("f",1); a.xy=fl(w.getJSONArray("xy")); l.add(a); } }
    public String json(){ try{ JSONObject o=new JSONObject(); o.put("v",2); o.put("resa",resa); o.put("p",par(p)); o.put("curve",cur(curve));
            JSONArray z=new JSONArray(); for(Livello l:livelli){ JSONObject k=new JSONObject(); k.put("nome",l.nome); k.put("acceso",l.acceso); k.put("v",arr(l.v)); k.put("p",par(l.p)); k.put("curve",cur(l.curve)); k.put("tratti",tra(l.tratti)); JSONArray c=new JSONArray(); for(Corr x:l.corr){ JSONObject w=new JSONObject(); w.put("r",x.raggio); w.put("m",x.morbido); w.put("t",x.trova); w.put("d",arr(new float[]{x.dx,x.dy})); w.put("xy",arr(x.xy)); c.put(w); } k.put("corr",c); z.put(k); } o.put("livelli",z);
            o.put("fluidi",tra(fluidi)); o.put("protetti",tra(protetti)); o.put("scontorno",tra(scontorno)); JSONArray h=new JSONArray(); for(float[] x:zone) h.put(arr(x)); o.put("zone",h); o.put("blocca",blocca); o.put("sfondo",sfondo); if(!stileNome.isEmpty()){ JSONArray sv=new JSONArray(); for(float[] x:stileVoci) sv.put(arr(x)); o.put("stile",new JSONObject().put("n",stileNome).put("v",sv).put("l",new JSONArray(stileLiv))); } return o.toString(); }catch(JSONException e){ throw new IllegalStateException(e); } }
    public static Regola da(String s){ Regola r=new Regola(); if(s==null) return r; try{ JSONObject o=new JSONObject(s); boolean v1=o.optInt("v",1)<2; r.resa=o.optInt("resa",1); leggiPar(o.optJSONObject("p"),r.p); leggiCur(o.optJSONArray("curve"),r.curve);
            JSONArray z=o.optJSONArray("livelli"); if(z!=null) for(int i=0;i<z.length();i++){ JSONObject k=z.getJSONObject(i); Livello l=new Livello(); l.nome=k.optString("nome","Livello"); l.acceso=k.optBoolean("acceso",true); float[] v=fl(k.getJSONArray("v")); System.arraycopy(v,0,l.v,0,Math.min(v.length,L_P)); if(v1){ l.v[L_CON]=-1; l.v[L_VISO]=-1; vecchio(v,l); } leggiPar(k.optJSONObject("p"),l.p); leggiCur(k.optJSONArray("curve"),l.curve); leggiTra(k.optJSONArray("tratti"),l.tratti);
                JSONArray c=k.optJSONArray("corr"); if(c!=null) for(int j=0;j<c.length();j++){ JSONObject w=c.getJSONObject(j); Corr x=new Corr(); x.raggio=(float)w.getDouble("r"); x.morbido=(float)w.getDouble("m"); x.trova=w.optBoolean("t",true); float[] d=fl(w.getJSONArray("d")); x.dx=d[0]; x.dy=d[1]; x.xy=fl(w.getJSONArray("xy")); l.corr.add(x); } r.livelli.add(l); }
            JSONArray h=o.optJSONArray("cerotti"); if(h!=null&&h.length()>0){ Livello l=new Livello(CEROTTO); for(int i=0;i<h.length();i++){ float[] x=fl(h.getJSONArray(i)); Corr c=new Corr(); c.xy=new float[]{x[0],x[1]}; c.raggio=x[2]; c.morbido=50; l.corr.add(c); } r.livelli.add(l); }
            leggiTra(o.optJSONArray("fluidi"),r.fluidi); leggiTra(o.optJSONArray("protetti"),r.protetti); leggiTra(o.optJSONArray("scontorno"),r.scontorno); h=o.optJSONArray("zone"); if(h!=null) for(int i=0;i<h.length();i++) r.zone.add(fl(h.getJSONArray(i))); r.blocca=o.optBoolean("blocca"); r.sfondo=o.optString("sfondo",""); JSONObject st=o.optJSONObject("stile"); if(st!=null){ r.stileNome=st.optString("n",""); JSONArray sv=st.getJSONArray("v"),sl=st.getJSONArray("l"); for(int i=0;i<sv.length();i++) r.stileVoci.add(fl(sv.getJSONArray(i))); for(int i=0;i<sl.length();i++) r.stileLiv.add(sl.getString(i)); } }catch(Exception e){ android.util.Log.w("PeppeRaw","regolazioni illeggibili",e); } return r; }
    /** Livelli della V01: quindici differenze dopo i dati della maschera. */
    private static void vecchio(float[] v,Livello l){ int[] id={ESP,CON,LUM,SAT,ALTE,OMBRE,BIANCO,NERO,CHI,STR}; if(v.length<35) return; for(int i=0;i<10;i++) l.p[id[i]]=v[20+i]; l.v[L_CALDO]=v[30]; l.v[L_VERDE]=v[31]; l.p[FOSCHIA]=v[32]; l.p[NIT]=100+v[33]*3; l.p[PELLE]=v[34]; }

    // ----- gruppi da copiare e incollare -----
    public static final String[] GRUPPI={"Esposizione e toni","Bilanciamento del bianco","Colore","Dettagli e resa","Pelle","Ritaglio e forma","Livelli e maschere che si adattano","Ritocco del viso","Fluidifica del viso","Sfondo e luci","Pennello, cerotti e timbri (stessa posizione)"};
    public static final boolean[] GRUPPI_SI={true,true,true,true,true,false,true,true,false,true,false};
    private static int gruppo(int i){ if(i>=VIS&&i<FLU_FORZA) return (i-VIS)%VN<=R_FORZA?7:8; if(i==FLU_FORZA) return 8; if(i>=COL4&&i<=PROF) return 2; if(i>=SF) return 9; if(i==KELVIN||i==TINTA) return 1; if(i==PELLE||i==PELLE_TRAMA) return 4; if((i>=DIST&&i<=CROP+3)) return 5; if((i>=NIT&&i<=GRANA_DIM)||i==ALONI) return 3; if(i==SAT||i==PROT_PELLE||(i>=BN&&i<=INC_ON)||i==INC_S) return 2; return 0; }
    /** Livelli che si ricalcolano da soli su un'altra foto: automatici, sfumature, cerchi, toni, intera foto. */
    private static ArrayList<Livello> adattabili(Regola r,boolean anchePosizione){ ArrayList<Livello> o=new ArrayList<>(),t=r.copia().livelli; HashMap<Integer,Integer> n=new HashMap<>(); for(int i=0;i<t.size();i++){ Livello l=t.get(i); boolean pos=l.tipo()==PENNELLO||l.ritocco(); if(pos&&!anchePosizione) continue; if(!anchePosizione) l.tratti.clear(); n.put(i,o.size()); o.add(l); } for(Livello l:o){ Integer k=n.get((int)l.v[L_CON]); if(k==null){ l.v[L_COMB]=0; l.v[L_CON]=-1; } else l.v[L_CON]=k; } return o; }
    public void incolla(Regola da,boolean[] g){ for(int i=0;i<NPAR;i++) if(salva(i)&&g[gruppo(i)]) p[i]=da.p[i]; Regola c=da.copia(); if(g[0]) curve=c.curve; if(g[3]) resa=da.resa; if(g[6]||g[10]) livelli=adattabili(da,g[10]); if(g[9]) sfondo=da.sfondo; if(g[8]&&g[10]){ fluidi=c.fluidi; zone=c.zone; blocca=c.blocca; } if(g[7]&&g[10]) protetti=c.protetti; }
    /** Uno stile cambia solo le voci che contiene; i suoi livelli automatici si ricalcolano sulla foto. */
    public void stile(Regola s){ stile("",s); }
    /** Prima toglie lo stile precedente, così gli stili si sostituiscono e non si sommano. Ciò che hai ritoccato dopo resta. */
    public void stile(String n,Regola s){ togliStile(); stileNome=n; for(int i=0;i<NPAR;i++) if(salva(i)&&s.p[i]!=DEF[i]&&gruppo(i)!=5){ stileVoci.add(new float[]{i,p[i],s.p[i]}); p[i]=s.p[i]; } Regola c=s.copia(); for(int i=0;i<5;i++) if(!dritta(c.curve.get(i))){ stileVoci.add(new float[]{-1-i,0,0}); curve.set(i,c.curve.get(i)); } if(!s.sfondo.isEmpty()) sfondo=s.sfondo; int base=livelli.size(); for(Livello l:adattabili(s,false)){ if(l.v[L_CON]>=0) l.v[L_CON]+=base; if(livelli.size()<16){ livelli.add(l); stileLiv.add(l.nome); } } }
    public void togliStile(){ for(float[] x:stileVoci){ int i=(int)x[0]; if(i<0) curve.set(-1-i,new Regola().curve.get(-1-i)); else if(Math.abs(p[i]-x[2])<1e-3f) p[i]=x[1]; } for(String n:stileLiv) for(int k=livelli.size()-1;k>=0;k--) if(n.equals(livelli.get(k).nome)){ togliLivello(k); break; } stileVoci.clear(); stileLiv.clear(); stileNome=""; }
    public void togliLivello(int k){ livelli.remove(k); for(Livello l:livelli){ int c=(int)l.v[L_CON]; if(c==k){ l.v[L_COMB]=0; l.v[L_CON]=-1; } else if(c>k) l.v[L_CON]=c-1; } }
    public void scambia(int a,int b){ Collections.swap(livelli,a,b); for(Livello l:livelli){ int c=(int)l.v[L_CON]; if(c==a) l.v[L_CON]=b; else if(c==b) l.v[L_CON]=a; } }
    public Livello doppio(int k){ return copia().livelli.get(k); }
}
