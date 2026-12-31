package android.graphics.drawable;
import android.graphics.*;
public class ColorDrawable extends Drawable { private final int c; public ColorDrawable(int c){ this.c=c; } public void draw(Canvas k){ if(c>>>24==0) return; Paint p=new Paint(); p.setColor(c); k.drawRect(b.left,b.top,b.right,b.bottom,p); } }
