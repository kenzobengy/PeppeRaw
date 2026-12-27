package it.pepperaw;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;

/** I lavori lunghi (importare, preparare le anteprime, esportare) continuano anche se si passa a un'altra app: una notifica dice a che punto sono e permette di fermarli. Non mostra mai i nomi delle foto. */
public class Lavoro extends Service {
    private static final int ID=41; private static final String CANALE="lavori"; private static final Handler UI=new Handler(Looper.getMainLooper());
    private static String titolo=""; private static int fatte,tutte; private static long detto; private static Runnable ferma; private static boolean attivo; private static int turno; private static Lavoro vivo; private PowerManager.WakeLock sveglia;
    private static final Runnable SPEGNI=()->{ if(attivo||vivo==null) return; vivo.stopForeground(true); vivo.stopSelf(); };
    /** Dal filo dell'interfaccia, mentre l'app è davanti. */
    static int inizia(Activity a,String t,int n,Runnable f){ turno++; if(Build.VERSION.SDK_INT>=33&&a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){ SharedPreferences p=a.getSharedPreferences("aspetto",0); if(!p.getBoolean("notifiche",false)){ p.edit().putBoolean("notifiche",true).apply(); a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},77); } }
        titolo=t; fatte=0; tutte=n; ferma=f; attivo=true; detto=0; dormito=-1; avvisato=false; pr(a).edit().putLong("da",System.currentTimeMillis()).apply(); UI.removeCallbacks(SPEGNI); a.getSystemService(NotificationManager.class).cancel(ID+1); if(vivo!=null){ vivo.mostra(); return turno; } try{ a.startForegroundService(new Intent(a,Lavoro.class)); }catch(RuntimeException e){ android.util.Log.w("PeppeRaw","lavoro senza notifica",e); } return turno; }
    /** Nessun altro lavoro lungo in corso. */
    static boolean libero(){ return !attivo; }
    /** La notifica è ancora di chi ha avuto questo turno? */
    static boolean mio(int k){ return attivo&&turno==k; }
    // ----- il dispositivo ci ha fermati? -----
    private static long dormito=-1; private static boolean avvisato; private static SharedPreferences pr(Context c){ return c.getSharedPreferences("lavoro",0); }
    /** Con la sveglia presa il dispositivo non deve dormire: se ha dormito, ci ha fermati lui. */
    private static void controlla(Context c){ long s=SystemClock.elapsedRealtime()-SystemClock.uptimeMillis(); if(dormito>=0&&s-dormito>30_000&&!avvisato){ avvisato=true; avvisaBlocco(c); } dormito=s; }
    /** Porta alla richiesta di Android per lavorare anche a schermo spento; se è già stata accettata, alle impostazioni dell'app. */
    static Intent sblocca(Context c){ android.net.Uri u=android.net.Uri.parse("package:"+c.getPackageName()); boolean gia=c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName()); return new Intent(gia?android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS:android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); }
    static void avvisaBlocco(Context c){ NotificationManager m=c.getSystemService(NotificationManager.class); m.createNotificationChannel(new NotificationChannel("blocco","Lavori fermati dal dispositivo",NotificationManager.IMPORTANCE_DEFAULT)); String t="Tocca per sbloccarla: poi scegli Consenti."; try{ m.notify(ID+2,new Notification.Builder(c,"blocco").setSmallIcon(R.drawable.ic_camera).setColor(0xFFE39A3C).setContentTitle("Il dispositivo ha fermato FotoLuce a schermo spento").setContentText(t).setStyle(new Notification.BigTextStyle().bigText(t)).setAutoCancel(true).setContentIntent(PendingIntent.getActivity(c,2,sblocca(c),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build()); }catch(RuntimeException ignored){} }
    /** All'apertura: l'ultima volta il lavoro è rimasto a metà perché il dispositivo ha chiuso l'app? */
    static boolean interrotto(Context c){ long da=pr(c).getLong("da",0); if(da==0||attivo) return false; pr(c).edit().remove("da").apply(); try{ if(c.getPackageManager().getPackageInfo(c.getPackageName(),0).lastUpdateTime>da) return false; }catch(PackageManager.NameNotFoundException ignored){} return true; }
    static void chiediSblocco(Activity a){ new AlertDialog.Builder(a).setTitle("Lavoro rimasto a metà").setMessage("Il dispositivo ha chiuso FotoLuce mentre lavorava, forse per risparmiare batteria. Ciò che era già fatto è salvo: rilancia il lavoro e continua da lì.\n\nPer non farlo succedere più, sbloccala e poi scegli Consenti.").setPositiveButton("Sblocca",(d,i)->{ try{ a.startActivity(sblocca(a)); }catch(ActivityNotFoundException e){ a.startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS)); } }).setNegativeButton("Dopo",null).show(); }
    /** Da qualunque filo: quante sono fatte. */
    static void passo(int i,int n){ UI.post(()->{ if(!attivo) return; fatte=i; tutte=n; if(vivo!=null) controlla(vivo); long ora=SystemClock.uptimeMillis(); if(vivo!=null&&ora-detto>400){ detto=ora; vivo.mostra(); } }); }
    /** Finito: se intanto si era passati a un'altra app, resta scritto com'è andata. */
    static void fine(Activity a,String esito){ attivo=false; pr(a).edit().remove("da").apply(); ferma=null; UI.removeCallbacks(SPEGNI); UI.postDelayed(SPEGNI,1500); if(esito==null||a.hasWindowFocus()||a.isDestroyed()||davanti(a)) return; canale(a); try{ a.getSystemService(NotificationManager.class).notify(ID+1,base(a).setContentTitle("FotoLuce").setContentText(esito).setAutoCancel(true).build()); }catch(RuntimeException ignored){} }
    /** Finito un lavoro in sottofondo, senza una schermata sua. */
    static void fine(Context c){ attivo=false; pr(c).edit().remove("da").apply(); ferma=null; UI.removeCallbacks(SPEGNI); UI.postDelayed(SPEGNI,500); }
    static boolean davanti(Context c){ ActivityManager.RunningAppProcessInfo i=new ActivityManager.RunningAppProcessInfo(); ActivityManager.getMyMemoryState(i); return i.importance==ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND; }
    private static void canale(Context c){ NotificationChannel k=new NotificationChannel(CANALE,"Lavori in corso",NotificationManager.IMPORTANCE_LOW); k.setDescription("Importazione, anteprime ed esportazione"); k.setShowBadge(false); c.getSystemService(NotificationManager.class).createNotificationChannel(k); }
    private static Notification.Builder base(Context c){ Intent i=new Intent(c,HomeActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); return new Notification.Builder(c,CANALE).setSmallIcon(R.drawable.ic_camera).setColor(0xFFE39A3C).setContentIntent(PendingIntent.getActivity(c,0,i,PendingIntent.FLAG_IMMUTABLE)); }
    static String detto(int i,int n){ return n>1?Math.min(n,i+1)+" di "+n:"In corso…"; }
    private Notification nota(){ Notification.Builder b=base(this).setContentTitle(titolo).setContentText(detto(fatte,tutte)).setOngoing(true).setOnlyAlertOnce(true).setProgress(Math.max(1,tutte),fatte,tutte<=1).addAction(new Notification.Action.Builder(null,"Ferma",PendingIntent.getService(this,1,new Intent(this,Lavoro.class).setAction("ferma"),PendingIntent.FLAG_IMMUTABLE)).build()); if(Build.VERSION.SDK_INT>=31&&tutte>3) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE); return b.build(); }
    private void mostra(){ try{ getSystemService(NotificationManager.class).notify(ID,nota()); }catch(RuntimeException ignored){} }
    @Override public void onCreate(){ super.onCreate(); vivo=this; canale(this); sveglia=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"fotoluce:lavoro"); sveglia.setReferenceCounted(false); }
    @Override public int onStartCommand(Intent i,int f,int id){ if(i!=null&&"ferma".equals(i.getAction())){ if(ferma!=null) ferma.run(); if(!attivo) SPEGNI.run(); return START_NOT_STICKY; } try{ startForeground(ID,nota(),ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC); sveglia.acquire(3*3600_000L); }catch(RuntimeException e){ android.util.Log.w("PeppeRaw","lavoro",e); stopSelf(); return START_NOT_STICKY; } if(!attivo) UI.postDelayed(SPEGNI,300); return START_NOT_STICKY; }
    @Override public void onDestroy(){ vivo=null; if(sveglia.isHeld()) sveglia.release(); super.onDestroy(); }
    @Override public IBinder onBind(Intent i){ return null; }
}
