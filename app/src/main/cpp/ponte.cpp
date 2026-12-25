// Ponte fra l'app Android e il motore
#include <jni.h>
#include <android/bitmap.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>
#include <new>
#include "motore.h"
using namespace peppe;
typedef std::shared_ptr<Foto> SF;
struct File_ { const uint8_t*p=nullptr;size_t n=0;bool m=false;std::vector<uint8_t>v;
  explicit File_(int fd){struct stat s;if(!fstat(fd,&s)&&S_ISREG(s.st_mode)&&s.st_size>0){void*q=mmap(nullptr,s.st_size,PROT_READ,MAP_PRIVATE,fd,0);if(q!=MAP_FAILED){p=(const uint8_t*)q;n=s.st_size;m=true;return;}}
    uint8_t b[65536];ssize_t k;while((k=read(fd,b,sizeof b))>0)v.insert(v.end(),b,b+k);p=v.data();n=v.size();}
  ~File_(){if(m)munmap((void*)p,n);} };
static void lancia(JNIEnv*e,const char*m){e->ThrowNew(e->FindClass("java/io/IOException"),m);}
#define F(r,n) extern "C" JNIEXPORT r JNICALL Java_it_pepperaw_Motore_##n
struct Fl{JNIEnv*e;jfloatArray a;jfloat*p;int n;Fl(JNIEnv*e,jfloatArray a):e(e),a(a),p(a?e->GetFloatArrayElements(a,nullptr):nullptr),n(a?e->GetArrayLength(a):0){}~Fl(){if(a)e->ReleaseFloatArrayElements(a,p,JNI_ABORT);}};
F(jlong,apri)(JNIEnv*e,jclass,jint fd,jint resa,jboolean tiff){try{File_ f(fd);std::string er;SF r=tiff?apriTiff(f.p,f.n,er):apriRaw(f.p,f.n,resa,er);if(!r){lancia(e,er.c_str());return 0;}return (jlong)new SF(r);}catch(std::bad_alloc&){lancia(e,"Memoria insufficiente per questa foto");}catch(std::exception&x){lancia(e,x.what());}catch(...){lancia(e,"Errore nella lettura della foto");}return 0;}
F(jlong,daBitmap)(JNIEnv*e,jclass,jobject b,jint sp){AndroidBitmapInfo i;void*p;if(AndroidBitmap_getInfo(e,b,&i)||i.format!=ANDROID_BITMAP_FORMAT_RGBA_8888||AndroidBitmap_lockPixels(e,b,&p)){lancia(e,"Immagine non leggibile");return 0;}jlong r=0;try{r=(jlong)new SF(apriPixel((uint8_t*)p,i.width,i.height,i.stride,sp));}catch(...){lancia(e,"Memoria insufficiente");}AndroidBitmap_unlockPixels(e,b);return r;}
F(void,chiudi)(JNIEnv*,jclass,jlong h){delete (SF*)h;}
F(jstring,info)(JNIEnv*e,jclass,jlong h){auto&f=**(SF*)h;std::string s;for(unsigned char c:f.info)s+=(c<32||c>126)?'?':(char)c;return e->NewStringUTF(s.c_str());}
F(jfloatArray,dati)(JNIEnv*e,jclass,jlong h){auto&f=**(SF*)h;float v[6]={(float)f.w,(float)f.h,f.kelvin0,f.tinta0,f.raw?1.f:0.f,f.sigmaL};auto a=e->NewFloatArray(6);e->SetFloatArrayRegion(a,0,6,v);return a;}
F(jintArray,misure)(JNIEnv*e,jclass,jlong h,jfloatArray P){Fl p(e,P);int v[2];misure(**(SF*)h,p.p,v[0],v[1]);auto a=e->NewIntArray(2);e->SetIntArrayRegion(a,0,2,v);return a;}
F(jboolean,rendi)(JNIEnv*e,jclass,jlong h,jfloatArray P,jfloatArray L,jdouble s,jint x,jint y,jint w,jint hh,jobject b,jint riga,jint mostra){Fl p(e,P),l(e,L);AndroidBitmapInfo i;void*q;if(p.n<NPAR||AndroidBitmap_getInfo(e,b,&i)||(int)i.width<w||(int)i.height<riga+hh||AndroidBitmap_lockPixels(e,b,&q))return false;bool ok=true;try{rendi(**(SF*)h,p.p,l.p,l.n/L_N,s,x,y,w,hh,(uint8_t*)q+(size_t)riga*i.stride,i.stride,nullptr,mostra);}catch(...){ok=false;}AndroidBitmap_unlockPixels(e,b);return ok;}
F(jboolean,tiff)(JNIEnv*e,jclass,jlong h,jfloatArray P,jfloatArray L,jdouble s,jint fd){Fl p(e,P),l(e,L);try{return scriviTiff(**(SF*)h,p.p,l.p,l.n/L_N,s,fd);}catch(...){return false;}}
F(jfloatArray,contagocce)(JNIEnv*e,jclass,jlong h,jfloatArray P,jfloat u,jfloat v,jint modo){Fl p(e,P);float r[3]={0,0,0};auto&f=**(SF*)h;if(modo==0)contagocce(f,p.p,u,v,r[0],r[1]);else if(modo==1)coloreIn(f,p.p,u,v,r);else if(modo==2)versoSorgente(f,p.p,u,v,r[0],r[1]);else autom(f,p.p,r);auto a=e->NewFloatArray(3);e->SetFloatArrayRegion(a,0,3,r);return a;}
F(void,maschera)(JNIEnv*e,jclass,jlong h,jint k,jint w,jint hh,jbyteArray d){auto&f=**(SF*)h;if((int)f.masch.size()<=k)f.masch.resize(k+1);auto&m=f.masch[k];m.w=w;m.h=hh;m.d.resize((size_t)w*hh);e->GetByteArrayRegion(d,0,w*hh,(jbyte*)m.d.data());}
F(jboolean,cerotto)(JNIEnv*,jclass,jlong h,jfloat u,jfloat v,jfloat r){return cerotto(**(SF*)h,u,v,r);}
F(void,togliCerotti)(JNIEnv*,jclass,jlong h,jint n){togliCerotti(**(SF*)h,n);}
F(jbyteArray,miniatura)(JNIEnv*e,jclass,jint fd,jintArray fl){try{File_ f(fd);std::vector<uint8_t>j;int k=0;if(!miniatura(f.p,f.n,j,k))return nullptr;e->SetIntArrayRegion(fl,0,1,&k);auto a=e->NewByteArray(j.size());e->SetByteArrayRegion(a,0,j.size(),(jbyte*)j.data());return a;}catch(...){return nullptr;}}
