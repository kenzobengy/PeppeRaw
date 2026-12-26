package it.pepperaw;

import android.content.*;
import android.net.Uri;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** Il catalogo in un file solo (.peppecat, dentro è uno ZIP): si porta su un altro dispositivo, ci si lavora e si riporta indietro. */
final class Passaggio {
    private Passaggio(){}
    static final int MODIFICHE=0,ANTEPRIME=1,ORIGINALI=2,SOLO_ORIGINALI=3; static final String EST=".peppecat";
    static boolean file(String n){ return n!=null&&n.toLowerCase(Locale.ROOT).replaceAll("( ?\\(\\d+\\))","").contains(EST); }
    /** Ciò che cambia lavorando una foto. */
    static final class Stato { String regola=""; int stelle; TreeSet<String> album=new TreeSet<>();
        static Stato di(Context c,Cataloghi.Foto f){ Stato s=new Stato(); Regola r=Archivio.regola(c,f.uri); s.regola=r.toccata()?r.json():""; s.stelle=Archivio.stelle(c,f.uri); s.album.addAll(f.album); return s; }
        String impronta(){ return Archivio.impronta(regola+"|"+stelle+"|"+album); }
        void metti(Context c,Cataloghi.Foto f){ Archivio.salva(c,f.uri,Regola.da(regola.isEmpty()?null:regola)); Archivio.stelle(c,f.uri,stelle); f.album.clear(); f.album.addAll(album); } }
    static final class Contesa { Cataloghi.Foto foto; Stato qui,file; final ArrayList<String> storia=new ArrayList<>(); /** Vale la versione scelta; l'altra risulta superata, anche per l'altro dispositivo. */ void decidi(Context c,boolean delFile){ foto.passato(storia); foto.passato(List.of(qui.impronta(),file.impronta())); if(delFile) file.metti(c,foto); } }
    static final class Esito { Cataloghi.Cat cat; int nuove,cambiate,mancano; final ArrayList<Contesa> contese=new ArrayList<>(); String errore; }
    static class Fermato extends IOException { Fermato(){ super("Fermato"); } }

