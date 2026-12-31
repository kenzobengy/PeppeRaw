package android.graphics.drawable;
import android.graphics.*;
public class LayerDrawable extends Drawable { private final Drawable[] l; private final int[][] m; public LayerDrawable(Drawable[] l){ this.l=l; m=new int[l.length][4]; } public void setLayerInset(int i,int a,int c,int d,int e){ m[i]=new int[]{a,c,d,e}; } public void draw(Canvas c){ for(int i=0;i<l.length;i++){ l[i].setBounds(b.left+m[i][0],b.top+m[i][1],b.right-m[i][2],b.bottom-m[i][3]); l[i].draw(c); } } }
