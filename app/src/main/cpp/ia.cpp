// PeppeRaw - riconoscimento di persona e viso, tutto sul dispositivo (ONNX Runtime caricato a richiesta)
#include "motore.h"
#include <cmath>
#include <cstring>
#include <algorithm>
#include <dlfcn.h>
#include "ort/onnxruntime_c_api.h"
namespace peppe {
static const OrtApi*A=nullptr;static OrtEnv*env=nullptr;
static void ok(OrtStatus*s){if(s){std::string m=A->GetErrorMessage(s);A->ReleaseStatus(s);throw std::runtime_error(m);}}
#ifndef FOTOLUCE_PC
static void*apriOrt(){return dlopen("libonnxruntime.so",RTLD_NOW);}
#endif
static std::mutex primo;static bool avvia(std::string&err){std::lock_guard<std::mutex>g1(primo);if(A)return true;void*h=apriOrt();if(!h){err=std::string("Riconoscimento non disponibile: ")+dlerror();return false;}
  auto g=(const OrtApiBase*(*)())dlsym(h,"OrtGetApiBase");if(!g){err="Libreria di riconoscimento non valida";return false;}const OrtApi*a=g()->GetApi(16);if(!a){err="Versione della libreria non adatta";return false;}A=a;ok(A->CreateEnv(ORT_LOGGING_LEVEL_ERROR,"peppe",&env));return true;}
struct Rete{OrtSession*s=nullptr;std::vector<std::string>in,out;OrtMemoryInfo*mi=nullptr;
  Rete(const Blob&b,int fili){OrtSessionOptions*o;ok(A->CreateSessionOptions(&o));A->SetIntraOpNumThreads(o,fili);A->DisableCpuMemArena(o);A->DisableMemPattern(o);auto*st=A->CreateSessionFromArray(env,b.p,b.n,o,&s);A->ReleaseSessionOptions(o);ok(st);
    ok(A->CreateCpuMemoryInfo(OrtArenaAllocator,OrtMemTypeDefault,&mi));OrtAllocator*al;ok(A->GetAllocatorWithDefaultOptions(&al));size_t n;ok(A->SessionGetInputCount(s,&n));for(size_t i=0;i<n;i++){char*c;ok(A->SessionGetInputName(s,i,al,&c));in.push_back(c);ok(A->AllocatorFree(al,c));}
    ok(A->SessionGetOutputCount(s,&n));for(size_t i=0;i<n;i++){char*c;ok(A->SessionGetOutputName(s,i,al,&c));out.push_back(c);ok(A->AllocatorFree(al,c));}}
  ~Rete(){if(s)A->ReleaseSession(s);if(mi)A->ReleaseMemoryInfo(mi);}
  std::vector<std::vector<float>> vai(std::vector<float>&x,std::vector<int64_t>d,int64_t lato=0){OrtValue*v[2]={nullptr,nullptr};ok(A->CreateTensorWithDataAsOrtValue(mi,&x[0],x.size()*4,&d[0],d.size(),ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT,&v[0]));int64_t u=1;int n=1;if(lato){ok(A->CreateTensorWithDataAsOrtValue(mi,&lato,8,&u,1,ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64,&v[1]));n=2;}
    std::vector<const char*>a,b;for(auto&q:in)a.push_back(q.c_str());for(auto&q:out)b.push_back(q.c_str());std::vector<OrtValue*>o(out.size(),nullptr);auto*st=A->Run(s,nullptr,&a[0],(const OrtValue*const*)v,n,&b[0],b.size(),&o[0]);for(auto*q:v)if(q)A->ReleaseValue(q);ok(st);
    std::vector<std::vector<float>>r;for(auto*q:o){OrtTensorTypeAndShapeInfo*t;ok(A->GetTensorTypeAndShape(q,&t));size_t k;A->GetTensorShapeElementCount(t,&k);A->ReleaseTensorTypeAndShapeInfo(t);float*p;ok(A->GetTensorMutableData(q,(void**)&p));r.emplace_back(p,p+k);A->ReleaseValue(q);}return r;}};
// ---------- riduzione del rumore ----------
std::shared_ptr<void> apriRumore(const Blob&b,std::string&err){if(!b.p){err="Manca la rete";return nullptr;}try{if(!avvia(err))return nullptr;return std::make_shared<Rete>(b,1);}catch(std::exception&e){err=e.what();return nullptr;}}
/** x: 1x3x256x256, entra sporco ed esce pulito. Si puo' chiamare da piu' fili insieme. */
bool giraRumore(void*q,float*x,float cond){Rete&r=*(Rete*)q;const int N=256;int64_t d[4]={1,3,N,N},u[2]={1,1};OrtValue*v[2]={nullptr,nullptr},*o=nullptr;ok(A->CreateTensorWithDataAsOrtValue(r.mi,x,(size_t)3*N*N*4,d,4,ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT,&v[0]));ok(A->CreateTensorWithDataAsOrtValue(r.mi,&cond,4,u,2,ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT,&v[1]));
  const char*ni[2]={"input","cond"},*no[1]={"output"};auto*st=A->Run(r.s,nullptr,ni,(const OrtValue*const*)v,2,no,1,&o);for(auto*z:v)A->ReleaseValue(z);ok(st);float*p;ok(A->GetTensorMutableData(o,(void**)&p));memcpy(x,p,(size_t)3*N*N*4);A->ReleaseValue(o);return true;}
// ---------- reti tenute aperte per nome (etichette, persone, foto piccole) ----------
static std::mutex lib;static std::vector<std::pair<std::string,std::shared_ptr<Rete>>> aperte;
bool reteLibera(const std::string&chi,const Blob&b,std::vector<float>&x,const std::vector<int64_t>&d,int fili,std::vector<std::vector<float>>&fuori,std::string&err){try{if(!avvia(err))return false;std::shared_ptr<Rete>r;{std::lock_guard<std::mutex>g(lib);for(auto&q:aperte)if(q.first==chi)r=q.second;}if(!r){if(!b.p){err="Manca la rete";return false;}r=std::make_shared<Rete>(b,fili);std::lock_guard<std::mutex>g(lib);aperte.push_back({chi,r});}fuori=r->vai(x,d);return true;}catch(std::exception&e){err=e.what();return false;}}
void scordaRete(const std::string&chi){std::shared_ptr<Rete>via;std::lock_guard<std::mutex>g(lib);for(size_t i=0;i<aperte.size();i++)if(aperte[i].first==chi){via=aperte[i].second;aperte.erase(aperte.begin()+i);break;}}
struct Img{int w,h;std::vector<uint8_t>d;};
static Img piccola(const Img&a,int w,int h){Img o{w,h,std::vector<uint8_t>((size_t)w*h*4)};
  #pragma omp parallel for schedule(static)
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){float x0=x*(float)a.w/w,x1=(x+1)*(float)a.w/w,y0=y*(float)a.h/h,y1=(y+1)*(float)a.h/h;float s[3]={0,0,0},t=0;for(int j=(int)y0;j<std::ceil(y1)&&j<a.h;j++)for(int i=(int)x0;i<std::ceil(x1)&&i<a.w;i++){float k=(std::min(x1,i+1.f)-std::max(x0,(float)i))*(std::min(y1,j+1.f)-std::max(y0,(float)j));if(k<=0)continue;const uint8_t*p=&a.d[((size_t)j*a.w+i)*4];for(int c=0;c<3;c++)s[c]+=k*p[c];t+=k;}for(int c=0;c<3;c++)o.d[((size_t)y*w+x)*4+c]=(uint8_t)(s[c]/std::max(t,1e-6f)+.5f);}return o;}
// ritaglio quadrato ruotato, NxN, valori k*v+z ; restituisce RGB intercalato
static std::vector<float> taglio(const Img&a,float cx,float cy,float lato,float ang,int N,float k,float z,bool sp=false){std::vector<float>o((size_t)N*N*3);float ca=std::cos(ang),sa=std::sin(ang),st=lato/N;int sub=std::max(1,std::min(6,(int)std::ceil(st)));
  for(int y=0;y<N;y++)for(int x=0;x<N;x++){float s[3]={0,0,0};for(int j=0;j<sub;j++)for(int i=0;i<sub;i++){float u=((x+(i+.5f)/sub)/N-.5f)*lato,v=((y+(j+.5f)/sub)/N-.5f)*lato;if(sp)u=-u;float px=cx+ca*u-sa*v-.5f,py=cy+sa*u+ca*v-.5f;int ix=(int)std::floor(px),iy=(int)std::floor(py);float fx=px-ix,fy=py-iy;for(int q=0;q<2;q++)for(int r=0;r<2;r++){int X=ix+r,Y=iy+q;if(X<0||Y<0||X>=a.w||Y>=a.h)continue;float g=(r?fx:1-fx)*(q?fy:1-fy);const uint8_t*p=&a.d[((size_t)Y*a.w+X)*4];for(int c=0;c<3;c++)s[c]+=g*p[c];}}
    for(int c=0;c<3;c++)o[((size_t)y*N+x)*3+c]=s[c]/(sub*sub)*k+z;}return o;}
