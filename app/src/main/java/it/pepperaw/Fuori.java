package it.pepperaw;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Dà a un'altra app una foto riservata, una sola, in lettura e solo quando la si condivide: non passa dalla Galleria. */
public class Fuori extends ContentProvider {
    /** L'indirizzo da condividere: quello di partenza se la foto non è riservata. */
    static Uri uri(Context c,Uri u){ if(!Cataloghi.dentro(c,u)) return Cataloghi.vero(u); File f=new File(u.getPath()); return new Uri.Builder().scheme("content").authority("it.pepperaw.fuori").appendPath(f.getParentFile().getName()).appendPath(f.getName()).build(); }
    /** Un file della cartella «manda», preparato per chi sceglie le foto. */
    static Uri daMandare(File f){ return new Uri.Builder().scheme("content").authority("it.pepperaw.fuori").appendPath("manda").appendPath(f.getName()).build(); }
    static void manda(android.app.Activity a,java.util.List<Uri> l,String app){ java.util.ArrayList<Uri> u=new java.util.ArrayList<>(); for(Uri x:l) if(!"peppe".equals(x.getScheme())) u.add(uri(a,x)); if(u.isEmpty()){ Ui.toast(a,"Qui c'è solo l'anteprima: prima esportala"); return; } Intent i=new Intent(u.size()==1?Intent.ACTION_SEND:Intent.ACTION_SEND_MULTIPLE).setType(tipo(a,l)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); if(u.size()==1) i.putExtra(Intent.EXTRA_STREAM,u.get(0)); else i.putParcelableArrayListExtra(Intent.EXTRA_STREAM,u); ClipData d=ClipData.newRawUri("",u.get(0)); for(int k=1;k<u.size();k++) d.addItem(new ClipData.Item(u.get(k))); i.setClipData(d); if(app!=null) try{ a.startActivity(new Intent(i).setPackage(app)); return; }catch(ActivityNotFoundException e){ Ui.toast(a,(app.contains("whatsapp")?"WhatsApp":"Instagram")+" non si apre: scegli un'altra app"); } a.startActivity(Intent.createChooser(i,"Manda con")); }
    private static String tipo(Context c,java.util.List<Uri> l){ boolean f=false,v=false; for(Uri u:l){ String m=c.getContentResolver().getType(uri(c,u)); if(m!=null&&m.startsWith("video/")) v=true; else f=true; } return v?f?"*/*":"video/*":"image/*"; }
    private File file(Uri u) throws FileNotFoundException { java.util.List<String> p=u.getPathSegments(); if(p.size()!=2) throw new FileNotFoundException(); boolean m=p.get(0).equals("manda"); File d=m?getContext().getCacheDir():Cataloghi.cartellaRiservata(getContext()),f=new File(new File(d,p.get(0)),p.get(1)); if(m) d=new File(d,"manda"); try{ if(!f.getCanonicalPath().startsWith(d.getCanonicalPath()+"/")||!f.isFile()) throw new FileNotFoundException(); }catch(IOException e){ throw new FileNotFoundException(); } return f; }
    @Override public boolean onCreate(){ return true; }
    @Override public ParcelFileDescriptor openFile(Uri u,String m) throws FileNotFoundException { if(!"r".equals(m)) throw new FileNotFoundException("sola lettura"); return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY); }
    @Override public Cursor query(Uri u,String[] c,String s,String[] a,String o){ try{ File f=file(u); if(c==null) c=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}; MatrixCursor m=new MatrixCursor(c); Object[] r=new Object[c.length]; for(int i=0;i<c.length;i++) r[i]=OpenableColumns.DISPLAY_NAME.equals(c[i])?f.getName():OpenableColumns.SIZE.equals(c[i])?f.length():null; m.addRow(r); return m; }catch(FileNotFoundException e){ return null; } }
    @Override public String getType(Uri u){ String n=u.getLastPathSegment(),m=n==null?null:n.endsWith(".html")?"text/html":Libreria.mime(n); return m==null?"application/octet-stream":m; }
    @Override public Uri insert(Uri u,ContentValues v){ return null; } @Override public int delete(Uri u,String s,String[] a){ return 0; } @Override public int update(Uri u,ContentValues v,String s,String[] a){ return 0; }
}
