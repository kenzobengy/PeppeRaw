package it.pepperaw;

import java.util.*;
import org.json.*;

/** Tutte le regolazioni di una foto. L'originale non viene mai toccato: si salva solo questo. */
public class Regola {
    // stessi indici di motore.h
    public static final int ESP=0,CON=1,LUM=2,SAT=3,ALTE=4,OMBRE=5,BIANCO=6,NERO=7,CHI=8,CHI_MET=9,STR=10,KELVIN=11,TINTA=12,FOSCHIA=13,VIGN=14,NIT=15,NIT_RAG=16,NIT_SOG=17,RUM_L=18,RUM_DET=19,RUM_C=20,GRANA=21,GRANA_DIM=22,PROT_PELLE=23,PELLE=24,PELLE_TRAMA=25,BN=26,BN_R=27,HSL=33,RUOTE=57,INC_H=68,INC_UH=69,INC_US=70,INC_UL=71,INC_DH=72,INC_DS=73,INC_DL=74,INC_ON=75,LIV_LO=76,LIV_G=77,LIV_HI=78,LIV_OLO=79,LIV_OHI=80,DIST=81,CA_R=82,CA_B=83,CAD_LUCE=84,ROT90=85,FLIP=86,ANGOLO=87,CROP=88,SPAZIO=92,ALONI=93,INC_S=94,CURVE=100,NCUR=33,NPAR=265;
    public static final int L_TIPO=0,L_INV=1,L_OPAC=2,L_X0=3,L_Y0=4,L_X1=5,L_Y1=6,L_SFUMA=7,L_LMIN=8,L_LMAX=9,L_MASK=10,L_DELTA=20,L_N=40;
    public static final String[] TIPI={"","Sfumatura","Cerchio","Pennello","Tono"};
    private static final float[] DEF=neutro();
    private static float[] neutro(){ float[] p=new float[NPAR]; p[NIT]=100; p[NIT_RAG]=.8f; p[NIT_SOG]=1; p[RUM_L]=50; p[RUM_DET]=50; p[RUM_C]=50; p[LIV_HI]=255; p[LIV_OHI]=255; p[CROP+2]=1; p[CROP+3]=1; p[GRANA_DIM]=20; return p; }
    public static float def(int i){ return DEF[i]; }

    public static class Tratto { public float raggio,morbido; public boolean gomma; public float[] xy=new float[0]; public transient ArrayList<Float> l=new ArrayList<>(); }
    public static class Livello { public String nome; public float[] v=new float[L_N]; public ArrayList<Tratto> tratti=new ArrayList<>(); public boolean acceso=true;
        Livello(){}
        public Livello(int tipo){ nome=TIPI[tipo]; v[L_TIPO]=tipo; v[L_OPAC]=100; v[L_LMAX]=255; v[L_SFUMA]=50; if(tipo==1){ v[L_X0]=.5f; v[L_Y0]=.15f; v[L_X1]=.5f; v[L_Y1]=.55f; } else if(tipo==2){ v[L_X0]=.5f; v[L_Y0]=.45f; v[L_X1]=.7f; v[L_Y1]=.65f; } else if(tipo==4) v[L_LMIN]=170; } }

    public float[] p=DEF.clone(); public int resa=1; public ArrayList<ArrayList<float[]>> curve=new ArrayList<>(); public ArrayList<Livello> livelli=new ArrayList<>(); public ArrayList<float[]> cerotti=new ArrayList<>();
    public Regola(){ for(int i=0;i<5;i++) curve.add(dritta()); }
    static ArrayList<float[]> dritta(){ ArrayList<float[]> l=new ArrayList<>(); l.add(new float[]{0,0}); l.add(new float[]{1,1}); return l; }
    public static boolean dritta(List<float[]> l){ return l.size()==2&&l.get(0)[0]==0&&l.get(0)[1]==0&&l.get(1)[0]==1&&l.get(1)[1]==1; }

    /** Curva morbida senza rimbalzi (Fritsch-Carlson). */
    public static float[] tabella(List<float[]> l,int N){ int n=l.size(); float[] m=new float[n],d=new float[n]; for(int i=0;i<n-1;i++) d[i]=(l.get(i+1)[1]-l.get(i)[1])/Math.max(1e-4f,l.get(i+1)[0]-l.get(i)[0]); m[0]=d[0]; m[n-1]=d[n-2]; for(int i=1;i<n-1;i++) m[i]=d[i-1]*d[i]<=0?0:(d[i-1]+d[i])/2;
        for(int i=0;i<n-1;i++){ if(d[i]==0){ m[i]=m[i+1]=0; continue; } float a=m[i]/d[i],b=m[i+1]/d[i],s=a*a+b*b; if(s>9){ s=3/(float)Math.sqrt(s); m[i]=s*a*d[i]; m[i+1]=s*b*d[i]; } }
        float[] t=new float[N]; int k=0; for(int i=0;i<N;i++){ float x=i/(float)(N-1); while(k<n-2&&x>l.get(k+1)[0]) k++; float x0=l.get(k)[0],x1=l.get(k+1)[0],h=Math.max(1e-4f,x1-x0),u=(x-x0)/h; if(u<=0){ t[i]=l.get(k)[1]; continue; } if(u>=1){ t[i]=l.get(k+1)[1]; continue; } float u2=u*u,u3=u2*u; t[i]=Math.max(0,Math.min(1,(2*u3-3*u2+1)*l.get(k)[1]+(u3-2*u2+u)*h*m[k]+(-2*u3+3*u2)*l.get(k+1)[1]+(u3-u2)*h*m[k+1])); } return t; }

