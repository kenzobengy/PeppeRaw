package it.pepperaw;

import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.nsd.*;
import android.os.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.*;
import java.util.zip.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.json.*;

/** Due dispositivi che lavorano insieme sulla stessa foto: uno la mostra, l'altro fa da comandi. Bluetooth per i comandi, Wi-Fi (se c'è) per foto e cataloghi. Tutto cifrato, senza internet. */
@SuppressLint("MissingPermission")
final class Coppia {
    static final int FERMO=0,MOSTRO=1,COMANDI=2; static final UUID SERVIZIO=UUID.fromString("5b1e0c52-6a0e-4c39-9d0e-70657070650a"); private static final String TIPO="_pepperaw._tcp.";
    private static final int GRANDE=8<<20;
    interface Ascolta { void cambiata(); void arrivato(JSONObject m,File f); }
    /** Un dispositivo a cui ci si può collegare: via Bluetooth oppure all'indirizzo sulla rete. */
    static final class Meta { final String nome,ip; final int porta; final BluetoothDevice dev; Meta(String n,BluetoothDevice d){ nome=n; dev=d; ip=null; porta=0; } Meta(String n,String i,int p){ nome=n; ip=i; porta=p; dev=null; } }
    private static Coppia mia; static synchronized Coppia di(Context c){ if(mia==null) mia=new Coppia(c.getApplicationContext(),"coppia"); return mia; }

    private final Context c; private final SharedPreferences pr; private final Handler ui=new Handler(Looper.getMainLooper()); final CopyOnWriteArrayList<Ascolta> ascolta=new CopyOnWriteArrayList<>();
    volatile int ruolo; volatile String errore; /** Accetta dispositivi nuovi: solo con la schermata del collegamento aperta. */ volatile boolean accetta; private volatile Filo capo,veloce,prova; private volatile boolean voluto,provo; private volatile Meta ultima; private volatile List<Meta> rete=List.of();
    private ServerSocket porta; private BluetoothServerSocket bts; private NsdManager.RegistrationListener reg; private NsdManager.DiscoveryListener sco; final Map<String,Meta> vicini=Collections.synchronizedMap(new TreeMap<>());
    Coppia(Context c,String dove){ this.c=c; pr=c.getSharedPreferences(dove,0); File[] v=c.getCacheDir().listFiles((d,n)->n.startsWith("arrivo")||n.startsWith("manda")); if(v!=null) for(File f:v) if(System.currentTimeMillis()-f.lastModified()>86_400_000L&&!f.delete()) f.deleteOnExit(); }

    // ----- com'è adesso -----
    boolean legati(){ return capo!=null; } boolean mostro(){ return ruolo==MOSTRO; } boolean comandi(){ return ruolo==COMANDI; } boolean perWifi(){ return grosse()!=null; } boolean bluetooth(){ Filo f=capo; return f!=null&&f.bt; } boolean provo(){ return provo; }
    String altro(){ Filo f=capo; if(f==null) f=prova; return f==null?"":f.nome; } String codice(){ Filo f=prova; return f==null?null:f.codice; } boolean confermato(){ Filo f=prova; return f!=null&&f.siMio; }
    int porta(){ return porta==null?0:porta.getLocalPort(); }
    /** Il collegamento che regge le cose grosse. */
    private Filo grosse(){ Filo f=veloce,k=capo; return f!=null?f:k!=null&&!k.bt?k:null; }
    String id(){ String i=pr.getString("id",null); if(i==null){ i=UUID.randomUUID().toString(); pr.edit().putString("id",i).apply(); } return i; }
    String nome(){ String n=pr.getString("nome",null); if(n==null) n=android.provider.Settings.Global.getString(c.getContentResolver(),"device_name"); return n==null||n.isEmpty()?Build.MODEL:n; }
    private int versione(){ try{ return (int)c.getPackageManager().getPackageInfo(c.getPackageName(),0).getLongVersionCode(); }catch(PackageManager.NameNotFoundException e){ return 0; } }
    private void detto(){ ui.post(()->{ for(Ascolta a:ascolta) a.cambiata(); }); }