    /** Peso previsto in byte. */
    static long peso(Context c,List<Cataloghi.Foto> ff,int cosa){ int l=Anteprime.lato(c); if(l<=0) l=2560; long s=3000L*ff.size(); if(cosa==MODIFICHE) return s; for(Cataloghi.Foto f:ff) { boolean r=Archivio.raw(f.nome)&&!f.soloAnteprima(); s+=f.soloAnteprima()?Cataloghi.ricevuta(c,f.uri).length():(cosa>=ORIGINALI||!r?f.dim:0)+(r&&cosa!=SOLO_ORIGINALI?(long)(Anteprime.mega(l)*1e6):0); } return s; }
    /** Scrive il file; restituisce le foto che non è riuscito a mettere, null se nessuna. */
    /** solo: l'album da mandare senza il resto dell'albero, null per l'albero intero. */
    static String scrivi(Context c,Cataloghi.Cat k,String solo,List<Cataloghi.Foto> l,int cosa,OutputStream fuori,Cataloghi.Passo p) throws Exception {
        TreeSet<String> sf=new TreeSet<>(); String er=null; int no=0;
        try(ZipOutputStream z=new ZipOutputStream(new BufferedOutputStream(fuori,1<<17))){ z.setLevel(Deflater.BEST_SPEED); JSONObject o=solo==null?Cataloghi.json(k,l):Cataloghi.solo(k,solo,l); JSONArray a=o.getJSONArray("foto"); boolean co=false; for(Cataloghi.Foto f:l) co|=!f.soloAnteprima()&&Archivio.raw(f.nome); if(co&&cosa==ORIGINALI) o.put("coppia",true); for(int i=0;i<l.size();i++){ Cataloghi.Foto f=l.get(i); Stato s=Stato.di(c,f); f.passato(List.of(s.impronta())); JSONObject x=a.getJSONObject(i); x.remove("u"); x.put("h",new JSONArray(f.storia)).put("s",s.stelle).put("r",s.regola); if(!s.regola.isEmpty()){ String q=Regola.da(s.regola).sfondo; if(q!=null&&!q.isEmpty()) sf.add(q); } }
            voce(z,"catalogo.json",w->w.write(o.toString().getBytes("UTF-8"))); for(String n:sf){ File g=Archivio.fileSfondo(c,n); if(g.exists()) voce(z,"sfondi/"+n,w->copia(g,w)); }
            if(cosa!=MODIFICHE){ z.setLevel(Deflater.NO_COMPRESSION); int i=0; for(Cataloghi.Foto f:l){ if(!p.a(i++,l.size(),f.nome)) throw new Fermato(); String q=Archivio.impronta(f.chiave()); try{ if(f.soloAnteprima()){ File g=Cataloghi.ricevuta(c,f.uri); if(!g.exists()) throw new IOException("anteprima persa"); voce(z,"anteprime/"+q,w->copia(g,w)); } else if(cosa>=ORIGINALI||!Archivio.raw(f.nome)){ long n=Cataloghi.lunga(c,f.uri); if(n<=0) throw new IOException("originale non raggiungibile"); voce(z,"originali/"+q,Cataloghi.da(c,f.uri)); if(cosa==ORIGINALI&&Archivio.raw(f.nome)){ File g=null; try{ g=Anteprime.perPassaggio(c,f); }catch(IOException e){ android.util.Log.w("PeppeRaw","senza anteprima "+f.nome,e); } if(g!=null){ final File h=g; voce(z,"anteprime/"+q,w->copia(h,w)); } } } else { File g=Anteprime.perPassaggio(c,f); voce(z,"anteprime/"+q,w->copia(g,w)); } }catch(Fuori e){ throw e.vero; }catch(Exception|OutOfMemoryError e){ if(Cataloghi.pieno(e)) throw e; no++; if(er==null) er=f.nome+": "+Cataloghi.motivo(e); } } }
            voce(z,"fine",w->w.write(1));
        }
        Cataloghi.salva(c,k); return no==0?null:(no==1?"1 foto è rimasta fuori. ":no+" foto sono rimaste fuori. ")+er; }
    /** Il file di arrivo non si scrive più: inutile continuare. */
    private static final class Fuori extends RuntimeException { final IOException vero; Fuori(IOException e){ vero=e; } }
    private static void voce(ZipOutputStream z,String n,Libreria.Scrivi s) throws IOException { z.putNextEntry(new ZipEntry(n)); OutputStream w=new OutputStream(){ @Override public void write(int b){ write(new byte[]{(byte)b},0,1); } @Override public void write(byte[] b,int o,int k){ try{ z.write(b,o,k); }catch(IOException e){ throw new Fuori(e); } } }; try{ s.a(w); }catch(Fuori e){ if(n.startsWith("catalogo")||n.startsWith("sfondi")) throw e.vero; throw e; } finally { try{ z.closeEntry(); }catch(IOException e){ android.util.Log.w("PeppeRaw","zip",e); } } }
    private static void copia(File g,OutputStream o) throws IOException { try(InputStream i=new FileInputStream(g)){ Libreria.copia(i,o); } }

