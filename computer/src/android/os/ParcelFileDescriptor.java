package android.os;
import java.io.*;
/** Il file si apre dal lato del motore, così il numero è quello che il motore capisce. */
public class ParcelFileDescriptor implements Closeable { public static final int MODE_READ_ONLY=0x10000000,MODE_WRITE_ONLY=0x20000000,MODE_READ_WRITE=0x30000000,MODE_CREATE=0x08000000,MODE_TRUNCATE=0x04000000; private int fd; private final File f;
    private ParcelFileDescriptor(File f,int fd){ this.f=f; this.fd=fd; }
    public static ParcelFileDescriptor open(File f,int m) throws FileNotFoundException { boolean w=(m&MODE_WRITE_ONLY)!=0; if(!w&&!f.isFile()) throw new FileNotFoundException(f.getPath()); int n=apri(f.getPath(),w?((m&MODE_READ_ONLY)!=0?2:1):0); if(n<0) throw new FileNotFoundException(f.getPath()); return new ParcelFileDescriptor(f,n); }
    private static native int apri(String p,int modo); private static native void chiudi(int fd);
    public int getFd(){ return fd; } public long getStatSize(){ return f.length(); } public File getFileDescriptor(){ return f; } public File file(){ return f; }
    @Override public void close() throws IOException { if(fd>=0) chiudi(fd); fd=-1; }
}
