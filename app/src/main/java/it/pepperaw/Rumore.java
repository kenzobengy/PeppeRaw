package it.pepperaw;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/** «Riduci rumore AI»: una rete ripulisce i punti del sensore prima dello sviluppo. Si calcola una volta per foto e resta in un file accanto alle regolazioni; la quantità si cambia quando si vuole e il RAW non si tocca mai. */
final class Rumore {
    private Rumore(){}
    /** La quantità di partenza quando si accende. */ static final int PARTENZA=80; private static final long GIORNO=86400_000L;
    private static File dir(Context c){ File f=new File(c.getNoBackupFilesDir(),"rumore"); if(!f.isDirectory()&&!f.mkdir()) android.util.Log.w("PeppeRaw","cartella rumore"); return f; }
    static File file(Context c,Uri u){ return new File(dir(c),Archivio.chiave(Cataloghi.vero(u))+".rum"); }
    private static boolean vale(Uri u,String nome,Regola r){ return r.ai>0&&Archivio.raw(nome)&&!"peppe".equals(Cataloghi.vero(u).getScheme()); }
    /** Come si apre la foto: la resa del RAW e, se il calcolo è pronto, quanta riduzione AI. */
    static int cod(Context c,Uri u,String nome,Regola r){ return vale(u,nome,r)&&file(c,u).exists()?r.resa|r.ai<<4:r.resa; }
    /** Accesa, ma ancora da calcolare. */
    static boolean manca(Context c,Uri u,String nome,Regola r){ return vale(u,nome,r)&&!file(c,u).exists(); }

    // ----- il calcolo -----
    private static final Object TURNO=new Object(); private static volatile Uri adesso; private static volatile boolean basta;
    /** Calcola se serve. Fuori dal filo dell'interfaccia; null se è a posto, altrimenti il motivo. */
    static String assicura(Context c,Uri u,String nome,Regola r){ return manca(c,u,nome,r)?calcola(c,u):null; }
    private static String calcola(Context c,Uri u){ synchronized(TURNO){ Uri v=Cataloghi.vero(u); File f=file(c,v); if(f.exists()) return null; File t=null; boolean ok=false; adesso=v; basta=false; Motore.rumoreFerma(false); try{ System.loadLibrary("onnxruntime"); t=File.createTempFile("nuovo",".tmp",dir(c)); String e; int n=Runtime.getRuntime().availableProcessors(); try(ParcelFileDescriptor i=c.getContentResolver().openFileDescriptor(v,"r"); ParcelFileDescriptor o=ParcelFileDescriptor.open(t,ParcelFileDescriptor.MODE_WRITE_ONLY|ParcelFileDescriptor.MODE_TRUNCATE)){ if(i==null) return "File non raggiungibile"; e=Motore.riduciRumore(i.getFd(),IA.apri(c,"rumore.onnx"),IA.apri(c,"rumorex.onnx"),Math.max(1,Qui.PC?n:Math.min(4,n)),o.getFd()); } if(basta) return "Fermato"; if(e!=null) return e; ok=Archivio.rinomina(t,f); return ok?null:"Non riesco a salvare il calcolo"; }catch(Throwable e){ android.util.Log.w("PeppeRaw","rumore AI",e); return e instanceof OutOfMemoryError?"Memoria insufficiente per questa foto":Cataloghi.pieno(e)?"Spazio insufficiente":"Non riesco a calcolarla su questo dispositivo"; } finally { adesso=null; if(!ok&&t!=null&&!t.delete()) t.deleteOnExit(); } } }

