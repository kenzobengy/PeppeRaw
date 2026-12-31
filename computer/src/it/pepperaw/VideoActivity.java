package it.pepperaw;
import android.app.Activity; import android.content.*; import java.util.*;
public class VideoActivity extends Base { static void apri(Activity a,List<Archivio.Voce> l,int q){ guarda(a,l.get(Math.max(0,q))); } static void guarda(Activity a,Archivio.Voce v){ try{ a.startActivity(new Intent(Intent.ACTION_VIEW,Cataloghi.vero(v.uri))); }catch(ActivityNotFoundException e){ Ui.toast(a,"Non trovo un programma per i video"); } } }
