package android.content;
import android.net.Uri;
public class ContentUris { public static Uri withAppendedId(Uri u,long i){ return Uri.parse(u+"/"+i); } }
