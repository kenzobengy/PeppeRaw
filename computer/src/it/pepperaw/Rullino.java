package it.pepperaw;
import android.app.Activity; import android.content.Context; import android.graphics.Bitmap; import java.util.*;
/** Niente fotocamera, quindi niente rullino: restano le due misure che servono ad altri. */
final class Rullino { interface Fatto { void a(CataloghiUI.Posto p,ArrayList<Archivio.Voce> l); } static String id(Context c){ return ""; } static CataloghiUI.Posto certo(Context c){ return new CataloghiUI.Posto("",""); } static void rientra(Activity a,Fatto f){} static void menu(HomeActivity a,Fatto f){}
@@RULLINO@@
}
