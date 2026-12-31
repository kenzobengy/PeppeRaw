package android.os;
import java.util.*;
public class Bundle { final HashMap<String,Object> m=new HashMap<>(); public void metti(String k,Object v){ m.put(k,v); } public Object get(String k){ return m.get(k); } public void putString(String k,String v){ m.put(k,v); } public String getString(String k){ return (String)m.get(k); } public boolean containsKey(String k){ return m.containsKey(k); } public Set<String> keySet(){ return m.keySet(); } }