    /** Legge il file: aggiunge ciò che manca, aggiorna ciò che è cambiato solo di là. Le foto cambiate da tutte e due le parti restano da decidere. */
    /** Cosa c'è nel file, senza toccare niente. */
    static Cataloghi.Cat guarda(InputStream dentro) throws Exception { ZipInputStream z=new ZipInputStream(new BufferedInputStream(dentro,1<<16)); try{ return Cataloghi.leggi(testa(z)); }catch(EOFException e){ throw new IOException(Busta.MONCO); } }
    private static JSONObject testa(ZipInputStream z) throws Exception { ZipEntry t=z.getNextEntry(); if(t==null||!t.getName().equals("catalogo.json")) throw new IOException("Non è un catalogo di PeppeRaw."); ByteArrayOutputStream b=new ByteArrayOutputStream(); Libreria.copia(z,b); JSONObject o=new JSONObject(b.toString("UTF-8")); if(o.optInt("v")>1) throw new IOException("Il catalogo viene da una versione più nuova: aggiorna PeppeRaw."); return o; }
    /** in: catalogo e album di qui dove metterlo; null = com'è arrivato, o aggiornando quello che c'è già. usa: tenere le anteprime arrivate insieme ai RAW. */
    static Esito leggi(Context c,InputStream dentro,CataloghiUI.Posto in,boolean usa,Cataloghi.Passo p) throws Exception { Esito e=new Esito(); try{ return leggi(c,dentro,in,usa,p,e); }catch(Exception x){ synchronized(Cataloghi.class){ if(in==null&&e.cat!=null&&e.cat.foto.isEmpty()) Cataloghi.togli(c,e.cat); } if(x instanceof EOFException) throw new IOException(Busta.MONCO); throw x; } }
    private static Esito leggi(Context c,InputStream dentro,CataloghiUI.Posto in,boolean usa,Cataloghi.Passo p,Esito e) throws Exception { try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(dentro,1<<17))){ ZipEntry t; boolean finito=false; JSONObject o=testa(z); boolean solo=o.optBoolean("solo"); Cataloghi.Cat k=Cataloghi.leggi(o); JSONArray a=o.getJSONArray("foto");
            HashMap<String,Archivio.Voce> qui=new HashMap<>(); for(Archivio.Voce v:Libreria.elenco(c)) qui.put(v.nome+"|"+v.dim,v);
            Cataloghi.Cat m; ArrayList<Cataloghi.Foto> mie=new ArrayList<>(); HashMap<String,Cataloghi.Foto> attese=new HashMap<>(); HashMap<String,Stato> stati=new HashMap<>(); HashMap<String,ArrayList<String>> storie=new HashMap<>();
            synchronized(Cataloghi.class){ m=Cataloghi.uno(c,in!=null?in.cat:k.id); if(m==null&&in!=null) throw new IOException("Il catalogo scelto non c'è più."); if(m==null){ m=Cataloghi.nuovo(c,k.id,k.nome); m.riservato=k.riservato; } for(Cataloghi.Album x:k.album){ Cataloghi.Album y=m.album(x.id); if(y==null){ if(in!=null&&x.padre.isEmpty()) x.padre=in.album; m.album.add(x); } else if(in==null){ y.nome=x.nome; if(!solo||!x.padre.isEmpty()) y.padre=x.padre; } } Cataloghi.ordina(m); }
            for(int i=0;i<a.length();i++){ JSONObject x=a.getJSONObject(i); Stato s=new Stato(); s.regola=x.optString("r"); if(!s.regola.isEmpty()) s.regola=Regola.da(s.regola).json(); s.stelle=x.optInt("s"); JSONArray q=x.optJSONArray("a"); for(int j=0;q!=null&&j<q.length();j++) s.album.add(q.getString(j)); String ch=x.getString("n")+"|"+x.getLong("d"),suo=s.impronta(); ArrayList<String> st=new ArrayList<>(); q=x.optJSONArray("h"); for(int j=0;q!=null&&j<q.length();j++) st.add(q.getString(j)); storie.put(ch,st); Cataloghi.Foto f=m.foto.get(ch); Archivio.Voce v=qui.get(ch); if(in!=null){ boolean sta=false; for(String z1:s.album) sta|=m.album(z1)!=null; if(!sta&&!in.album.isEmpty()) s.album.add(in.album); }
                if(f==null){ f=new Cataloghi.Foto(); f.nome=x.getString("n"); f.dim=x.getLong("d"); f.data=x.optLong("t"); f.uri=v!=null?v.uri:Cataloghi.uriRicevuta(ch); attese.put(Archivio.impronta(ch),f); stati.put(ch,s); mie.add(f); continue; }
                if(f.soloAnteprima()&&v!=null) Cataloghi.cambia(c,f.uri,v.uri); if(f.soloAnteprima()) attese.put(Archivio.impronta(ch),f); Stato t0=Stato.di(c,f); String mio=t0.impronta(); if(mio.equals(suo)){ f.passato(st); continue; } if(st.contains(mio)){ if(in!=null) s.album.addAll(f.album); s.metti(c,f); f.passato(st); e.cambiate++; continue; } if(f.storia.contains(suo)) continue; Contesa w=new Contesa(); w.foto=f; w.qui=t0; w.file=s; w.storia.addAll(st); e.contese.add(w); }
            Cataloghi.salva(c,m); e.cat=m; int fatte=0; HashSet<String> viste=new HashSet<>();
            while((t=z.getNextEntry())!=null){ String n=t.getName(); int g=n.indexOf('/'); if(n.equals("fine")) finito=true; if(g<0) continue; String tipo=n.substring(0,g),q=n.substring(g+1); if(tipo.equals("sfondi")){ if(q.matches("s\\d+\\.jpg")){ File f=Archivio.fileSfondo(c,q); if(!f.exists()) su(f,z); } continue; } Cataloghi.Foto f=attese.get(q); if(f==null) continue; if(viste.add(q)) fatte++; if(!p.a(fatte-1,Math.max(attese.size(),fatte),f.nome)) throw new Fermato(); boolean riceve=f.soloAnteprima();
                if(tipo.equals("anteprime")){ File d=Cataloghi.ricevuta(c,Cataloghi.uriRicevuta(f.chiave())); if(riceve&&!d.exists()){ su(d,z); if(d.length()<300&&!d.delete()) d.deleteOnExit(); } else if(!riceve&&usa) Anteprime.adotta(c,f.uri,z); }
                else if(tipo.equals("originali")&&riceve){ Uri v=f.uri,u; if(m.riservato) try{ u=Cataloghi.nascondi(c,f.nome,f.dim,w->Libreria.copia(z,w)); }catch(ZipException x){ throw x; }catch(IOException x){ if(Cataloghi.pieno(x)) throw x; continue; } else { u=Libreria.nuova(c,f.nome,Libreria.IMPORTATE,w->Libreria.copia(z,w)); if(Cataloghi.lunga(c,u)!=f.dim){ c.getContentResolver().delete(u,null,null); continue; } } if(m.foto.containsKey(f.chiave())) Cataloghi.cambia(c,v,u); f.uri=u; } }
            if(!finito) throw new IOException(Busta.MONCO);
            synchronized(Cataloghi.class){ for(Cataloghi.Foto f:mie){ if(f.soloAnteprima()&&!Cataloghi.ricevuta(c,f.uri).exists()){ e.mancano++; continue; } Stato s=stati.get(f.chiave()); Stato t0=Stato.di(c,f); t0.album=new TreeSet<>(s.album); m.foto.put(f.chiave(),f); if((!t0.regola.isEmpty()||t0.stelle!=0)&&!t0.impronta().equals(s.impronta())){ f.album.addAll(s.album); Contesa w=new Contesa(); w.foto=f; w.qui=t0; w.file=s; w.storia.addAll(storie.get(f.chiave())); e.contese.add(w); } else { s.metti(c,f); f.passato(storie.get(f.chiave())); } e.nuove++; } Cataloghi.salva(c,m); } return e; } }
    private static void su(File f,InputStream i) throws IOException { File t=new File(f.getPath()+".tmp"); boolean ok=false; try{ try(OutputStream o=new FileOutputStream(t)){ Libreria.copia(i,o); } ok=t.renameTo(f); if(!ok) throw new IOException("Anteprima non salvata"); } finally { if(!ok&&t.exists()&&!t.delete()) t.deleteOnExit(); } }
}
