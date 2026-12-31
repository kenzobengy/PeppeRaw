package it.pepperaw;

import android.content.Context;
import android.graphics.Bitmap;
import java.io.*;
import java.util.concurrent.ConcurrentHashMap;

/** Le tabelle dei colori delle pellicole: si calcolano una volta sola e restano sul dispositivo. */
final class Tabelle {
    private Tabelle(){}
    private static final ConcurrentHashMap<String,byte[]> M=new ConcurrentHashMap<>(); private static volatile File dove;
    private static File cartella(Context c){ File d=dove; if(d!=null) return d; long v=0; try{ v=c.getPackageManager().getPackageInfo(c.getPackageName(),0).getLongVersionCode(); }catch(android.content.pm.PackageManager.NameNotFoundException ignored){} String n="stili-"+v; File[] l=Qui.tabelle(c).listFiles(); if(l!=null) for(File x:l) if(x.getName().startsWith("stili-")&&!x.getName().equals(n)){ File[] z=x.listFiles(); if(z!=null) for(File y:z) if(!y.delete()) y.deleteOnExit(); if(!x.delete()) x.deleteOnExit(); } d=new File(Qui.tabelle(c),n); if(!d.isDirectory()&&!d.mkdirs()) android.util.Log.w("PeppeRaw","cartella degli stili"); return dove=d; }
    static boolean pronta(Regola s){ return M.containsKey(s.json()); }
    /** La tabella di uno stile: dalla memoria, dal dispositivo o fatta adesso dal motore. */
    static byte[] di(Context c,Regola s) throws IOException { String j=s.json(); byte[] t=M.get(j); if(t!=null) return t; File f=new File(cartella(c),Archivio.impronta(j)); int n=Vivo.N*Vivo.N*Vivo.N*4; if(f.length()==n) try(DataInputStream i=new DataInputStream(new FileInputStream(f))){ t=new byte[n]; i.readFully(t); M.put(j,t); return t; }catch(IOException ignored){} t=Vivo.tabella(s); M.put(j,t); File q=new File(f.getPath()+"."+Thread.currentThread().getId()); try(FileOutputStream o=new FileOutputStream(q)){ o.write(t); }catch(IOException e){ android.util.Log.w("PeppeRaw","tabella non salvata",e); return t; } if(!Archivio.rinomina(q,f)&&!q.delete()) q.deleteOnExit(); return t; }
    /** Mette la pellicola su un'immagine piccola, come fa l'anteprima dal vivo. null: l'immagine com'è. */
    static Bitmap applica(byte[] t,int[] q,int w,int h){ if(t==null) return Bitmap.createBitmap(q,w,h,Bitmap.Config.ARGB_8888); final int N=Vivo.N; int[] o=new int[q.length]; for(int i=0;i<q.length;i++){ int c=q[i],r=(c>>16&255)*(N-1),g=(c>>8&255)*(N-1),b=(c&255)*(N-1); int a=Math.min(r/255,N-2),e=Math.min(g/255,N-2),d=Math.min(b/255,N-2),x=r-a*255,y=g-e*255,z=b-d*255,base=(e*N*N+d*N+a)*4,v=0;
            for(int k=0;k<3;k++){ int m=base+k; long s0=(long)((t[m]&255)*(255-x)+(t[m+4]&255)*x)*(255-z)+(long)((t[m+N*4]&255)*(255-x)+(t[m+N*4+4]&255)*x)*z; m+=N*N*4; long s1=(long)((t[m]&255)*(255-x)+(t[m+4]&255)*x)*(255-z)+(long)((t[m+N*4]&255)*(255-x)+(t[m+N*4+4]&255)*x)*z; v=v<<8|(int)((s0*(255-y)+s1*y+8290687)/16581375); } o[i]=0xFF000000|v; } return Bitmap.createBitmap(o,w,h,Bitmap.Config.ARGB_8888); }
}
