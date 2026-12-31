package it.pepperaw;

import android.content.Context;
import java.util.*;
import org.json.*;

/** Preset di Nitidezza e Riduzione rumore: i pronti, provati su foto vere, e quelli salvati. Si scelgono, non si applicano mai da soli. */
final class Dettagli {
    private Dettagli(){}
    /** Nitidezza: quantità, raggio, soglia. Rumore: luminanza, dettagli fini, colore. */
    static final String[] NOMI={"Standard","Giorno","Interni","Sera","Quasi buio"};
    private static final float[][] NIT={{100,.8f,1},{180,1,1},{130,.9f,1.5f},{100,.8f,2.5f},{60,1,4}},RUM={{50,50,50},{20,60,50},{45,50,55},{65,40,70},{90,25,90}};
    static float[] pronto(boolean nit,int i){ return (nit?NIT:RUM)[i].clone(); }
    static boolean pronto(boolean nit,String n){ return Arrays.asList(NOMI).contains(n); }
    static LinkedHashMap<String,float[]> tutti(Context c,boolean nit){ LinkedHashMap<String,float[]> m=new LinkedHashMap<>(); for(int i=0;i<NOMI.length;i++) m.put(NOMI[i],pronto(nit,i)); m.putAll(miei(c,nit)); return m; }
    static LinkedHashMap<String,float[]> miei(Context c,boolean nit){ LinkedHashMap<String,float[]> m=new LinkedHashMap<>(); try{ JSONArray a=new JSONArray(c.getSharedPreferences("dettagli",0).getString(nit?"nit":"rum","[]")); for(int i=0;i<a.length();i++){ JSONObject o=a.getJSONObject(i); JSONArray v=o.getJSONArray("v"); m.put(o.getString("n"),new float[]{(float)v.getDouble(0),(float)v.getDouble(1),(float)v.getDouble(2)}); } }catch(JSONException ignored){} return m; }
    static void salva(Context c,boolean nit,LinkedHashMap<String,float[]> m){ try{ JSONArray a=new JSONArray(); for(Map.Entry<String,float[]> e:m.entrySet()){ JSONArray v=new JSONArray(); for(float x:e.getValue()) v.put(Math.round(x*100)/100.); a.put(new JSONObject().put("n",e.getKey()).put("v",v)); } c.getSharedPreferences("dettagli",0).edit().putString(nit?"nit":"rum",a.toString()).apply(); }catch(JSONException ignored){} }
    static void metti(Regola r,boolean nit,float[] v){ int[] q=EditorActivity.DETT[nit?0:1]; for(int i=0;i<3;i++) r.p[q[i]]=v[i]; }
    /** Il preset adatto a questi ISO, da proporre: 1 giorno, 2 interni, 3 sera, 4 quasi buio. */
    static int perIso(int iso){ return iso<=250?1:iso<=1250?2:iso<=4500?3:4; }
}
