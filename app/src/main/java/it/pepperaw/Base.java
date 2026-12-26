package it.pepperaw;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Schermate che possono mostrare foto riservate: se si esce per scegliere un file o condividere, al ritorno non si richiede il PIN. */
abstract class Base extends Activity {
    @Override public void startActivityForResult(Intent i,int q,Bundle b){ if(i.getComponent()==null||!getPackageName().equals(i.getComponent().getPackageName())) Blocco.esco(); super.startActivityForResult(i,q,b); }
}
