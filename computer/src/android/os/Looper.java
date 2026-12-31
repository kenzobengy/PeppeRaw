package android.os;
public class Looper { private static final Looper M=new Looper(); public static Looper getMainLooper(){ return M; } public static Looper myLooper(){ return javax.swing.SwingUtilities.isEventDispatchThread()?M:null; } }
