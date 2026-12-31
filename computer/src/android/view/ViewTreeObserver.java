package android.view;
import java.util.*;
public class ViewTreeObserver { public interface OnGlobalLayoutListener { void onGlobalLayout(); } final ArrayList<OnGlobalLayoutListener> l=new ArrayList<>(); public void addOnGlobalLayoutListener(OnGlobalLayoutListener x){ l.add(x); } public void removeOnGlobalLayoutListener(OnGlobalLayoutListener x){ l.remove(x); } void fatto(){ for(OnGlobalLayoutListener x:new ArrayList<>(l)) x.onGlobalLayout(); } }
