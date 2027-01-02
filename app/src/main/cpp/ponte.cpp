// Ponte fra l'app Android e il motore
#include <jni.h>
#include <android/bitmap.h>
#ifndef _WIN32
#include <sys/mman.h>
#endif
#include <sys/stat.h>
#include <unistd.h>
#include <new>
#include "motore.h"
using namespace peppe;
typedef std::shared_ptr<Foto> FotoP;
struct File_ { const uint8_t*p=nullptr;size_t n=0;bool m=false;std::vector<uint8_t>v;
#ifdef _WIN32
  explicit File_(int fd){
#else
  explicit File_(int fd){struct stat s;if(!fstat(fd,&s)&&S_ISREG(s.st_mode)&&s.st_size>0){void*q=mmap(nullptr,s.st_size,PROT_READ,MAP_PRIVATE,fd,0);if(q!=MAP_FAILED){p=(const uint8_t*)q;n=s.st_size;m=true;return;}}
#endif
    uint8_t b[65536];ssize_t k;while((k=read(fd,b,sizeof b))>0)v.insert(v.end(),b,b+k);p=v.data();n=v.size();}
  ~File_(){
#ifndef _WIN32
    if(m)munmap((void*)p,n);
#endif
  } };
static void lancia(JNIEnv*e,const char*m){e->ThrowNew(e->FindClass("java/io/IOException"),m);}
#define F(r,n) extern "C" JNIEXPORT r JNICALL Java_it_pepperaw_Motore_##n
struct Fl{JNIEnv*e;jfloatArray a;jfloat*p;int n;Fl(JNIEnv*e,jfloatArray a):e(e),a(a),p(a?e->GetFloatArrayElements(a,nullptr):nullptr),n(a?e->GetArrayLength(a):0){}~Fl(){if(a)e->ReleaseFloatArrayElements(a,p,JNI_ABORT);}};
F(jlong,apri)(JNIEnv*e,jclass,jint fd,jint resa,jboolean tiff){try{File_ f(fd);std::string er;FotoP r=tiff?apriTiff(f.p,f.n,er):apriRaw(f.p,f.n,resa,er);if(!r){lancia(e,er.c_str());return 0;}return (jlong)new FotoP(r);}catch(std::bad_alloc&){lancia(e,"Memoria insufficiente per questa foto");}catch(std::exception&x){lancia(e,x.what());}catch(...){lancia(e,"Errore nella lettura della foto");}return 0;}
F(jlong,daBitmap)(JNIEnv*e,jclass,jobject b,jint sp){AndroidBitmapInfo i;void*p;if(AndroidBitmap_getInfo(e,b,&i)||i.format!=ANDROID_BITMAP_FORMAT_RGBA_8888||AndroidBitmap_lockPixels(e,b,&p)){lancia(e,"Immagine non leggibile");return 0;}jlong r=0;try{r=(jlong)new FotoP(apriPixel((uint8_t*)p,i.width,i.height,i.stride,sp));}catch(...){lancia(e,"Memoria insufficiente");}AndroidBitmap_unlockPixels(e,b);return r;}
// impronta dell'originale: se il file cambia, l'anteprima non vale piu'
static int64_t orma(int fd){struct stat s;if(fd<0||fstat(fd,&s)||s.st_size<=0)return 0;return (int64_t)s.st_size*1000003+(int64_t)s.st_mtime;}
F(jlong,apriConRumore)(JNIEnv*e,jclass,jint fd,jint resa,jint fr,jint ai){try{File_ f(fd),g(fr);std::string er;FotoP r=apriRaw(f.p,f.n,resa,er,g.p,g.n,orma(fd),ai);if(!r){lancia(e,er.c_str());return 0;}return (jlong)new FotoP(r);}catch(std::bad_alloc&){lancia(e,"Memoria insufficiente per questa foto");}catch(std::exception&x){lancia(e,x.what());}catch(...){lancia(e,"Errore nella lettura della foto");}return 0;}
static Blob retta(JNIEnv*e,jobject b){Blob x;if(b){x.p=e->GetDirectBufferAddress(b);x.n=(size_t)e->GetDirectBufferCapacity(b);}return x;}
F(jstring,riduciRumore)(JNIEnv*e,jclass,jint fd,jobject a,jobject x,jint fili,jint fo){std::string er;bool ok=false;try{File_ f(fd);ok=riduciRumore(f.p,f.n,retta(e,a),retta(e,x),fili,orma(fd),fo,er);}catch(std::bad_alloc&){er="Memoria insufficiente per questa foto";}catch(std::exception&z){er=z.what();}catch(...){er="Non riuscito";}for(char&c:er)if((unsigned char)c<32||(unsigned char)c>126)c=' ';return ok?nullptr:e->NewStringUTF(er.empty()?"Non riuscito":er.c_str());}
F(jint,rumoreAvanti)(JNIEnv*,jclass){int t=rumTot;return t>0?(int)(1000LL*rumFatto/t):0;}
F(void,rumoreFerma)(JNIEnv*,jclass,jboolean s){rumStop=s;}
F(jint,rumoreDi)(JNIEnv*,jclass,jlong h){return h?(**(FotoP*)h).ai:0;}
F(jboolean,salvaAnteprima)(JNIEnv*,jclass,jlong h,jint lato,jint fo,jint fd){try{auto a=anteprima(**(FotoP*)h,lato);return a&&scriviAnteprima(*a,lato,orma(fo),fd);}catch(...){return false;}}
F(jlong,apriAnteprima)(JNIEnv*,jclass,jint fd,jint fo,jint lato){try{File_ f(fd);auto r=leggiAnteprima(f.p,f.n,lato,orma(fo));return r?(jlong)new FotoP(r):0;}catch(...){return 0;}}
F(jint,ridotta)(JNIEnv*,jclass,jlong h){auto&f=**(FotoP*)h;return piena(f)?0:std::max(f.mip[0].w,f.mip[0].h);}
F(void,completa)(JNIEnv*,jclass,jlong h,jlong k){completa(**(FotoP*)h,**(FotoP*)k);}
F(void,chiudi)(JNIEnv*,jclass,jlong h){delete (FotoP*)h;}
F(jstring,info)(JNIEnv*e,jclass,jlong h){auto&f=**(FotoP*)h;std::string s;for(unsigned char c:f.info)s+=(c<32||c>126)?'?':(char)c;return e->NewStringUTF(s.c_str());}
F(jstring,lente)(JNIEnv*e,jclass,jlong h){if(!h)return e->NewStringUTF("");auto&f=**(FotoP*)h;return e->NewStringUTF(f.lente.c?f.lente.nome.c_str():"");}
F(jfloatArray,dati)(JNIEnv*e,jclass,jlong h){auto&f=**(FotoP*)h;float v[6]={(float)f.w,(float)f.h,f.kelvin0,f.tinta0,f.raw?1.f:0.f,f.sigmaL};auto a=e->NewFloatArray(6);e->SetFloatArrayRegion(a,0,6,v);return a;}
F(jintArray,misure)(JNIEnv*e,jclass,jlong h,jfloatArray P){Fl p(e,P);int v[2];misure(**(FotoP*)h,p.p,v[0],v[1]);auto a=e->NewIntArray(2);e->SetIntArrayRegion(a,0,2,v);return a;}
#ifndef FOTOLUCE_PC
F(jboolean,rendi)(JNIEnv*e,jclass,jlong h,jfloatArray P,jfloatArray L,jdouble s,jint x,jint y,jint w,jint hh,jobject b,jint riga,jint mostra){Fl p(e,P),l(e,L);AndroidBitmapInfo i;void*q;if(p.n<NPAR||AndroidBitmap_getInfo(e,b,&i)||(int)i.width<w||(int)i.height<riga+hh||AndroidBitmap_lockPixels(e,b,&q))return false;bool ok=true;try{rendi(**(FotoP*)h,p.p,l.p,l.n/L_N,s,x,y,w,hh,(uint8_t*)q+(size_t)riga*i.stride,i.stride,nullptr,mostra);}catch(...){ok=false;}AndroidBitmap_unlockPixels(e,b);return ok;}
#else
bool rendiRighe(JNIEnv*e,jobject b,int riga,int w,int hh,const std::vector<uint8_t>&v);
F(jboolean,rendi)(JNIEnv*e,jclass,jlong h,jfloatArray P,jfloatArray L,jdouble s,jint x,jint y,jint w,jint hh,jobject b,jint riga,jint mostra){Fl p(e,P),l(e,L);AndroidBitmapInfo i;if(p.n<NPAR||AndroidBitmap_getInfo(e,b,&i)||(int)i.width<w||(int)i.height<riga+hh)return false;try{std::vector<uint8_t>v((size_t)w*hh*4);rendi(**(FotoP*)h,p.p,l.p,l.n/L_N,s,x,y,w,hh,v.data(),w*4,nullptr,mostra);return rendiRighe(e,b,riga,w,hh,v);}catch(...){return false;}}
#endif
F(jboolean,tiff)(JNIEnv*e,jclass,jlong h,jfloatArray P,jfloatArray L,jdouble s,jint fd){Fl p(e,P),l(e,L);try{return scriviTiff(**(FotoP*)h,p.p,l.p,l.n/L_N,s,fd);}catch(...){return false;}}
F(jfloatArray,contagocce)(JNIEnv*e,jclass,jlong h,jfloatArray P,jfloat u,jfloat v,jint modo){Fl p(e,P);float r[3]={0,0,0};auto&f=**(FotoP*)h;if(modo==6){float o[7];autoDettaglio(f,p.p,o);auto a=e->NewFloatArray(7);e->SetFloatArrayRegion(a,0,7,o);return a;}if(modo==0)contagocce(f,p.p,u,v,r[0],r[1]);else if(modo==1)coloreIn(f,p.p,u,v,r);else if(modo==2)versoSorgente(f,p.p,u,v,r[0],r[1]);else if(modo==4)versoPiano(f,p.p,u,v,r[0],r[1]);else if(modo==5)biancoAuto(f,r[0],r[1]);else autom(f,p.p,r);auto a=e->NewFloatArray(3);e->SetFloatArrayRegion(a,0,3,r);return a;}
// k: numero del livello; -1 protezione del ritocco. d puo' contenere due piani (aggiunte e cancellature)
F(void,segni)(JNIEnv*e,jclass,jlong h,jfloatArray v){Fl p(e,v);try{segniFin(**(FotoP*)h,p.p,p.n);}catch(...){}}
F(void,maschera)(JNIEnv*e,jclass,jlong h,jint k,jint w,jint hh,jbyteArray d){auto&f=**(FotoP*)h;if(k>=0&&(int)f.masch.size()<=k)f.masch.resize(k+1);auto&m=k<=-10?f.finPen[std::min(7,-10-k)]:k<0?f.prot:f.masch[k];if(!d){m.w=m.h=0;m.d.clear();return;}m.w=w;m.h=hh;int n=e->GetArrayLength(d);m.d.resize(n);e->GetByteArrayRegion(d,0,n,(jbyte*)m.d.data());}
static Blob blob(JNIEnv*e,jobject b){Blob o;if(b){o.p=e->GetDirectBufferAddress(b);o.n=(size_t)e->GetDirectBufferCapacity(b);}return o;}
F(jobjectArray,rete)(JNIEnv*e,jclass,jstring chi,jobject b,jfloatArray x,jlongArray d,jint fili){const char*n=e->GetStringUTFChars(chi,nullptr);std::string k=n;e->ReleaseStringUTFChars(chi,n);std::vector<float>v(e->GetArrayLength(x));std::vector<jlong>q(e->GetArrayLength(d));if(v.empty()||q.empty())return nullptr;e->GetFloatArrayRegion(x,0,(jsize)v.size(),&v[0]);e->GetLongArrayRegion(d,0,(jsize)q.size(),&q[0]);std::vector<int64_t>m(q.begin(),q.end());std::vector<std::vector<float>>o;std::string er;if(!reteLibera(k,blob(e,b),v,m,fili,o,er)){lancia(e,er.c_str());return nullptr;}jobjectArray r=e->NewObjectArray((jsize)o.size(),e->FindClass("[F"),nullptr);if(!r)return nullptr;for(size_t i=0;i<o.size();i++){jfloatArray z=e->NewFloatArray((jsize)o[i].size());if(!z)return nullptr;e->SetFloatArrayRegion(z,0,(jsize)o[i].size(),o[i].data());e->SetObjectArrayElement(r,(jsize)i,z);e->DeleteLocalRef(z);}return r;}
F(void,scordaRete)(JNIEnv*e,jclass,jstring chi){const char*n=e->GetStringUTFChars(chi,nullptr);scordaRete(n);e->ReleaseStringUTFChars(chi,n);}
F(jfloatArray,scena)(JNIEnv*e,jclass,jobject r,jintArray q,jint w,jint h){if(w<1||h<1||e->GetArrayLength(q)<w*h)return nullptr;std::vector<uint32_t>v((size_t)w*h);e->GetIntArrayRegion(q,0,w*h,(jint*)&v[0]);float p[1000];std::string er;if(!scena(blob(e,r),&v[0],w,h,p,er))return nullptr;jfloatArray o=e->NewFloatArray(1000);if(o)e->SetFloatArrayRegion(o,0,1000,p);return o;}
F(jstring,togli)(JNIEnv*e,jclass,jlong h,jobject r,jint w,jint hh,jbyteArray d,jint var,jfloat op){std::string er;bool ok=false;try{if(w<2||hh<2||e->GetArrayLength(d)<(jsize)((size_t)w*hh))return e->NewStringUTF("Selezione non valida");std::vector<uint8_t>v((size_t)w*hh);e->GetByteArrayRegion(d,0,v.size(),(jbyte*)v.data());ok=togli(**(FotoP*)h,blob(e,r),w,hh,&v[0],var,op,er);}catch(...){er="Memoria insufficiente";}for(char&x:er)if((unsigned char)x<32||(unsigned char)x>126)x=' ';return ok?nullptr:e->NewStringUTF(er.empty()?"Non riuscito":er.c_str());}
F(jstring,analizza)(JNIEnv*e,jclass,jlong h,jobject a,jobject b,jobject c,jobject d,jint lato){std::string er;bool ok=false;try{ok=analizza(**(FotoP*)h,blob(e,a),blob(e,b),blob(e,c),blob(e,d),lato,er);}catch(...){er="Riconoscimento non riuscito";}for(char&x:er)if((unsigned char)x<32||(unsigned char)x>126)x=' ';return ok?nullptr:e->NewStringUTF(er.empty()?"Riconoscimento non riuscito":er.c_str());}
static jbyteArray bytes(JNIEnv*e,const std::vector<uint8_t>&v){if(v.empty())return nullptr;auto a=e->NewByteArray(v.size());if(a)e->SetByteArrayRegion(a,0,v.size(),(const jbyte*)v.data());return a;}
F(jbyteArray,persona)(JNIEnv*e,jclass,jlong h){std::vector<uint8_t>o;salvaPersona(**(FotoP*)h,o);return bytes(e,o);}
F(jboolean,mettiPersona)(JNIEnv*e,jclass,jlong h,jbyteArray d){std::vector<uint8_t>v(e->GetArrayLength(d));e->GetByteArrayRegion(d,0,v.size(),(jbyte*)v.data());try{return leggiPersona(**(FotoP*)h,v.data(),v.size());}catch(...){return false;}}
// area della persona, poi per ogni viso 470 punti x,y
F(jfloatArray,visi)(JNIEnv*e,jclass,jlong h){auto p=std::atomic_load(&(**(FotoP*)h).pers);if(!p)return nullptr;std::vector<float>o{(float)p->area};for(auto&v:p->visi)for(int i=0;i<470;i++){o.push_back(v.x[i]);o.push_back(v.y[i]);}auto a=e->NewFloatArray(o.size());e->SetFloatArrayRegion(a,0,o.size(),o.data());return a;}
F(jbyteArray,maschAuto)(JNIEnv*e,jclass,jlong h,jint tipo,jint viso,jintArray mis){try{int v[3]={0,0,0};std::vector<uint8_t>o;v[2]=maschAuto(**(FotoP*)h,tipo,viso,v[0],v[1],o)?1:0;e->SetIntArrayRegion(mis,0,3,v);return v[2]?bytes(e,o):nullptr;}catch(...){return nullptr;}}
F(jfloatArray,correggi)(JNIEnv*e,jclass,jlong h,jint modo,jfloatArray xy,jfloat r,jfloat m,jfloat op,jboolean trova,jfloat dx,jfloat dy){Fl p(e,xy);float v[2]={dx,dy};bool ok=false;try{ok=correggi(**(FotoP*)h,modo,p.p,p.n/2,r,m,op,trova,v[0],v[1]);}catch(...){}if(!ok)return nullptr;auto a=e->NewFloatArray(2);e->SetFloatArrayRegion(a,0,2,v);return a;}
F(void,fluido)(JNIEnv*e,jclass,jlong h,jint modo,jfloatArray xy,jfloat r,jfloat fz){if(modo<0){azzeraFluido(**(FotoP*)h);return;}Fl p(e,xy);try{if(modo==9)fluidoZone(**(FotoP*)h,p.p,p.n/6);else fluido(**(FotoP*)h,modo,p.p,p.n/2,r,fz);}catch(...){}}
F(jfloatArray,mappa)(JNIEnv*e,jclass,jlong h,jfloatArray P,jdouble x0,jdouble y0,jdouble x1,jdouble y1,jint nx,jint ny){Fl p(e,P);std::vector<float>o((size_t)nx*ny*2);mappa(**(FotoP*)h,p.p,x0,y0,x1,y1,nx,ny,&o[0]);auto a=e->NewFloatArray(o.size());if(a)e->SetFloatArrayRegion(a,0,o.size(),&o[0]);return a;}
F(jbyteArray,blocco)(JNIEnv*e,jclass,jlong h,jintArray mis){auto&f=**(FotoP*)h;bool on=false;for(uint8_t v:f.blocca)if(v>8){on=true;break;}if(!on)return nullptr;int v[2]={f.blw,f.blh};e->SetIntArrayRegion(mis,0,2,v);return bytes(e,f.blocca);}
F(jboolean,haMurale)(JNIEnv*,jclass,jint n){return haMurale(n);}
F(void,murale)(JNIEnv*e,jclass,jint n,jobject b){AndroidBitmapInfo i;void*p;if(AndroidBitmap_getInfo(e,b,&i)||i.format!=ANDROID_BITMAP_FORMAT_RGBA_8888||AndroidBitmap_lockPixels(e,b,&p))return;try{mettiMurale(n,(uint8_t*)p,i.width,i.height,i.stride);}catch(...){}AndroidBitmap_unlockPixels(e,b);}
F(void,bloccaSfondo)(JNIEnv*,jclass,jlong h,jboolean si){bloccaSfondo(**(FotoP*)h,si);}
F(void,bloccaZona)(JNIEnv*e,jclass,jlong h,jint w,jint hh,jbyteArray d,jboolean si){std::vector<uint8_t>v(e->GetArrayLength(d));if(w<1||hh<1||v.size()<(size_t)w*hh)return;e->GetByteArrayRegion(d,0,v.size(),(jbyte*)v.data());bloccaZona(**(FotoP*)h,w,hh,&v[0],si);}
// due piani: prendi e lascia fuori. Rende la zona dell'oggetto, stesse misure
F(jbyteArray,selezione)(JNIEnv*e,jclass,jlong h,jint w,jint hh,jbyteArray d,jboolean senza){try{std::vector<uint8_t>v(e->GetArrayLength(d)),o;if(v.size()<(size_t)w*hh*2)return nullptr;e->GetByteArrayRegion(d,0,v.size(),(jbyte*)v.data());int W=0,H=0;if(!selezione(**(FotoP*)h,w,hh,&v[0],1280,W,H,o,senza))return nullptr;std::vector<uint8_t>r((size_t)w*hh);for(int y=0;y<hh;y++)for(int x=0;x<w;x++){float a=std::min(W-1.001f,std::max(0.f,(x+.5f)*W/w-.5f)),b=std::min(H-1.001f,std::max(0.f,(y+.5f)*H/hh-.5f));int i=(int)a,j=(int)b;a-=i;b-=j;const uint8_t*z=&o[(size_t)j*W+i];r[(size_t)y*w+x]=(uint8_t)((z[0]*(1-a)+z[1]*a)*(1-b)+(z[W]*(1-a)+z[W+1]*a)*b+.5f);}return bytes(e,r);}catch(...){return nullptr;}}
F(jbyteArray,scontorno)(JNIEnv*e,jclass,jlong h){std::vector<uint8_t>o;try{salvaScontorno(**(FotoP*)h,o);}catch(...){return nullptr;}return bytes(e,o);}
F(jboolean,mettiScontorno)(JNIEnv*e,jclass,jlong h,jbyteArray d){try{std::vector<uint8_t>v(e->GetArrayLength(d));e->GetByteArrayRegion(d,0,v.size(),(jbyte*)v.data());return leggiScontorno(**(FotoP*)h,v.data(),v.size());}catch(...){return false;}}
F(jboolean,scontorna)(JNIEnv*,jclass,jlong h){try{scontorna(**(FotoP*)h);return true;}catch(...){return false;}}
F(void,ritoccaScontorno)(JNIEnv*e,jclass,jlong h,jint w,jint hh,jbyteArray d){if(!d){ritoccaScontorno(**(FotoP*)h,0,0,nullptr);return;}std::vector<uint8_t>v(e->GetArrayLength(d));e->GetByteArrayRegion(d,0,v.size(),(jbyte*)v.data());if(v.size()>=(size_t)w*hh*4)ritoccaScontorno(**(FotoP*)h,w,hh,v.data());}
F(void,sfondo)(JNIEnv*e,jclass,jlong h,jobject b,jint sp){auto&f=**(FotoP*)h;if(!b){mettiSfondo(f,nullptr,0,0,0,0);return;}AndroidBitmapInfo i;void*p;if(AndroidBitmap_getInfo(e,b,&i)||i.format!=ANDROID_BITMAP_FORMAT_RGBA_8888||AndroidBitmap_lockPixels(e,b,&p))return;try{mettiSfondo(f,(uint8_t*)p,i.width,i.height,i.stride,sp);}catch(...){}AndroidBitmap_unlockPixels(e,b);}
F(jfloatArray,trovaLuce)(JNIEnv*e,jclass,jlong h,jfloatArray P){Fl p(e,P);float o[3]={.5f,.4f,0};bool k=false;try{k=trovaLuce(**(FotoP*)h,p.p,o);}catch(...){}if(!k)return nullptr;auto a=e->NewFloatArray(3);e->SetFloatArrayRegion(a,0,3,o);return a;}
F(jfloatArray,armonizza)(JNIEnv*e,jclass,jlong h,jfloatArray P){Fl p(e,P);float o[5]={0,0,0,10,35};try{armonizza(**(FotoP*)h,p.p,o);}catch(...){}auto a=e->NewFloatArray(5);e->SetFloatArrayRegion(a,0,5,o);return a;}
F(jboolean,cerotto)(JNIEnv*,jclass,jlong h,jfloat u,jfloat v,jfloat r){return cerotto(**(FotoP*)h,u,v,r);}
F(void,togliCerotti)(JNIEnv*,jclass,jlong h,jint n){togliCerotti(**(FotoP*)h,n);}
F(jbyteArray,miniatura)(JNIEnv*e,jclass,jint fd,jintArray fl){try{File_ f(fd);std::vector<uint8_t>j;int k=0;if(!miniatura(f.p,f.n,j,k))return nullptr;e->SetIntArrayRegion(fl,0,1,&k);auto a=e->NewByteArray(j.size());e->SetByteArrayRegion(a,0,j.size(),(jbyte*)j.data());return a;}catch(...){return nullptr;}}
