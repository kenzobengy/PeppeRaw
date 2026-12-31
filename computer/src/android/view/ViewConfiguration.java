package android.view;
public class ViewConfiguration { private final int s; private ViewConfiguration(int s){ this.s=s; } public static ViewConfiguration get(android.content.Context c){ return new ViewConfiguration(Math.max(4,Math.round(5*c.getResources().getDisplayMetrics().density))); } public int getScaledTouchSlop(){ return s; } public static int getLongPressTimeout(){ return 450; } }
