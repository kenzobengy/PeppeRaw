package android.util;
import java.io.*;
public class Base64OutputStream extends FilterOutputStream { public Base64OutputStream(OutputStream o,int f){ super(java.util.Base64.getEncoder().wrap(o)); } @Override public void write(byte[] b,int i,int n) throws IOException { out.write(b,i,n); } }
