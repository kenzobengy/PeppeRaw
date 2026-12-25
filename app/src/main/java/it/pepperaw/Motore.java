package it.pepperaw;

import android.graphics.Bitmap;
import java.io.IOException;

/** Ponte verso il motore di sviluppo (C++). */
public final class Motore {
    static { System.loadLibrary("pepperaw"); }
    private Motore(){}
    public static native long apri(int fd,int resa,boolean tiff) throws IOException;
    public static native long daBitmap(Bitmap b,int spazio) throws IOException;
    public static native void chiudi(long h);
    public static native String info(long h);
    /** larghezza, altezza, kelvin e tinta di scatto, è un RAW, rumore */
    public static native float[] dati(long h);
    public static native int[] misure(long h,float[] p);
    public static native boolean rendi(long h,float[] p,float[] livelli,double scala,int x,int y,int w,int hh,Bitmap b,int riga,int mostra);
    public static native boolean tiff(long h,float[] p,float[] livelli,double scala,int fd);
    /** modo 0 bianco (K, tinta), 1 colore (L, C, tonalità), 2 posizione sulla foto originale, 3 regolazione automatica */
    public static native float[] contagocce(long h,float[] p,float u,float v,int modo);
    public static native void maschera(long h,int k,int w,int hh,byte[] d);
    public static native boolean cerotto(long h,float u,float v,float raggio);
    public static native void togliCerotti(long h,int quanti);
    public static native byte[] miniatura(int fd,int[] giro);
}
