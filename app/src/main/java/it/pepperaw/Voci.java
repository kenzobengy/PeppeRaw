package it.pepperaw;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.*;
import java.util.List;

/** Le voci di un menù con la loro icona a destra, tutte in colonna: si riconosce prima l'icona della scritta. */
public final class Voci extends BaseAdapter {
    private final Context c; private final List<String> n;
    public Voci(Context c,List<String> n){ this.c=c; this.n=n; }
    private static final Object[][] TUTTE={{"Elimina",R.drawable.ic_elimina},{"Cestino",R.drawable.ic_elimina},{"Applica stile",R.drawable.ic_tavolozza},{"Copia regolazioni",R.drawable.ic_duplica},{"Incolla regolazioni",R.drawable.ic_preset},{"Usa come riferimento",R.drawable.ic_stella},{"Uniforma",R.drawable.ic_uniforma},{"Condividi",R.drawable.ic_condividi},{"Riduci rumore",R.drawable.ic_grana},{"Usa come copertina",R.drawable.ic_galleria},{"Togli la copertina",R.drawable.ic_galleria},{"Porta su un altro",R.drawable.ic_coppia},{"Usa questa versione",R.drawable.ic_ok},{"Togli da questo album",R.drawable.ic_cart_meno},{"Mostra il file",R.drawable.ic_cartella},{"Mostra la cartella",R.drawable.ic_cartella},{"Manda con",R.drawable.ic_esporta},{"Togli dal catalogo",R.drawable.ic_cart_via},{"Togli dall'elenco",R.drawable.ic_cart_via},{"Copia nella memoria",R.drawable.ic_importa},{"Rimetti dov'erano",R.drawable.ic_ripristina},{"Esporta originale",R.drawable.ic_importa},{"Esporta",R.drawable.ic_esporta},
        {"Nuovo album",R.drawable.ic_cart_piu},{"Nuovo sotto-album",R.drawable.ic_cart_piu},{"Rinomina",R.drawable.ic_modifica},{"Togli il riservato",R.drawable.ic_aperto},{"Rendi riservato",R.drawable.ic_lucchetto},{"PIN e avvisi",R.drawable.ic_lucchetto},{"Sposta",R.drawable.ic_cart_va},{"Metti in un catalogo",R.drawable.ic_cart_va},{"Manda da scegliere",R.drawable.ic_manda},{"Mi piace ricevuti",R.drawable.ic_cuore},{"Anteprime di lavoro",R.drawable.ic_dettagli},{"Presentazione",R.drawable.ic_riproduci},{"Riproduzione",R.drawable.ic_riproduci},
        {"Apri",R.drawable.ic_lente},{"Crea variant",R.drawable.ic_piu},{"Duplica variant",R.drawable.ic_sovrapponi},{"Regolazione automatica",R.drawable.ic_bacchetta},{"Nascondi avviso",R.drawable.ic_sole},{"Mostra avviso",R.drawable.ic_sole},{"Azzera tutto",R.drawable.ic_ripristina},{"Foto precedente",R.drawable.ic_indietro},{"Foto successiva",R.drawable.ic_avanti},{"Nascondi istogramma",R.drawable.ic_istogramma},{"Mostra istogramma",R.drawable.ic_istogramma},{"Istogramma",R.drawable.ic_istogramma},{"Tablet e telefono",R.drawable.ic_coppia},{"Scritte e cursori",R.drawable.ic_regola},{"Posizione dei comandi",R.drawable.ic_colonna},{"Copia la foto",R.drawable.ic_duplica}};
    /** 0: questa voce non ha un'icona. */
    public static int icona(String s){ for(Object[] v:TUTTE) if(s.startsWith((String)v[0])) return (Integer)v[1]; return 0; }
    /** Il rosso è solo per quello che elimina: «Togli» lascia la foto al suo posto. */
    public static int tinta(String s){ return s.startsWith("Elimina")?0xFFFF6B6B:0xFFB8C0C8; }
    public static Drawable disegno(Context c,String s,int lato){ int i=icona(s); if(i==0) return null; Drawable d=c.getDrawable(i).mutate(); d.setTint(tinta(s)); d.setBounds(0,0,lato,lato); return d; }
    @Override public int getCount(){ return n.size(); } @Override public Object getItem(int i){ return n.get(i); } @Override public long getItemId(int i){ return i; }
    @Override public View getView(int i,View o,ViewGroup g){ TextView t=o instanceof TextView?(TextView)o:Ui.testo(c,"",16,Ui.TESTO); String s=n.get(i); int m=Ui.dp(c,24); t.setText(s); t.setTextColor(s.startsWith("Elimina")?tinta(s):Ui.TESTO); t.setGravity(Gravity.CENTER_VERTICAL); t.setMinHeight(Ui.dp(c,48)); t.setPadding(m,Ui.dp(c,8),m,Ui.dp(c,8)); t.setCompoundDrawablePadding(Ui.dp(c,14)); t.setCompoundDrawablesRelative(null,null,disegno(c,s,Ui.dp(c,22)),null); return t; }
}
