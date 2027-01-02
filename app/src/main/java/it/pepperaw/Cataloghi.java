package it.pepperaw;

import android.content.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.util.*;
import org.json.*;

/** Cataloghi, album e sotto-album. Le foto restano dove sono: qui c'è solo l'elenco. In quelli riservati, invece, le foto stanno dentro FotoLuce. */
final class Cataloghi {
    private Cataloghi(){}
    /** Foto riconosciuta da nome e dimensione, così la si ritrova anche su un altro dispositivo. "storia": impronte degli stati già scambiati, dal più vecchio. */
    static final class Foto { Uri uri; String nome; /** Sul computer: dove stava prima di entrare nel catalogo. Non esce mai da questo dispositivo. */ String da=""; /** Lasciata apposta fuori dal catalogo anche se l'album è riservato. */ boolean fuori; final LinkedHashSet<String> storia=new LinkedHashSet<>(); void passato(Collection<String> s){ storia.addAll(s); while(storia.size()>30) storia.remove(storia.iterator().next()); } long dim,data; final TreeSet<String> album=new TreeSet<>(); String base(){ return nome+"|"+dim; } String segno(){ return uri.getFragment(); } String chiave(){ return segno()==null?base():base()+"#"+segno(); } /** Versione arrivata da un altro dispositivo, accanto alla propria: stesso file, regolazioni sue. */ boolean variante(){ return versione(uri); } /** Copia fatta apposta, col suo sviluppo: stesso file. */ boolean copia(){ return segno()!=null&&segno().startsWith(COPIA); } /** Di una versione arrivata: la chiave della mia. */ String mia(){ int i=segno().indexOf('.'); return i<0?base():base()+"#"+segno().substring(i+1); } boolean soloAnteprima(){ return "peppe".equals(uri.getScheme()); } }
    static final class Album { String id,nome,padre=""; /** La foto scelta come copertina: la sua chiave, o vuoto. */ String copertina=""; boolean riservato; boolean confronto(){ return id.startsWith(CFR); } }
    static final String CFR="cfr",COPIA="cp";
    static boolean versione(Uri u){ return u.getFragment()!=null&&u.getFragment().startsWith(CFR); } static boolean copia(Uri u){ return u.getFragment()!=null&&u.getFragment().startsWith(COPIA); }
    /** L'indirizzo del file, senza il segno della versione. */
    static Uri vero(Uri u){ return u.getFragment()==null?u:u.buildUpon().fragment(null).build(); }
    static Uri come(Uri file,Uri segno){ return segno.getFragment()==null?file:file.buildUpon().fragment(segno.getFragment()).build(); }
    static final class Cat { String id,nome; boolean riservato; /** Nel file ricevuto ci sono RAW e anteprime insieme. */ boolean coppia; final ArrayList<Album> album=new ArrayList<>(); final LinkedHashMap<String,Foto> foto=new LinkedHashMap<>();
        Album album(String i){ for(Album a:album) if(a.id.equals(i)) return a; return null; }
        ArrayList<Album> figli(String p){ ArrayList<Album> l=new ArrayList<>(); for(Album a:album) if(a.padre.equals(p)) l.add(a); l.sort((a,b)->a.nome.compareToIgnoreCase(b.nome)); return l; }
        /** L'album e tutti quelli sotto. */
        HashSet<String> ramo(String i){ HashSet<String> s=new HashSet<>(); s.add(i); for(Album a:figli(i)) s.addAll(ramo(a.id)); return s; }
        String percorso(String i){ Album a=album(i); return a==null?nome:percorso(a.padre)+" › "+a.nome; }
        /** Riservato lui, un album che lo contiene o tutto il catalogo. */
        boolean segreto(String i){ if(riservato) return true; for(Album a=album(i);a!=null;a=album(a.padre)) if(a.riservato) return true; return false; }
        /** Basta un album riservato: la foto è riservata dappertutto. */
        boolean segreta(Foto f){ return riservato||basiSegrete().contains(f.base()); }
        private HashSet<String> basiSegrete(){ HashSet<String> s=new HashSet<>(); for(Foto f:foto.values()) for(String a:f.album) if(segreto(a)){ s.add(f.base()); break; } return s; }
        boolean haSegreti(){ if(riservato) return true; for(Album a:album) if(a.riservato) return true; return false; }
        /** Quelle che si possono vedere adesso. */
        ArrayList<Foto> visibili(String i){ ArrayList<Foto> l=dentro(i); if(!Blocco.aperto()){ Set<Uri> s=segrete(null); if(!s.isEmpty()) l.removeIf(f->s.contains(vero(f.uri))); } return l; }
        int quante(String i){ return visibili(i).size(); }
        /** Sta in un album che c'è davvero? */
        boolean sistemata(Foto f){ for(String a:f.album) if(album(a)!=null) return true; return false; }
        /** Le foto di un album e dei suoi sotto-album; "" = tutte. */
        ArrayList<Foto> dentro(String i){ if(i.isEmpty()){ ArrayList<Foto> l=new ArrayList<>(foto.values()); l.removeIf(Foto::variante); return l; } HashSet<String> r=ramo(i); ArrayList<Foto> l=new ArrayList<>(); for(Foto f:foto.values()) for(String a:f.album) if(r.contains(a)){ l.add(f); break; } return l; } }

