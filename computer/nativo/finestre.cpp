// La finestra di scelta di Windows 10 e 11, con accesso rapido, Download, Immagini, Documenti e i dischi.
#ifdef _WIN32
#define NOMINMAX
#define _WIN32_WINNT 0x0A00
#include <windows.h>
#include <shobjidl.h>
#include <shlobj.h>
#include <jni.h>
#include <cstdio>
#include <string>
#include <vector>
static std::wstring testo(JNIEnv*e,jstring s){if(!s)return L"";const jchar*c=e->GetStringChars(s,nullptr);std::wstring w((const wchar_t*)c,e->GetStringLength(s));e->ReleaseStringChars(s,c);return w;}
static BOOL CALLBACK nostra(HWND h,LPARAM p){DWORD d=0;GetWindowThreadProcessId(h,&d);if(d!=GetCurrentProcessId()||!IsWindowVisible(h)||GetWindow(h,GW_OWNER))return TRUE;*(HWND*)p=h;return FALSE;}
static void metti(IFileDialog*d,IShellItem*&q,const std::wstring&p,bool prima){IShellItem*i=nullptr;if(p.empty()||FAILED(SHCreateItemFromParsingName(p.c_str(),nullptr,IID_PPV_ARGS(&i))))return;if(prima)q=i;else{d->AddPlace(i,FDAP_BOTTOM);i->Release();}}
/** modo: 0 apri, 1 cartella, 2 salva. null: la finestra non si è potuta aprire; vuoto: si è annullato. */
extern "C" JNIEXPORT jobjectArray JNICALL Java_android_app_Sistema_finestra(JNIEnv*e,jclass,jint modo,jstring jt,jstring jd,jstring jn,jboolean molte){
  HRESULT co=CoInitializeEx(nullptr,COINIT_APARTMENTTHREADED|COINIT_DISABLE_OLE1DDE);HRESULT z=co;const char*dove="avvio";if(FAILED(co)){fprintf(stderr,"finestra di Windows: %s %08lx\n",dove,(unsigned long)z);return nullptr;}
  std::vector<std::wstring> f;bool bene=false;IFileDialog*d=nullptr;
  dove="creazione";if(SUCCEEDED(z=CoCreateInstance(modo==2?CLSID_FileSaveDialog:CLSID_FileOpenDialog,nullptr,CLSCTX_INPROC_SERVER,IID_PPV_ARGS(&d)))){
    DWORD o=0;d->GetOptions(&o);o|=FOS_FORCEFILESYSTEM|FOS_NOCHANGEDIR;if(modo==1)o|=FOS_PICKFOLDERS;if(modo==0&&molte)o|=FOS_ALLOWMULTISELECT;if(modo==2)o|=FOS_OVERWRITEPROMPT;d->SetOptions(o);
    std::wstring t=testo(e,jt),c=testo(e,jd),n=testo(e,jn);if(!t.empty())d->SetTitle(t.c_str());
    if(modo==1)d->SetOkButtonLabel(L"Scegli questa cartella");
    if(modo==2&&!n.empty()){d->SetFileName(n.c_str());size_t p=n.rfind(L'.');if(p!=std::wstring::npos){std::wstring x=n.substr(p+1),m=L"*."+x;COMDLG_FILTERSPEC s[2]={{x.c_str(),m.c_str()},{L"Tutti i file",L"*.*"}};d->SetFileTypes(2,s);d->SetDefaultExtension(x.c_str());}}
    IShellItem*q=nullptr;metti(d,q,c,true);if(q){d->SetFolder(q);q->Release();}
    HWND w=GetForegroundWindow();DWORD mio=0;if(w)GetWindowThreadProcessId(w,&mio);if(mio!=GetCurrentProcessId()){w=nullptr;EnumWindows(nostra,(LPARAM)&w);}
    HRESULT r=d->Show(w);dove="apertura";z=r;bene=SUCCEEDED(r)||r==HRESULT_FROM_WIN32(ERROR_CANCELLED);
    if(SUCCEEDED(r)){auto uno=[&](IShellItem*i){PWSTR p=nullptr;if(SUCCEEDED(i->GetDisplayName(SIGDN_FILESYSPATH,&p))){f.push_back(p);CoTaskMemFree(p);}};
      IFileOpenDialog*a=nullptr;IShellItemArray*l=nullptr;if(modo!=2&&SUCCEEDED(d->QueryInterface(IID_PPV_ARGS(&a)))&&SUCCEEDED(a->GetResults(&l))){DWORD k=0;l->GetCount(&k);for(DWORD j=0;j<k;j++){IShellItem*i=nullptr;if(SUCCEEDED(l->GetItemAt(j,&i))){uno(i);i->Release();}}l->Release();}
      else{IShellItem*i=nullptr;if(SUCCEEDED(d->GetResult(&i))){uno(i);i->Release();}}
      if(a)a->Release();}
    d->Release();}
  CoUninitialize();if(!bene){fprintf(stderr,"finestra di Windows: %s %08lx\n",dove,(unsigned long)z);return nullptr;}
  jobjectArray o=e->NewObjectArray((jsize)f.size(),e->FindClass("java/lang/String"),nullptr);for(size_t i=0;i<f.size();i++){jstring s=e->NewString((const jchar*)f[i].data(),(jsize)f[i].size());e->SetObjectArrayElement(o,(jsize)i,s);e->DeleteLocalRef(s);}return o;}
#endif