    // ----- Bluetooth -----
    static BluetoothAdapter radio(Context c){ BluetoothManager m=c.getSystemService(BluetoothManager.class); return m==null?null:m.getAdapter(); }
    static boolean permesso(Context c){ return Build.VERSION.SDK_INT<31||c.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED; }
    static boolean acceso(Context c){ BluetoothAdapter a=radio(c); return a!=null&&permesso(c)&&a.isEnabled(); }
    /** Telefoni e tablet già abbinati nelle impostazioni Bluetooth; cuffie, orologi e tastiere restano fuori. */
    List<Meta> abbinati(){ ArrayList<Meta> l=new ArrayList<>(); if(!acceso(c)) return l; for(BluetoothDevice d:radio(c).getBondedDevices()){ BluetoothClass k=d.getBluetoothClass(); int m=k==null?BluetoothClass.Device.Major.UNCATEGORIZED:k.getMajorDeviceClass(); if(m==BluetoothClass.Device.Major.AUDIO_VIDEO||m==BluetoothClass.Device.Major.WEARABLE||m==BluetoothClass.Device.Major.PERIPHERAL||m==BluetoothClass.Device.Major.HEALTH||m==BluetoothClass.Device.Major.TOY) continue; l.add(new Meta(d.getName()==null?d.getAddress():d.getName(),d)); } l.sort((a,b)->a.nome.compareToIgnoreCase(b.nome)); return l; }

    // ----- chi mostra la foto: aspetta -----
    synchronized void mostra(){ if(ruolo!=MOSTRO) ferma(); ruolo=MOSTRO; errore=null; if(porta==null) try{ final ServerSocket s=new ServerSocket(0); porta=s; filo("coppia rete",()->{ while(!s.isClosed()) try{ Socket k=s.accept(); k.setTcpNoDelay(true); filo("coppia saluto",()->accogli(k)); }catch(IOException e){ if(!s.isClosed()) SystemClock.sleep(500); } }); annuncia(s.getLocalPort()); }catch(IOException e){ android.util.Log.w("PeppeRaw","porta",e); }
        if(bts==null&&acceso(c)) try{ final BluetoothServerSocket b=radio(c).listenUsingRfcommWithServiceRecord("PeppeRaw",SERVIZIO); bts=b; filo("coppia bluetooth",()->{ while(bts==b) try{ BluetoothSocket k=b.accept(); filo("coppia saluto",()->accogli(k)); }catch(IOException e){ synchronized(this){ if(bts==b){ bts=null; try{ b.close(); }catch(IOException ignored){} detto(); } } return; } }); }catch(IOException|SecurityException e){ android.util.Log.w("PeppeRaw","bluetooth",e); } detto(); }
    boolean aspettaBluetooth(){ return bts!=null; }
    private void annuncia(int p){ NsdManager n=c.getSystemService(NsdManager.class); if(n==null) return; NsdServiceInfo i=new NsdServiceInfo(); i.setServiceName("PeppeRaw "+nome()); i.setServiceType(TIPO); i.setPort(p); reg=new NsdManager.RegistrationListener(){ @Override public void onRegistrationFailed(NsdServiceInfo s,int e){ android.util.Log.w("PeppeRaw","annuncio "+e); } @Override public void onUnregistrationFailed(NsdServiceInfo s,int e){} @Override public void onServiceRegistered(NsdServiceInfo s){} @Override public void onServiceUnregistered(NsdServiceInfo s){} }; try{ n.registerService(i,NsdManager.PROTOCOL_DNS_SD,reg); }catch(RuntimeException e){ reg=null; } }
    private void accogli(Closeable k){ Filo f=null; try{ f=new Filo(k,false); JSONObject io=f.saluta("capo"); if(io.optString("tipo").equals("veloce")){ synchronized(this){ Filo q=capo; if(!f.noto||q==null||!q.id.equals(f.id)) throw new IOException("non atteso"); Filo v=veloce; veloce=f; if(v!=null) v.chiudi(); } f.via(); detto(); return; }
            synchronized(this){ if(ruolo!=MOSTRO) throw new IOException("fermo"); if(!f.noto&&(!accetta||capo!=null||prova!=null)) throw new IOException("non atteso"); if(f.noto&&capo!=null&&!capo.id.equals(f.id)) throw new IOException("già collegato"); } accolto(f); }catch(Exception e){ android.util.Log.w("PeppeRaw","saluto: "+e.getMessage()); if(e instanceof Vecchia){ errore=e.getMessage(); detto(); } if(f!=null) f.chiudi(); else try{ k.close(); }catch(IOException ignored){} } }

