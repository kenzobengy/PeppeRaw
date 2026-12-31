package it.pepperaw;

import android.content.*;
import java.io.*;
import java.net.*;

/** Aggiornamento dall'app: cerca l'ultima versione pubblicata su GitHub, e la fa scaricare dal browser. */
public class Aggiorna {
    public static class Versione { public String nome,url; public int numero; }
    private static final String BASE="https://github.com/kenzobengy/PeppeRaw/releases";
    public static long attuale(Context c){ try{ return c.getPackageManager().getPackageInfo(c.getPackageName(),0).getLongVersionCode(); }catch(Exception e){ return Long.MAX_VALUE; } }

    /** La versione pubblicata, se è più nuova di quella indicata; altrimenti null. */
    public static Versione cerca(long attuale) throws Exception {
        // la pagina "latest" rimanda all'ultima versione: a differenza dell'API di GitHub non ha un limite di richieste
        HttpURLConnection h=(HttpURLConnection)new URL(BASE+"/latest").openConnection(); h.setInstanceFollowRedirects(false); h.setConnectTimeout(10000); h.setReadTimeout(20000); h.setRequestProperty("User-Agent","FotoLuce");
        try{ String l=h.getHeaderField("Location"); if(l==null||!l.contains("/tag/V")) throw new IOException("Risposta "+h.getResponseCode()); Versione v=new Versione(); v.nome=l.substring(l.lastIndexOf('/')+1); v.numero=Integer.parseInt(v.nome.replaceAll("\\D","")); v.url=BASE+"/download/"+v.nome+"/FotoLuce_"+v.nome+Qui.PACCHETTO; if(v.numero<=attuale) return null; if(Qui.PC){ /* per il computer può uscire più tardi: si propone solo se c'è */ HttpURLConnection q=(HttpURLConnection)new URL(v.url).openConnection(); try{ q.setRequestMethod("HEAD"); q.setInstanceFollowRedirects(false); q.setConnectTimeout(10000); q.setReadTimeout(20000); if(q.getResponseCode()>=400) return null; } finally { q.disconnect(); } } return v; } finally { h.disconnect(); }
    }
}
