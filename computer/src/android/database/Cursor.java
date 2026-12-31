package android.database;
public interface Cursor extends java.io.Closeable { boolean moveToFirst(); boolean moveToNext(); String getString(int i); long getLong(int i); int getInt(int i); boolean isNull(int i); int getCount(); String[] getColumnNames(); @Override void close(); }
