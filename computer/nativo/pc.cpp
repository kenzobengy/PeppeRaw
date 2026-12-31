#include "pc.h"
#include "android/bitmap.h"
#include <string>
#include <vector>
#include <cstring>
#include <fcntl.h>
#ifdef _WIN32
#undef stat
#undef fstat
#define NOMINMAX
#include <windows.h>
void*cercaOrt(void*h,const char*n){return (void*)GetProcAddress((HMODULE)h,n);}
const char*dlerror(){static char s[40];snprintf(s,sizeof s,"errore %lu",GetLastError());return s;}
static std::wstring qui(){HMODULE m=nullptr;GetModuleHandleExW(GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS|GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT,(LPCWSTR)&qui,&m);std::wstring s(32768,0);s.resize(GetModuleFileNameW(m,&s[0],(DWORD)s.size()));return s.substr(0,s.find_last_of(L"\\/")+1);}
void*apriOrt(){return (void*)LoadLibraryExW((qui()+L"onnxruntime.dll").c_str(),nullptr,LOAD_WITH_ALTERED_SEARCH_PATH);}
#else
#include <dlfcn.h>
#include <unistd.h>
void*apriOrt(){Dl_info i;std::string s;if(dladdr((void*)&apriOrt,&i)&&i.dli_fname){s=i.dli_fname;s=s.substr(0,s.rfind('/')+1);}
#ifdef __APPLE__
  return dlopen((s+"libonnxruntime.dylib").c_str(),RTLD_NOW);
#else
  return dlopen((s+"libonnxruntime.so").c_str(),RTLD_NOW);
#endif
}
#endif
// ----- file -----
extern "C" JNIEXPORT jint JNICALL Java_android_os_ParcelFileDescriptor_apri(JNIEnv*e,jclass,jstring p,jint modo){
#ifdef _WIN32
  const jchar*c=e->GetStringChars(p,nullptr);std::wstring w((const wchar_t*)c,e->GetStringLength(p));e->ReleaseStringChars(p,c);if(w.size()>240&&w[0]!=L'\\')w=L"\\\\?\\"+w;
  return _wopen(w.c_str(),(modo==0?_O_RDONLY:modo==1?_O_WRONLY|_O_CREAT|_O_TRUNC:_O_RDWR|_O_CREAT)|_O_BINARY|_O_NOINHERIT,_S_IREAD|_S_IWRITE);
#else
  // Java scrive i nomi in UTF-16: qui servono in UTF-8 vero, anche per le faccine
  const jchar*c=e->GetStringChars(p,nullptr);jsize n=e->GetStringLength(p);std::string s;for(jsize i=0;i<n;i++){uint32_t u=c[i];if(u>=0xD800&&u<0xDC00&&i+1<n)u=0x10000+((u-0xD800)<<10)+(c[++i]-0xDC00);if(u<0x80)s+=(char)u;else if(u<0x800){s+=(char)(0xC0|u>>6);s+=(char)(0x80|(u&63));}else if(u<0x10000){s+=(char)(0xE0|u>>12);s+=(char)(0x80|(u>>6&63));s+=(char)(0x80|(u&63));}else{s+=(char)(0xF0|u>>18);s+=(char)(0x80|(u>>12&63));s+=(char)(0x80|(u>>6&63));s+=(char)(0x80|(u&63));}}e->ReleaseStringChars(p,c);
  return open(s.c_str(),(modo==0?O_RDONLY:modo==1?O_WRONLY|O_CREAT|O_TRUNC:O_RDWR|O_CREAT)|O_CLOEXEC,0644);
#endif
}
extern "C" JNIEXPORT void JNICALL Java_android_os_ParcelFileDescriptor_chiudi(JNIEnv*,jclass,jint f){
#ifdef _WIN32
  _close(f);
#else
  close(f);
#endif
}
// ----- immagini: il motore lavora in rosso-verde-blu, Java in un intero ARGB -----
static jfieldID fp,fw,fh;static void campi(JNIEnv*e,jobject b){if(fp)return;jclass k=e->GetObjectClass(b);fw=e->GetFieldID(k,"w","I");fh=e->GetFieldID(k,"h","I");fp=e->GetFieldID(k,"px","[I");}
struct Presa{jobject b;uint8_t*p;size_t n;};static thread_local std::vector<Presa> prese;
int AndroidBitmap_getInfo(JNIEnv*e,jobject b,AndroidBitmapInfo*i){if(!b)return -1;campi(e,b);i->width=e->GetIntField(b,fw);i->height=e->GetIntField(b,fh);i->stride=i->width*4;i->format=ANDROID_BITMAP_FORMAT_RGBA_8888;return 0;}
static inline void gira(uint32_t*v,size_t n){for(size_t i=0;i<n;i++){uint32_t c=v[i];v[i]=(c&0xFF00FF00u)|(c>>16&255)|(c&255)<<16;}}
int AndroidBitmap_lockPixels(JNIEnv*e,jobject b,void**p){campi(e,b);jintArray a=(jintArray)e->GetObjectField(b,fp);size_t n=e->GetArrayLength(a);uint8_t*q=(uint8_t*)malloc(n*4);if(!q)return -1;e->GetIntArrayRegion(a,0,(jsize)n,(jint*)q);e->DeleteLocalRef(a);gira((uint32_t*)q,n);prese.push_back({b,q,n});*p=q;return 0;}
int AndroidBitmap_unlockPixels(JNIEnv*e,jobject b){if(prese.empty())return -1;Presa q=prese.back();prese.pop_back();free(q.p);(void)e;(void)b;return 0;}
// Solo le righe appena sviluppate tornano in Java: con i pezzi da 512 righe si evita di copiare ogni volta tutta la foto
bool rendiRighe(JNIEnv*e,jobject b,int riga,int w,int hh,const std::vector<uint8_t>&v){campi(e,b);int W=e->GetIntField(b,fw);jintArray a=(jintArray)e->GetObjectField(b,fp);gira((uint32_t*)v.data(),(size_t)w*hh);if(w==W)e->SetIntArrayRegion(a,riga*W,w*hh,(const jint*)v.data());else for(int y=0;y<hh;y++)e->SetIntArrayRegion(a,(riga+y)*W,w,(const jint*)v.data()+(size_t)y*w);e->DeleteLocalRef(a);return !e->ExceptionCheck();}
