package android.os;
public class HandlerThread extends Thread { public HandlerThread(String n){ super(n); setDaemon(true); } public Looper getLooper(){ return Looper.getMainLooper(); } public boolean quitSafely(){ return true; } }