struct Tr{float x,y,l,s,e[4];};
static void cerca(Rete&r,const Img&a,float cx,float cy,float lato,float soglia,std::vector<Tr>&T){auto x=taglio(a,cx,cy,lato,0,128,1/127.5f,-1);auto o=r.vai(x,{1,128,128,3});const auto&B=o[0].size()>o[1].size()?o[0]:o[1];const auto&S=o[0].size()>o[1].size()?o[1]:o[0];int i=0;
  for(int l=0;l<2;l++){int n=l?8:16,k=l?6:2;for(int y=0;y<n;y++)for(int q=0;q<n;q++)for(int j=0;j<k;j++,i++){float s=1/(1+std::exp(-std::max(-60.f,std::min(60.f,S[i]))));if(s<soglia)continue;float ax=(q+.5f)/n,ay=(y+.5f)/n;const float*b=&B[i*16];auto X=[&](float v){return cx+(v-.5f)*lato;};auto Y=[&](float v){return cy+(v-.5f)*lato;};Tr t;t.x=X(b[0]/128+ax);t.y=Y(b[1]/128+ay);t.l=std::max(b[2],b[3])/128*lato;t.s=s;for(int e=0;e<2;e++){t.e[e*2]=X(b[4+e*2]/128+ax);t.e[e*2+1]=Y(b[5+e*2]/128+ay);}T.push_back(t);}}}