    // ----- chi fa da comandi: cerca e si collega -----
    synchronized void comanda(){ if(ruolo!=COMANDI) ferma(); ruolo=COMANDI; errore=null; NsdManager n=c.getSystemService(NsdManager.class); if(n!=null&&sco==null){ vicini.clear(); final ArrayDeque<NsdServiceInfo> coda=new ArrayDeque<>(); final boolean[] in={false}; sco=new NsdManager.DiscoveryListener(){ @Override public void onStartDiscoveryFailed(String t,int e){ if(sco==this) sco=null; } @Override public void onStopDiscoveryFailed(String t,int e){} @Override public void onDiscoveryStarted(String t){} @Override public void onDiscoveryStopped(String t){}
            @Override public void onServiceFound(NsdServiceInfo i){ ui.post(()->{ coda.add(i); avanti(); }); } @Override public void onServiceLost(NsdServiceInfo i){ vicini.remove(i.getServiceName()); detto(); }
            /** Un indirizzo per volta: di più il telefono li rifiuta. */
            @SuppressWarnings("deprecation") private void avanti(){ if(in[0]||coda.isEmpty()) return; in[0]=true; NsdServiceInfo q=coda.poll(); n.resolveService(q,new NsdManager.ResolveListener(){ @Override public void onResolveFailed(NsdServiceInfo i,int e){ ui.post(()->{ in[0]=false; avanti(); }); } @Override public void onServiceResolved(NsdServiceInfo i){ if(i.getHost()!=null) vicini.put(q.getServiceName(),new Meta(q.getServiceName().replaceFirst("^PeppeRaw ",""),i.getHost().getHostAddress(),i.getPort())); detto(); ui.post(()->{ in[0]=false; avanti(); }); } }); } }; try{ n.discoverServices(TIPO,NsdManager.PROTOCOL_DNS_SD,sco); }catch(RuntimeException e){ sco=null; } } detto(); }
    void collega(Meta m){ if(provo||capo!=null) return; provo=true; errore=null; detto(); filo("coppia collega",()->{ String e=prova(m,"capo"); provo=false; if(e!=null) errore=e; else { ultima=m; voluto=true; } detto(); }); }
    /** null = riuscito. */
    private String prova(Meta m,String tipo){ Filo f=null; Closeable k=null; try{ if(m.dev!=null){ if(!acceso(c)) return "Il Bluetooth è spento."; BluetoothSocket b=m.dev.createRfcommSocketToServiceRecord(SERVIZIO); k=b; b.connect(); } else { Socket s=new Socket(); k=s; s.connect(new InetSocketAddress(m.ip,m.porta),2500); s.setTcpNoDelay(true); } f=new Filo(k,true); f.saluta(tipo); if(tipo.equals("veloce")){ synchronized(this){ Filo q=capo; if(!f.noto||q==null||!q.id.equals(f.id)) throw new IOException("non atteso"); veloce=f; } f.via(); detto(); return null; } accolto(f); return null; }
        catch(Exception e){ android.util.Log.w("PeppeRaw","collega: "+e); if(f!=null) f.chiudi(); else if(k!=null) try{ k.close(); }catch(IOException ignored){} return e instanceof Vecchia?e.getMessage():m.nome+" non risponde. Controlla che di là sia aperto «Mostro la foto»"+(m.dev!=null?" e che il Bluetooth sia acceso.":" e che siate sulla stessa rete Wi-Fi."); } }
    /** Caduto il collegamento, chi fa da comandi riprova da solo finché non si scollega. */
    private void riprova(){ if(provo) return; provo=true; filo("coppia riprova",()->{ while(voluto&&ruolo==COMANDI&&capo==null){ ArrayList<Meta> l=new ArrayList<>(); if(ultima!=null) l.add(ultima); l.addAll(rete); for(Meta m:l) if(voluto&&capo==null&&prova(m,"capo")==null) break; if(capo==null) SystemClock.sleep(2500); } provo=false; detto(); }); }

