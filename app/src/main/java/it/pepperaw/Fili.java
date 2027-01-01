package it.pepperaw;

import java.util.concurrent.*;

/** I fili che usano il motore. Vivono quanto l'app: se un filo che ha usato i calcoli paralleli muore, il successivo può bloccare il programma. */
final class Fili {
    private Fili(){}
    private static ThreadFactory nome(String n){ return r->{ Thread t=new Thread(r,n); t.setDaemon(true); return t; }; }
    static final ExecutorService SVILUPPO=Executors.newSingleThreadExecutor(nome("sviluppo")),VIVO=Executors.newSingleThreadExecutor(nome("in diretta")),ESPORTA=Executors.newSingleThreadExecutor(nome("esporta")),FONDO=Executors.newSingleThreadExecutor(r->nome("in sottofondo").newThread(()->{ android.os.Process.setThreadPriority(10); r.run(); })),INTERO=Executors.newSingleThreadExecutor(r->nome("raw intero").newThread(()->{ android.os.Process.setThreadPriority(4); r.run(); })),RUMORE=Executors.newSingleThreadExecutor(r->nome("rumore").newThread(()->{ android.os.Process.setThreadPriority(6); r.run(); })),MINIATURE=Executors.newFixedThreadPool(3,nome("miniature"));
}
