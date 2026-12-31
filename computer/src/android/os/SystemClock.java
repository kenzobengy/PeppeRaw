package android.os;
public class SystemClock { private static final long T=System.nanoTime()-3_600_000_000_000L; public static long uptimeMillis(){ return (System.nanoTime()-T)/1_000_000; } public static long elapsedRealtime(){ return uptimeMillis(); } public static void sleep(long ms){ try{ Thread.sleep(ms); }catch(InterruptedException e){ Thread.currentThread().interrupt(); } } }
