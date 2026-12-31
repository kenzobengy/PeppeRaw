package android.content.res;
import java.io.*;
public class AssetManager { public static File dove; private static File f(String n){ return new File(dove,n); } public InputStream open(String n) throws IOException { return new FileInputStream(f(n)); } public AssetFileDescriptor openFd(String n) throws IOException { return new AssetFileDescriptor(f(n)); } }
