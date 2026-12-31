package android.graphics;
public class BlurMaskFilter extends MaskFilter { public enum Blur { NORMAL,SOLID } public final float r; public BlurMaskFilter(float r,Blur b){ this.r=r; } }
