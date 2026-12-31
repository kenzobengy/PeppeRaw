package android.view;
public class Display { public static final int DEFAULT_DISPLAY=0; public void getRealSize(android.graphics.Point p){ android.util.DisplayMetrics d=android.content.res.Resources.unica().getDisplayMetrics(); p.x=d.widthPixels; p.y=d.heightPixels; } public int getRotation(){ return 0; } }