    // ----- in sottofondo -----
    interface Ascolta { /** er: null se è pronta, altrimenti il motivo. Dal filo dell'interfaccia. */ void fatta(Uri u,String er); }
    static final CopyOnWriteArrayList<Ascolta> ascolta=new CopyOnWriteArrayList<>(); private static final ArrayDeque<Object[]> coda=new ArrayDeque<>(); private static boolean gira; private static int serie,fatte,turno; private static final Handler UI=new Handler(Looper.getMainLooper());
    /** La foto aperta: prima di tutte. */
    static void chiedi(Context c,Archivio.Voce v){ Uri u=Cataloghi.vero(v.uri); synchronized(coda){ if(u.equals(adesso)) return; coda.removeIf(x->x[0].equals(u)); coda.addFirst(new Object[]{u,v.nome}); serie=Math.max(serie,fatte+coda.size()+(adesso!=null?1:0)); } parti(c.getApplicationContext()); }
    /** Tante insieme: si accende a quelle che non ce l'hanno e si calcola mentre si fa altro. */
    static void tutte(Activity a,List<Archivio.Voce> l){ fermata=false; int n=0; for(Archivio.Voce v:l){ if(!Archivio.raw(v.nome)||v.zip!=null||"peppe".equals(Cataloghi.vero(v.uri).getScheme())) continue; Regola r=Archivio.regola(a,v.uri); if(r.ai<=0){ r.ai=PARTENZA; Archivio.salva(a,v.uri,r); Archivio.leggiVoce(a,v); } if(!manca(a,v.uri,v.nome,r)) continue; Uri u=Cataloghi.vero(v.uri); synchronized(coda){ if(u.equals(adesso)) continue; coda.removeIf(x->x[0].equals(u)); coda.addLast(new Object[]{u,v.nome}); } n++; } if(n==0){ Ui.toast(a,"Già fatta, o non sono RAW"); return; } synchronized(coda){ serie=fatte+coda.size()+(adesso!=null?1:0); } if(Lavoro.libero()) turno=Lavoro.inizia(a,"Riduco il rumore",serie,Rumore::ferma); Ui.toast(a,"Riduco il rumore di "+CataloghiUI.foto(n)+" in sottofondo: intanto puoi lavorare"); parti(a.getApplicationContext()); }
    private static void parti(Context c){ synchronized(coda){ if(gira) return; gira=true; } Fili.RUMORE.execute(()->{ for(;;){ Object[] x; synchronized(coda){ x=coda.pollFirst(); if(x==null){ gira=false; serie=fatte=0; break; } } Uri u=(Uri)x[0]; String er; try{ er=calcola(c,u); }catch(Throwable e){ er="Non riuscita"; } final String e=er; synchronized(coda){ fatte++; if(Lavoro.mio(turno)) Lavoro.passo(fatte,Math.max(2,serie)); } UI.post(()->{ for(Ascolta q:ascolta) q.fatta(u,e); }); } UI.post(()->{ if(Lavoro.mio(turno)) Lavoro.fine(c); }); }); }
    /** Ferma quella in corso e lascia perdere le altre: resta accesa, e si calcola quando la foto si apre o si esporta. */
    static void ferma(){ fermata=true; smetti(); }
    private static boolean fermata;
    /** Aprendo una griglia: riprende quelle rimaste indietro, poi le anteprime. */
    static String griglia(Activity a,List<Archivio.Voce> l){ if(!fermata&&libero()){ Context c=a.getApplicationContext(); List<Archivio.Voce> s=new ArrayList<>(l); Fili.RUMORE.execute(()->{ ArrayList<Archivio.Voce> q=new ArrayList<>(); for(Archivio.Voce v:s) if(v.lavorata&&v.zip==null&&manca(c,v.uri,v.nome,Archivio.regola(c,v.uri))) q.add(v); if(!q.isEmpty()) UI.post(()->{ if(!a.isDestroyed()&&libero()) tutte(a,q); }); }); } return Anteprime.daGriglia(a,l); }
    /** Il catalogo si chiude: smette e aspetta che la rete si fermi. */
    static void chiudi(long ms){ smetti(); long f=SystemClock.uptimeMillis()+ms; while(!libero()&&SystemClock.uptimeMillis()<f) SystemClock.sleep(30); }
    private static void smetti(){ synchronized(coda){ coda.clear(); } if(adesso!=null){ basta=true; Motore.rumoreFerma(true); } }
    /** Solo questa. */
    static void ferma(Uri u){ Uri v=Cataloghi.vero(u); synchronized(coda){ coda.removeIf(x->x[0].equals(v)); } if(v.equals(adesso)){ basta=true; Motore.rumoreFerma(true); } }
    static boolean inCorso(Uri u){ Uri v=Cataloghi.vero(u); if(v.equals(adesso)) return true; synchronized(coda){ for(Object[] x:coda) if(x[0].equals(v)) return true; } return false; }
    static boolean libero(){ synchronized(coda){ return !gira&&adesso==null; } }
    /** A che punto è questa foto: 0-100, -1 se aspetta il suo turno. */
    static int punto(Uri u){ return Cataloghi.vero(u).equals(adesso)?Motore.rumoreAvanti()/10:-1; }
    /** Da mostrare nella griglia; null se è fermo. */
    static String avanzamento(){ synchronized(coda){ return !gira?null:"Riduco il rumore"+(serie>1?": "+Math.min(serie,fatte+1)+" di "+serie:"")+"  ·  "+Motore.rumoreAvanti()/10+"%"; } }

    /** I calcoli che non servono più: di foto tolte o con la riduzione spenta, non usati da un mese. Se servono ancora si rifanno da soli. */
    static void pulisci(Context c){ Fili.FONDO.execute(()->{ File[] l=dir(c).listFiles(); if(l==null||l.length==0) return; long ora=System.currentTimeMillis(); ArrayList<File> v=new ArrayList<>(); for(File f:l) if(ora-f.lastModified()>(f.getName().endsWith(".tmp")?1:30)*GIORNO) v.add(f); if(v.isEmpty()) return; HashSet<String> si=new HashSet<>(); synchronized(Cataloghi.class){ for(Cataloghi.Cat k:Cataloghi.elenco(c)) for(Cataloghi.Foto f:k.foto.values()) if(Archivio.regola(c,f.uri).ai>0) si.add(Archivio.chiave(Cataloghi.vero(f.uri))+".rum"); } for(File f:v) if(!si.contains(f.getName())&&!f.delete()) f.deleteOnExit(); }); }
}
