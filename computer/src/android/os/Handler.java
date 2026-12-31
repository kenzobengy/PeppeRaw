package android.os;
import java.util.*;
/** Tutto passa dal filo dell'interfaccia di Java. */
public class Handler { private final Map<Object,List<TimerTask>> m=new HashMap<>(); private static final Timer T=new Timer("attese",true); private final Set<Runnable> via=Collections.newSetFromMap(new IdentityHashMap<>());
    public Handler(Looper l){} public Handler(){}
    public boolean post(Runnable r){ return postDelayed(r,0); }
    public boolean postDelayed(Runnable r,long ms){ TimerTask[] t={null}; t[0]=new TimerTask(){ @Override public void run(){ javax.swing.SwingUtilities.invokeLater(()->{ synchronized(m){ List<TimerTask> l=m.get(r); if(l==null||!l.remove(t[0])) return; if(l.isEmpty()) m.remove(r); } r.run(); }); } }; synchronized(m){ m.computeIfAbsent(r,k->new ArrayList<>()).add(t[0]); } if(ms<=0) t[0].run(); else T.schedule(t[0],ms); return true; }
    public void removeCallbacks(Runnable r){ synchronized(m){ List<TimerTask> l=m.remove(r); if(l!=null) for(TimerTask t:l) t.cancel(); } }
    public void removeCallbacksAndMessages(Object o){ synchronized(m){ for(List<TimerTask> l:m.values()) for(TimerTask t:l) t.cancel(); m.clear(); } } }
