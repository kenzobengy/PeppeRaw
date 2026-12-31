package android.content.res;
public class Resources { static final Resources R=new Resources(); public static Resources unica(){ return R; } private final android.util.DisplayMetrics d=new android.util.DisplayMetrics(); private final Configuration c=new Configuration(); public android.util.DisplayMetrics getDisplayMetrics(){ return d; } public Configuration getConfiguration(){ return c; }
    /** Finestra di w per h punti veri, con questa scala. */
    public void misura(int w,int h,float s){ d.density=d.scaledDensity=s; d.widthPixels=w; d.heightPixels=h; d.densityDpi=c.densityDpi=Math.round(160*s); c.screenWidthDp=Math.round(w/s); c.screenHeightDp=Math.round(h/s); c.smallestScreenWidthDp=Math.min(c.screenWidthDp,c.screenHeightDp); c.orientation=w>h?2:1; }
    public String getString(int i){ return "FotoLuce"; }
    public class Theme { public void applyStyle(int i,boolean f){} } }