// che cosa c'è nella foto: mille probabilità; la rete resta pronta per la volta dopo
bool scena(const Blob&rete,const uint32_t*q,int w,int h,float*fuori,std::string&err){static Rete*r=nullptr;
  try{if(!avvia(err))return false;if(!r)r=new Rete(rete,2);const int N=224;Img a{w,h,std::vector<uint8_t>((size_t)w*h*4)};for(size_t i=0;i<(size_t)w*h;i++){a.d[i*4]=q[i]>>16;a.d[i*4+1]=q[i]>>8;a.d[i*4+2]=q[i];}Img b=piccola(a,N,N);
    std::vector<float>x(3*N*N);const float M[3]={.485f,.456f,.406f},S[3]={.229f,.224f,.225f};for(int i=0;i<N*N;i++)for(int c=0;c<3;c++)x[i+c*N*N]=(b.d[i*4+c]/255.f-M[c])/S[c];auto o=r->vai(x,{1,3,N,N})[0];if(o.size()<1000){err="Rete non adatta";return false;}
    float mx=*std::max_element(o.begin(),o.begin()+1000),t=0;for(int i=0;i<1000;i++)t+=fuori[i]=std::exp(o[i]-mx);for(int i=0;i<1000;i++)fuori[i]/=t;return true;
  }catch(std::bad_alloc&){err="Memoria insufficiente";}catch(std::exception&e){err=e.what();}return false;}
// ricostruisce le zone coperte: in e out RGB intercalato NxN, via=1 dove l'immagine va inventata
bool ricostruisci(const Blob&rete,int N,const uint8_t*in,const uint8_t*via,std::vector<uint8_t>&out,std::string&err){
  try{if(!avvia(err))return false;Rete r(rete,std::max(1,std::min(4,(int)std::thread::hardware_concurrency())));size_t n=(size_t)N*N;std::vector<uint8_t>a(n*3),m(n);for(size_t i=0;i<n;i++){m[i]=via[i]?0:255;for(int c=0;c<3;c++)a[i+c*n]=in[i*3+c];}
    int64_t da[4]={1,3,N,N},dm[4]={1,1,N,N};OrtValue*v[2]={nullptr,nullptr},*o=nullptr;ok(A->CreateTensorWithDataAsOrtValue(r.mi,&a[0],a.size(),da,4,ONNX_TENSOR_ELEMENT_DATA_TYPE_UINT8,&v[0]));ok(A->CreateTensorWithDataAsOrtValue(r.mi,&m[0],m.size(),dm,4,ONNX_TENSOR_ELEMENT_DATA_TYPE_UINT8,&v[1]));
    const char*ni[2]={"image","mask"},*no[1]={"result"};auto*st=A->Run(r.s,nullptr,ni,(const OrtValue*const*)v,2,no,1,&o);for(auto*q:v)A->ReleaseValue(q);ok(st);uint8_t*p;ok(A->GetTensorMutableData(o,(void**)&p));out.resize(n*3);for(size_t i=0;i<n;i++)for(int c=0;c<3;c++)out[i*3+c]=p[i+c*n];A->ReleaseValue(o);return true;
  }catch(std::bad_alloc&){err="Memoria insufficiente";}catch(std::exception&e){err=e.what();}return false;}