    private static ArrayList<Cat> tutti;
    private static File dir(Context c,String n){ File f=new File(n.equals("cataloghi")?c.getFilesDir():c.getNoBackupFilesDir(),n); if(!f.isDirectory()&&!f.mkdir()) android.util.Log.w("PeppeRaw","cartella "+n); return f; }
    static String id(){ return Long.toString(System.currentTimeMillis(),36)+Integer.toString(new Random().nextInt(46656),36); }
    static synchronized ArrayList<Cat> elenco(Context c){ if(tutti==null){ tutti=new ArrayList<>(); File[] f=dir(c,"cataloghi").listFiles((d,n)->n.endsWith(".json")); if(f!=null) for(File x:f) try{ tutti.add(leggi(new JSONObject(Archivio.leggi(x)))); }catch(Exception e){ android.util.Log.w("PeppeRaw","catalogo "+x,e); } } ArrayList<Cat> l=new ArrayList<>(tutti); String ru=Rullino.id(c); l.sort((a,b)->a.id.equals(ru)!=b.id.equals(ru)?(a.id.equals(ru)?-1:1):a.nome.compareToIgnoreCase(b.nome)); return l; }
    static Cat uno(Context c,String id){ for(Cat k:elenco(c)) if(k.id.equals(id)) return k; return null; }
    static synchronized void scorda(){ tutti=null; }
    static Cat nuovo(Context c,String nome){ return nuovo(c,id(),nome); }
    static synchronized Cat nuovo(Context c,String id,String nome){ elenco(c); Cat k=new Cat(); k.id=id; k.nome=nome; tutti.add(k); salva(c,k); return k; }
    static synchronized Album nuovoAlbum(Context c,Cat k,String padre,String nome){ Album a=new Album(); a.id=id(); a.nome=nome; a.padre=padre==null?"":padre; k.album.add(a); salva(c,k); return a; }
    static synchronized void salva(Context c,Cat k){ try{ Archivio.scrivi(new File(dir(c,"cataloghi"),k.id+".json"),json(k).toString()); }catch(JSONException e){ android.util.Log.w("PeppeRaw","catalogo",e); } }
    /** Toglie il catalogo dall'elenco: le foto non si toccano. */
    static synchronized void togli(Context c,Cat k){ elenco(c); tutti.remove(k); File f=new File(dir(c,"cataloghi"),k.id+".json"); if(!f.delete()) android.util.Log.w("PeppeRaw","catalogo non tolto"); pulisci(c); }
    /** Toglie l'album e i suoi sotto-album; le foto restano nel catalogo. */
    static synchronized void togliAlbum(Context c,Cat k,String id){ HashSet<String> r=k.ramo(id); k.foto.values().removeIf(f->{ boolean v=f.variante()&&!Collections.disjoint(f.album,r); if(v) Archivio.scorda(c,f.uri); return v; }); k.album.removeIf(a->r.contains(a.id)); for(Foto f:k.foto.values()) f.album.removeAll(r); salva(c,k); }
    /** Fotografia di album, foto e riservati di un catalogo: a chiamarla torna com'era. Le foto nel frattempo spostate restano dove sono arrivate. */
    static Runnable ricorda(Cat k){ boolean r=k.riservato; ArrayList<Album> al=new ArrayList<>(k.album); ArrayList<Object[]> st=new ArrayList<>(); for(Album a:al) st.add(new Object[]{a.padre,a.riservato}); LinkedHashMap<String,Foto> ff=new LinkedHashMap<>(k.foto); HashMap<Foto,TreeSet<String>> dove=new HashMap<>(); for(Foto f:ff.values()) dove.put(f,new TreeSet<>(f.album)); return ()->{ k.riservato=r; k.album.clear(); k.album.addAll(al); for(int i=0;i<al.size();i++){ al.get(i).padre=(String)st.get(i)[0]; al.get(i).riservato=(Boolean)st.get(i)[1]; } k.foto.clear(); k.foto.putAll(ff); for(Foto f:ff.values()){ f.album.clear(); f.album.addAll(dove.get(f)); } }; }
    /** Come togliAlbum, ma solo in memoria. */
    static void stacca(Cat k,String id){ HashSet<String> r=k.ramo(id); k.foto.values().removeIf(f->f.variante()&&!Collections.disjoint(f.album,r)); k.album.removeIf(a->r.contains(a.id)); for(Foto f:k.foto.values()) f.album.removeAll(r); }

