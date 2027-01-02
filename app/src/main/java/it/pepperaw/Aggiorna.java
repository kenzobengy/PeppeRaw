package it.pepperaw;

import android.content.*;
import java.io.*;
import java.net.*;

/** Aggiornamento dall'app: cerca l'ultima versione pubblicata su GitHub, e la fa scaricare dal browser. */
public class Aggiorna {
    public static class Versione { public String nome,url; public int numero; }
    /** Una pagina sola per tutti i programmi, con i soli installanti: il file di testo dice qual è l'ultima versione di FotoLuce. */
    private static final String BASE="https://github.com/kenzobengy/Download/releases",QUALE="https://raw.githubusercontent.com/kenzobengy/Download/main/versioni/fotoluce.txt"; static String segno(String nome){ return "FotoLuce-"+nome; }
    public static long attuale(Context c){ try{ return c.getPackageManager().getPackageInfo(c.getPackageName(),0).getLongVersionCode(); }catch(Exception e){ return Long.MAX_VALUE; } }

    /** La versione pubblicata, se è più nuova di quella indicata; altrimenti null. */
    public static Versione cerca(long attuale) throws Exception {
        HttpURLConnection h=(HttpURLConnection)new URL(QUALE).openConnection(); h.setConnectTimeout(10000); h.setReadTimeout(20000); h.setRequestProperty("User-Agent","FotoLuce");
        try{ if(h.getResponseCode()!=200) throw new IOException("Risposta "+h.getResponseCode()); String l; try(BufferedReader b=new BufferedReader(new InputStreamReader(h.getInputStream(),"UTF-8"))){ l=b.readLine(); } if(l==null||!l.trim().matches("V\\d{1,5}")) throw new IOException("Risposta strana"); Versione v=new Versione(); v.nome=l.trim(); v.numero=Integer.parseInt(v.nome.substring(1)); v.url=BASE+"/download/"+segno(v.nome)+"/FotoLuce_"+v.nome+Qui.PACCHETTO; if(v.numero<=attuale) return null; if(Qui.PC){ /* per il computer può uscire più tardi: si propone solo se c'è */ HttpURLConnection q=(HttpURLConnection)new URL(v.url).openConnection(); try{ q.setRequestMethod("HEAD"); q.setInstanceFollowRedirects(false); q.setConnectTimeout(10000); q.setReadTimeout(20000); if(q.getResponseCode()>=400) return null; } finally { q.disconnect(); } } return v; } finally { h.disconnect(); }
    }
}
