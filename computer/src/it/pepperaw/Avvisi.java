package it.pepperaw;
import android.app.Activity; import android.content.Context;
final class Avvisi { static boolean attivi(Context c){ return false; } static void manda(Context c,String s){} static void scelte(Activity a){ Ui.avviso(a,"Avvisi su Telegram","Gli avvisi funzionano sul telefono e sul tablet."); } }