    static JSONObject json(Cat k) throws JSONException { JSONObject o=json(k,k.foto.values()); JSONArray a=o.getJSONArray("foto"); int i=0; for(Foto f:k.foto.values()){ if(!f.da.isEmpty()) a.getJSONObject(i).put("da",f.da); if(f.fuori) a.getJSONObject(i).put("fu",true); i++; } return o; }
    /** Tutto l'albero, ma solo le foto dette. */
    static JSONObject json(Cat k,Collection<Foto> quali) throws JSONException { JSONArray a=new JSONArray(),f=new JSONArray(); for(Album x:k.album) a.put(album(x,x.padre,x.riservato)); for(Foto x:quali) f.put(new JSONObject().put("u",x.uri.toString()).put("n",x.nome).put("d",x.dim).put("t",x.data).put("h",new JSONArray(x.storia)).put("a",new JSONArray(x.album))); return new JSONObject().put("v",1).put("id",k.id).put("nome",k.nome).put("riservato",k.riservato).put("album",a).put("foto",f); }
    private static JSONObject album(Album x,String padre,boolean ris) throws JSONException { JSONObject o=new JSONObject().put("id",x.id).put("n",x.nome).put("p",padre); if(!x.copertina.isEmpty()&&!ris) o.put("cop",x.copertina); return ris?o.put("r",true):o; }
    /** Per un altro dispositivo: gli album di confronto restano qui. */
    static JSONObject fuori(Cat k,Collection<Foto> quali) throws JSONException { JSONObject o=json(k,quali); JSONArray a=new JSONArray(),b=o.getJSONArray("album"); for(int i=0;i<b.length();i++) if(!b.getJSONObject(i).getString("id").startsWith(CFR)) a.put(b.getJSONObject(i)); return o.put("album",a); }
    /** Solo un ramo: senza i nomi degli altri album né del catalogo. */
    static JSONObject solo(Cat k,String album,Collection<Foto> quali) throws JSONException { JSONObject o=json(k,quali); HashSet<String> r=k.ramo(album); JSONArray a=new JSONArray(); for(Album x:k.album) if(r.contains(x.id)) a.put(x.id.equals(album)?album(x,"",k.segreto(album)):album(x,x.padre,x.riservato)); return o.put("album",a).put("nome",k.album(album).nome).put("solo",true); }
    static Cat leggi(JSONObject o) throws JSONException { Cat k=new Cat(); k.id=o.getString("id"); if(!k.id.matches("[a-z0-9]{1,40}")) throw new JSONException("catalogo rovinato"); k.nome=o.getString("nome"); k.riservato=o.optBoolean("riservato"); k.coppia=o.optBoolean("coppia"); JSONArray a=o.getJSONArray("album"); for(int i=0;i<a.length();i++){ JSONObject x=a.getJSONObject(i); Album q=new Album(); q.id=x.getString("id"); q.nome=x.getString("n"); q.padre=x.optString("p"); q.riservato=x.optBoolean("r"); q.copertina=x.optString("cop"); k.album.add(q); } ordina(k); a=o.getJSONArray("foto"); for(int i=0;i<a.length();i++){ JSONObject x=a.getJSONObject(i); Foto f=new Foto(); f.uri=Uri.parse(x.optString("u","peppe://nessuna"+(x.has("c")?"#"+x.getString("c"):""))); f.nome=x.getString("n"); f.dim=x.getLong("d"); f.data=x.optLong("t"); f.da=x.optString("da"); f.fuori=x.optBoolean("fu"); JSONArray z=x.optJSONArray("h"); for(int j=0;z!=null&&j<z.length();j++) f.storia.add(z.getString(j)); z=x.optJSONArray("a"); for(int j=0;z!=null&&j<z.length();j++) f.album.add(z.getString(j)); k.foto.put(f.chiave(),f); } return k; }
    /** Un album senza padre, o padre di se stesso, torna in cima. */
    static void ordina(Cat k){ for(Album a:k.album){ HashSet<String> v=new HashSet<>(); Album p=a; while(p!=null&&!p.padre.isEmpty()&&v.add(p.id)) p=k.album(p.padre); if(p==null||!p.padre.isEmpty()) a.padre=""; } }

