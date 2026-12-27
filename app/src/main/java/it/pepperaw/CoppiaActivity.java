package it.pepperaw;

import android.app.*;
import android.bluetooth.BluetoothAdapter;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import org.json.JSONObject;

/** Tablet e telefono insieme: chi fa cosa, il codice della prima volta, e l'attesa della foto. */
public class CoppiaActivity extends Base implements Coppia.Ascolta {
    private static final int PERM=1,ACCENDI=2; private Coppia co; private int voluto;
    @Override protected void onCreate(Bundle b){ super.onCreate(b); co=Coppia.di(this); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); disegna(); }
    @Override protected void onResume(){ super.onResume(); co.accetta=true; co.ascolta.addIfAbsent(this); if(!co.legati()&&co.mostro()) co.mostra(); disegna(); }
    @Override protected void onPause(){ super.onPause(); co.accetta=false; co.ascolta.remove(this); }
    @Override public void onConfigurationChanged(android.content.res.Configuration c){ super.onConfigurationChanged(c); disegna(); }
    @Override public void cambiata(){ if(!isDestroyed()) disegna(); }
    @Override public void arrivato(JSONObject m,File f){ String t=m.optString("t"); if(t.equals("foto")&&f!=null&&co.comandi()) startActivity(EditorActivity.comandi(this,co,m,f)); else if(t.equals("catalogo")) startActivity(new Intent(this,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP)); else if(f!=null&&!f.delete()) f.deleteOnExit(); }

    private void scegli(int r){ voluto=r; if(Coppia.radio(this)!=null&&!Coppia.permesso(this)){ requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT},PERM); return; } vai(); }
    private void vai(){ if(voluto==Coppia.MOSTRO) co.mostra(); else if(voluto==Coppia.COMANDI) co.comanda(); }
    @Override public void onRequestPermissionsResult(int q,String[] p,int[] r){ super.onRequestPermissionsResult(q,p,r); vai(); }
    @Override protected void onActivityResult(int q,int k,Intent d){ super.onActivityResult(q,k,d); vai(); if(co.mostro()) co.mostra(); disegna(); }
    @SuppressWarnings("MissingPermission") private void accendi(){ if(!Coppia.permesso(this)){ voluto=co.ruolo; requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT},PERM); return; } voluto=co.ruolo; try{ startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),ACCENDI); }catch(ActivityNotFoundException e){ impostazioni(Settings.ACTION_BLUETOOTH_SETTINGS); } }
    private void impostazioni(String s){ Blocco.esco(); try{ startActivity(new Intent(s)); }catch(ActivityNotFoundException e){ Ui.toast(this,"Aprile dalle impostazioni del telefono"); } }

    private LinearLayout l; private void titolo(String s){ TextView t=Ui.testo(this,s,22,Ui.TESTO); t.setPadding(Ui.dp(this,4),Ui.dp(this,14),0,Ui.dp(this,6)); l.addView(t); } private void nota(String s){ TextView t=Ui.nota(this,s); t.setTextSize(14.5f); l.addView(t); }
    private void bot(String s,boolean pieno,Runnable r){ l.addView(Ui.bottone(this,s,pieno,r),Ui.m(this,Ui.lp(Ui.MP,Ui.WC,0),0,8,0,4)); }
    private void disegna(){ LinearLayout q=Ui.col(this); q.setBackgroundColor(Ui.SFONDO); q.setFitsSystemWindows(true); LinearLayout t=Ui.riga(this); t.addView(Ui.icona(this,R.drawable.ic_indietro,"Indietro",this::onBackPressed)); t.addView(Ui.testo(this,"Tablet e telefono insieme",17,Ui.TESTO)); q.addView(t); l=Ui.col(this); int m=Ui.dp(this,20),w=getResources().getConfiguration().screenWidthDp; int lato=w>680?Ui.dp(this,(w-640)/2f):m; l.setPadding(lato,Ui.dp(this,4),lato,m); ScrollView s=new ScrollView(this); s.addView(l); q.addView(s,Ui.lp(Ui.MP,0,1));
        if(co.codice()!=null) codice(); else if(co.legati()) legati(); else if(co.mostro()) aspetta(); else if(co.comandi()) cerca(); else chi(); setContentView(q); }
    private void chi(){ titolo("Cosa fa questo dispositivo?"); nota("Apri questa schermata su tutti e due, con la stessa versione di FotoLuce."); bot("Mostro la foto",true,()->scegli(Coppia.MOSTRO)); nota("Di solito il tablet. La foto prende tutto lo schermo e ci lavori sopra col dito o con la penna: Fluidifica, luci, cerotti, pennelli."); bot("Faccio da comandi",true,()->scegli(Coppia.COMANDI)); nota("Di solito il telefono. Cursori, menu, stili, livelli, annulla, prima e dopo."); if(co.conosciuto()) bot("Dimentica i dispositivi conosciuti",false,()->{ co.dimentica(); disegna(); }); }
    private void errore(){ if(co.errore!=null){ TextView e=Ui.testo(this,co.errore,14.5f,0xFFFFB4A8); e.setPadding(Ui.dp(this,12),Ui.dp(this,10),Ui.dp(this,12),Ui.dp(this,10)); e.setBackground(Ui.sf(this,Ui.PIANO,10)); l.addView(e,Ui.m(this,Ui.lp(Ui.MP,Ui.WC,0),0,8,0,8)); } }
    private void spento(){ if(Coppia.radio(this)!=null&&!Coppia.acceso(this)) bot("Accendi il Bluetooth",true,this::accendi); }
    private void aspetta(){ titolo("Aspetto il telefono"); errore(); nota("Sul telefono tocca «Faccio da comandi» e poi «"+co.nome()+"»."); boolean bt=Coppia.acceso(this); nota(bt&&co.aspettaBluetooth()?"Bluetooth pronto. Se i due non sono mai stati abbinati, fallo prima dalle impostazioni Bluetooth.":"Il Bluetooth è spento: così ci si collega solo se siete sulla stessa rete Wi-Fi."); spento(); if(bt) bot("Impostazioni Bluetooth",false,()->impostazioni(Settings.ACTION_BLUETOOTH_SETTINGS)); bot("Indietro",false,co::ferma); }
    private void cerca(){ titolo("Con chi mi collego?"); errore(); if(co.provo()) nota("Mi collego…"); else { List<Coppia.Meta> b=co.abbinati(); ArrayList<Coppia.Meta> v; synchronized(co.vicini){ v=new ArrayList<>(co.vicini.values()); } if(!b.isEmpty()){ l.addView(Ui.sezione(this,"Bluetooth")); for(Coppia.Meta x:b) riga(x,R.drawable.ic_coppia,"Bluetooth "+x.nome); } if(!v.isEmpty()){ l.addView(Ui.sezione(this,"Sulla stessa rete Wi-Fi")); for(Coppia.Meta x:v) riga(x,R.drawable.ic_coppia,"Wi-Fi "+x.nome); } if(b.isEmpty()&&v.isEmpty()) nota("Non ne vedo ancora."); nota("Non c'è? Abbina i due dispositivi una volta sola dalle impostazioni Bluetooth, poi torna qui."); spento(); if(Coppia.radio(this)!=null) bot("Impostazioni Bluetooth",false,()->impostazioni(Settings.ACTION_BLUETOOTH_SETTINGS)); } bot("Indietro",false,co::ferma); }
    private void riga(Coppia.Meta x,int ic,String d){ LinearLayout r=Ui.riga(this); r.setMinimumHeight(Ui.dp(this,54)); r.setBackground(Ui.liscio()); ImageView i=new ImageView(this); i.setImageResource(ic); i.setColorFilter(Ui.ACC); r.addView(i,new LinearLayout.LayoutParams(Ui.dp(this,24),Ui.dp(this,24))); TextView n=Ui.testo(this,x.nome,16,Ui.TESTO); Ui.ellissi(n); n.setPadding(Ui.dp(this,12),0,0,0); r.addView(n,Ui.lp(0,Ui.WC,1)); r.setContentDescription(d); r.setOnClickListener(z->co.collega(x)); l.addView(r); l.addView(Ui.filo(this)); }
    private void codice(){ titolo("Il codice è uguale sui due schermi?"); TextView n=Ui.testo(this,co.codice().substring(0,3)+" "+co.codice().substring(3),46,Ui.ACC); n.setGravity(Gravity.CENTER); n.setPadding(0,Ui.dp(this,16),0,Ui.dp(this,16)); n.setContentDescription("Codice "+co.codice()); l.addView(n); nota("Collegamento con «"+co.altro()+"». Si chiede solo la prima volta: poi si riconoscono da soli."); if(co.confermato()) nota("Qui è confermato. Tocca «Sì» anche sull'altro."); else { bot("Sì, è uguale",true,()->co.conferma(true)); bot("No",false,()->co.conferma(false)); } }
    private void legati(){ titolo("Collegato a «"+co.altro()+"»"); nota(co.bluetooth()?co.perWifi()?"Comandi via Bluetooth, foto via Wi-Fi.":"Tutto via Bluetooth. Se siete anche sulla stessa rete Wi-Fi le foto passano di lì, più in fretta e più definite.":"Via Wi-Fi."); if(co.mostro()){ nota("Adesso apri una foto: i comandi compaiono da soli sull'altro."); bot("Vai alle foto",true,this::finish); } else { nota("Apri una foto sull'altro: qui arrivano i comandi da soli."); bot("Riprendi i comandi",true,()->{ co.manda(Coppia.msg("foto?")); Ui.toast(this,"Se di là c'è una foto aperta, arriva"); }); } bot("Scollega",false,co::ferma); }
}
