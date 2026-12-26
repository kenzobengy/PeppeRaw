package it.pepperaw;

import android.app.*;
import android.hardware.biometrics.*;
import android.os.*;

/** Impronta o PIN del telefono per i cataloghi riservati. Si richiude un minuto dopo che l'app non è più davanti. */
final class Blocco {
    private Blocco(){}
    private static final long ATTESA=60_000; private static boolean sbloccato; private static int davanti; private static long uscita;
    static void entra(){ if(davanti++==0&&SystemClock.elapsedRealtime()-uscita>ATTESA) sbloccato=false; } static void esce(){ davanti=Math.max(0,davanti-1); if(davanti==0) uscita=SystemClock.elapsedRealtime(); }
    static boolean aperto(){ return sbloccato; } static void apri(){ sbloccato=true; } static void chiudi(){ sbloccato=false; }
    static void chiedi(Activity a,Runnable fatto){ if(sbloccato){ fatto.run(); return; }
        if(!a.getSystemService(KeyguardManager.class).isDeviceSecure()){ new AlertDialog.Builder(a).setTitle("Catalogo riservato").setMessage("Questo dispositivo non ha impronta, PIN o sequenza: finché non ne imposti uno, il catalogo non si può chiudere a chiave.").setPositiveButton("Apri lo stesso",(d,i)->{ sbloccato=true; fatto.run(); }).setNegativeButton("Annulla",null).show(); return; }
        BiometricPrompt.Builder b=new BiometricPrompt.Builder(a).setTitle("Catalogo riservato"); if(Build.VERSION.SDK_INT>=30) b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK|BiometricManager.Authenticators.DEVICE_CREDENTIAL); else vecchio(b);
        b.build().authenticate(new CancellationSignal(),a.getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){ @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r){ sbloccato=true; if(!a.isDestroyed()) fatto.run(); } @Override public void onAuthenticationError(int k,CharSequence s){ if(k!=BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED&&k!=BiometricPrompt.BIOMETRIC_ERROR_CANCELED&&!a.isDestroyed()) Ui.toast(a,""+s); } }); }
    @SuppressWarnings("deprecation") private static void vecchio(BiometricPrompt.Builder b){ b.setDeviceCredentialAllowed(true); }
}