    // ----- foto -----
    static Archivio.Voce voce(Context c,Foto f){ Archivio.Voce v=new Archivio.Voce(); v.uri=f.uri; v.nome=f.nome; v.dim=f.dim; v.data=f.data; Archivio.leggiVoce(c,v); return v; }
    static Foto trova(Cat k,Uri u){ for(Foto f:k.foto.values()) if(f.uri.equals(u)) return f; for(Foto f:k.foto.values()) if(vero(f.uri).equals(vero(u))) return f; return null; }
    /** Mette una foto nel catalogo e, se detto, in un album. Se c'era solo l'anteprima, le regolazioni passano all'originale. */
    static synchronized Foto metti(Context c,Cat k,String album,Archivio.Voce v){ if(v.dim<=0) v.dim=lunga(c,v.uri); Foto f=new Foto(); f.uri=v.uri; f.nome=v.nome; f.dim=v.dim; f.data=v.data; Foto g=k.foto.get(f.chiave()); if(g==null) k.foto.put(f.chiave(),g=f); else if((g.soloAnteprima()||Qui.manca(g.uri))&&!f.soloAnteprima()) cambia(c,g.uri,f.uri); if(album!=null&&!album.isEmpty()) g.album.add(album); return g; }
    static long lunga(Context c,Uri u){ try(ParcelFileDescriptor p=c.getContentResolver().openFileDescriptor(vero(u),"r")){ return p==null?0:Math.max(0,p.getStatSize()); }catch(Exception e){ return 0; } }
    /** La stessa foto ha cambiato posto: regolazioni, stelle ed elenchi la seguono. */
    static synchronized void cambia(Context c,Uri da,Uri a){ da=vero(da); if(da.equals(a)) return; HashSet<Uri> fatte=new HashSet<>(); fatte.add(da); Archivio.sposta(c,da,a); for(Cat k:elenco(c)){ boolean t=false; for(Foto f:k.foto.values()) if(vero(f.uri).equals(da)){ if(fatte.add(f.uri)) Archivio.sposta(c,f.uri,come(a,f.uri)); f.uri=come(a,f.uri); t=true; } if(t) salva(c,k); } }
    /** I file di tutte le foto riservate, contando ogni catalogo tranne quello detto. */
    static synchronized HashSet<Uri> riservate(Context c,Cat tranne){ elenco(c); return segrete(tranne); }
    private static synchronized HashSet<Uri> segrete(Cat tranne){ HashSet<Uri> s=new HashSet<>(); if(tutti!=null) for(Cat k:tutti) if(k!=tranne&&k.haSegreti()){ HashSet<String> b=k.riservato?null:k.basiSegrete(); for(Foto f:k.foto.values()) if(b==null||b.contains(f.base())) s.add(vero(f.uri)); } return s; }
    static boolean esistono(Context c){ for(Cat k:elenco(c)) if(k.haSegreti()) return true; return false; }
    static boolean riservata(Context c,Uri u){ return riservate(c,null).contains(vero(u)); }

