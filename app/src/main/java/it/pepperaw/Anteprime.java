package it.pepperaw;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/** Anteprime di lavoro: la foto già sviluppata dal RAW, ridotta alla grandezza scelta e tenuta sul telefono. Si riapre subito; il RAW intero serve solo da vicino e per esportare. */
final class Anteprime {
    private Anteprime(){}
    static final int[] LATI={0,1600,2048,2560,3840,-1}; static final String[] NOMI={"Automatica","1600","2048","2560","3840","Nessuna"}; static final int[] GIGA={1,2,5,10};
    private static SharedPreferences pr(Context c){ return c.getSharedPreferences("anteprime",0); }
    static int scelta(Context c){ return pr(c).getInt("lato",0); } static void scegli(Context c,int l){ pr(c).edit().putInt("lato",l).apply(); }
    static int giga(Context c){ return pr(c).getInt("giga",2); }
    /** Lato lungo in punti; 0 = niente anteprime. */
    static int lato(Context c){ int l=scelta(c); if(l<0) return 0; if(l>0) return l; android.graphics.Point p=new android.graphics.Point(); ((WindowManager)c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealSize(p); int m=Math.max(p.x,p.y); for(int k:new int[]{1600,2048,2560,3200}) if(m<=k) return k; return 3840; }
    /** Megabyte di una foto 3:2, misurati sui NEF della D750. */
    static float mega(int lato){ return lato*(float)lato*1.08e-6f; }
    private static File dir(Context c){ File f=new File(c.getNoBackupFilesDir(),"lavoro"); if(!f.isDirectory()&&!f.mkdir()) android.util.Log.w("PeppeRaw","cartella lavoro"); return f; }
    static File file(Context c,Uri u,int resa){ return new File(dir(c),Archivio.chiave(Cataloghi.vero(u))+"_"+resa+".prw"); }
    private static File[] tutte(Context c){ File[] f=dir(c).listFiles(); return f==null?new File[0]:f; }
    static long spazio(Context c){ long s=0; for(File f:tutte(c)) s+=f.length(); return s; }
    static int quante(Context c){ return tutte(c).length; }
    static void svuota(Context c){ for(File f:tutte(c)) if(!f.delete()) f.deleteOnExit(); }
    /** Tiene lo spazio sotto il limite, buttando quelle non aperte da più tempo. */
    static synchronized void limita(Context c,File salva){ File[] f=tutte(c); long s=0,max=giga(c)*1_000_000_000L; for(File x:f) s+=x.length(); if(s<=max) return; HashMap<File,Long> q=new HashMap<>(); for(File x:f) q.put(x,x.lastModified()); Arrays.sort(f,Comparator.comparing(q::get)); for(File x:f){ if(s<=max) break; if(x.equals(salva)) continue; long n=x.length(); if(x.delete()) s-=n; } }

    /** Apre la foto per lavorarci: dall'anteprima se c'è ed è ancora buona, altrimenti dal RAW, salvandola per la prossima volta. */
    static long apri(Context c,Uri u,String nome,int resa) throws IOException {
        int l=lato(c); if(l<=0||!Archivio.raw(nome)||"peppe".equals(u.getScheme())) return Archivio.apri(c,u,nome,resa); return apri(c,Cataloghi.vero(u),resa,l); }
    private static long apri(Context c,Uri u,int resa,int l) throws IOException { File a=file(c,u,resa);
        try(ParcelFileDescriptor o=c.getContentResolver().openFileDescriptor(u,"r")){ if(o==null) throw new IOException("File non raggiungibile");
            if(a.exists()) try(ParcelFileDescriptor p=ParcelFileDescriptor.open(a,ParcelFileDescriptor.MODE_READ_ONLY)){ long h=Motore.apriAnteprima(p.getFd(),o.getFd(),l); if(h!=0){ if(!a.setLastModified(System.currentTimeMillis())) android.util.Log.w("PeppeRaw","data"); return h; } }
            long h=Archivio.grezzo(c,u,o.getFd(),resa); if(resa>15&&Motore.rumoreDi(h)==0) return h; salva(c,a,h,o.getFd(),l); return h; }
    }
    private static void salva(Context c,File a,long h,int fd,int l){ File t=null; boolean ok=false; try{ t=File.createTempFile("nuova",".tmp",dir(c)); try(ParcelFileDescriptor p=ParcelFileDescriptor.open(t,ParcelFileDescriptor.MODE_WRITE_ONLY|ParcelFileDescriptor.MODE_TRUNCATE)){ ok=Motore.salvaAnteprima(h,l,fd,p.getFd()); } ok=ok&&Archivio.rinomina(t,a); }catch(IOException e){ android.util.Log.w("PeppeRaw","anteprima",e); } finally { if(!ok&&t!=null&&!t.delete()) t.deleteOnExit(); } if(ok){ String n=a.getName(); int q=n.lastIndexOf('_'); if(n.length()>q+6) /* con la riduzione AI ne resta una sola: le altre quantità si rifanno */ for(File x:tutte(c)) if(!x.equals(a)&&x.getName().startsWith(n.substring(0,q+1))&&x.getName().length()>q+6&&!x.delete()) x.deleteOnExit(); limita(c,a); } }
    static void sposta(Context c,Uri da,Uri a){ String k=Archivio.chiave(Cataloghi.vero(da))+"_",z=Archivio.chiave(Cataloghi.vero(a))+"_"; for(File f:tutte(c)) if(f.getName().startsWith(k)&&!Archivio.rinomina(f,new File(f.getParentFile(),z+f.getName().substring(k.length())))) android.util.Log.w("PeppeRaw","non spostato "+f); }
    /** Un'anteprima arrivata insieme al suo RAW: vale come se l'avesse preparata questo dispositivo, finché non si cambia grandezza. */
    static void adotta(Context c,Uri u,InputStream i) throws IOException { int l=lato(c); if(l<=0) return; File t=File.createTempFile("nuova",".tmp",dir(c)); boolean ok=false; try{ try(OutputStream o=new FileOutputStream(t)){ Libreria.copia(i,o); } int r=-1,ai=0; if(t.length()>300) try(RandomAccessFile f=new RandomAccessFile(t,"rw")){ byte[] b=new byte[4]; f.readFully(b); f.seek(28); if(b[0]=='P'&&b[1]=='R'&&b[2]=='A'&&b[3]=='W') { r=Integer.reverseBytes(f.readInt()); f.seek(152); ai=Math.max(0,Math.min(100,Integer.reverseBytes(f.readInt()))); } f.seek(24); f.writeInt(Integer.reverseBytes(l)); f.seek(40); f.writeLong(0); } if(r>=0&&r<3){ File a=file(c,u,r|ai<<4); ok=Archivio.rinomina(t,a); if(ok) limita(c,a); } } finally { if(!ok&&!t.delete()) t.deleteOnExit(); } }
    /** L'anteprima da portare su un altro dispositivo; se manca si prepara. */
    static File perPassaggio(Context c,Cataloghi.Foto f) throws IOException { int l=lato(c),r=Rumore.cod(c,f.uri,f.nome,Archivio.regola(c,f.uri)); if(l<=0) l=2560; File a=file(c,f.uri,r); long h=apri(c,f.uri,r,l); try{ if(!a.exists()){ float[] d=Motore.dati(h); int m=(int)Math.max(d[0],d[1])-1; try(ParcelFileDescriptor o=c.getContentResolver().openFileDescriptor(f.uri,"r")){ if(o!=null) salva(c,a,h,o.getFd(),Math.min(l,m)); } } if(!a.exists()) throw new IOException("anteprima non riuscita: controlla lo spazio libero"); return a; } finally { Motore.chiudi(h); } }
    /** C'è già ed è buona? Altrimenti la prepara. */
    private static void prepara(Context c,Archivio.Voce v) throws IOException { long h=apri(c,v.uri,v.nome,Rumore.cod(c,v.uri,v.nome,Archivio.regola(c,v.uri))); Motore.chiudi(h); }

    // ----- in sottofondo: mentre si lavora sulle prime si preparano le altre -----
    static boolean daSole(Context c){ return pr(c).getBoolean("daSole",true)&&lato(c)>0; }
    private static final ArrayDeque<Archivio.Voce> coda=new ArrayDeque<>(); private static boolean gira; private static int serie,serieFatte,turno; /** Chi sta aprendo una foto ha la precedenza. */ static volatile int davanti;
    private static boolean manca(Context c,Archivio.Voce v){ return v.zip==null&&Archivio.raw(v.nome)&&!"peppe".equals(v.uri.getScheme())&&!file(c,v.uri,Rumore.cod(c,v.uri,v.nome,Archivio.regola(c,v.uri))).exists(); }
    /** Le foto vicine a quella aperta, prima di tutte le altre in attesa. */
    static void vicine(Context c,List<Archivio.Voce> l){ if(!daSole(c)) return; Context a=c.getApplicationContext(); synchronized(coda){ for(int i=l.size()-1;i>=0;i--){ Archivio.Voce v=l.get(i); coda.removeIf(x->x.uri.equals(v.uri)); coda.addFirst(v); } while(coda.size()>5000) coda.removeLast(); } gira(a); }
    /** Dopo l'importazione: tutte, con la notifica. Non più di quante ne stanno nello spazio scelto. */
    static void tutteInSottofondo(Activity a,List<Archivio.Voce> l){ List<Archivio.Voce> r=raw(l); int max=(int)(giga(a)*950/mega(lato(a))); if(r.size()>max) r=r.subList(0,Math.max(1,max)); if(r.isEmpty()) return; synchronized(coda){ if(serie==serieFatte) serie=serieFatte=0; serie+=r.size(); coda.addAll(r); } if(Lavoro.libero()||Lavoro.mio(turno)) turno=Lavoro.inizia(a,"Preparo le anteprime",serie,Anteprime::fermaSottofondo); Ui.toast(a,"Preparo le anteprime in sottofondo: intanto puoi lavorare"); gira(a.getApplicationContext()); }
    /** Quante sono pronte e quante in tutto, mentre lavora; null se è fermo. */
    static int[] avanzamento(){ synchronized(coda){ return gira&&serie>1?new int[]{Math.min(serieFatte,serie),serie}:null; } }
    /** Aprendo una griglia: prepara quelle che mancano, se è acceso «da sole» e se c'è posto. Restituisce un avviso da mostrare una volta, oppure null. */
    static String daGriglia(Activity a,List<Archivio.Voce> l){ if(!daSole(a)||inAttesa()>0) return null; Context c=a.getApplicationContext(); ArrayList<Archivio.Voce> v=new ArrayList<>(); File[] f=tutte(c); HashSet<String> ci=new HashSet<>(); for(File x:f) ci.add(x.getName().substring(0,Math.max(0,x.getName().lastIndexOf('_')))); int max=(int)(giga(c)*950/mega(lato(c)))-f.length; for(Archivio.Voce x:l){ if(v.size()>=max) break; if(x.zip==null&&Archivio.raw(x.nome)&&!"peppe".equals(x.uri.getScheme())){ String k=Archivio.chiave(Cataloghi.vero(x.uri)); if(!ci.contains(k)) v.add(x); } } if(v.isEmpty()) return null; long serve=(long)(v.size()*mega(lato(c))*1e6),libero=c.getNoBackupFilesDir().getUsableSpace(); if(libero-serve<1_000_000_000L){ return pr(c).getLong("avviso",0)>System.currentTimeMillis()-86400_000L?null:avvisato(c,"Per preparare "+v.size()+" anteprime servono "+gb(serve)+" e nel telefono "+(libero<1_000_000_000L?"è rimasto solo ":"sono rimasti ")+gb(libero)+". Non le preparo da solo: libera spazio, oppure scegli una grandezza minore in «Anteprime di lavoro»."); } tutteInSottofondo(a,v); return null; }
    private static String avvisato(Context c,String s){ pr(c).edit().putLong("avviso",System.currentTimeMillis()).apply(); return s; }
    static void fermaSottofondo(){ synchronized(coda){ coda.clear(); serie=serieFatte=0; } }
    /** Lascia perdere quelle in attesa e aspetta che finisca quella in corso. */
    static void ferma(Context c,long ms){ fermaSottofondo(); long f=SystemClock.uptimeMillis()+ms; while(inAttesa()>0&&SystemClock.uptimeMillis()<f) SystemClock.sleep(30); if(inAttesa()==0&&Lavoro.mio(turno)) Lavoro.fine(c); }
    /** L'anteprima c'è già: la foto si apre subito. */
    static boolean pronta(Context c,Archivio.Voce v){ if(v.zip!=null||!Archivio.raw(v.nome)||lato(c)<=0) return false; for(int i=0;i<3;i++) if(file(c,v.uri,i).exists()) return true; return v.lavorata&&file(c,v.uri,Rumore.cod(c,v.uri,v.nome,Archivio.regola(c,v.uri))).exists(); }
    /** Avvisata a ogni anteprima finita, dal filo dell'interfaccia. */
    static java.util.function.Consumer<Uri> finita; private static void detta(Uri u){ new Handler(Looper.getMainLooper()).post(()->{ if(finita!=null) finita.accept(u); }); }
    static int inAttesa(){ synchronized(coda){ return coda.size()+(gira?1:0); } }
    private static void gira(Context c){ synchronized(coda){ if(gira) return; gira=true; } Fili.FONDO.execute(()->{ for(;;){ Archivio.Voce v; synchronized(coda){ v=coda.pollFirst(); if(v==null){ gira=false; serie=serieFatte=0; break; } } while(davanti>0) SystemClock.sleep(150); try{ Regola r=Archivio.regola(c,v.uri); boolean m=manca(c,v); if(m||r.serveIA()&&Archivio.raw(v.nome)&&!Archivio.scontornata(c,v.uri,r)){ long h=apri(c,v.uri,v.nome,Rumore.cod(c,v.uri,v.nome,r)); try{ if(r.serveIA()) Archivio.prepara(c,v.uri,h,r,0); } finally { Motore.chiudi(h); } } }catch(Throwable e){ android.util.Log.w("PeppeRaw","in sottofondo",e); if(e instanceof OutOfMemoryError) fermaSottofondo(); } detta(v.uri); synchronized(coda){ if(serieFatte<serie) serieFatte++; } if(Lavoro.mio(turno)) Lavoro.passo(serieFatte,Math.max(2,serie)); } new Handler(Looper.getMainLooper()).post(()->{ if(Lavoro.mio(turno)) Lavoro.fine(c); }); }); }

    // ----- preparazione in serie, come all'importazione -----
    static List<Archivio.Voce> raw(List<Archivio.Voce> l){ ArrayList<Archivio.Voce> o=new ArrayList<>(); for(Archivio.Voce v:l) if(Archivio.raw(v.nome)) o.add(v); return o; }
    static void prepara(Activity a,List<Archivio.Voce> tutte){ prepara(a,tutte,()->{}); }
    static void prepara(Activity a,List<Archivio.Voce> tutte,Runnable poi){ if(lato(a)<=0){ Ui.avviso(a,"Anteprime spente","Scegli prima una grandezza in «Anteprime di lavoro»."); return; } List<Archivio.Voce> vv=raw(tutte); if(vv.isEmpty()){ Ui.toast(a,"Servono solo per i RAW"); return; }
        LinearLayout l=Ui.col(a); int m=Ui.dp(a,22); l.setPadding(m,m,m,m); TextView t=Ui.testo(a,"Preparo…",15,Ui.TESTO); ProgressBar b=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal); b.setMax(vv.size()); l.addView(t); l.addView(b,Ui.m(a,Ui.lp(Ui.MP,Ui.WC,0),0,12,0,0)); boolean[] stop={false}; AlertDialog d=new AlertDialog.Builder(a).setTitle("Anteprime di lavoro").setView(l).setCancelable(false).setNegativeButton("Ferma",(x,i)->stop[0]=true).show(); Lavoro.inizia(a,"Preparo le anteprime",vv.size(),()->stop[0]=true); a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Fili.ESPORTA.execute(()->{ int ok=0; String er=null; for(int i=0;i<vv.size()&&!stop[0]&&!a.isDestroyed();i++){ Archivio.Voce v=vv.get(i); final int n=i; Lavoro.passo(n,vv.size()); a.runOnUiThread(()->{ t.setText(v.nome+(vv.size()>1?"  ("+(n+1)+" di "+vv.size()+")":"")); b.setProgress(n); }); try{ prepara(a,v); ok++; detta(v.uri); }catch(Throwable e){ er=v.nome+": "+(e instanceof OutOfMemoryError?"memoria insufficiente":e.getMessage()); } }
            final int f=ok; final String err=er; a.runOnUiThread(()->{ Lavoro.fine(a,f==1?"1 anteprima pronta":f+" anteprime pronte"); a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); if(a.isDestroyed()) return; d.dismiss(); if(err!=null) Ui.avviso(a,f+" anteprime pronte","Da guardare: "+err); else Ui.toast(a,f==1?"1 anteprima pronta":f+" anteprime pronte"); poi.run(); }); }); }

    // ----- scelte -----
    private static String mb(float x){ return x<10?String.format(Locale.ITALY,"%.1f MB",x):Math.round(x)+" MB"; }
    private static String gb(long b){ return b<1_000_000_000L?mb(b/1e6f):String.format(Locale.ITALY,"%.1f GB",b/1e9); }
    private static String detto(Context c){ int l=lato(c); if(l<=0) return "Ogni volta si sviluppa il RAW intero: apre più lentamente, ma non occupa spazio."; int n=(int)(giga(c)*1000/mega(l)); return l+" punti sul lato lungo, circa "+mb(mega(l))+" a foto: in "+giga(c)+" GB ne stanno circa "+(n>=100?Math.round(n/50f)*50:n)+"."; }
    /** Dopo l'importazione: decide chi usa l'app. */
    static void proponi(Activity a,List<Archivio.Voce> l){ int n=raw(l).size(); if(n<1||lato(a)<=0) return; if(daSole(a)){ tutteInSottofondo(a,l); return; } if(n<2) return; LinearLayout w=Ui.col(a); int m=Ui.dp(a,20); w.setPadding(m,Ui.dp(a,6),m,0); w.addView(Ui.nota(a,"Sono "+n+" RAW nuovi. Se le preparo adesso, dopo si aprono subito. Altrimenti ognuna si prepara la prima volta che la apri.")); w.addView(Ui.sezione(a,"Quanto grandi?")); int k=0; for(int i=0;i<LATI.length;i++) if(LATI[i]==scelta(a)) k=i; TextView t=Ui.nota(a,""); Runnable mo=()->t.setText(lato(a)+" punti sul lato lungo: circa "+mb(mega(lato(a)))+" a foto, "+gb((long)(n*mega(lato(a))*1e6))+" in tutto."); w.addView(Ui.opzioni(a,Arrays.copyOf(NOMI,LATI.length-1),k,i->{ scegli(a,LATI[i]); mo.run(); })); mo.run(); w.addView(t); ScrollView z=new ScrollView(a); z.addView(w); new AlertDialog.Builder(a).setTitle("Preparo le anteprime?").setView(z).setPositiveButton("Prepara",(d,i)->prepara(a,l)).setNegativeButton("Dopo",null).show(); }
    /** vista: le foto mostrate nella griglia, da preparare tutte insieme se si vuole. */
    static void scelte(Activity a,Runnable fine,List<Archivio.Voce> vista){ LinearLayout l=Ui.col(a); int m=Ui.dp(a,20); l.setPadding(m,Ui.dp(a,8),m,0); final int prima=scelta(a); TextView t=Ui.nota(a,detto(a)),s=Ui.nota(a,"");
        l.addView(Ui.nota(a,"Regoli una copia ridotta del RAW, che si riapre subito. Il RAW intero si carica quando ingrandisci e quando esporti.")); l.addView(Ui.interruttore(a,"Preparale da sole, in sottofondo",pr(a).getBoolean("daSole",true),x->{ pr(a).edit().putBoolean("daSole",x).apply(); if(!x) fermaSottofondo(); })); l.addView(Ui.sezione(a,"Grandezza")); int k=0; for(int i=0;i<LATI.length;i++) if(LATI[i]==prima) k=i; l.addView(Ui.opzioni(a,NOMI,k,i->{ scegli(a,LATI[i]); t.setText(detto(a)); })); l.addView(t); l.addView(Ui.sezione(a,"Spazio massimo")); String[] g=new String[GIGA.length]; int q=1; for(int i=0;i<g.length;i++){ g[i]=GIGA[i]+" GB"; if(GIGA[i]==giga(a)) q=i; } l.addView(Ui.opzioni(a,g,q,i->{ pr(a).edit().putInt("giga",GIGA[i]).apply(); t.setText(detto(a)); }));
        Runnable conta=()->{ int n=quante(a); s.setText(n==0?"Ora non ce ne sono.":(n==1?"Ora ce n'è 1, occupa ":"Ora ce ne sono "+n+", occupano ")+gb(spazio(a))+". Quando lo spazio finisce, se ne vanno quelle che non apri da più tempo."); }; conta.run(); l.addView(s); AlertDialog[] dd=new AlertDialog[1]; int nv=vista==null?0:raw(vista).size(); if(nv>0){ ArrayList<Archivio.Voce> fv=new ArrayList<>(vista); l.addView(Ui.bottone(a,nv==1?"Prepara la foto in vista":"Prepara le "+nv+" foto in vista",false,()->{ dd[0].dismiss(); if(daSole(a)) tutteInSottofondo(a,fv); else prepara(a,fv); }),Ui.m(a,Ui.lp(Ui.MP,Ui.WC,0),0,6,0,0)); } l.addView(Ui.bottone(a,"Svuota le anteprime",false,()->{ svuota(a); conta.run(); Ui.toast(a,"Svuotate. Foto e regolazioni non sono state toccate"); }),Ui.m(a,Ui.lp(Ui.MP,Ui.WC,0),0,6,0,6)); ScrollView z=new ScrollView(a); z.addView(l);
        AlertDialog d=new AlertDialog.Builder(a).setTitle("Anteprime di lavoro").setView(z).setPositiveButton("Fatto",null).create(); dd[0]=d; d.setOnDismissListener(x->{ Context c=a.getApplicationContext(); Fili.ESPORTA.execute(()->limita(c,null)); if(fine!=null&&prima!=scelta(a)) fine.run(); }); d.show(); }
}
