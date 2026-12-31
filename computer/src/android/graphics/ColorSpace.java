package android.graphics;
public class ColorSpace { public enum Named { SRGB,DISPLAY_P3,ADOBE_RGB } public final Named n; private ColorSpace(Named n){ this.n=n; } public static ColorSpace get(Named n){ return new ColorSpace(n); } }
