package android.widget;
public abstract class BaseAdapter implements ListAdapter { Runnable cambiato; public void notifyDataSetChanged(){ if(cambiato!=null) cambiato.run(); } }
