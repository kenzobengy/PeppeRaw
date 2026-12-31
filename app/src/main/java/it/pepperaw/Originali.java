package it.pepperaw;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.*;
import java.util.*;

/** Copia fuori dall'app i file originali, così come sono: RAW, JPEG o video. */
final class Originali {
    private Originali(){}
    static final int DOVE=93; private static ArrayList<Archivio.Voce> attesa;
    static void esporta(Activity a,List<Archivio.Voce> l){ ArrayList<Archivio.Voce> v=new ArrayList<>(l); int sole=0; for(Archivio.Voce x:l) if("peppe".equals(x.uri.getScheme())) sole++; v.removeIf(x->"peppe".equals(x.uri.getScheme())); if(v.isEmpty()){ Ui.avviso(a,"Manca l'originale",sole==1?"Di questa foto qui c'è solo l'anteprima.":"Di queste foto qui ci sono solo le anteprime."); return; } int ris=0; Set<Uri> s=Cataloghi.riservate(a,null); for(Archivio.Voce x:v) if(s.contains(Cataloghi.vero(x.uri))) ris++; long p=0; for(Archivio.Voce x:v) p+=x.dim>0?x.dim:Cataloghi.lunga(a,x.uri); final int so=sole; Runnable vai=()->{ attesa=v; Blocco.esco(); a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),DOVE); };
        new AlertDialog.Builder(a).setTitle(v.size()==1?"Esporto l'originale":"Esporto "+v.size()+" originali").setMessage((v.size()==1?v.get(0).nome:"I file")+(v.size()==1?" viene copiato":" vengono copiati")+" così "+(v.size()==1?"com'è":"come sono")+", senza le regolazioni: "+peso(p)+"."+(ris>0?"\n\nAttenzione: "+(ris==1?"una foto è riservata. La copia":ris+" sono riservate. Le copie")+" fuori da FotoLuce non "+(ris==1?"è protetta":"sono protette")+" dal PIN.":"")+(so>0?"\n\nDi "+CataloghiUI.foto(so)+" qui c'è solo l'anteprima: quelle si saltano.":"")).setPositiveButton("Scegli la cartella",(d,i)->vai.run()).setNegativeButton("Annulla",null).show(); }
    static String peso(long b){ return b<1_000_000?Math.max(1,b/1000)+" KB":b<1_000_000_000L?Math.round(b/1e6)+" MB":String.format(Locale.ITALY,"%.1f GB",b/1e9); }
    static boolean risultato(Activity a,int q,int k,Intent d){ if(q!=DOVE) return false; ArrayList<Archivio.Voce> l=attesa; attesa=null; if(k==Activity.RESULT_OK&&d!=null&&d.getData()!=null&&l!=null) copia(a,l,d.getData()); return true; }
    private static void copia(Activity a,List<Archivio.Voce> l,Uri t){ int[] ok={0}; String[] er={null}; CataloghiUI.lavoro(a,l.size()==1?"Copio l'originale":"Copio gli originali",p->{ Uri dir=DocumentsContract.buildDocumentUriUsingTree(t,DocumentsContract.getTreeDocumentId(t)); int i=0; for(Archivio.Voce v:l){ if(!p.a(i++,l.size(),v.nome)) break; Uri n=null; boolean fatto=false; try{ n=DocumentsContract.createDocument(a.getContentResolver(),dir,"application/octet-stream",v.nome); if(n==null) throw new IOException("Non riesco a creare il file"); try(OutputStream o=a.getContentResolver().openOutputStream(n,"w")){ if(o==null) throw new IOException("File non scrivibile"); BufferedOutputStream b=new BufferedOutputStream(o,1<<17); Cataloghi.da(a,v.uri).a(b); b.flush(); } fatto=true; ok[0]++; }catch(Exception e){ er[0]=v.nome+": "+Cataloghi.motivo(e); if(Cataloghi.pieno(e)) break; } finally { if(!fatto&&n!=null) try{ DocumentsContract.deleteDocument(a.getContentResolver(),n); }catch(Exception ignored){} } } },e->{ if(e==null) e=er[0]; String s=ok[0]==1?"1 originale copiato":ok[0]+" originali copiati"; if(e!=null) Ui.avviso(a,s,"Da guardare: "+e); else Ui.toast(a,s); }); }
}
