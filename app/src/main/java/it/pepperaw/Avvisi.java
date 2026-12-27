package it.pepperaw;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.security.keystore.*;
import android.util.Base64;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

/** Avvisi sul Telegram di chi usa l'app, col suo bot: tentativi col PIN sbagliato e cambi di PIN. Se manca internet partono appena torna. */
final class Avvisi {
    private Avvisi(){}
    private static SharedPreferences pr(Context c){ return c.getSharedPreferences("avvisi",0); }
    static boolean attivi(Context c){ return pr(c).getBoolean("si",false)&&pr(c).contains("chat"); }
    private static String nome(Context c){ String n=chiamato(c); return n==null||n.isEmpty()?Build.MODEL:n; }
    private static String chiamato(Context c){ try{ return android.provider.Settings.Global.getString(c.getContentResolver(),"device_name"); }catch(RuntimeException e){ return null; } }

    // ----- il codice del bot sta cifrato, con una chiave che non esce dal dispositivo -----
    private static SecretKey chiave() throws Exception { KeyStore k=KeyStore.getInstance("AndroidKeyStore"); k.load(null); Key s=k.getKey("pepperaw_avvisi",null); if(s!=null) return (SecretKey)s; KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore"); g.init(new KeyGenParameterSpec.Builder("pepperaw_avvisi",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()); return g.generateKey(); }
    static String chiudi(String s) throws Exception { Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,chiave()); return Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(s.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP); }
    static String apri(String s) throws Exception { String[] p=s.split(":"); Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,chiave(),new GCMParameterSpec(128,Base64.decode(p[0],0))); return new String(c.doFinal(Base64.decode(p[1],0)),StandardCharsets.UTF_8); }

    private static JSONObject chiama(String codice,String cosa,JSONObject dati) throws Exception { HttpURLConnection h=(HttpURLConnection)new URL("https://api.telegram.org/bot"+codice+"/"+cosa).openConnection(); try{ h.setConnectTimeout(12000); h.setReadTimeout(15000); h.setRequestMethod("POST"); h.setRequestProperty("Content-Type","application/json"); h.setDoOutput(true); try(OutputStream o=h.getOutputStream()){ o.write((dati==null?"{}":dati.toString()).getBytes(StandardCharsets.UTF_8)); } int r=h.getResponseCode(); InputStream i=r<400?h.getInputStream():h.getErrorStream(); ByteArrayOutputStream b=new ByteArrayOutputStream(); if(i!=null) try(InputStream z=i){ Libreria.copia(z,b); } if(r==401||r==404) throw new Rifiuto("Telegram non riconosce questo codice: ricopialo intero da BotFather."); JSONObject o=new JSONObject(b.toString("UTF-8")); if(!o.optBoolean("ok")) throw new Rifiuto("Telegram dice: "+o.optString("description")); return o; }catch(IOException e){ throw e instanceof Rifiuto?e:new IOException("Serve internet: Telegram non risponde."); } finally { h.disconnect(); } }
    /** Inutile riprovare: è sbagliato qualcosa, non la linea. */
    private static final class Rifiuto extends IOException { Rifiuto(String s){ super(s); } }

    /** Mette in coda e prova subito. */
    static void manda(Context x,String cosa){ Context c=x.getApplicationContext(); if(!attivi(c)) return; coda(c,"FotoLuce – "+nome(c)+"\n"+cosa+", "+Blocco.quando(System.currentTimeMillis())); new Thread(()->{ if(!svuota(c)) piuTardi(c); }).start(); }
    private static synchronized void coda(Context c,String s){ try{ JSONArray a=new JSONArray(pr(c).getString("coda","[]")); a.put(s); while(a.length()>20) a.remove(0); pr(c).edit().putString("coda",a.toString()).commit(); }catch(JSONException e){ android.util.Log.w("PeppeRaw","avvisi",e); } }
    /** Vero se non resta niente da spedire. */
    static synchronized boolean svuota(Context c){ try{ JSONArray a=new JSONArray(pr(c).getString("coda","[]")); if(a.length()==0) return true; if(!attivi(c)){ pr(c).edit().remove("coda").commit(); return true; } String k=apri(pr(c).getString("codice","")); while(a.length()>0){ try{ chiama(k,"sendMessage",new JSONObject().put("chat_id",pr(c).getLong("chat",0)).put("text",a.getString(0))); }catch(Rifiuto e){ android.util.Log.w("PeppeRaw","avviso rifiutato: "+e.getMessage()); } a.remove(0); pr(c).edit().putString("coda",a.toString()).commit(); } return true; }catch(Exception e){ return false; } }
    private static void piuTardi(Context c){ c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(4105,new ComponentName(c,Spedisci.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setBackoffCriteria(30_000,JobInfo.BACKOFF_POLICY_LINEAR).build()); }
    public static final class Spedisci extends JobService { @Override public boolean onStartJob(JobParameters p){ new Thread(()->jobFinished(p,!svuota(getApplicationContext()))).start(); return true; } @Override public boolean onStopJob(JobParameters p){ return true; } }

    // ----- collegamento guidato -----
    static void scelte(Activity a){ if(attivi(a)){ new AlertDialog.Builder(a).setTitle("Avvisi su Telegram").setMessage("Accesi: arrivano da @"+pr(a).getString("bot","")+" ogni 3 PIN sbagliati e quando il PIN cambia.").setPositiveButton("Manda una prova",(d,i)->prova(a)).setNeutralButton("Spegni",(d,i)->{ pr(a).edit().clear().commit(); Ui.toast(a,"Avvisi spenti"); }).setNegativeButton("Chiudi",null).show(); return; } passo1(a); }
    private static void vai(Activity a,String u){ try{ a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u))); }catch(ActivityNotFoundException e){ Ui.toast(a,"Non trovo un'app per aprire "+u); } }
    private static void passo1(Activity a){ LinearLayout l=Ui.col(a); int m=Ui.dp(a,20); l.setPadding(m,Ui.dp(a,6),m,0); l.addView(Ui.nota(a,"1.  Apri BotFather, il servizio di Telegram che crea i bot, e tocca «Avvia».\n2.  Scrivi  /newbot\n3.  Come nome scrivi  Avvisi FotoLuce\n4.  Come nome utente inventane uno che finisca per  bot,  per esempio  peppe_avvisi_raw_bot\n5.  Ti risponde con un codice lungo: copialo e incollalo qui sotto.")); l.addView(Ui.bottone(a,"Apri BotFather",false,()->vai(a,"https://t.me/BotFather")),Ui.m(a,Ui.lp(Ui.MP,Ui.WC,0),0,6,0,8)); EditText e=new EditText(a); e.setTextColor(Ui.TESTO); e.setHintTextColor(Ui.TENUE); e.setHint("Codice del bot"); e.setSingleLine(); e.setContentDescription("Codice del bot"); l.addView(e); TextView s=Ui.nota(a,""); l.addView(s); ScrollView z=new ScrollView(a); z.addView(l); AlertDialog d=new AlertDialog.Builder(a).setTitle("Collega Telegram").setView(z).setPositiveButton("Continua",null).setNegativeButton("Annulla",null).create(); d.setCanceledOnTouchOutside(false); d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{ java.util.regex.Matcher t=java.util.regex.Pattern.compile("\\d{6,}:[A-Za-z0-9_-]{30,}").matcher(e.getText().toString()); if(!t.find()){ s.setText("Il codice è fatto così: numeri, due punti, lettere e numeri."); return; } String k=t.group(); s.setText("Controllo…"); new Thread(()->{ String er=null,b=null; try{ b=chiama(k,"getMe",null).getJSONObject("result").getString("username"); }catch(Exception q){ er=q.getMessage(); } final String n=b,err=er; a.runOnUiThread(()->{ if(a.isDestroyed()||!d.isShowing()) return; if(n==null){ s.setText(err); return; } d.dismiss(); passo2(a,k,n); }); }).start(); }); }
    private static void passo2(Activity a,String k,String bot){ String segno=Long.toString(Math.abs(new SecureRandom().nextLong()),36); LinearLayout l=Ui.col(a); int m=Ui.dp(a,20); l.setPadding(m,Ui.dp(a,6),m,0); l.addView(Ui.nota(a,"Trovato @"+bot+".\n\n1.  Tocca «Apri la chat».\n2.  In Telegram tocca «Avvia».\n3.  Torna qui e tocca «Fatto».")); l.addView(Ui.bottone(a,"Apri la chat",true,()->vai(a,"https://t.me/"+bot+"?start="+segno)),Ui.m(a,Ui.lp(Ui.MP,Ui.WC,0),0,6,0,8)); TextView s=Ui.nota(a,""); l.addView(s); AlertDialog d=new AlertDialog.Builder(a).setTitle("Ultimo passo").setView(l).setPositiveButton("Fatto",null).setNegativeButton("Annulla",null).create(); d.setCanceledOnTouchOutside(false); d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{ s.setText("Cerco la chat…"); Context c=a.getApplicationContext(); new Thread(()->{ String er="Non vedo ancora «Avvia»: toccalo nella chat del bot e riprova."; boolean ok=false; try{ for(int g=0;g<4&&!ok;g++){ if(g>0) SystemClock.sleep(1200); long chat=cerca(chiama(k,"getUpdates",null),segno); if(chat!=0){ pr(c).edit().putString("codice",chiudi(k)).putString("bot",bot).putLong("chat",chat).putBoolean("si",true).commit(); chiama(k,"sendMessage",new JSONObject().put("chat_id",chat).put("text","FotoLuce – "+nome(c)+"\nCollegato: gli avvisi arriveranno qui.")); ok=true; } } }catch(Exception q){ er=q.getMessage(); } final boolean si=ok; final String err=er; a.runOnUiThread(()->{ if(a.isDestroyed()||!d.isShowing()) return; if(!si){ s.setText(err); return; } d.dismiss(); Ui.avviso(a,"Avvisi accesi","Ti ho mandato un messaggio di prova su Telegram."); }); }).start(); }); }
    /** Solo la chat in cui è arrivato il nostro segno: nessun altro può intromettersi. */
    static long cerca(JSONObject o,String segno) throws JSONException { JSONArray r=o.getJSONArray("result"); for(int i=r.length()-1;i>=0;i--){ JSONObject g=r.getJSONObject(i).optJSONObject("message"); if(g!=null&&("/start "+segno).equals(g.optString("text"))&&g.has("chat")) return g.getJSONObject("chat").getLong("id"); } return 0; }
    private static void prova(Activity a){ Context c=a.getApplicationContext(); new Thread(()->{ String er=null; try{ chiama(apri(pr(c).getString("codice","")),"sendMessage",new JSONObject().put("chat_id",pr(c).getLong("chat",0)).put("text","FotoLuce – "+nome(c)+"\nProva: gli avvisi funzionano.")); }catch(Exception e){ er=e.getMessage(); } final String err=er; a.runOnUiThread(()->{ if(!a.isDestroyed()) Ui.avviso(a,err==null?"Mandato":"Non mandato",err==null?"Guarda la chat del tuo bot su Telegram.":err); }); }).start(); }
}