    // ----- foto esportate che restano riservate -----
    static final String ESPORTATE="Esportate";
    /** Mette il file appena sviluppato nel sotto-album «Esportate» dell'album riservato da cui viene. Restituisce [indirizzo, posto da mostrare]. */
    static synchronized String[] esportata(Context c,Uri da,Uri nuova) throws IOException { for(Cat k:elenco(c)){ Foto g=k.haSegreti()?trova(k,da):null; if(g==null||!k.segreta(g)) continue; String al=""; for(String a:g.album) if(k.album(a)!=null&&k.segreto(a)&&!k.album(a).confronto()){ al=a; break; } Album e=k.album(al); if(e==null||!e.nome.equals(ESPORTATE)){ e=null; for(Album x:k.figli(al)) if(x.nome.equals(ESPORTATE)) e=x; if(e==null){ e=new Album(); e.id=id(); e.nome=ESPORTATE; e.padre=al; k.album.add(e); } }
        File f=new File(nuova.getPath()); String n=f.getName(); int p=n.lastIndexOf('.'); HashSet<String> usati=new HashSet<>(); for(Foto x:k.foto.values()) usati.add(x.nome); String m=n; for(int i=1;usati.contains(m);i++) m=n.substring(0,p)+" ("+i+")"+n.substring(p); File t=new File(f.getParentFile(),m); if(!t.equals(f)&&!Archivio.rinomina(f,t)) throw new IOException("File non salvato"); Archivio.Voce v=new Archivio.Voce(); v.uri=Uri.fromFile(t); v.nome=m; v.dim=t.length(); v.data=System.currentTimeMillis(); metti(c,k,e.id,v); salva(c,k); return new String[]{v.uri.toString(),k.percorso(e.id)}; } throw new IOException("La foto non è più riservata"); }
    /** Un posto nuovo fra le riservate. */
    static File posto(Context c,String nome) throws IOException { File d=new File(cartellaRiservata(c),id()); if(!d.mkdir()) throw new IOException("Cartella non creata"); return new File(d,nome.replaceAll("[/\\\\\\x00-\\x1f]","_")); }
    /** Mette la stessa foto anche in un altro punto. separata: con uno sviluppo suo, che parte da quello che ha adesso. Solo in memoria. */
    static Foto unisci(Cat k,String album,Foto f,boolean separata){ Foto n=new Foto(); n.uri=separata?f.uri.buildUpon().fragment(COPIA+id()).build():f.uri; n.nome=f.nome; n.dim=f.dim; n.data=f.data; n.da=f.da; n.fuori=f.fuori; if(!separata) n.storia.addAll(f.storia); Foto g=k.foto.get(n.chiave()); if(g==null) k.foto.put(n.chiave(),g=n); if(!album.isEmpty()) g.album.add(album); return g; }
    static void butta(Uri u){ via(new File(u.getPath())); }

    // ----- anteprime ricevute da un altro dispositivo, senza l'originale -----
    static Uri uriRicevuta(String chiave){ return Uri.parse("peppe://foto/"+Archivio.impronta(chiave)); }
    static File ricevuta(Context c,Uri u){ String n=u.getLastPathSegment(); return new File(dir(c,"ricevute"),(n==null||!n.matches("[0-9a-f]{40}")?"nessuna":n)+".prw"); }
    /** Butta anteprime ricevute che nessun catalogo usa più. */
    private static void pulisci(Context c){ HashSet<String> s=new HashSet<>(); for(Cat k:elenco(c)) for(Foto f:k.foto.values()) if(f.soloAnteprima()) s.add(ricevuta(c,f.uri).getName()); File[] l=dir(c,"ricevute").listFiles(); if(l!=null) for(File f:l) if(!s.contains(f.getName())&&!f.delete()) f.deleteOnExit(); }
    static synchronized void togliFoto(Context c,Cat k,Foto f){ if(f.variante()) Archivio.scorda(c,f.uri); else for(Foto x:new ArrayList<>(k.foto.values())) if(x.variante()&&x.mia().equals(f.chiave())) k.foto.remove(x.chiave()); k.foto.remove(f.chiave()); salva(c,k); pulisci(c); }

