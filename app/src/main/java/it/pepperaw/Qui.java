package it.pepperaw;
import android.content.Context; import android.widget.LinearLayout; import java.io.File;
/** Dove gira FotoLuce. La versione per Mac e Windows ha la sua copia di questo file, con PC acceso. */
final class Qui { private Qui(){} static final boolean PC=false; /** Come finisce il nome del file da scaricare. */ static final String PACCHETTO=".apk";
    /** Quello che vale per tutta l'app: stili, silhouette, sfondi personali, regolazioni copiate. Sul computer resta fuori dai cataloghi. */ static File comune(Context c){ return c.getFilesDir(); }
    /** Mette la foto finita negli appunti. */ static void copia(android.app.Activity a,android.graphics.Bitmap b) throws java.io.IOException { File d=new File(a.getCacheDir(),"manda"); if(!d.isDirectory()&&!d.mkdirs()) throw new java.io.IOException("cartella"); File f=new File(d,"FotoLuce copiata.jpg"); try(java.io.OutputStream o=new java.io.FileOutputStream(f)){ b.compress(android.graphics.Bitmap.CompressFormat.JPEG,95,o); } android.net.Uri u=Fuori.daMandare(f); a.runOnUiThread(()->a.getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newUri(a.getContentResolver(),"Foto",u))); }
    /** L'immagine che c'è negli appunti; null se non c'è. */ static android.net.Uri incollata(android.app.Activity a){ android.content.ClipData c=a.getSystemService(android.content.ClipboardManager.class).getPrimaryClip(); if(c==null||c.getItemCount()==0||c.getDescription()==null||!c.getDescription().hasMimeType("image/*")) return null; return c.getItemAt(0).getUri(); }
    static void aggiorna(android.app.Activity a,Aggiorna.Versione v){ a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(v.url))); }
    static void grandezza(android.app.Activity a){}
    /** Sul computer: la riga col catalogo aperto, in cima alla prima schermata. */ static void testata(HomeActivity a,LinearLayout l){} }
