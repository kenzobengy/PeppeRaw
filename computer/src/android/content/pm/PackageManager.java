package android.content.pm;
public class PackageManager { public static final int PERMISSION_GRANTED=0,PERMISSION_DENIED=-1; public static class NameNotFoundException extends Exception {} public PackageInfo getPackageInfo(String n,int f) throws NameNotFoundException { return new PackageInfo(); } }
