package android.content.res;
import java.io.*;
public class AssetFileDescriptor implements Closeable { private final FileInputStream i; private final long n; AssetFileDescriptor(File f) throws IOException { i=new FileInputStream(f); n=f.length(); } public FileDescriptor getFileDescriptor() throws IOException { return i.getFD(); } public long getStartOffset(){ return 0; } public long getDeclaredLength(){ return n; } @Override public void close() throws IOException { /* lo chiude chi lo legge */ } }
