package android.graphics;
public class BitmapShader extends Shader { public final Bitmap b; public BitmapShader(Bitmap b,TileMode x,TileMode y){ this.b=b; } public java.awt.Paint awt(){ return new java.awt.TexturePaint(b.im,new java.awt.Rectangle(0,0,b.getWidth(),b.getHeight())); } }
