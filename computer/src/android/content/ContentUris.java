package android.content;
import android.net.Uri;
public class ContentUris { public static Uri withAppendedId(Uri u,long i){ java.io.File f=ContentResolver.trovata(i); return f!=null?Uri.fromFile(f):Uri.parse(u+"/"+i); } }