    // ----- la prima volta il codice, poi si riconoscono -----
    private void accolto(Filo f){ if(f.noto){ diventa(f); f.via(); return; } synchronized(this){ Filo v=prova; prova=f; if(v!=null) v.chiudi(); } f.via(); detto(); }
    void conferma(boolean si){ Filo f=prova; if(f==null) return; if(!si){ f.manda(msg("no")); ui.postDelayed(f::chiudi,300); synchronized(this){ prova=null; } detto(); return; } f.siMio=true; f.manda(msg("ok")); if(f.siSuo) nuovo(f); else detto(); }
    private void nuovo(Filo f){ synchronized(this){ if(prova!=f) return; prova=null; } pr.edit().putString("k_"+f.id,b64(f.chiave)).putString("n_"+f.id,f.nome).apply(); diventa(f); }
    private void diventa(Filo f){ Filo v; synchronized(this){ v=capo; capo=f; errore=null; } if(v!=null) v.chiudi(); if(ruolo==MOSTRO&&f.bt) f.manda(indirizzi()); if(ruolo==COMANDI){ voluto=true; if(f.bt) filo("coppia wifi",()->{ while(capo==f){ if(veloce==null) for(Meta m:rete) if(capo==f&&veloce==null&&prova(m,"veloce")==null) break; SystemClock.sleep(4000); if(capo==f&&veloce==null) f.manda(msg("rete?")); } }); } detto(); }
    boolean conosciuto(){ for(String k:pr.getAll().keySet()) if(k.startsWith("k_")) return true; return false; }
    void dimentica(){ SharedPreferences.Editor e=pr.edit(); for(String k:pr.getAll().keySet()) if(k.startsWith("k_")||k.startsWith("n_")) e.remove(k); e.apply(); ferma(); }
    /** Chiude tutto: nessuno può più collegarsi. */
    void ferma(){ Filo[] f; synchronized(this){ voluto=false; f=new Filo[]{capo,veloce,prova}; ruolo=FERMO; capo=veloce=prova=null; ultima=null; rete=List.of(); if(porta!=null) try{ porta.close(); }catch(IOException ignored){} porta=null; BluetoothServerSocket b=bts; bts=null; if(b!=null) try{ b.close(); }catch(IOException ignored){} NsdManager n=c.getSystemService(NsdManager.class); try{ if(reg!=null) n.unregisterService(reg); }catch(RuntimeException ignored){} try{ if(sco!=null) n.stopServiceDiscovery(sco); }catch(RuntimeException ignored){} reg=null; sco=null; } for(Filo x:f) if(x!=null) x.saluto(); detto(); }
    private void perso(Filo f,boolean voluta){ boolean era=false; Filo v=null; synchronized(this){ if(prova==f){ prova=null; if(!voluta&&ruolo==COMANDI&&errore==null) errore="Di là non era pronto. Apri «Mostro la foto» e riprova."; } if(veloce==f) veloce=null; if(capo==f){ capo=null; era=true; v=veloce; veloce=null; if(voluta) voluto=false; } } if(v!=null) v.chiudi(); detto(); if(era&&ruolo==COMANDI&&voluto) riprova(); }
    private JSONObject indirizzi(){ JSONArray a=new JSONArray(); try{ for(NetworkInterface n:Collections.list(NetworkInterface.getNetworkInterfaces())) if(n.isUp()&&!n.isLoopback()&&!n.isPointToPoint()) for(InetAddress i:Collections.list(n.getInetAddresses())) if(i instanceof Inet4Address&&i.isSiteLocalAddress()) a.put(i.getHostAddress()); }catch(SocketException ignored){} JSONObject m=msg("rete"); try{ m.put("ip",a).put("porta",porta()); }catch(JSONException ignored){} return m; }

