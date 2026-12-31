package android.graphics.drawable;
import android.graphics.*;
public class BitmapDrawable extends Drawable { private final Bitmap m; public BitmapDrawable(android.content.res.Resources r,Bitmap m){ this.m=m; } public BitmapDrawable(Bitmap m){ this.m=m; } public Bitmap getBitmap(){ return m; } public int getIntrinsicWidth(){ return m.getWidth(); } public int getIntrinsicHeight(){ return m.getHeight(); } public void draw(Canvas c){ c.drawBitmap(m,null,new RectF(b.left,b.top,b.right,b.bottom),new Paint()); } }
