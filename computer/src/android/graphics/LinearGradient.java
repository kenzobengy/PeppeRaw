package android.graphics;
public class LinearGradient extends Shader { private final java.awt.Paint p; public LinearGradient(float a,float b,float c,float d,int[] col,float[] f,TileMode t){ p=a==c&&b==d?new java.awt.Color(col[0],true):new java.awt.LinearGradientPaint(a,b,c,d,RadialGradient.passi(col,f),RadialGradient.colori(col)); } public java.awt.Paint awt(){ return p; } }
