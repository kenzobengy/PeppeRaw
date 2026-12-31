package it.pepperaw;
import android.content.Context; import android.net.Uri; import java.io.*;
/** Sul computer un file si passa agli altri programmi così com'è. */
public class Fuori { static Uri uri(Context c,Uri u){ return Cataloghi.vero(u); } static Uri daMandare(File f){ return Uri.fromFile(f); } static void manda(android.app.Activity a,java.util.List<Uri> l,String app){ for(Uri u:l) if("file".equals(u.getScheme())){ android.app.Sistema.mostra(uri(a,u)); return; } Ui.toast(a,"Qui c'è solo l'anteprima: prima esportala"); } }
