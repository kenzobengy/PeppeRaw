package android.content;
import java.util.*;
public class ContentValues { public final HashMap<String,Object> m=new HashMap<>(); public void put(String k,String v){ m.put(k,v); } public void put(String k,Integer v){ m.put(k,v); } public void put(String k,Long v){ m.put(k,v); } public void clear(){ m.clear(); } }