    // ----- riservate: dentro FotoLuce, invisibili a Galleria e altre app -----
    static File cartellaRiservata(Context c){ return dir(c,"riservate"); }
    static boolean dentro(Context c,Uri u){ return "file".equals(u.getScheme())&&u.getPath()!=null&&new File(u.getPath()).getPath().startsWith(cartellaRiservata(c).getPath()+File.separator); }
    /** Copia una foto fra le riservate e controlla che sia arrivata tutta. */
    static Uri nascondi(Context c,String nome,long dim,Libreria.Scrivi s) throws IOException { File f=posto(c,nome); boolean ok=false; try{ try(FileOutputStream o=new FileOutputStream(f)){ BufferedOutputStream b=new BufferedOutputStream(o,1<<16); s.a(b); b.flush(); o.getFD().sync(); } if(f.length()<=0||dim>0&&f.length()!=dim) throw new IOException("Copia incompleta"); ok=true; return Uri.fromFile(f); } finally { if(!ok) via(f); } }
    private static void via(File f){ File d=f.getParentFile(); if(f.exists()&&!f.delete()) f.deleteOnExit(); if(d!=null&&!d.delete()) d.deleteOnExit(); }
    static Libreria.Scrivi da(Context c,Uri u){ return o->{ try(InputStream i=c.getContentResolver().openInputStream(vero(u))){ if(i==null) throw new IOException("File non raggiungibile"); Libreria.copia(i,o); } }; }
    interface Passo { boolean a(int i,int n,String nome); }
    /** Porta le foto fuori dalla Galleria. Quelle che il telefono non lascia cancellare senza conferma finiscono in "restano". */
    static String nascondi(Context c,List<Foto> l,ArrayList<Uri> restano,Passo p){ return nascondi(c,l,restano,p,false); }
    /** tieni: gli originali che stanno fuori dal catalogo restano dove sono, dentro ne va una copia. */
    static String nascondi(Context c,List<Foto> l,ArrayList<Uri> restano,Passo p,boolean tieni){ String er=null; int i=0; for(Foto f:l){ if(!p.a(i++,l.size(),f.nome)) break; if(f.soloAnteprima()||dentro(c,f.uri)) continue; Uri v=vero(f.uri); try{ Uri n=nascondi(c,f.nome,f.dim,da(c,v)); boolean fuori=Qui.esterna(v); try{ Qui.uguali(c,v,n); }catch(IOException e){ butta(n); throw e; } long d=quando(c,v); File g=new File(n.getPath()); if(d>0&&!g.setLastModified(d)) android.util.Log.w("PeppeRaw","data"); if(fuori) veniva(c,v); cambia(c,v,n); if(fuori&&tieni) continue; try{ if("media".equals(v.getAuthority())){ if(c.getContentResolver().delete(v,null,null)<1) restano.add(v); } else if(!android.provider.DocumentsContract.deleteDocument(c.getContentResolver(),v)) restano.add(v); }catch(Exception e){ restano.add(v); } }catch(Exception e){ er=f.nome+": "+motivo(e); if(pieno(e)) break; } } return er; }
    /** Le rimette fra le foto del telefono. */
    static String mostra(Context c,List<Foto> l,Passo p){ String er=null; int i=0; for(Foto f:l){ if(!p.a(i++,l.size(),f.nome)) break; if(!dentro(c,f.uri)) continue; Uri v=vero(f.uri); try{ Uri n=Libreria.nuova(c,f.nome,Libreria.IMPORTATE,da(c,v)); if(lunga(c,n)!=new File(v.getPath()).length()){ c.getContentResolver().delete(n,null,null); throw new IOException("Copia incompleta"); } cambia(c,v,n); via(new File(v.getPath())); }catch(Exception e){ er=f.nome+": "+motivo(e); if(pieno(e)) break; } } return er; }
    /** Segna su ogni foto che usa questo file dove stava. */
    private static synchronized void veniva(Context c,Uri v){ for(Cat k:elenco(c)) for(Foto f:k.foto.values()) if(vero(f.uri).equals(v)) f.da=v.toString(); }
    private static long quando(Context c,Uri u){ try(ParcelFileDescriptor p=c.getContentResolver().openFileDescriptor(u,"r")){ return p==null?0:android.system.Os.fstat(p.getFileDescriptor()).st_mtime*1000; }catch(Exception e){ return 0; } }
    static boolean pieno(Throwable e){ return (""+e.getMessage()).contains("ENOSPC"); }
    static String motivo(Throwable e){ return pieno(e)?"lo spazio nel telefono è finito":e instanceof OutOfMemoryError?"memoria insufficiente":e.getMessage()==null?"non riuscita":e.getMessage(); }
}
