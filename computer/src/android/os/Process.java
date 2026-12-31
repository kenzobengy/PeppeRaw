package android.os;
public class Process { public static final int THREAD_PRIORITY_BACKGROUND=10,THREAD_PRIORITY_DEFAULT=0; public static boolean is64Bit(){ return true; } public static void setThreadPriority(int p){ Thread.currentThread().setPriority(p>=10?2:p>0?4:5); } public static int myPid(){ return (int)ProcessHandle.current().pid(); } }