    public float[] motore(){ float[] q=p.clone(); for(int c=0;c<5;c++) System.arraycopy(tabella(curve.get(c),NCUR),0,q,CURVE+c*NCUR,NCUR); return q; }
    public float[] motoreLivelli(){ float[] o=new float[livelli.size()*L_N]; for(int i=0;i<livelli.size();i++){ Livello l=livelli.get(i); System.arraycopy(l.v,0,o,i*L_N,L_N); o[i*L_N+L_MASK]=i; if(!l.acceso) o[i*L_N+L_OPAC]=0; } return o; }

    public Regola copia(){ return da(json()); }
    public boolean toccata(){ return !json().equals(new Regola().json()); }

    private static JSONArray arr(float[] v) throws JSONException { JSONArray a=new JSONArray(); for(float x:v) a.put(Math.round(x*1e5)/1e5); return a; }
    private static float[] fl(JSONArray a){ float[] v=new float[a.length()]; for(int i=0;i<v.length;i++) v[i]=(float)a.optDouble(i,0); return v; }
    public String json(){ try{ JSONObject o=new JSONObject(); o.put("v",1); o.put("resa",resa); JSONObject q=new JSONObject(); for(int i=0;i<CURVE;i++) if(p[i]!=DEF[i]&&i!=SPAZIO) q.put(""+i,Math.round(p[i]*1e5)/1e5); o.put("p",q);
            JSONArray c=new JSONArray(); for(List<float[]> l:curve){ JSONArray k=new JSONArray(); for(float[] x:l) k.put(arr(x)); c.put(k); } o.put("curve",c);
            JSONArray z=new JSONArray(); for(Livello l:livelli){ JSONObject k=new JSONObject(); k.put("nome",l.nome); k.put("acceso",l.acceso); k.put("v",arr(l.v)); JSONArray t=new JSONArray(); for(Tratto r:l.tratti){ JSONObject w=new JSONObject(); w.put("r",r.raggio); w.put("m",r.morbido); w.put("g",r.gomma); w.put("xy",arr(r.xy)); t.put(w); } k.put("tratti",t); z.put(k); } o.put("livelli",z);
            JSONArray h=new JSONArray(); for(float[] x:cerotti) h.put(arr(x)); o.put("cerotti",h); return o.toString(); }catch(JSONException e){ throw new IllegalStateException(e); } }
    public static Regola da(String s){ Regola r=new Regola(); if(s==null) return r; try{ JSONObject o=new JSONObject(s); r.resa=o.optInt("resa",1); JSONObject q=o.optJSONObject("p"); if(q!=null) for(Iterator<String> i=q.keys();i.hasNext();){ String k=i.next(); int n=Integer.parseInt(k); if(n>=0&&n<CURVE) r.p[n]=(float)q.getDouble(k); }
            JSONArray c=o.optJSONArray("curve"); if(c!=null) for(int i=0;i<Math.min(5,c.length());i++){ ArrayList<float[]> l=new ArrayList<>(); JSONArray k=c.getJSONArray(i); for(int j=0;j<k.length();j++) l.add(fl(k.getJSONArray(j))); if(l.size()>=2) r.curve.set(i,l); }
            JSONArray z=o.optJSONArray("livelli"); if(z!=null) for(int i=0;i<z.length();i++){ JSONObject k=z.getJSONObject(i); Livello l=new Livello(); l.nome=k.optString("nome","Livello"); l.acceso=k.optBoolean("acceso",true); float[] v=fl(k.getJSONArray("v")); System.arraycopy(v,0,l.v,0,Math.min(v.length,L_N)); JSONArray t=k.optJSONArray("tratti"); if(t!=null) for(int j=0;j<t.length();j++){ JSONObject w=t.getJSONObject(j); Tratto a=new Tratto(); a.raggio=(float)w.getDouble("r"); a.morbido=(float)w.getDouble("m"); a.gomma=w.getBoolean("g"); a.xy=fl(w.getJSONArray("xy")); l.tratti.add(a); } r.livelli.add(l); }
            JSONArray h=o.optJSONArray("cerotti"); if(h!=null) for(int i=0;i<h.length();i++) r.cerotti.add(fl(h.getJSONArray(i))); }catch(Exception e){ android.util.Log.w("PeppeRaw","regolazioni illeggibili",e); } return r; }

    // ----- gruppi da copiare e incollare -----
    public static final String[] GRUPPI={"Esposizione e toni","Bilanciamento del bianco","Colore","Dettagli e resa","Pelle","Ritaglio e forma","Livelli e maschere"};
    private static int gruppo(int i){ if(i==KELVIN||i==TINTA) return 1; if(i==PELLE||i==PELLE_TRAMA) return 4; if((i>=DIST&&i<=CROP+3)) return 5; if((i>=NIT&&i<=GRANA_DIM)||i==ALONI) return 3; if(i==SAT||i==PROT_PELLE||(i>=BN&&i<=INC_ON)||i==INC_S) return 2; return 0; }
    public void incolla(Regola da,boolean[] g){ for(int i=0;i<CURVE;i++) if(i!=SPAZIO&&g[gruppo(i)]) p[i]=da.p[i]; if(g[0]){ Regola c=da.copia(); curve=c.curve; } if(g[3]) resa=da.resa; if(g[6]) livelli=da.copia().livelli; }
    /** Uno stile cambia solo le voci che contiene. */
    public void stile(Regola s){ for(int i=0;i<CURVE;i++) if(s.p[i]!=DEF[i]&&gruppo(i)!=5&&i!=SPAZIO) p[i]=s.p[i]; Regola c=s.copia(); for(int i=0;i<5;i++) if(!dritta(c.curve.get(i))) curve.set(i,c.curve.get(i)); }
}
