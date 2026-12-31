package android.graphics;
public class Typeface { public static final int NORMAL=0,BOLD=1; public final boolean medio; private Typeface(boolean m){ medio=m; } public static final Typeface DEFAULT=new Typeface(false),DEFAULT_BOLD=new Typeface(true); public static Typeface create(String n,int s){ return n!=null&&n.contains("medium")||s==BOLD?DEFAULT_BOLD:DEFAULT; } }
