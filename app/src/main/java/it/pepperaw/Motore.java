package it.pepperaw;

import android.graphics.Bitmap;
import java.io.IOException;

/** Ponte verso il motore di sviluppo (C++). */
public final class Motore {
    static { System.loadLibrary("pepperaw"); }
    private Motore(){}
    public static native long apri(int fd,int resa,boolean tiff) throws IOException;
    /** Come apri, mescolando i punti già ripuliti dalla rete: ai da 1 a 100. Se il file non è di questa foto si sviluppa il RAW com'è. */
    public static native long apriConRumore(int fd,int resa,int fdRumore,int ai) throws IOException;
    /** Ripulisce i punti del sensore e li scrive in fdFuori. null se è andata bene, altrimenti il motivo. */
    public static native String riduciRumore(int fd,java.nio.ByteBuffer rete,java.nio.ByteBuffer reteX,int fili,int fdFuori);
    /** Millesimi fatti. */ public static native int rumoreAvanti(); public static native void rumoreFerma(boolean si); /** La quantità con cui è stata aperta. */ public static native int rumoreDi(long h);
    public static native long daBitmap(Bitmap b,int spazio) throws IOException;
    /** Scrive l'anteprima di lavoro; false se la foto è già più piccola o se la scrittura non riesce. */
    public static native boolean salvaAnteprima(long h,int lato,int fdOriginale,int fd);
    /** Riapre un'anteprima di lavoro; 0 se non è di questa foto o di questa grandezza. fdOriginale -1: senza controllo. */
    public static native long apriAnteprima(int fd,int fdOriginale,int lato);
    /** Lato lungo dell'anteprima di lavoro, 0 se la foto è intera. */
    public static native int ridotta(long h);
    /** Mette i punti del RAW intero al posto dell'anteprima; "intera" resta da chiudere. I cerotti vanno rifatti. */
    public static native void completa(long h,long intera);
    public static native void chiudi(long h);
    public static native String info(long h); /** Il nome dell'obiettivo che si sa correggere, vuoto se non c'è. */ public static native String lente(long h);
    /** larghezza, altezza, kelvin e tinta di scatto, è un RAW, rumore */
    public static native float[] dati(long h);
    public static native int[] misure(long h,float[] p);
    public static native boolean rendi(long h,float[] p,float[] livelli,double scala,int x,int y,int w,int hh,Bitmap b,int riga,int mostra);
    public static native boolean tiff(long h,float[] p,float[] livelli,double scala,int fd);
    /** modo 0 bianco (K, tinta), 1 colore (L, C, tonalità), 2 posizione sulla foto originale, 3 regolazione automatica */
    public static native float[] contagocce(long h,float[] p,float u,float v,int modo);
    public static native void segni(long h,float[] v);
    public static native void maschera(long h,int k,int w,int hh,byte[] d);
    public static native boolean cerotto(long h,float u,float v,float raggio);
    public static native void togliCerotti(long h,int quanti);
    /** Persona o oggetto via: d = w*h, 255 dove togliere; variante 0..2. null se è andata bene, altrimenti il motivo. */
    public static native String togli(long h,java.nio.ByteBuffer rete,int w,int hh,byte[] d,int variante,float forza);
    public static native byte[] miniatura(int fd,int[] giro);
    // ----- persona, livelli e sfondo -----
    /** null se riuscita, altrimenti il motivo. */
    /** Mille probabilità su che cosa c'è nell'immagine, o null. */
    /** Una rete tenuta aperta sotto il suo nome; il modello serve solo la prima volta. */ static native float[][] rete(String chi,java.nio.ByteBuffer modello,float[] x,long[] misure,int fili) throws IOException; static native void scordaRete(String chi);
    static native float[] scena(java.nio.ByteBuffer rete,int[] q,int w,int h);
    public static native String analizza(long h,java.nio.ByteBuffer persona,java.nio.ByteBuffer trova,java.nio.ByteBuffer viso,java.nio.ByteBuffer iride,int lato);
    public static native byte[] persona(long h);
    public static native boolean mettiPersona(long h,byte[] d);
    public static native float[] visi(long h);
    /** Maschera automatica: misure[0..1] larghezza e altezza, misure[2] = 1 se trovata. */
    public static native byte[] maschAuto(long h,int tipo,int viso,int[] misure);
    /** modo 0 cerotto, 1 timbro. Restituisce lo spostamento usato, null se non riuscita. */
    public static native float[] correggi(long h,int modo,float[] xy,float raggio,float morbido,float opacita,boolean trova,float dx,float dy);
    /** 0 sposta 1 stringi 2 gonfia 3 ripristina 4 blocca 5 sblocca 9 zone; -1 azzera. */
    public static native void fluido(long h,int modo,float[] xy,float raggio,float forza);
    /** Griglia nx per ny del riquadro dato (pixel della foto finita): da che punto della sorgente viene ogni nodo. */
    public static native float[] mappa(long h,float[] p,double x0,double y0,double x1,double y1,int nx,int ny);
    /** Zona bloccata, 0..255 sulla foto originale; null se non c'è niente di bloccato. */
    public static native byte[] blocco(long h,int[] misure);
    public static native void bloccaSfondo(long h,boolean si);
    /** Blocca o sblocca una zona di Fluidifica disegnata su tutta la foto. */
    public static native void bloccaZona(long h,int w,int hh,byte[] d,boolean si);
    public static native boolean scontorna(long h);
    /** Lo scontorno già fatto, da tenere per la prossima volta; null se non c'è. */
    public static native byte[] scontorno(long h);
    public static native boolean mettiScontorno(long h,byte[] d);
    public static native void ritoccaScontorno(long h,int w,int hh,byte[] d);
    public static native boolean haMurale(int n);
    /** Disegni pronti: 0 il murale, da 1 a 10 le finestre. Colori non premoltiplicati. */
    public static native void murale(int n,Bitmap b);
    public static native void sfondo(long h,Bitmap b,int spazio);
    /** Oggetto preso con due tratti di dito: d ha due piani w*hh, prendi e lascia fuori. */
    public static native byte[] selezione(long h,int w,int hh,byte[] d,boolean senzaPersona);
    /** Dove sta la luce vera dietro la persona: x, y e quanto la foto somiglia a un controluce. */
    public static native float[] trovaLuce(long h,float[] p);
    public static native float[] armonizza(long h,float[] p);
}
