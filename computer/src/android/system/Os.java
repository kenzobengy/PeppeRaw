package android.system;
import java.io.*;
public class Os { public static StructStat fstat(File f){ StructStat s=new StructStat(); s.st_mtime=f.lastModified()/1000; return s; } }