    // ----- mandare -----
    static JSONObject msg(String t){ try{ return new JSONObject().put("t",t); }catch(JSONException e){ throw new IllegalStateException(e); } }
    void manda(JSONObject m){ Filo f=capo; if(f!=null) f.manda(m); }
    /** Il file parte sul Wi-Fi se c'è, altrimenti sul Bluetooth. fine: null se è arrivato in fondo. */
    void manda(JSONObject m,File f,DoublePredicate quanto,Consumer<String> fine){ Filo x=grosse(); if(x==null) x=capo; if(x==null){ fine.accept("Il collegamento non c'è più."); return; } x.manda(new Invio(m,f,quanto,fine)); }
    private static final class Invio { final JSONObject m; final File f; final DoublePredicate quanto; final Consumer<String> fine; long off; int n; RandomAccessFile r; Invio(JSONObject m,File f,DoublePredicate q,Consumer<String> e){ this.m=m; this.f=f; quanto=q; fine=e; } }
    private static final class Arrivo { JSONObject m; File f; OutputStream o; long tot,fatti; }

    // ----- numeri e chiavi -----
    private static final SecureRandom CASO=new SecureRandom();
    private static String b64(byte[] b){ return Base64.encodeToString(b,Base64.NO_WRAP); } private static byte[] da64(String s){ return Base64.decode(s,Base64.NO_WRAP); }
    private static byte[] sha(String s) throws GeneralSecurityException { return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)); }
    private static byte[] hmac(byte[] k,byte[] d,String z) throws GeneralSecurityException { Mac m=Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(k,"HmacSHA256")); m.update(d); return m.doFinal(z.getBytes(StandardCharsets.UTF_8)); }
    private static void filo(String n,Runnable r){ Thread t=new Thread(r,n); t.setDaemon(true); t.start(); }
    /** Di là c'è un'altra versione. */
    private static final class Vecchia extends IOException { Vecchia(String s){ super(s); } }

    /** Un collegamento aperto, qualunque strada faccia. */
    final class Filo {
        final Closeable s; final boolean bt,primo; private final DataInputStream in; private final DataOutputStream out; private SecretKeySpec kIn,kOut; private long nIn,nOut; volatile String id="",nome="",codice=""; byte[] chiave; boolean noto; volatile boolean siMio,siSuo; private volatile boolean chiuso; private volatile long sentito; private final ArrayDeque<JSONObject> posta=new ArrayDeque<>(); private final ArrayDeque<Invio> grandi=new ArrayDeque<>(); private final HashMap<Integer,Arrivo> arrivi=new HashMap<>(); private int numero;
        Filo(Closeable k,boolean primo) throws IOException { s=k; this.primo=primo; bt=k instanceof BluetoothSocket; in=new DataInputStream(new BufferedInputStream(bt?((BluetoothSocket)k).getInputStream():((Socket)k).getInputStream(),1<<16)); out=new DataOutputStream(new BufferedOutputStream(bt?((BluetoothSocket)k).getOutputStream():((Socket)k).getOutputStream(),1<<16)); }
        private void chiaro(String t) throws IOException { byte[] b=t.getBytes(StandardCharsets.UTF_8); out.writeInt(b.length); out.write(b); out.flush(); }
        private String chiaro() throws IOException { int n=in.readInt(); if(n<2||n>4096) throw new IOException("saluto sbagliato"); byte[] b=new byte[n]; in.readFully(b); return new String(b,StandardCharsets.UTF_8); }
        private void stessa(int v) throws Vecchia { if(v!=versione()) throw new Vecchia("Di là c'è un'altra versione di PeppeRaw (V"+String.format(Locale.ROOT,"%02d",v)+", qui V"+String.format(Locale.ROOT,"%02d",versione())+"): installa la stessa su tutti e due."); }
        /** Si scambiano le chiavi. Chi comincia si impegna sulla sua prima di vedere l'altra: così nessuno in mezzo può scegliersi il codice. */
        JSONObject saluta(String tipo) throws Exception { boolean[] finito={false}; ui.postDelayed(()->{ if(!finito[0]) try{ s.close(); }catch(IOException ignored){} },15000); try{ KeyPairGenerator g=KeyPairGenerator.getInstance("EC"); g.initialize(new ECGenParameterSpec("secp256r1"),CASO); KeyPair k=g.generateKeyPair(); byte[] n=new byte[16]; CASO.nextBytes(n); String mio=new JSONObject().put("v",versione()).put("id",id()).put("nome",nome()).put("pub",b64(k.getPublic().getEncoded())).put("n",b64(n)).put("tipo",tipo).toString(),suo;
                if(primo){ chiaro(new JSONObject().put("v",versione()).put("impegno",b64(sha(mio))).toString()); suo=chiaro(); stessa(new JSONObject(suo).getInt("v")); chiaro(mio); } else { JSONObject p=new JSONObject(chiaro()); chiaro(mio); stessa(p.getInt("v")); suo=chiaro(); if(!MessageDigest.isEqual(sha(suo),da64(p.getString("impegno")))) throw new IOException("impegno non mantenuto"); }
                JSONObject o=new JSONObject(suo); stessa(o.getInt("v")); id=o.getString("id"); nome=o.getString("nome"); if(!id.matches("[0-9a-f-]{36}")||id.equals(id())) throw new IOException("identità sbagliata"); if(nome.length()>60) nome=nome.substring(0,60); byte[] t=sha(primo?mio+"\n"+suo:suo+"\n"+mio); KeyAgreement a=KeyAgreement.getInstance("ECDH"); a.init(k.getPrivate()); a.doPhase(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(da64(o.getString("pub")))),true); byte[] base=hmac(a.generateSecret(),t,"base"); kOut=new SecretKeySpec(hmac(base,t,primo?"A":"B"),"AES"); kIn=new SecretKeySpec(hmac(base,t,primo?"B":"A"),"AES"); chiave=hmac(base,t,"coppia"); codice=String.format(Locale.ROOT,"%06d",Long.remainderUnsigned(ByteBuffer.wrap(t).getLong(),1_000_000));
                String z=pr.getString("k_"+id,null); byte[] sa=z==null?new byte[32]:da64(z); scrivi(0,comprimi(new JSONObject().put("so",z!=null).put("m",z==null?"":b64(hmac(sa,t,primo?"A":"B"))))); JSONObject q=new JSONObject(espandi(leggi())); noto=z!=null&&q.optBoolean("so")&&MessageDigest.isEqual(da64(q.optString("m")),hmac(sa,t,primo?"B":"A")); sentito=SystemClock.elapsedRealtime(); return o; } finally { finito[0]=true; } }
        private byte[] nonce(long n){ return ByteBuffer.allocate(12).putInt(0).putLong(n).array(); }
        private void scrivi(int tipo,byte[] d) throws Exception { Cipher k=Cipher.getInstance("AES/GCM/NoPadding"); k.init(Cipher.ENCRYPT_MODE,kOut,new GCMParameterSpec(128,nonce(nOut++))); byte[] a=k.update(new byte[]{(byte)tipo}),b=k.doFinal(d); int la=a==null?0:a.length; out.writeInt(la+b.length); if(la>0) out.write(a); out.write(b); out.flush(); }
        /** Il primo byte dice cos'è: 0 un messaggio, 1 un pezzo di file. */
        private byte[] leggi() throws Exception { int n=in.readInt(); if(n<17||n>GRANDE) throw new IOException("dati rovinati"); byte[] b=new byte[n]; in.readFully(b); Cipher k=Cipher.getInstance("AES/GCM/NoPadding"); k.init(Cipher.DECRYPT_MODE,kIn,new GCMParameterSpec(128,nonce(nIn++))); return k.doFinal(b); }
        private byte[] comprimi(JSONObject m) throws IOException { ByteArrayOutputStream b=new ByteArrayOutputStream(); try(DeflaterOutputStream d=new DeflaterOutputStream(b)){ d.write(m.toString().getBytes(StandardCharsets.UTF_8)); } return b.toByteArray(); }
        private String espandi(byte[] d) throws IOException { if(d[0]!=0) throw new IOException("dati rovinati"); ByteArrayOutputStream o=new ByteArrayOutputStream(); try(InflaterInputStream i=new InflaterInputStream(new ByteArrayInputStream(d,1,d.length-1))){ byte[] b=new byte[1<<15]; int k; while((k=i.read(b))>0){ o.write(b,0,k); if(o.size()>4*GRANDE) throw new IOException("dati troppo grandi"); } } return o.toString("UTF-8"); }

        void via(){ filo("coppia legge",this::legge); filo("coppia scrive",this::scrive); }
        /** Regolazioni e strumento: conta solo l'ultimo, quelli in attesa si buttano. */
        void manda(JSONObject m){ synchronized(posta){ String t=m.optString("t"); if(t.equals("s")||t.equals("r")) posta.removeIf(x->x.optString("t").equals(t)); posta.add(m); posta.notifyAll(); } }
        void manda(Invio i){ Invio via=null; synchronized(posta){ if(chiuso) via=i; else { if("foto".equals(i.m.optString("t"))) for(Iterator<Invio> z=grandi.iterator();z.hasNext();){ Invio x=z.next(); if("foto".equals(x.m.optString("t"))&&x.r==null){ z.remove(); via=x; } } i.n=++numero; grandi.add(i); posta.notifyAll(); } } if(via!=null) finito(via,"Fermato"); }
        private void finito(Invio i,String e){ if(i.r!=null) try{ i.r.close(); }catch(IOException ignored){} ui.post(()->i.fine.accept(e)); }
        private void scrive(){ long ultimo=SystemClock.elapsedRealtime(); byte[] b=new byte[4+(bt?6000:60000)]; try{ while(!chiuso){ JSONObject m; Invio g; synchronized(posta){ if(posta.isEmpty()&&grandi.isEmpty()) posta.wait(1500); m=posta.poll(); g=m==null?grandi.peek():null; } long ora=SystemClock.elapsedRealtime(); if(ora-sentito>16000) throw new IOException("di là non risponde");
                if(m!=null){ scrivi(0,comprimi(m)); ultimo=ora; } else if(g!=null){ if(g.r==null){ g.r=new RandomAccessFile(g.f,"r"); scrivi(0,comprimi(msg("file").put("n",g.n).put("tot",g.r.length()).put("m",g.m))); } ByteBuffer.wrap(b).putInt(g.n); int k=g.r.read(b,4,b.length-4); if(k>0){ scrivi(1,k==b.length-4?b:Arrays.copyOf(b,k+4)); g.off+=k; if(!g.quanto.test(g.off/(double)g.r.length())){ scrivi(0,comprimi(msg("basta").put("n",g.n))); synchronized(posta){ grandi.remove(g); } finito(g,"Fermato"); continue; } } if(k<=0||g.off>=g.r.length()){ synchronized(posta){ grandi.remove(g); } finito(g,null); } ultimo=ora; } else if(ora-ultimo>4000){ scrivi(0,comprimi(msg("ci sono"))); ultimo=ora; } } }catch(Exception e){ if(!chiuso) android.util.Log.w("PeppeRaw","coppia scrive: "+e); } chiudi(); }
        private void legge(){ boolean voluta=false; try{ while(!chiuso){ byte[] d=leggi(); sentito=SystemClock.elapsedRealtime(); if(d[0]==1){ int n=ByteBuffer.wrap(d,1,4).getInt(); Arrivo a=arrivi.get(n); if(a==null) throw new IOException("pezzo non atteso"); a.fatti+=d.length-5; if(a.fatti>a.tot) throw new IOException("file più lungo del detto"); a.o.write(d,5,d.length-5); if(a.fatti==a.tot) finito(n,a); continue; } JSONObject m=new JSONObject(espandi(d)); String t=m.optString("t"); switch(t){ case "ci sono": break; case "ok": siSuo=true; if(siMio) nuovo(this); else detto(); break; case "no": errore="Di là hanno detto che il codice è diverso."; voluta=true; throw new IOException("no"); case "ciao": voluta=true; throw new IOException("ciao");
                case "rete?": if(capo==this) manda(indirizzi()); break; case "rete": ArrayList<Meta> l=new ArrayList<>(); JSONArray a=m.optJSONArray("ip"); for(int i=0;a!=null&&i<a.length()&&i<8;i++) if(a.getString(i).matches("[0-9.]{7,15}")) l.add(new Meta(nome,a.getString(i),m.getInt("porta"))); if(capo==this) rete=l; break;
                case "basta": Arrivo b=arrivi.remove(m.getInt("n")); if(b!=null){ b.o.close(); if(!b.f.delete()) b.f.deleteOnExit(); } break;
                case "file": if(capo!=this&&veloce!=this) throw new IOException("file prima del codice"); Arrivo z=new Arrivo(); z.m=m.getJSONObject("m"); z.tot=m.getLong("tot"); if(z.tot<=0||z.tot>c.getCacheDir().getUsableSpace()-50_000_000L) throw new IOException("spazio insufficiente"); z.f=File.createTempFile("arrivo",".tmp",c.getCacheDir()); z.o=new BufferedOutputStream(new FileOutputStream(z.f),1<<16); arrivi.put(m.getInt("n"),z); break;
                default: if(capo==this||veloce==this) ui.post(()->{ for(Ascolta x:ascolta) x.arrivato(m,null); }); } } }catch(Exception e){ if(!chiuso) android.util.Log.w("PeppeRaw","coppia legge: "+e); } for(Arrivo a:arrivi.values()){ try{ a.o.close(); }catch(IOException ignored){} if(!a.f.delete()) a.f.deleteOnExit(); } if(voluta) saluta=true; chiudi(); }
        private void finito(int n,Arrivo a) throws IOException { arrivi.remove(n); a.o.close(); boolean cat=a.m.optString("t").equals("catalogo"); ui.post(()->{ if(cat) HomeActivity.arrivati.add(a.f); else if(ascolta.isEmpty()&&!a.f.delete()) a.f.deleteOnExit(); for(Ascolta x:ascolta) x.arrivato(a.m,cat?null:a.f); }); }
        private volatile boolean saluta;
        /** Si scollega dicendolo, così di là non si riprova. */
        void saluto(){ manda(msg("ciao")); ui.postDelayed(this::chiudi,400); }
        void chiudi(){ synchronized(posta){ if(chiuso) return; chiuso=true; posta.notifyAll(); } try{ s.close(); }catch(IOException ignored){} ArrayList<Invio> l; synchronized(posta){ l=new ArrayList<>(grandi); grandi.clear(); } for(Invio i:l) finito(i,"Il collegamento è caduto."); perso(this,saluta); }
    }
}