bool analizza(Foto&f,const Blob&persona,const Blob&trova,const Blob&viso,const Blob&iride,int lato,std::string&err){
  try{if(!avvia(err))return false;int fili=std::max(1,std::min(4,(int)std::thread::hardware_concurrency()));
    std::vector<float>P(NPAR);neutri(&P[0]);float au[3];autom(f,&P[0],au);P[ESP]=au[0]+.2f;P[ALTE]=au[1];P[OMBRE]=20;P[NIT]=0;double s=std::min(1.,2048./std::max(f.w,f.h));Img a;a.w=std::max(1,(int)(f.w*s));a.h=std::max(1,(int)(f.h*s));a.d.resize((size_t)a.w*a.h*4);
    for(int y=0;y<a.h;y+=512)rendi(f,&P[0],nullptr,0,s,0,y,a.w,std::min(512,a.h-y),&a.d[(size_t)y*a.w*4],a.w*4,nullptr);
    auto R=std::make_shared<Persona>();
    {Rete r(persona,fili);R->w=R->h=lato;size_t N=(size_t)lato*lato;R->d.resize(N);std::vector<float>m(N,0.f);auto corri=[&](const Img&q){std::vector<float>x(N*3);for(size_t i=0;i<N;i++)for(int c=0;c<3;c++)x[i+c*N]=q.d[i*4+c]/255.f-.5f;return r.vai(x,{1,3,lato,lato},lato)[0];};
      // due sguardi diversi (allungato e nelle proporzioni vere): insieme perdono meno pezzi
      {Img q=piccola(a,lato,lato);auto o=corri(q);for(size_t i=0;i<N;i++)m[i]=o[i];}
      {double k=lato/(double)std::max(a.w,a.h);int W=std::max(1,(int)(a.w*k)),H=std::max(1,(int)(a.h*k)),x0=(lato-W)/2,y0=(lato-H)/2;Img p=piccola(a,W,H),q{lato,lato,std::vector<uint8_t>(N*4,255)};for(int y=0;y<H;y++)memcpy(&q.d[((size_t)(y+y0)*lato+x0)*4],&p.d[(size_t)y*W*4],W*4);auto o=corri(q);
        for(int y=0;y<lato;y++)for(int x=0;x<lato;x++){float u=std::max(0.f,std::min(W-1.001f,(x+.5f)*W/lato-.5f)),v=std::max(0.f,std::min(H-1.001f,(y+.5f)*H/lato-.5f));int i=(int)u,j=(int)v;u-=i;v-=j;const float*z=&o[(size_t)(j+y0)*lato+i+x0];float g=(z[0]*(1-u)+z[1]*u)*(1-v)+(z[lato]*(1-u)+z[lato+1]*u)*v;m[(size_t)y*lato+x]=std::max(m[(size_t)y*lato+x],g);}}
      // le zone grigie larghe sono persona riconosciuta con poca sicurezza: si riempiono; i capelli fini restano come sono
      std::vector<float>s1(m),t1(N);int B=lato/70;for(int g=0;g<2;g++){for(int y=0;y<lato;y++){double s=0;for(int x=-B;x<=B;x++)s+=s1[(size_t)y*lato+std::max(0,x)];for(int x=0;x<lato;x++){t1[(size_t)y*lato+x]=s/(2*B+1);s+=s1[(size_t)y*lato+std::min(lato-1,x+B+1)]-s1[(size_t)y*lato+std::max(0,x-B)];}}for(int x=0;x<lato;x++){double s=0;for(int y=-B;y<=B;y++)s+=t1[(size_t)std::max(0,y)*lato+x];for(int y=0;y<lato;y++){s1[(size_t)y*lato+x]=s/(2*B+1);s+=t1[(size_t)std::min(lato-1,y+B+1)*lato+x]-t1[(size_t)std::max(0,y-B)*lato+x];}}}
      auto st=[](float a,float b,float x){x=std::max(0.f,std::min(1.f,(x-a)/(b-a)));return x*x*(3-2*x);};double t=0;for(size_t i=0;i<N;i++){float v=std::max(m[i],st(.24f,.46f,s1[i])*st(.12f,.34f,m[i]));v=std::max(0.f,std::min(1.f,v));R->d[i]=(uint8_t)(v*255+.5f);t+=v;}const Img q=piccola(a,8,8);R->area=t/R->d.size();
}
    std::vector<Tr>T;{Rete r(trova,1);float L=std::max(a.w,a.h);cerca(r,a,a.w*.5f,a.h*.5f,L,.6f,T);float m=std::min(a.w,a.h);for(int d=1;d<=3;d++){float l=m/(d==1?1.f:d==2?1.8f:3.2f);int nx=std::max(1,(int)std::ceil((a.w-l)/(l*.55f))+1),ny=std::max(1,(int)std::ceil((a.h-l)/(l*.55f))+1);for(int j=0;j<ny;j++)for(int i=0;i<nx;i++)cerca(r,a,l/2+(nx>1?(a.w-l)*i/(nx-1):(a.w-l)/2),l/2+(ny>1?(a.h-l)*j/(ny-1):(a.h-l)/2),l,.75f,T);}}
    std::sort(T.begin(),T.end(),[](const Tr&p,const Tr&q){return p.s>q.s;});std::vector<Tr>U;for(auto&t:T){bool d=false;for(auto&u:U)if(std::hypot(t.x-u.x,t.y-u.y)<.5f*std::max(t.l,u.l))d=true;if(!d)U.push_back(t);if(U.size()>=12)break;}
    {Rete r(viso,1),ir(iride,1);for(auto&t:U){float cx=t.x,cy=t.y,l=t.l*1.5f,an=std::atan2(t.e[3]-t.e[1],t.e[2]-t.e[0]);Volto v;bool buono=true;float pres=0;
        for(int g=0;g<3&&buono;g++){auto x=taglio(a,cx,cy,l,an,192,1/255.f,0);auto o=r.vai(x,{1,192,192,3});const auto&M=o[0].size()>5?o[0]:o[1];const auto&Q=o[0].size()>5?o[1]:o[0];pres=Q[0];if(pres<0||pres>1)pres=1/(1+std::exp(-pres));if(pres<.5f){buono=false;break;}float ca=std::cos(an),sa=std::sin(an);float x0=1e9,y0=1e9,x1=-1e9,y1=-1e9;for(int i=0;i<468;i++){float u=(M[i*3]/192-.5f)*l,w=(M[i*3+1]/192-.5f)*l;v.x[i]=cx+ca*u-sa*w;v.y[i]=cy+sa*u+ca*w;v.z[i]=M[i*3+2]/192*l;x0=std::min(x0,u);x1=std::max(x1,u);y0=std::min(y0,w);y1=std::max(y1,w);}
          float mu=(x0+x1)/2,mv=(y0+y1)/2;cx+=ca*mu-sa*mv;cy+=sa*mu+ca*mv;l=std::max(x1-x0,y1-y0)*1.5f;an=std::atan2(v.y[263]-v.y[33],v.x[263]-v.x[33]);}
        if(!buono)continue;
        for(int e=0;e<2;e++){int p=e?362:33,q=e?263:133;float ex=(v.x[p]+v.x[q])/2,ey=(v.y[p]+v.y[q])/2,el=std::hypot(v.x[p]-v.x[q],v.y[p]-v.y[q])*2.3f;auto x=taglio(a,ex,ey,el,an,64,1/255.f,0,e==0);auto o=ir.vai(x,{1,64,64,3});const auto&I=o[0].size()==15?o[0]:o[1];float ca=std::cos(an),sa=std::sin(an);float X[5],Y[5];for(int i=0;i<5;i++){float u=(I[i*3]/64-.5f)*el,w=(I[i*3+1]/64-.5f)*el;if(e==0)u=-u;X[i]=ex+ca*u-sa*w;Y[i]=ey+sa*u+ca*w;}v.x[468+e]=X[0];v.y[468+e]=Y[0];float rr=0;for(int i=1;i<5;i++)rr+=std::hypot(X[i]-X[0],Y[i]-Y[0])/4;v.ri[e]=rr;}
        bool dop=false;for(auto&z:R->visi)if(std::hypot(z.x[1]*a.w-v.x[1],z.y[1]*a.h-v.y[1])<.4f*l/1.5f)dop=true;if(dop)continue;float M=std::max(a.w,a.h);for(int i=0;i<470;i++){v.x[i]/=a.w;v.y[i]/=a.h;v.z[i]=i<468?v.z[i]/M:0;}v.ri[0]/=M;v.ri[1]/=M;v.lato=l/1.5f/M;v.sicuro=pres;R->visi.push_back(v);if(R->visi.size()>=NVISI)break;}}
    std::sort(R->visi.begin(),R->visi.end(),[](const Volto&p,const Volto&q){return p.x[1]<q.x[1];});impostaPersona(f,R);return true;
  }catch(std::bad_alloc&){err="Memoria insufficiente per il riconoscimento";}catch(std::exception&e){err=e.what();}return false;}
}
