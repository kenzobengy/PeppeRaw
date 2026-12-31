package android.content;
public class ComponentName { final Class<?> c; public ComponentName(Context x,Class<?> c){ this.c=c; } public String getPackageName(){ return "it.pepperaw"; } public String getClassName(){ return c.getName(); } }
