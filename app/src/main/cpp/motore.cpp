#include "motore.h"
#include <cmath>
#include <cstring>
#include <algorithm>
#include <functional>
#include <array>
#include <unistd.h>
#include <cerrno>
#include <atomic>
#include <memory>
#include <zlib.h>
#undef far
#include "libraw/libraw.h"
#undef far // su Windows torna con libraw.h
#undef near
#include <omp.h>
namespace peppe {
typedef std::vector<float> VF;
// ---------- matematica veloce, vettorizzabile ----------
static inline float flog2(float x){ union{float f;int32_t i;}u={x}; float e=(float)((u.i>>23)-127); u.i=(u.i&0x7fffff)|0x3f800000; float m=u.f;
  float p=-3.4436006e-2f; p=p*m+3.1821337e-1f; p=p*m-1.2315303f; p=p*m+2.5988452f; p=p*m-3.3241990f; p=p*m+3.1157899f; return p*(m-1)+e; }
static inline float fexp2(float x){ x=x<-120?-120:(x>120?120:x); float i=std::floor(x),f=x-i; union{int32_t i;float f;}u={(int32_t)((i+127)*8388608.f)};
  float p=1.8775767e-3f; p=p*f+8.9893397e-3f; p=p*f+5.5826318e-2f; p=p*f+2.4015361e-1f; p=p*f+6.9315308e-1f; p=p*f+9.9999994e-1f; return u.f*p; }
static inline float fpow(float x,float g){ return x>1e-9f?fexp2(g*flog2(x)):0.f; }
static inline float cl(float x,float a,float b){return x<a?a:(x>b?b:x);}
static inline float sst(float a,float b,float x){x=cl((x-a)/(b-a),0,1);return x*x*(3-2*x);}
static void mul3(const float*a,const float*b,float*o){float t[9];for(int i=0;i<3;i++)for(int j=0;j<3;j++)t[i*3+j]=a[i*3]*b[j]+a[i*3+1]*b[3+j]+a[i*3+2]*b[6+j];memcpy(o,t,36);}
static void inv3(const float*m,float*o){double a=m[0],b=m[1],c=m[2],d=m[3],e=m[4],f=m[5],g=m[6],h=m[7],i=m[8],D=a*(e*i-f*h)-b*(d*i-f*g)+c*(d*h-e*g);
  double t[9]={e*i-f*h,c*h-b*i,b*f-c*e,f*g-d*i,a*i-c*g,c*d-a*f,d*h-e*g,b*g-a*h,a*e-b*d};for(int k=0;k<9;k++)o[k]=(float)(t[k]/D);}
static void ap(const float*m,const float*v,float*o){float x=v[0],y=v[1],z=v[2];for(int i=0;i<3;i++)o[i]=m[i*3]*x+m[i*3+1]*y+m[i*3+2]*z;}
// spazi (D50 adattato)
static const float P3_XYZ50[9]={.515119f,.291978f,.157103f,.241189f,.692244f,.066567f,-.00105f,.041879f,.784071f};
static const float SR_XYZ50[9]={.436041f,.385113f,.143046f,.222485f,.716905f,.06061f,.01392f,.097067f,.713913f};
static const float AD_XYZ50[9]={.609741f,.205273f,.149187f,.311113f,.625675f,.063212f,.019465f,.060875f,.74456f};
static const float P3_XYZ65[9]={.4865709f,.2656677f,.1982173f,.2289746f,.6917385f,.0792869f,0,.0451134f,1.0439444f};
static const float OKM[9]={.8189330101f,.3618667424f,-.1288597137f,.0329845436f,.9293118715f,.0361456387f,.0482003018f,.2643662691f,.6338517070f};
static const float YP[3]={.228975f,.691739f,.079287f};
// Profilo D750 ricavato dalla SpyderCheckr 24 di Giuseppe Madonia (errore medio dE 2,1)
static const float D750[9]={.78081138f,.2094785f,-.02608988f,.30432205f,.98653107f,-.29085312f,.03960031f,-.24800415f,1.03330384f};
// Profili del realme 14 Pro+ (RMX5051), fotocamera principale: SpyderCheckr 24 di Giuseppe Madonia, 1/1/2027, ISO 200, 1600 e 5000
static const float REALME[4][9]={{0.709051f,0.244026f,0.011123f,0.212225f,1.012711f,-0.224935f,0.050250f,-0.502399f,1.277049f},
  {0.751398f,0.228936f,-0.016133f,0.243942f,1.006544f,-0.250486f,0.028423f,-0.353123f,1.149600f},
  {0.675326f,0.251326f,0.037548f,0.188969f,1.007413f,-0.196382f,0.028458f,-0.564011f,1.360453f},
  {0.741417f,0.225037f,-0.002254f,0.178017f,1.049745f,-0.227762f,0.027924f,-0.621806f,1.418783f}};
/** E' una foto per cui valgono: stesso telefono e stesso obiettivo, gli altri hanno un sensore diverso. */
static bool realme(const Foto&f){return f.raw&&(f.info.find("realme|14 Pro+ 5G")!=std::string::npos||f.info.find("RMX5051")!=std::string::npos)&&f.focale>5.2f&&f.focale<6.f;}
// Nikon D750 e Fuji X-T10 sotto luce calda o da interno: SpyderCheckr 24 di Giuseppe Madonia, 27/9/2026 e 1/1/2027. Di giorno e col flash vale lo Standard.
// La terza e' la frontale del realme sotto una lampada: 1/1/2027, ISO 1600 (errore medio dE2000 da 4,2 a 2,3)
static const float INTERNI[3][9]={{0.766554f,0.166454f,0.031192f,0.256936f,0.919596f,-0.176531f,0.066689f,-0.313746f,1.071958f},
  {0.658751f,0.282522f,0.022926f,0.220629f,0.957658f,-0.178288f,0.096266f,-0.456446f,1.185080f},
  {0.809706f,0.070420f,0.084074f,0.252848f,0.877268f,-0.130116f,-0.066420f,-0.404111f,1.295430f}};
// La frontale del realme di giorno, accanto a una finestra: 2/1/2027, ISO 100 (errore medio dE2000 da 3,0 a 2,0)
static const float FR_GIORNO[9]={0.804135f,0.090141f,0.069924f,0.335103f,0.844205f,-0.179308f,-0.012542f,-0.290986f,1.128428f};
/** La fotocamera davanti del realme: stesso telefono, 2,8 mm. */
static bool frontale(const Foto&f){return f.raw&&(f.info.find("realme|14 Pro+ 5G")!=std::string::npos||f.info.find("RMX5051")!=std::string::npos)&&f.focale>2.6f&&f.focale<3.1f;}
static int dellaTabella(const Foto&f){return !f.raw?-1:f.info.find("Nikon|D750|")!=std::string::npos?0:f.info.find("Fujifilm|X-T10|")!=std::string::npos?1:frontale(f)?2:-1;}
/** Quanto pesa il profilo da interni: tutto fino a 4200 K, niente da 5600 in su. */
static float interno(const Foto&f){float l=1e6f/std::max(1000.f,f.kelvin0);return std::min(1.f,std::max(0.f,(l-1e6f/5600)/(1e6f/4200-1e6f/5600)));}
// Il profilo automatico guarda la luce dello scatto: calda (4400 K in giù), giorno (5100), giorno freddo (6300 in su). In mezzo mescola i due vicini.
static void misto(const Foto&f,float*q){static const int Q[3]={3,0,1};static const float n[3]={1e6f/4400,1e6f/5100,1e6f/6290};float l=1e6f/std::max(1000.f,f.kelvin0);int a=l>n[1]?0:1;float k=std::min(1.f,std::max(0.f,(n[a]-l)/(n[a]-n[a+1])));for(int i=0;i<9;i++)q[i]=REALME[Q[a]][i]*(1-k)+REALME[Q[a+1]][i]*k;}
static const float CODA=8.f;                       // la sorgente tiene luci fino a 8 volte il bianco
static inline uint16_t cod(float x){return (uint16_t)(std::sqrt(cl(x/CODA,0,1))*65535.f+.5f);}
static const float DEC=CODA/(65535.f*65535.f);
static inline float dec(uint16_t v){float a=v;return a*a*DEC;}
static const float HA=1.8f,HC=.213f;               // curva morbida di base
static inline float hill(float x){ if(x<=0)return 0; float t=fpow(x/HC,HA); return t/(1+t); }
// ---------- sfocature ----------
static void gaussPl(const float*in,float*out,int w,int h,float s){
  if(s<.25f){if(in!=out)memcpy(out,in,sizeof(float)*w*h);return;}
  int r=std::max(1,(int)std::ceil(s*2.6f)); std::vector<float>k(2*r+1);float S=0;for(int i=-r;i<=r;i++)S+=k[i+r]=std::exp(-.5f*i*i/(s*s));for(auto&v:k)v/=S;
  VF t((size_t)w*h);
  #pragma omp parallel for schedule(static)
  for(int y=0;y<h;y++){float*o=&t[(size_t)y*w];std::fill(o,o+w,0.f);for(int j=-r;j<=r;j++){const float*p=in+(size_t)std::min(h-1,std::max(0,y+j))*w;float q=k[j+r];for(int x=0;x<w;x++)o[x]+=q*p[x];}}
  #pragma omp parallel
  { VF b(w+2*r);
  #pragma omp for schedule(static)
  for(int y=0;y<h;y++){const float*p=&t[(size_t)y*w];for(int x=0;x<w+2*r;x++)b[x]=p[std::min(w-1,std::max(0,x-r))];float*o=out+(size_t)y*w;std::fill(o,o+w,0.f);
    for(int j=0;j<=2*r;j++){float q=k[j];const float*c=&b[j];for(int x=0;x<w;x++)o[x]+=q*c[x];}} }
}
// media mobile (tre passate = quasi gaussiana), costo indipendente dal raggio
static void box1(const float*in,float*out,int w,int h,int r){
  VF t((size_t)w*h);
  #pragma omp parallel for schedule(static)
  for(int y=0;y<h;y++){const float*p=in+(size_t)y*w;float*o=&t[(size_t)y*w];double s=0;for(int x=-r;x<=r;x++)s+=p[std::min(w-1,std::max(0,x))];float n=1.f/(2*r+1);
    for(int x=0;x<w;x++){o[x]=(float)s*n;s+=p[std::min(w-1,x+r+1)]-p[std::max(0,x-r)];}}
  int nb=(w+63)/64;
  #pragma omp parallel for schedule(static)
  for(int b=0;b<nb;b++){int x0=b*64,x1=std::min(w,x0+64);double s[64]={0};for(int y=-r;y<=r;y++){const float*p=&t[(size_t)std::min(h-1,std::max(0,y))*w];for(int x=x0;x<x1;x++)s[x-x0]+=p[x];}
    float n=1.f/(2*r+1);for(int y=0;y<h;y++){float*o=out+(size_t)y*w;const float*a=&t[(size_t)std::min(h-1,y+r+1)*w],*c=&t[(size_t)std::max(0,y-r)*w];for(int x=x0;x<x1;x++){o[x]=(float)s[x-x0]*n;s[x-x0]+=a[x]-c[x];}}}
}
static void sfoca(const float*in,float*out,int w,int h,float s){ if(s<6){gaussPl(in,out,w,h,s);return;} int r=std::max(1,(int)std::lround((std::sqrt(4*s*s+1)-1)/2));VF t((size_t)w*h);box1(in,&t[0],w,h,r);box1(&t[0],out,w,h,r);box1(out,&t[0],w,h,r);memcpy(out,&t[0],sizeof(float)*w*h);}
// filtro guidato: coefficienti a,b (conserva i bordi)
static void guidato(const VF&L,int w,int h,int r,float eps,VF&A,VF&B){ size_t n=(size_t)w*h;VF m(n),q(n),t(n);A.resize(n);B.resize(n);
  for(size_t i=0;i<n;i++)t[i]=L[i]*L[i];box1(&L[0],&m[0],w,h,r);box1(&t[0],&q[0],w,h,r);for(size_t i=0;i<n;i++){float v=q[i]-m[i]*m[i];A[i]=v/(v+eps);B[i]=m[i]*(1-A[i]);}
  t=A;box1(&t[0],&A[0],w,h,r);t=B;box1(&t[0],&B[0],w,h,r);}
// ---------- apertura ----------
static void riduci(Foto&f){ while(std::max(f.mip.back().w,f.mip.back().h)>700){ Livello n;const Livello&p=f.mip.back();n.w=p.w/2;n.h=p.h/2;n.d.resize((size_t)n.w*n.h*3);
  #pragma omp parallel for schedule(static)
  for(int y=0;y<n.h;y++){const uint16_t*a=&p.d[(size_t)2*y*p.w*3],*b=a+p.w*3;uint16_t*o=&n.d[(size_t)y*n.w*3];for(int x=0;x<n.w;x++)for(int c=0;c<3;c++){float s=0;for(int k=0;k<2;k++){float u=a[(2*x+k)*3+c],v=b[(2*x+k)*3+c];s+=u*u+v*v;}o[x*3+c]=(uint16_t)std::sqrt(s*.25f);}}
  f.mip.push_back(std::move(n)); } }
static void xyKelvin(float T,float&x,float&y){double t=1000./T;x=T<4000?(-.2661239*t*t*t-.2343589*t*t+.8776956*t+.17991):(-3.0258469*t*t*t+2.1070379*t*t+.2226347*t+.24039);double a=x;
  y=T<2222?(-1.1063814*a*a*a-1.3481102*a*a+2.18555832*a-.20219683):T<4000?(-.9549476*a*a*a-1.37418593*a*a+2.09137015*a-.16748867):(3.081758*a*a*a-5.8733867*a*a+3.75112997*a-.37001483);}
static void neutro(const Foto&f,float T,float tinta,float*cam){ float x,y;xyKelvin(T,x,y);float d=-2*x+12*y+3,u=4*x/d,v=6*y/d; v+=-tinta*.0006f*1.f; // tinta: + magenta
  float D=2*u-8*v+4,X=3*u/D,Y=2*v/D;float xyz[3]={X/Y,1,(1-X-Y)/Y};ap(f.xyz2cam,xyz,cam);for(int i=0;i<3;i++)cam[i]=std::max(cam[i],1e-3f);float g=cam[1];for(int i=0;i<3;i++)cam[i]/=g;}
static void cercaKT(const Foto&f,const float*cam,float&K,float&t){ float be=1e9;K=5500;t=0;for(int pas=0;pas<3;pas++){float k0=K,t0=t;float sk=pas==0?0:(pas==1?.03f:.004f),st=pas==1?2.f:.25f;
   for(int i=(pas?-12:0);i<=(pas?12:60);i++)for(int j=(pas?-12:-25);j<=(pas?12:25);j++){float T=pas?k0*(1+i*sk):2000*std::pow(7.5f,i/60.f),q=pas?t0+j*st:j*4.f;if(T<1900||T>16000)continue;float c[3];neutro(f,T,q,c);float e=std::pow(std::log(c[0]/cam[0]),2)+std::pow(std::log(c[2]/cam[2]),2);if(e<be){be=e;K=T;t=q;}}}}
static void rumoreStima(Foto&f){ // MAD dei dettagli piu' fini, sul quarto di blocchi piu' lisci
  const Livello&m=f.mip[0];std::vector<float>sL,sC;const int B=16;for(int by=8;by+B+2<m.h;by+=std::max(B,m.h/90))for(int bx=8;bx+B+2<m.w;bx+=std::max(B,m.w/90)){float a[3]={0,0,0},med=0;std::vector<float>d,e;
    for(int y=by;y<by+B;y++)for(int x=bx;x<bx+B;x++){const uint16_t*p=&m.d[((size_t)y*m.w+x)*3],*q=p+3,*r=p+3*m.w,*s=r+3;float g=(p[1]-q[1]-r[1]+s[1])/65535.f*.5f,k=((p[0]-p[1])-(q[0]-q[1])-(r[0]-r[1])+(s[0]-s[1]))/65535.f*.5f;d.push_back(std::fabs(g));e.push_back(std::fabs(k));med+=p[1];}
    (void)a;med/=B*B*65535.f;if(med<.03f||med>.33f)continue;std::nth_element(d.begin(),d.begin()+d.size()/2,d.end());std::nth_element(e.begin(),e.begin()+e.size()/2,e.end());sL.push_back(d[d.size()/2]*1.48f);sC.push_back(e[e.size()/2]*1.48f);}
  auto q=[](std::vector<float>&v){if(v.empty())return 0.f;std::nth_element(v.begin(),v.begin()+v.size()/5,v.end());return v[v.size()/5];};f.sigmaL=q(sL);f.sigmaC=q(sC);}
static bool tutto(int fd,const void*b,size_t n,bool scr){char*p=(char*)b;while(n){ssize_t k=scr?write(fd,p,n):read(fd,p,n);if(k<0&&errno==EINTR)continue;if(k<=0)return false;p+=k;n-=k;}return true;}
#include "rumore.inc"
static std::string lenteFuji(const uint8_t*b,size_t n);template<class C> static std::string lenteDng(const uint8_t*b,size_t n,C colore);static void trovaLente(Foto&f);
std::shared_ptr<Foto> apriRaw(const uint8_t*buf,size_t n,int resa,std::string&err,const uint8_t*rum,size_t nr,int64_t orma,int ai){
  auto pr=std::make_unique<LibRaw>();LibRaw&R=*pr;auto&O=R.imgdata.params;O.use_camera_wb=1;O.output_color=0;O.output_bps=16;O.no_auto_bright=1;O.gamm[0]=O.gamm[1]=1;O.highlight=2;O.user_flip=-1;O.use_camera_matrix=1;
  int e=R.open_buffer((void*)buf,n);if(e){err=std::string("File non riconosciuto: ")+libraw_strerror(e);return nullptr;}
  bool xt=R.imgdata.idata.filters==9; int q[3]={xt?3:11,xt?3:12,xt?0:3};O.user_qual=q[resa<0?0:(resa>2?2:resa)];O.med_passes=resa==1?(xt?2:1):(resa==2?2:0);
  if((e=R.unpack())){err=std::string("Non riesco a leggere il RAW: ")+libraw_strerror(e);return nullptr;}
  std::string ottDng;if(R.imgdata.idata.dng_version){ottDng=lenteDng(buf,n,[&](int y,int x){return R.COLOR(y,x);});if(ottDng.empty())ottDng="|F:";}
  if(ai>0&&!mettiRumore(R,rum,nr,orma,cl(ai/100.f,0,1)))ai=0;
  if((e=R.dcraw_process())){err=std::string("Sviluppo non riuscito: ")+libraw_strerror(e);return nullptr;}
  auto f=std::make_shared<Foto>();f->raw=true;f->resa=resa;f->ai=ai;auto&S=R.imgdata.sizes;auto&C=R.imgdata.color;int iw=S.iwidth,ih=S.iheight,fl=S.flip;
  f->w=(fl&4)?ih:iw;f->h=(fl&4)?iw:ih;f->mip.emplace_back();Livello&m=f->mip[0];m.w=f->w;m.h=f->h;m.d.resize((size_t)m.w*m.h*3);
  float pm[3]={C.pre_mul[0],C.pre_mul[1],C.pre_mul[2]};float mn=std::min({pm[0],pm[1],pm[2]}),mx=std::max({pm[0],pm[1],pm[2]});float gain=mx/mn/65535.f; // highlight=2 normalizza sul massimo
  uint16_t lut[65536];for(int i=0;i<65536;i++)lut[i]=cod(i*gain);
  bool mono=R.imgdata.idata.colors==1;
  #pragma omp parallel for schedule(static)
  for(int y=0;y<m.h;y++){uint16_t*o=&m.d[(size_t)y*m.w*3];for(int x=0;x<m.w;x++){int r=y,c=x;if(fl&4)std::swap(r,c);if(fl&2)r=ih-1-r;if(fl&1)c=iw-1-c;const ushort*p=R.imgdata.image[(size_t)r*iw+c];for(int k=0;k<3;k++)o[x*3+k]=lut[p[mono?0:k]];}}
  const char*mk=R.imgdata.idata.make,*md=R.imgdata.idata.model;
  float ip3[9];inv3(P3_XYZ50,ip3);
  if(strstr(md,"D750"))mul3(ip3,D750,f->cam2p3); else {float rc[9];for(int i=0;i<3;i++)for(int j=0;j<3;j++)rc[i*3+j]=C.rgb_cam[i][j];float t[9];mul3(SR_XYZ50,rc,t);mul3(ip3,t,f->cam2p3);}
  bool ok=false;for(int i=0;i<3;i++)for(int j=0;j<3;j++){f->xyz2cam[i*3+j]=C.cam_xyz[i][j];ok|=C.cam_xyz[i][j]!=0;} if(!ok){int k=C.dng_color[0].illuminant==21?0:1;for(int t=0;t<2&&!ok;t++,k^=1)for(int i=0;i<3;i++)for(int j=0;j<3;j++){float v=C.dng_color[k].colormatrix[i][j];if(!t||!ok||v)f->xyz2cam[i*3+j]=v;ok|=v!=0;}} if(!ok)inv3(SR_XYZ50,f->xyz2cam);
  float cm[3]={C.cam_mul[1]/std::max(1e-3f,C.cam_mul[0]),1,C.cam_mul[1]/std::max(1e-3f,C.cam_mul[2])};if(C.cam_mul[0]<=0){cm[0]=pm[1]/pm[0];cm[2]=pm[1]/pm[2];}cercaKT(*f,cm,f->kelvin0,f->tinta0);
  auto&T=R.imgdata.other;char b[400];float ex=T.shutter;char ss[32];if(ex>0&&ex<.4f)snprintf(ss,32,"1/%d",(int)std::lround(1/ex));else snprintf(ss,32,"%.1f",ex);
  f->focale=T.focal_len;f->diaframma=T.aperture;f->sensore=R.imgdata.lens.makernotes.CameraFormat==LIBRAW_FORMAT_APSC?23.6f:R.imgdata.lens.makernotes.CameraFormat==LIBRAW_FORMAT_FT?17.3f:36;if(T.focal_len>0&&T.focal_len<12&&R.imgdata.lens.FocalLengthIn35mmFormat>0)f->sensore=36*T.focal_len/R.imgdata.lens.FocalLengthIn35mmFormat;
  snprintf(b,400,"%s|%s|%s|%.0f|%s|%.1f|%.0f|%lld|%s",mk,md,R.imgdata.lens.Lens,T.iso_speed,ss,T.aperture,T.focal_len,(long long)T.timestamp,T.artist);f->info=b;{auto&N=R.imgdata.lens;auto&K=R.imgdata.lens.makernotes;char w[80];float fa=N.MinFocal>0?N.MinFocal:K.MinFocal,fb=N.MaxFocal>0?N.MaxFocal:K.MaxFocal,ap=N.MaxAp4MinFocal>0?N.MaxAp4MinFocal:K.MaxAp4MinFocal;if(!strncmp(mk,"Nikon",5)){if(fa>0&&fb>0&&ap>0)snprintf(w,80,"|L:%.1f,%.1f,%.2f",fa,fb,ap);else strcpy(w,"|L:");f->info+=w;}
    if(!strncmp(mk,"Fuji",4)){float l=-.7f-R.imgdata.makernotes.fuji.ExpoMidPointShift;if(R.imgdata.makernotes.fuji.ExpoMidPointShift>-9&&l>.2f&&l<4){snprintf(w,80,"|B:%.1f",l);f->info+=w;}std::string z=lenteFuji(buf,n);f->info+=z.empty()?"|F:":z;}
    else if(strncmp(mk,"Nikon",5))f->info+=ottDng;}
  R.recycle();pr.reset();trovaLente(*f);
  riduci(*f);rumoreStima(*f);return f;}
#include "lente.inc"
#include "anteprima.inc"
static float invHill(float y){y=cl(y,0,.9985f);return HC*std::pow(y/(1-y),1/HA);}
static std::shared_ptr<Foto> daLineare(int w,int h,int spazio){auto f=std::make_shared<Foto>();f->w=w;f->h=h;f->mip.emplace_back();f->mip[0].w=w;f->mip[0].h=h;f->mip[0].d.resize((size_t)w*h*3);float ip3[9];inv3(P3_XYZ50,ip3);const float id[9]={1,0,0,0,1,0,0,0,1};(void)spazio;memcpy(f->cam2p3,id,36);
  float P65[9];memcpy(P65,P3_XYZ65,36);inv3(P65,f->xyz2cam);f->kelvin0=6500;f->tinta0=0;float c[3]={1,1,1};cercaKT(*f,c,f->kelvin0,f->tinta0);return f;}
static void spazioP3(int sp,float*M){float ip3[9];inv3(P3_XYZ50,ip3);mul3(ip3,sp==2?AD_XYZ50:sp==1?P3_XYZ50:SR_XYZ50,M);}
static inline float linSp(float v,int sp){return sp==2?std::pow(v,2.19921875f):(v<=.04045f?v/12.92f:std::pow((v+.055f)/1.055f,2.4f));}
std::shared_ptr<Foto> apriPixel(const uint8_t*px,int w,int h,int st,int sp){auto f=daLineare(w,h,sp);float M[9];spazioP3(sp,M);float L[256];for(int i=0;i<256;i++)L[i]=linSp(i/255.f,sp);
  #pragma omp parallel for schedule(static)
  for(int y=0;y<h;y++){const uint8_t*p=px+(size_t)y*st;uint16_t*o=&f->mip[0].d[(size_t)y*w*3];for(int x=0;x<w;x++){float v[3]={L[p[x*4]],L[p[x*4+1]],L[p[x*4+2]]},r[3];ap(M,v,r);for(int c=0;c<3;c++)o[x*3+c]=cod(invHill(r[c]));}}
  riduci(*f);rumoreStima(*f);return f;}
bool miniatura(const uint8_t*buf,size_t n,std::vector<uint8_t>&jpg,int&flip){auto pr=std::make_unique<LibRaw>();if(pr->open_buffer((void*)buf,n)||pr->unpack_thumb())return false;flip=pr->imgdata.sizes.flip;auto&t=pr->imgdata.thumbnail;if(t.tformat!=LIBRAW_THUMBNAIL_JPEG)return false;jpg.assign((uint8_t*)t.thumb,(uint8_t*)t.thumb+t.tlength);return true;}
// ---------- TIFF: a strisce o a tasselli, senza compressione, LZW o ZIP ----------
static bool lzw(const uint8_t*b,size_t n,uint8_t*o,size_t m){std::vector<uint16_t>pre(4097);std::vector<uint8_t>ult(4097),pri(4097);std::vector<uint16_t>lun(4097);for(int i=0;i<256;i++){ult[i]=pri[i]=i;lun[i]=1;}
  size_t p=0,q=0;uint32_t ac=0;int nb=0,w=9,nx=258,vec=-1;while(q<m){while(nb<w){if(p>=n)return false;ac=ac<<8|b[p++];nb+=8;}int c=ac>>(nb-w)&((1u<<w)-1);nb-=w;if(c==257)break;if(c==256){w=9;nx=258;vec=-1;continue;}
    if(vec<0){if(c>255)return false;o[q++]=c;vec=c;continue;}if(c>nx||nx>4096||(c>255&&c<258))return false;
    if(nx<4096){pre[nx]=vec;pri[nx]=pri[vec];ult[nx]=c==nx?pri[vec]:pri[c];lun[nx]=lun[vec]+1;nx++;}else if(c==nx)return false;
    int l=lun[c],x=c;for(int i=l-1;i>=0;i--){if(q+i<m)o[q+i]=ult[x];x=pre[x];}q+=l;if(nx>=(1<<w)-1&&w<12)w++;vec=c;}return q>=m;}
static bool sgonfia(const uint8_t*b,size_t n,uint8_t*o,size_t m){z_stream z;memset(&z,0,sizeof z);if(inflateInit(&z)!=Z_OK)return false;z.next_in=(Bytef*)b;z.avail_in=(uInt)n;z.next_out=o;z.avail_out=(uInt)m;int r=inflate(&z,Z_FINISH);size_t f=z.total_out;inflateEnd(&z);return (r==Z_STREAM_END||r==Z_BUF_ERROR||r==Z_OK)&&f==m;}
std::shared_ptr<Foto> apriTiff(const uint8_t*b,size_t n,std::string&err){
  if(n<8||!((b[0]=='I'&&b[1]=='I')||(b[0]=='M'&&b[1]=='M'))){err="TIFF non valido";return nullptr;}bool le=b[0]=='I';
  auto u16=[&](size_t p)->uint32_t{if(p+2>n)return 0;return le?b[p]|b[p+1]<<8:b[p]<<8|b[p+1];};auto u32=[&](size_t p)->uint32_t{if(p+4>n)return 0;return le?u16(p)|u16(p+2)<<16:u16(p)<<16|u16(p+2);};
  if(u16(2)!=42){err="Questo TIFF è di un tipo che non so leggere (BigTIFF)";return nullptr;}
  size_t d=u32(4);int c=u16(d);uint32_t W=0,H=0,comp=1,spp=1,bps=8,rps=0,ori=1,plan=1,phot=2,pred=1,tw=0,th=0,fmt=1;size_t so=0,co=0;uint32_t sn=0;int st4=4,ct4=4,sp=0;
  for(int i=0;i<c;i++){size_t e=d+2+i*12;int t=u16(e),ty=u16(e+2);uint32_t k=u32(e+4);uint32_t v=ty==3?u16(e+8):u32(e+8);
    if(t==256)W=v;if(t==257)H=v;if(t==258)bps=k>2?u16(u32(e+8)):v;if(t==259)comp=v;if(t==262)phot=v;if(t==274)ori=v;if(t==277)spp=v;if(t==278)rps=v;if(t==284)plan=v;if(t==317)pred=v;if(t==322)tw=v;if(t==323)th=v;if(t==339)fmt=k>2?u16(u32(e+8)):v;
    if(t==273||t==324){sn=k;st4=ty==3?2:4;so=((uint64_t)k*st4<=4)?e+8:u32(e+8);}if(t==279||t==325){ct4=ty==3?2:4;co=((uint64_t)k*ct4<=4)?e+8:u32(e+8);}
    if(t==34675){size_t o=u32(e+8);if(o+k<=n){std::string s((const char*)b+o,k);if(s.find("Adobe RGB")!=std::string::npos)sp=2;else if(s.find("P3")!=std::string::npos)sp=1;}}}
  const char*no=!W||!H||!sn||W>30000||H>30000||!spp||spp>16?"rovinato, o troppo grande":phot==5?"colori CMYK, da stampa":phot==8||phot==9?"colori Lab":phot==3?"colori a tavolozza":phot==6?"colori YCbCr":phot>2?"tipo di colore":fmt==3||bps==32?"32 bit":bps!=8&&bps!=16?"numero di bit":comp!=1&&comp!=5&&comp!=8&&comp!=32946?"compressione":pred>2?"compressione":phot==2&&spp<3?"tipo di colore":plan>2?"tipo":nullptr;
  if(no){err=std::string("Questo TIFF è di un tipo che non so leggere (")+no+"). Salvalo in RGB a 8 o 16 bit, senza compressione, LZW o ZIP.";return nullptr;}
  bool tas=tw&&th;if(tas&&(tw>30000||th>30000)){err="TIFF non valido";return nullptr;}if(!tas){tw=W;th=!rps||rps>H?H:rps;}uint32_t nx=(W+tw-1)/tw,ny=(H+th-1)/th,nc=nx*ny,pi=phot==2?3:1,cp=plan==2?pi:1,ss=plan==2?1:spp;int B=bps/8;if((uint64_t)nc*cp>sn||((uint64_t)tw*th*ss*B)>1500000000ull){err="TIFF incompleto";return nullptr;}
  bool rot=ori>=5;auto f=daLineare(rot?H:W,rot?W:H,sp);float M[9];spazioP3(sp,M);std::vector<float>L(bps==8?256:65536);for(size_t i=0;i<L.size();i++)L[phot==0?L.size()-1-i:i]=linSp(i/(float)(L.size()-1),sp);
  std::atomic<bool>ko{false};
  #pragma omp parallel for schedule(dynamic)
  for(int ch=0;ch<(int)nc;ch++){if(ko)continue;uint32_t cx=ch%nx,cy=ch/nx,rh=tas?th:std::min(th,H-cy*th);size_t riga=(size_t)tw*ss*B,tot=riga*rh;const uint8_t*pz[3];std::vector<uint8_t>bu[3];
    for(uint32_t q=0;q<cp&&!ko;q++){size_t s=(size_t)q*nc+ch,o=st4==2?u16(so+s*2):u32(so+s*4),l=!co?(comp==1?tot:n-std::min(n,o)):ct4==2?u16(co+s*2):u32(co+s*4);if(comp==1)l=tot;if(o>=n||(comp==1&&o+l>n)){ko=true;break;}l=std::min(l,n-o);
      if(comp==1&&pred!=2){pz[q]=b+o;continue;}bu[q].resize(tot);uint8_t*w=bu[q].data();if(comp==1)memcpy(w,b+o,tot);else if(!(comp==5?lzw(b+o,l,w,tot):sgonfia(b+o,l,w,tot))){ko=true;break;}pz[q]=w;
      if(pred==2)for(uint32_t y=0;y<rh;y++){uint8_t*r=w+y*riga;if(B==1)for(size_t x=ss;x<riga;x++)r[x]+=r[x-ss];else for(size_t x=ss;x<(size_t)tw*ss;x++){uint8_t*a=r+x*2,*z=r+(x-ss)*2;uint32_t v=le?(a[0]|a[1]<<8)+(z[0]|z[1]<<8):(a[0]<<8|a[1])+(z[0]<<8|z[1]);if(le){a[0]=v;a[1]=v>>8;}else{a[0]=v>>8;a[1]=v;}}}}
    if(ko)continue;for(uint32_t yy=0;yy<rh&&cy*th+yy<H;yy++){int y=cy*th+yy;for(uint32_t xx=0;xx<tw&&cx*tw+xx<W;xx++){int x=cx*tw+xx;float v[3],r[3];for(uint32_t k=0;k<3;k++){uint32_t kk=pi==3?k:0;const uint8_t*p=plan==2?pz[kk]+yy*riga+(size_t)xx*B:pz[0]+yy*riga+((size_t)xx*spp+kk)*B;v[k]=L[B==1?p[0]:le?p[0]|p[1]<<8:p[0]<<8|p[1]];}ap(M,v,r);
      int X=x,Y=y;switch(ori){case 2:X=W-1-x;break;case 3:X=W-1-x;Y=H-1-y;break;case 4:Y=H-1-y;break;case 5:X=y;Y=x;break;case 6:X=H-1-y;Y=x;break;case 7:X=H-1-y;Y=W-1-x;break;case 8:X=y;Y=W-1-x;break;}
      uint16_t*q=&f->mip[0].d[((size_t)Y*f->w+X)*3];for(int k=0;k<3;k++)q[k]=cod(invHill(r[k]));}}}
  if(ko){err="TIFF incompleto";return nullptr;}riduci(*f);rumoreStima(*f);return f;}
// ---------- geometria ----------
struct Geo{double FW,FH,x0,y0,W,H,ca,sa,RW,RH;int r90;bool fl;double sw,sh,k,cr,cb;std::shared_ptr<Campo>w1,w2;float kf=0;double M=1;const Lente*le=nullptr;};
static std::shared_ptr<Campo> formaVisi(Foto&f,const float*P);static inline void leggiC(const Campo&c,float u,float v,float&dx,float&dy);
static Geo geo(const Foto&f,const float*P){Geo g;g.r90=((int)P[ROT90]%4+4)%4;g.fl=P[FLIP]>0;g.sw=f.w;g.sh=f.h;bool s=g.r90&1;g.RW=s?f.h:f.w;g.RH=s?f.w:f.h;double a=P[ANGOLO]*M_PI/180;g.ca=std::cos(a);g.sa=std::sin(a);
  double z=std::fabs(g.ca)+std::fabs(g.sa)*std::max(g.RW/g.RH,g.RH/g.RW);g.FW=g.RW/z;g.FH=g.RH/z;g.x0=P[CROP]*g.FW;g.y0=P[CROP+1]*g.FH;g.W=std::max(8.,(P[CROP+2]-P[CROP])*g.FW);g.H=std::max(8.,(P[CROP+3]-P[CROP+1])*g.FH);
  g.k=P[DIST]*.0012;g.cr=1+P[CA_R]*.00002;g.cb=1+P[CA_B]*.00002;g.M=std::max(f.w,f.h);g.le=P[OTT_ON]>0&&f.lente.c?&f.lente:nullptr;g.kf=P[FLU_FORZA]/100;if(g.kf>0){g.w1=std::atomic_load(&f.pennello);g.w2=formaVisi(const_cast<Foto&>(f),P);}return g;}
static inline void src(const Geo&g,double x,double y,double&u,double&v){ // x,y pixel pieni della foto finita -> sorgente
  double dx=x+g.x0-g.FW/2,dy=y+g.y0-g.FH/2,rx=g.ca*dx-g.sa*dy+g.RW/2,ry=g.sa*dx+g.ca*dy+g.RH/2;if(g.fl)rx=g.RW-rx;
  switch(g.r90){case 0:u=rx;v=ry;break;case 1:u=ry;v=g.sh-rx;break;case 2:u=g.sw-rx;v=g.sh-ry;break;default:u=g.sw-ry;v=rx;}
  if(g.k!=0){double cx=u-g.sw/2,cy=v-g.sh/2,R=(g.sw*g.sw+g.sh*g.sh)/4,r=(cx*cx+cy*cy)/R,m=1+g.k*r;if(g.k>0)m/=1+g.k;u=cx*m+g.sw/2;v=cy*m+g.sh/2;}
  if(g.le){double cx=u-g.sw/2,cy=v-g.sh/2,R=std::sqrt(g.sw*g.sw+g.sh*g.sh)/2;cx*=g.le->sc;cy*=g.le->sc;float m=nodo(g.le->d,(float)(std::sqrt(cx*cx+cy*cy)/R));u=cx*m+g.sw/2;v=cy*m+g.sh/2;}
  if(g.w1){float a,b;leggiC(*g.w1,(float)(u/g.M),(float)(v/g.M),a,b);u+=a*g.kf*g.M;v+=b*g.kf*g.M;}if(g.w2){float a,b;leggiC(*g.w2,(float)(u/g.M),(float)(v/g.M),a,b);u+=a*g.kf*g.M;v+=b*g.kf*g.M;}}
void misure(const Foto&f,const float*P,int&w,int&h){Geo g=geo(f,P);w=(int)std::floor(g.W+1e-6);h=(int)std::floor(g.H+1e-6);}
void versoPiano(const Foto&f,const float*P,float u,float v,float&su,float&sv){Geo g=geo(f,P);g.w1.reset();g.w2.reset();double a,b;src(g,u*g.W,v*g.H,a,b);su=a/f.w;sv=b/f.h;}
void versoSorgente(const Foto&f,const float*P,float u,float v,float&su,float&sv){Geo g=geo(f,P);double a,b;src(g,u*g.W,v*g.H,a,b);su=a/f.w;sv=b/f.h;}
/** Da dove viene ogni punto di una griglia della foto finita (pixel della sorgente): serve a deformare subito l'immagine a schermo. */
void mappa(const Foto&f,const float*P,double x0,double y0,double x1,double y1,int nx,int ny,float*o){Geo g=geo(f,P);for(int j=0;j<ny;j++)for(int i=0;i<nx;i++,o+=2){double u,v;src(g,x0+(x1-x0)*i/(nx-1),y0+(y1-y0)*j/(ny-1),u,v);o[0]=(float)u;o[1]=(float)v;}}
struct Pl{int w,h;VF r,g,b;void prendi(int W,int H){w=W;h=H;size_t n=(size_t)W*H;r.resize(n);g.resize(n);b.resize(n);}};
static void campiona(const Foto&f,const Geo&g,double s,int X,int Y,int W,int H,Pl&o){o.prendi(W,H);int L=0;double q=f.mip[0].w/(s*f.w);const double q0=q;while(L+1<(int)f.mip.size()&&q>=1.999){q/=2;L++;}
  const Livello&m=f.mip[L];double sx=(double)m.w/f.w,sy=(double)m.h/f.h;bool dir=L==0&&s==1&&m.w==f.w&&g.ca==1&&g.k==0&&g.cr==1&&g.cb==1&&!g.w1&&!g.w2&&!g.le;bool cub=q0<1/.70&&!dir;bool ca=g.cr!=1||g.cb!=1||g.le;const double DG=std::sqrt((double)f.w*f.w+(double)f.h*f.h)/2;
  const bool lar=!cub&&!dir&&q>1.001;const float qz=(float)std::min(16.,std::max(1.,q));const int R=(int)std::ceil(2*qz);
  // rimpicciolita: il filtro e' largo quanto il punto d'arrivo, cosi' il dettaglio resta e non nascono righe finte
  std::vector<float>TC;if(lar){TC.resize(2050);for(int i=0;i<2050;i++){float t=i/1024.f;TC[i]=t<1?(1.5f*t-2.5f)*t*t+1:t<2?((-.5f*t+2.5f)*t-4)*t+2:0.f;}}
  auto largo=[&](double u,double v,int c0,int c1,float*o3){u=u*sx-.5;v=v*sy-.5;int iu=(int)std::floor(u),iv=(int)std::floor(v);float a=u-iu,b=v-iv,wx[64],wy[64],ax=0,ay=0;const int N=2*R;
    for(int i=0;i<N;i++){wx[i]=TC[std::min(2049,(int)(std::fabs(i-R+1-a)/qz*1024+.5f))];wy[i]=TC[std::min(2049,(int)(std::fabs(i-R+1-b)/qz*1024+.5f))];ax+=wx[i];ay+=wy[i];}
    float t[3]={0,0,0};const int x0=iu-R+1;const bool den=x0>=0&&x0+N<=m.w;
    if(c0==c1){float s=0;for(int j=0;j<N;j++){if(wy[j]==0)continue;int yy=std::min(m.h-1,std::max(0,iv-R+1+j));const uint16_t*r=&m.d[(size_t)yy*m.w*3+c0];float z=0;if(den){r+=(size_t)x0*3;for(int i=0;i<N;i++){float e=r[i*3];z+=wx[i]*e*e;}}else for(int i=0;i<N;i++){float e=r[(size_t)std::min(m.w-1,std::max(0,x0+i))*3];z+=wx[i]*e*e;}s+=wy[j]*z;}o3[c0]=std::max(0.f,s*DEC/(ax*ay));return;}
    for(int j=0;j<N;j++){if(wy[j]==0)continue;int yy=std::min(m.h-1,std::max(0,iv-R+1+j));const uint16_t*r=&m.d[(size_t)yy*m.w*3];float z0=0,z1=0,z2=0;
      for(int i=0;i<N;i++){int xx=den?x0+i:std::min(m.w-1,std::max(0,x0+i));const uint16_t*e=r+(size_t)xx*3;float e0=e[0],e1=e[1],e2=e[2];z0+=wx[i]*e0*e0;z1+=wx[i]*e1*e1;z2+=wx[i]*e2*e2;}t[0]+=wy[j]*z0;t[1]+=wy[j]*z1;t[2]+=wy[j]*z2;}
    float k=DEC/(ax*ay);for(int c=c0;c<=c1;c++)o3[c]=std::max(0.f,t[c]*k);};
  auto leggi=[&](double u,double v,int c)->float{if(lar){float t[3];largo(u,v,c,c,t);return t[c];}u=u*sx-.5;v=v*sy-.5;int iu=(int)std::floor(u),iv=(int)std::floor(v);float a=u-iu,b=v-iv;
    if(!cub){float t=0;for(int j=0;j<2;j++)for(int i=0;i<2;i++){int xx=std::min(m.w-1,std::max(0,iu+i)),yy=std::min(m.h-1,std::max(0,iv+j));t+=(i?a:1-a)*(j?b:1-b)*dec(m.d[((size_t)yy*m.w+xx)*3+c]);}return t;}
    float wx[4],wy[4];auto cw=[](float t,float*w){w[0]=((-.5f*t+1)*t-.5f)*t;w[1]=(1.5f*t-2.5f)*t*t+1;w[2]=((-1.5f*t+2)*t+.5f)*t;w[3]=(.5f*t-.5f)*t*t;};cw(a,wx);cw(b,wy);float t=0;
    for(int j=0;j<4;j++){int yy=std::min(m.h-1,std::max(0,iv-1+j));float z=0;for(int i=0;i<4;i++){int xx=std::min(m.w-1,std::max(0,iu-1+i));z+=wx[i]*m.d[((size_t)yy*m.w+xx)*3+c];}t+=wy[j]*z;}t=std::max(0.f,t);return t*t*DEC;};
  #pragma omp parallel for schedule(dynamic,8)
  for(int y=0;y<H;y++){size_t k=(size_t)y*W;for(int x=0;x<W;x++,k++){double u,v;src(g,(X+x+.5)/s,(Y+y+.5)/s,u,v);
    if(dir){int iu=std::min(m.w-1,std::max(0,(int)u)),iv=std::min(m.h-1,std::max(0,(int)v));const uint16_t*p=&m.d[((size_t)iv*m.w+iu)*3];o.r[k]=dec(p[0]);o.g[k]=dec(p[1]);o.b[k]=dec(p[2]);}
    else if(!ca&&lar){float t[3];largo(u,v,0,2,t);o.r[k]=t[0];o.g[k]=t[1];o.b[k]=t[2];}
    else if(!ca){o.r[k]=leggi(u,v,0);o.g[k]=leggi(u,v,1);o.b[k]=leggi(u,v,2);}
    else {double cx=f.w*.5,cy=f.h*.5,er=g.cr,eb=g.cb;if(g.le){float q=(float)(std::sqrt((u-cx)*(u-cx)+(v-cy)*(v-cy))/DG);er*=nodo(g.le->r,q);eb*=nodo(g.le->b,q);}o.r[k]=leggi(cx+(u-cx)*er,cy+(v-cy)*er,0);o.g[k]=leggi(u,v,1);o.b[k]=leggi(cx+(u-cx)*eb,cy+(v-cy)*eb,2);}}}
}
// ---------- rumore: wavelet a trous nella codifica radice ----------
static void atrous(const VF&in,VF&out,int w,int h,int st){VF t((size_t)w*h);out.resize((size_t)w*h);auto cx=[](int v,int n){return v<0?std::min(n-1,-v):(v>=n?std::max(0,2*n-2-v):v);};
  #pragma omp parallel for schedule(static)
  for(int y=0;y<h;y++){const float*a=&in[(size_t)cx(y-2*st,h)*w],*b=&in[(size_t)cx(y-st,h)*w],*c=&in[(size_t)y*w],*d=&in[(size_t)cx(y+st,h)*w],*e=&in[(size_t)cx(y+2*st,h)*w];float*o=&t[(size_t)y*w];for(int x=0;x<w;x++)o[x]=.0625f*(a[x]+e[x])+.25f*(b[x]+d[x])+.375f*c[x];}
  #pragma omp parallel for schedule(static)
  for(int y=0;y<h;y++){const float*p=&t[(size_t)y*w];float*o=&out[(size_t)y*w];for(int x=0;x<w;x++){if(x>=2*st&&x<w-2*st)o[x]=.0625f*(p[x-2*st]+p[x+2*st])+.25f*(p[x-st]+p[x+st])+.375f*p[x];else o[x]=.0625f*(p[cx(x-2*st,w)]+p[cx(x+2*st,w)])+.25f*(p[cx(x-st,w)]+p[cx(x+st,w)])+.375f*p[x];}}}
static void pulisci(VF&v,int w,int h,int liv,const float*th){VF c=v,n;std::fill(v.begin(),v.end(),0.f);for(int l=0;l<liv;l++){atrous(c,n,w,h,1<<l);float t=th[l],t2=t*t;size_t N=v.size();
  #pragma omp parallel for simd schedule(static)
  for(size_t i=0;i<N;i++){float d=c[i]-n[i];float q=d*d;v[i]+=d*(q/(q+t2+1e-20f));}c.swap(n);}size_t N=v.size();
  #pragma omp parallel for simd schedule(static)
  for(size_t i=0;i<N;i++)v[i]+=c[i];}
/** Nitidezza e pulizia adatte a questa foto: grana misurata, quanta se ne vedra' con l'esposizione scelta, e quanto sono fini i contorni.
 o: quantita', raggio, soglia, luminanza, dettagli fini, colore, 1 se niente e' nitido (mossa o fuori fuoco). */
void autoDettaglio(const Foto&f,const float*P,float*o){float su=std::pow(2.f,.5f*cl(P[ESP],-2,3)),v=f.sigmaL*1000*su,c=f.sigmaC*1000*su;auto l2=[](float x){return std::log2(std::max(.05f,x));};
  float L=f.raw?cl(20+34*l2(v/1.7f),8,95):0,C=f.raw?cl(50+18*l2(c/.26f),35,95):0;const auto&m=f.mip[0];std::vector<std::pair<float,float>>g;int pa=std::max(16,std::min(m.w,m.h)/110);
  for(int by=4;by+20<m.h;by+=pa)for(int bx=4;bx+20<m.w;bx+=pa){float s1=0,s2=0,md=0;for(int y=by;y<by+16;y++)for(int x=bx;x<bx+16;x++){auto q=[&](int X,int Y){return std::sqrt(m.d[((size_t)Y*m.w+X)*3+1]/65535.f);};float z=q(x,y);md+=z;float d1=z*2-q(x-1,y)-q(x+1,y),d2=z*2-q(x-3,y)-q(x+3,y),e1=z*2-q(x,y-1)-q(x,y+1),e2=z*2-q(x,y-3)-q(x,y+3);s1+=d1*d1+e1*e1;s2+=d2*d2+e2*e2;}md/=256;if(md<.05f||md>.95f)continue;float n=6*f.sigmaL*f.sigmaL*2*1.6f;s1=std::max(0.f,s1/256-n);s2=std::max(0.f,s2/256-n);g.push_back({s2,s1});}
  float fi=.30f;bool molle=false;if(g.size()>40){std::sort(g.begin(),g.end(),[](auto&a,auto&b){return a.first>b.first;});size_t k=std::max<size_t>(12,g.size()/12);std::vector<float>r;for(size_t i=0;i<k;i++)if(g[i].first>1e-6f)r.push_back(std::sqrt(g[i].second/g[i].first));if(!r.empty()){std::nth_element(r.begin(),r.begin()+r.size()*7/10,r.end());fi=r[r.size()*7/10];}molle=fi<.16f;}{float a=sst(2.f,4.f,v);fi=fi*(1-a)+.33f*a;}
  o[0]=std::round(cl(195-1.4f*L,50,190)*(molle?.7f:1)/5)*5;o[1]=std::round(cl(1.35f-1.35f*fi,.7f,1.3f)*20)/20;o[2]=std::round((1+3*std::pow(L/95,1.5f))*10)/10;o[3]=std::round(L/5)*5;o[4]=std::round(cl(68-.45f*L,25,65)/5)*5;o[5]=std::round(C/5)*5;if(!f.raw){o[0]=std::max(100.f,o[0]*.7f);o[3]=o[5]=50;o[4]=50;}o[6]=molle;}
/** Punti isolati, che la pulizia a onde lascia indietro: uno o due pixel ben fuori da tutti i vicini prendono il valore di mezzo. chiari=false: solo quelli scuri. */
static void punti(VF&v,int w,int h,float t,bool chiari){if(w<5||h<5||t<=0)return;for(int giro=0;giro<2;giro++){VF o=v;
  #pragma omp parallel for schedule(static)
  for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){const float*c=&v[(size_t)y*w+x];float z=*c,n[8]={c[-1],c[1],c[-w-1],c[-w],c[-w+1],c[w-1],c[w],c[w+1]},m1=9e9f,m2=9e9f,M1=-9e9f,M2=-9e9f,so=0;for(float q:n){so+=q;if(q<m1){m2=m1;m1=q;}else if(q<m2)m2=q;if(q>M1){M2=M1;M1=q;}else if(q>M2)M2=q;}if(z<m2-t||(chiari&&z>M2+t)){std::nth_element(n,n+4,n+8);o[(size_t)y*w+x]=n[4];}}v.swap(o);}}
static void rumore(const Foto&f,const float*P,double s,Pl&p){float kl=P[RUM_L]/50.f,kc=P[RUM_C]/50.f;if(!f.raw){kl=std::max(0.f,kl-1)*2;kc=std::max(0.f,kc-1)*2;}if(kl<=0&&kc<=0)return;float sl=f.sigmaL*(float)s,sc=f.sigmaC*(float)s;if(sl*kl<6e-5f&&sc*kc<6e-5f)return;size_t n=p.r.size();VF Y(n),U(n),V(n);
  #pragma omp parallel for simd schedule(static)
  for(size_t i=0;i<n;i++){float r=std::sqrt(p.r[i]/CODA),g=std::sqrt(p.g[i]/CODA),b=std::sqrt(p.b[i]/CODA);Y[i]=.25f*r+.6f*g+.15f*b;U[i]=r-g;V[i]=b-g;}
  float fr=f.resa==0?.75f:f.resa==2?1.7f:1.1f;float det=1.6f-P[RUM_DET]/50.f*.8f;static const float wl[4]={.89f,.2f,.085f,.04f};
  if(s>.4){if(kl>0)punti(Y,p.w,p.h,sl*std::max(.9f,2.6f-.9f*kl),false);if(kc>0){float t=sc*std::max(.9f,3.f-1.f*kc);punti(U,p.w,p.h,t,true);punti(V,p.w,p.h,t,true);}}
  if(kl>0){float t[4];for(int i=0;i<4;i++)t[i]=sl*fr*(.7f+f.sigmaL*450)*kl*det*wl[i]*(i?1.3f:1);pulisci(Y,p.w,p.h,3,t);}
  if(kc>0){float t[5];for(int i=0;i<5;i++)t[i]=sc*kc*fr*4.2f*(1+f.sigmaC*900)*(i<4?wl[i]:.02f)*(i?2.6f:1);int l=s>.6?5:3;pulisci(U,p.w,p.h,l,t);pulisci(V,p.w,p.h,l,t);}
  #pragma omp parallel for simd schedule(static)
  for(size_t i=0;i<n;i++){float y=Y[i]-.25f*U[i]-.15f*V[i];float r=y+U[i],b=y+V[i],g=y;r=r<0?0:r;g=g<0?0:g;b=b<0?0:b;p.r[i]=r*r*CODA;p.g[i]=g*g*CODA;p.b[i]=b*b*CODA;}}
// ---------- toni ----------
static const int NL=2048;static const float LA=-13,LB=5;
#include "stili.inc"
struct Toni{float t[4][NL+1];float mix;Stile st,std;bool aggiusta=false;std::vector<float>a[4];};
static inline float legge(const float*t,float x){float q=(flog2(x>1e-6f?x:1e-6f)-LA)*(NL/(LB-LA));q=q<0?0:(q>NL-1?NL-1:q);int i=(int)q;float a=q-i;return t[i]*(1-a)+t[i+1]*a;}
#include "profili.inc"
static float curva(const float*c,float y){float q=cl(y,0,1)*(NCUR-1);int i=std::min(NCUR-2,(int)q);return c[i]+(c[i+1]-c[i])*(q-i);}
static void faiToni(const Foto&f,const float*P,Toni&T){T.mix=f.raw?.5f:0;float con=P[CON]/25.f;if(con<0)con*=.34f;float lum=std::pow(1.78f,P[LUM]/25.f);
  float hp=std::max(0.f,P[ALTE])/100,sm=std::max(0.f,-P[OMBRE])/100,w=P[BIANCO]/50,b=P[NERO]/50;
  int ns=(int)P[STILE];T.st=stileDi(f,ns);if(!f.raw){if(ns<=10)T.st=Stile();else T.std=stileDi(f,10);}
  auto giro=[&](int c,float y)->float{
    auto pk=[&](float A,float p,float q){return A*std::pow(y,p)*std::pow(std::max(0.f,1-y),q);};float d=0;
    d+=hp*pk(1.118f,4.46f,1.014f)+sm*pk(-1.435f,1.156f,3.173f)+(w>0?w*pk(.918f,5.85f,.876f):-w*pk(-.056f,4.96f,.5f))+(b<0?-b*pk(-.275f,.45f,5.47f):b*pk(.061f,.4f,5.3f));y=cl(y+d,0,1);
    if(con!=0)y=cl(y+con*5.362f*(y-.405f)*std::pow(y,1.607f)*std::pow(1-y,1.886f)*(1.f),0,1);
    y=lum*y/(1+(lum-1)*y);
    float lo=P[LIV_LO]/255,hi=P[LIV_HI]/255;if(lo!=0||hi!=1||P[LIV_G]!=0||P[LIV_OLO]!=0||P[LIV_OHI]!=255){y=cl((y-lo)/std::max(.01f,hi-lo),0,1);y=std::pow(y,std::pow(2.f,-P[LIV_G]));y=(P[LIV_OLO]+y*(P[LIV_OHI]-P[LIV_OLO]))/255;}
    y=curva(P+CURVE,y);if(c<3)y=curva(P+CURVE+NCUR*(2+c),y);return y;};
  for(int c=0;c<4;c++)for(int i=0;i<=NL;i++){float x=std::pow(2.f,LA+(LB-LA)*i/NL);float t=std::pow(x/HC,HA);float y=std::pow(t/(1+t),1/2.2f);y=tonoProfilo(ns<10&&ns>0?ns:0,x,y);T.t[c][i]=giro(c,y);}
  T.aggiusta=false;if(T.st.t)for(int c=0;c<4;c++){T.a[c].resize(1025);for(int i=0;i<=1024;i++){float y=i/1024.f;T.a[c][i]=giro(c,y);if(std::fabs(T.a[c][i]-y)>1e-4f)T.aggiusta=true;}}}
// mappe globali calcolate su una copia piccola
struct Mappe{int w,h;VF A,B,Y,V;bool loc,chi,fos;double s;};
struct Prep{float M[9];Toni T;float hl,sh;float Ylum[2*0+1];bool lumCur;const float*P;float vig;};
static void prepara(const Foto&f,const float*P,Prep&q){q.P=P;float g[3]={1,1,1};if(std::fabs(P[KELVIN])>0&&(std::fabs(P[KELVIN]-f.kelvin0)>.5f||std::fabs(P[TINTA]-f.tinta0)>.01f)){float a[3],b[3];neutro(f,f.kelvin0,f.tinta0,a);neutro(f,P[KELVIN],P[TINTA],b);for(int i=0;i<3;i++)g[i]=a[i]/b[i];}
  float mr[9];const float*cm=f.cam2p3;int np=(int)P[PROF];if(np==9&&!realme(f)&&dellaTabella(f)>=0)np=11;if(np>=6&&np<=10&&realme(f)){float ip[9],q[9];if(np!=9){const float*z=REALME[np==10?3:np-6];std::copy(z,z+9,q);}else misto(f,q);inv3(P3_XYZ50,ip);mul3(ip,q,mr);cm=mr;}int ta;if(np>=13&&np<=19&&f.raw){/* provati apposta su un'altra macchina */float ip[9];inv3(P3_XYZ50,ip);mul3(ip,np<=16?REALME[np-13]:INTERNI[np-17],mr);cm=mr;}if((np==11||np==12||(np==20&&frontale(f)))&&(ta=dellaTabella(f))>=0){float ip[9],z[9],gi[9],k=np==12?1:np==20?0:interno(f);inv3(P3_XYZ50,ip);mul3(ip,INTERNI[ta],z);if(ta==2)mul3(ip,FR_GIORNO,gi);else memcpy(gi,f.cam2p3,36);for(int i=0;i<9;i++)mr[i]=gi[i]*(1-k)+z[i]*k;cm=mr;}
  faiToni(f,P,q.T);float ms[9];if(q.T.st.t&&f.raw&&famiglia(f)==0){/* gli stili partono dai colori di fabbrica della D750: la correzione della tabella si aggiunge sopra */float ic[9],d[9];inv3(f.cam2p3,ic);mul3(cm,ic,d);mul3(d,FABBRICA,ms);cm=ms;}
  float e=std::pow(2.f,P[ESP])*(f.raw&&q.T.st.t?q.T.st.g:1);for(int i=0;i<3;i++)for(int j=0;j<3;j++)q.M[i*3+j]=cm[i*3+j]*g[j]*e;q.hl=std::max(0.f,-P[ALTE])/100;q.sh=std::max(0.f,P[OMBRE])/100;q.lumCur=false;for(int i=0;i<NCUR;i++)if(std::fabs(P[CURVE+NCUR+i]-i/(float)(NCUR-1))>1e-4f)q.lumCur=true;}
static inline float evLoc(float b,float hl,float sh){float t=(b+3.6f)/2.6f;t=t<0?0:(t>1?1:t);float h=t*t*(3-2*t);float k=b+.9f;k=k<0?0:(k>3?3:k);float u=(-2.f-b)/3.6f;u=u<0?0:(u>1?1:u);float z=u*u*(3-2*u);return -hl*(1.0f*h+.45f*k)+sh*(1.75f-.45f*sh)*z;}
static void vignetta(const Foto&f,const Geo&g,const float*P,double s,int X,int Y,int W,int H,Pl&p){float v=P[VIGN]/100,c=P[CAD_LUCE]/100;const Lente*le=g.le;if(v==0&&c==0&&!le)return;const float DG=std::sqrt((float)f.w*f.w+(float)f.h*f.h)/2;
  #pragma omp parallel for schedule(static)
  for(int y=0;y<H;y++)for(int x=0;x<W;x++){float e=0;double a=(X+x+.5)/s,b=(Y+y+.5)/s;if(v!=0){float dx=(a/g.W-.5)*2,dy=(b/g.H-.5)*2,r=(dx*dx+dy*dy)*.5f;e+=v*2.6f*sst(.12f,1.05f,r);}if(c!=0){double u,w;src(g,a,b,u,w);float dx=(u/f.w-.5)*2,dy=(w/f.h-.5)*2,r=(dx*dx+dy*dy)*.5f;e+=c*1.6f*r;}
    float k=fexp2(e);if(le){double u,w;src(g,a,b,u,w);float dx=u-f.w*.5f,dy=w-f.h*.5f;float q=std::sqrt(dx*dx+dy*dy)/DG;k/=nodo(le->v,q);size_t i=(size_t)y*W+x;p.r[i]*=k*nodo(le->vr,q);p.g[i]*=k;p.b[i]*=k*nodo(le->vb,q);continue;}size_t i=(size_t)y*W+x;p.r[i]*=k;p.g[i]*=k;p.b[i]*=k;}}
static void toni(const Prep&q,const Mappe*m,double s,int X,int Y,const Pl&in,Pl&o,VF&YY){ // da lineare fotocamera a codificato P3
  size_t n=in.r.size();o.prendi(in.w,in.h);YY.resize(n);const float*M=q.M;float dz=q.P[FOSCHIA]/100;bool loc=m&&(q.hl>0||q.sh>0),fos=m&&dz!=0;const float mx=q.T.mix;double rs=m?m->s/s:1;
  #pragma omp parallel for schedule(static)
  for(int y=0;y<in.h;y++){float fy=0;int y0=0,y1=0;if(m){fy=cl((float)((Y+y+.5)*rs-.5),0,m->h-1.001f);y0=(int)fy;y1=std::min(m->h-1,y0+1);fy-=y0;}
   for(int x=0;x<in.w;x++){size_t i=(size_t)y*in.w+x;float a=in.r[i],b=in.g[i],c=in.b[i];float r=M[0]*a+M[1]*b+M[2]*c,g=M[3]*a+M[4]*b+M[5]*c,l=M[6]*a+M[7]*b+M[8]*c;
    if(loc||fos){float fx=cl((float)((X+x+.5)*rs-.5),0,m->w-1.001f);int x0=(int)fx,x1=x0+1;fx-=x0;auto bl=[&](const VF&v){return (v[(size_t)y0*m->w+x0]*(1-fx)+v[(size_t)y0*m->w+x1]*fx)*(1-fy)+(v[(size_t)y1*m->w+x0]*(1-fx)+v[(size_t)y1*m->w+x1]*fx)*fy;};
      if(fos){float v=bl(m->V)*dz*.8f;if(dz<0)v=.10f*dz;float k=1/(1-(v>0?v:0)*1.f);r=(r-v)*k;g=(g-v)*k;l=(l-v)*k;}
      if(loc){float Y0=YP[0]*r+YP[1]*g+YP[2]*l;float L=flog2(Y0>1e-5f?Y0:1e-5f);float e=fexp2(evLoc(bl(m->A)*L+bl(m->B),q.hl,q.sh));r*=e;g*=e;l*=e;}}
    float Y1=YP[0]*r+YP[1]*g+YP[2]*l;if(Y1<1e-6f)Y1=1e-6f;float er,eg,eb;
    if(q.T.st.t){float v[3]={r,g,l},o3[3];if(q.T.std.t){/* un JPEG ha gia' il suo sviluppo: si aggiunge solo la differenza dallo Standard */float s3[3];const float kg=q.T.st.g,ks=q.T.std.g;float va[3]={r*kg,g*kg,l*kg},vb[3]={r*ks,g*ks,l*ks};leggiStile(q.T.st.t,va,o3);leggiStile(q.T.std.t,vb,s3);auto hi=[](float x){return fpow(hill(x),.45454547f);};float b3[3]={hi(r),hi(g),hi(l)};if(q.T.st.bn){float yb=YP[0]*b3[0]+YP[1]*b3[1]+YP[2]*b3[2],ys=YP[0]*s3[0]+YP[1]*s3[1]+YP[2]*s3[2];for(int c=0;c<3;c++)o3[c]=yb+o3[c]-ys;}else for(int c=0;c<3;c++)o3[c]=b3[c]+o3[c]-s3[c];}else leggiStile(q.T.st.t,v,o3);
      er=o3[0];eg=o3[1];eb=o3[2];if(q.T.aggiusta){float y0=YP[0]*er+YP[1]*eg+YP[2]*eb;auto ag=[&](int c,float x){if(x<=0)return q.T.a[c][0]+x;float p=x*1024;int i=(int)p;if(i>=1024)return q.T.a[c][1024]+(x-1)*.5f;return q.T.a[c][i]+(q.T.a[c][i+1]-q.T.a[c][i])*(p-i);};float k=y0>1e-4f?ag(3,y0)/y0:1;er=ag(0,er)*(1-mx)+er*k*mx;eg=ag(1,eg)*(1-mx)+eg*k*mx;eb=ag(2,eb)*(1-mx)+eb*k*mx;}}
    else {er=legge(q.T.t[0],r);eg=legge(q.T.t[1],g);eb=legge(q.T.t[2],l);
    if(mx>0){float ly=flog2(Y1),t=legge(q.T.t[3],Y1);auto z=[&](float v){return v>1e-6f?t*fexp2((flog2(v)-ly)*.4545f):0.f;};er=er*(1-mx)+z(r)*mx;eg=eg*(1-mx)+z(g)*mx;eb=eb*(1-mx)+z(l)*mx;}}
    float ye=YP[0]*er+YP[1]*eg+YP[2]*eb;if(q.lumCur){float k=curva(q.P+CURVE+NCUR,ye)-ye;er+=k;eg+=k;eb+=k;ye+=k;}
    o.r[i]=er;o.g[i]=eg;o.b[i]=eb;YY[i]=ye;}}}
static void mappe(const Foto&f,const Geo&g,const Prep&q,Mappe&m){const float*P=q.P;m.loc=q.hl>0||q.sh>0;m.fos=P[FOSCHIA]!=0;m.chi=P[CHI]>0;m.s=std::min(1.,640./std::max(g.W,g.H));m.w=std::max(2,(int)(g.W*m.s));m.h=std::max(2,(int)(g.H*m.s));if(!m.loc&&!m.fos&&!m.chi)return;
  Pl p;campiona(f,g,m.s,0,0,m.w,m.h,p);vignetta(f,g,P,m.s,0,0,m.w,m.h,p);size_t n=p.r.size();VF L(n),D(n);const float*M=q.M;for(size_t i=0;i<n;i++){float a=p.r[i],b=p.g[i],c=p.b[i];float v[3]={M[0]*a+M[1]*b+M[2]*c,M[3]*a+M[4]*b+M[5]*c,M[6]*a+M[7]*b+M[8]*c};L[i]=flog2(std::max(1e-5f,YP[0]*v[0]+YP[1]*v[1]+YP[2]*v[2]));D[i]=std::max(0.f,std::min({v[0],v[1],v[2]}));}
  int r=std::max(4,std::max(m.w,m.h)/36);if(m.fos){VF t(n);for(int y=0;y<m.h;y++)for(int x=0;x<m.w;x++){float z=9;for(int j=-3;j<=3;j++)for(int i=-3;i<=3;i++)z=std::min(z,D[(size_t)std::min(m.h-1,std::max(0,y+j))*m.w+std::min(m.w-1,std::max(0,x+i))]);t[(size_t)y*m.w+x]=std::min(z,.6f);}m.V.resize(n);sfoca(&t[0],&m.V[0],m.w,m.h,r*.8f);}
  if(m.loc)guidato(L,m.w,m.h,r,.55f,m.A,m.B);
  if(m.chi){Pl o;VF y;toni(q,&m,m.s,0,0,p,o,y);m.Y.resize(n);sfoca(&y[0],&m.Y[0],m.w,m.h,(float)(300*std::max(f.w,f.h)/6016.*m.s));}}
// ---------- dettaglio ----------
static void dettaglio(const Foto&f,const Prep&q,const Mappe&m,double s,int X,int Y,Pl&o,VF&y){const float*P=q.P;int w=o.w,h=o.h;size_t n=y.size();float u=std::max(f.w,f.h)/6016.f*(float)s;VF d(n,0.f),t(n);bool fa=false;float molt=0;
  auto somma=[&](float k,float sg,float soglia){ if(k==0||sg<.22f)return;sfoca(&y[0],&t[0],w,h,sg);fa=true;
    #pragma omp parallel for simd schedule(static)
    for(size_t i=0;i<n;i++){float e=y[i]-t[i];float a=e<0?-e:e;float z=soglia>0?a/(a+soglia):1.f;d[i]+=k*e*z;}};
  float c=P[CHI];int met=(int)P[CHI_MET];
  if(c!=0){float fz=1,ff=1;if(c>0){fz=met==1?2.1f:met==2?1.8f:met==3?.6f:1;ff=met==1?1.7f:met==2?1.5f:met==3?.6f:1;}
    if(c<0){somma(.0023f*c*(met==1||met==2?1.25f:1),24*u,0);somma(.0011f*c,2*u,0);}
    else {somma(.0022f*c*ff,3*u,0);double rs=m.s/s;float k=.0026f*c*fz;fa=true;molt=met==1?.5f:0;
      #pragma omp parallel for schedule(static)
      for(int yy=0;yy<h;yy++){float fy=cl((float)((Y+yy+.5)*rs-.5),0,m.h-1.001f);int y0=(int)fy;fy-=y0;for(int x=0;x<w;x++){float fx=cl((float)((X+x+.5)*rs-.5),0,m.w-1.001f);int x0=(int)fx;fx-=x0;const float*a=&m.Y[(size_t)y0*m.w+x0],*b=a+m.w;float g=(a[0]*(1-fx)+a[1]*fx)*(1-fy)+(b[0]*(1-fx)+b[1]*fx)*fy;size_t i=(size_t)yy*w+x;float v=y[i];float e=v-g;float pr=met==3&&e>0?(1-v):1;d[i]+=k*e*4*v*(1-v)*1.35f*pr;}}}}
  if(P[STR]!=0){float k=P[STR]>0?.021f*P[STR]:.0112f*P[STR];somma(k,2.5f*u,P[STR]>0?.004f:0);}
  float nit=f.raw?P[NIT]:std::max(0.f,P[NIT]-100);// rimpicciolita a schermo o esportata piccola: serve lo stesso, con un raggio da schermo
  if(nit>0){somma(nit/100*(f.resa==0?1.02f:f.resa==2?.48f:.80f)*(s>.45?1:1.8f),std::max(s>.45?0.f:.5f,P[NIT_RAG]*.95f*(float)s),.0035f*P[NIT_SOG]*(1+f.sigmaL*250));}
  if(!fa)return;
  #pragma omp parallel for simd schedule(static)
  for(size_t i=0;i<n;i++){float e=d[i];float v=y[i];float lim=.35f;e=e>lim?lim:(e<-lim?-lim:e);float k=molt>0&&v>.02f?e/v*molt:0;float a=e*(1-molt);o.r[i]+=a+o.r[i]*k;o.g[i]+=a+o.g[i]*k;o.b[i]+=a+o.b[i]*k;y[i]=v+e;}}
// ---------- colore (Oklab) ----------
struct Col{int prof=0;bool sel=false;float a[9],ia[9];float h[361][3];bool hsl,inc,ruote,bn,qual;float bw[361];};
static const float HC8[8]={25,55,105,142,195,258,300,345};
static inline float pesoColore(float h,float C,float h0,float am,float sf){float d=std::fabs(h-h0);if(d>180)d=360-d;return (1-sst(am,am+std::max(1.f,sf),d))*sst(.012f,.035f,C);}
static void preparaCol(const float*P,Col&c){c.prof=P[STILE]>=10?0:(int)P[STILE];c.sel=P[MOSTRA_COL]>0;for(int i=0;i<NCOL;i++)c.sel|=P[COL4+i*CN]>0;float t[9];mul3(OKM,P3_XYZ65,t);memcpy(c.a,t,36);inv3(t,c.ia);c.hsl=false;for(int i=0;i<24;i++)if(P[HSL+i]!=0)c.hsl=true;c.inc=P[INC_ON]>0;c.ruote=false;for(int i=0;i<11;i++)if((i==1||i==3||i==4||i==6||i==7||i==9||i==10)&&P[RUOTE+i]!=0)c.ruote=true;c.bn=P[BN]>0;
  static const float BC[6]={25,105,142,195,258,335};auto peso=[](const float*C,int n,float g,float*w){for(int i=0;i<n;i++)w[i]=0;for(int i=0;i<n;i++){float a=C[i],b=C[(i+1)%n];if(b<=a)b+=360;float x=g;if(x<a)x+=360;if(x>=a&&x<b){float k=(x-a)/(b-a);k=k*k*(3-2*k);w[i]=1-k;w[(i+1)%n]=k;return;}}};
  for(int g=0;g<=360;g++){float w[8];peso(HC8,8,g%360,w);for(int k=0;k<3;k++){float s=0;for(int i=0;i<8;i++)s+=w[i]*P[HSL+i*3+k];c.h[g][k]=s;}peso(BC,6,g%360,w);float s=0;for(int i=0;i<6;i++)s+=w[i]*P[BN_R+i];c.bw[g]=s;}
  c.qual=c.prof>0||c.sel||c.hsl||c.inc||c.ruote||c.bn||P[SAT]!=0||P[ALONI]>0||P[PELLE]>0||(P[CHI]>0&&P[CHI_MET]==1);}
static inline float fatan2(float y,float x){float a=std::fabs(x),b=std::fabs(y);float m=std::max(a,b);if(m<1e-9f)return 0;float t=std::min(a,b)/m,s=t*t;float r=((-.0464964749f*s+.15931422f)*s-.327622764f)*s*t+t;if(b>a)r=1.57079637f-r;if(x<0)r=3.14159274f-r;return y<0?-r:r;}
static inline float pellePeso(float h,float C,float L){float d=std::fabs(h-52);if(d>180)d=360-d;return (1-sst(20,40,d))*sst(.015f,.04f,C)*(1-sst(.16f,.22f,C))*sst(.25f,.45f,L);}
static inline float cub(float x){return x*x*x;}
static void colore(const float*P,const Col&c,Pl&o,const VF*base,const VF*fine){size_t n=o.r.size();const float sat=P[SAT]/100;const bool prot=P[PROT_PELLE]>0;float enf=(P[CHI]>0&&P[CHI_MET]==1)?1+P[CHI]*.0012f:1;const float pu=P[PELLE]/100;
  auto vec=[](float h,float s,float*v){v[0]=std::cos(h*(float)M_PI/180)*s;v[1]=std::sin(h*(float)M_PI/180)*s;};float R0[2],R1[2],R2[2],R3[2];vec(P[RUOTE],P[RUOTE+1]*.0010f,R0);vec(P[RUOTE+2],P[RUOTE+3]*.0012f,R1);vec(P[RUOTE+5],P[RUOTE+6]*.0012f,R2);vec(P[RUOTE+8],P[RUOTE+9]*.0012f,R3);
  #pragma omp parallel for schedule(static)
  for(size_t i=0;i<n;i++){float r=fpow(o.r[i],2.2f),g=fpow(o.g[i],2.2f),b=fpow(o.b[i],2.2f);const float*A=c.a;float l=A[0]*r+A[1]*g+A[2]*b,m=A[3]*r+A[4]*g+A[5]*b,s=A[6]*r+A[7]*g+A[8]*b;l=fpow(l,.33333334f);m=fpow(m,.33333334f);s=fpow(s,.33333334f);
    float L=.2104542553f*l+.7936177850f*m-.0040720468f*s,a=1.9779984951f*l-2.4285922050f*m+.4505937099f*s,q=.0259040371f*l+.7827717662f*m-.8086757660f*s;
    float C=std::sqrt(a*a+q*q),h=fatan2(q,a)*57.29578f;if(h<0)h+=360;if(c.prof)coloreProfilo(c.prof,L,C,h);float h0=h;int ih=(int)h;float fh=h-ih;float C0=C;float pp=(prot||pu>0)?pellePeso(h,C,L):0;
    if(pu>0&&base&&pp>0){float d=(*fine)[i]-(*base)[i];L-=pu*pp*d*.95f*(1-sst(.06f,.16f,std::fabs(d)));}
    if(c.bn){float k=c.bw[ih]*(1-fh)+c.bw[ih+1]*fh;L*=1+k*.01f*std::min(1.f,C/.12f)*.6f;C=0;}
    if(c.hsl){float pc=std::min(1.f,C/.03f);const float*u=c.h[ih],*v=c.h[ih+1];float dh=u[0]+(v[0]-u[0])*fh,ds=u[1]+(v[1]-u[1])*fh,dl=u[2]+(v[2]-u[2])*fh;h+=dh*.35f*pc;C*=std::max(0.f,1+ds*.01f);L*=1+dl*.0035f*pc;}
    float mos=1;if(c.sel)for(int k=0;k<NCOL;k++){const float*z=P+COL4+k*CN;if(z[C_ON]<=0)continue;float w=pesoColore(h0,C0,z[C_H],z[C_AMP],z[C_SFU]);if((int)P[MOSTRA_COL]==k+1)mos=w;h+=z[C_DT]*.45f*w;C*=std::max(0.f,1+z[C_DS]*.01f*w);L*=1+z[C_DL]*.004f*w;}
    if(c.inc){float d=h0-P[INC_H];if(d>180)d-=360;if(d<-180)d+=360;float w=(1-sst(16,42,std::fabs(d)))*sst(.40f,.56f,L)*sst(.008f,.03f,C)*(1-sst(.18f,.26f,C));h-=d*P[INC_UH]*.01f*w;C+=(P[INC_S]-C)*P[INC_US]*.01f*w;L+=(.72f-L)*P[INC_UL]*.0045f*w;h+=P[INC_DH]*.25f*w;C*=1+P[INC_DS]*.01f*w;L*=1+P[INC_DL]*.0035f*w;}
    if(sat<0)C*=1+sat;else if(sat>0){float k=sat*1.15f*std::max(.06f,1-C/.235f);if(prot)k*=1-.75f*pp;C*=1+k;}
    C*=enf;if(P[ALONI]>0){float d=std::fabs(h-308);if(d<45&&C>.03f)C*=1-P[ALONI]*.01f*(1-sst(25,45,d));}
    if(P[MOSTRA_COL]>0)C*=mos;
    float hr=h*.017453293f;a=C*std::cos(hr);q=C*std::sin(hr);
    if(c.ruote){float ws=1-sst(.12f,.62f,L),wh=sst(.52f,.95f,L),wm=1-ws-wh;if(wm<0)wm=0;float z=std::min(1.f,L*4)*std::min(1.f,(1.04f-L)*6);a+=(R0[0]+ws*R1[0]+wm*R2[0]+wh*R3[0])*z;q+=(R0[1]+ws*R1[1]+wm*R2[1]+wh*R3[1])*z;L+=(ws*P[RUOTE+4]+wm*P[RUOTE+7]+wh*P[RUOTE+10])*.0014f*z;}
    l=cub(L+.3963377774f*a+.2158037573f*q);m=cub(L-.1055613458f*a-.0638541728f*q);s=cub(L-.0894841775f*a-1.2914855480f*q);const float*I=c.ia;
    r=I[0]*l+I[1]*m+I[2]*s;g=I[3]*l+I[4]*m+I[5]*s;b=I[6]*l+I[7]*m+I[8]*s;o.r[i]=fpow(r,.45454547f);o.g[i]=fpow(g,.45454547f);o.b[i]=fpow(b,.45454547f);}}
// ---------- maschere ----------
static void pesoUno(const Foto&f,const Geo&g,const float*L,double s,int X,int Y,int W,int H,const VF&lum,VF&w,const VF*tin){w.resize((size_t)W*H);int t=(int)L[L_TIPO];const Maschera*mk=nullptr;{int k=(int)L[L_MASK];if(k>=0&&k<(int)f.masch.size()&&f.masch[k].w>1)mk=&f.masch[k];}bool ras=t==3||t==6||t==10||t==11,due=mk&&!ras&&mk->d.size()>=(size_t)mk->w*mk->h*2;
  float asp=(float)f.w/f.h;float x0=L[L_X0]*asp,y0=L[L_Y0],x1=L[L_X1]*asp,y1=L[L_Y1];float dx=x1-x0,dy=y1-y0,dd=std::max(1e-6f,dx*dx+dy*dy);float sf=std::max(.02f,L[L_SFUMA]/100);
  #pragma omp parallel for schedule(static)
  for(int y=0;y<H;y++)for(int x=0;x<W;x++){size_t i=(size_t)y*W+x;double u,v;src(g,(X+x+.5)/s,(Y+y+.5)/s,u,v);float a=u/f.w*asp,b=v/f.h,k=1;auto rs=[&](size_t o){float p=cl((float)(u/f.w)*mk->w-.5f,0,mk->w-1.001f),q=cl((float)(v/f.h)*mk->h-.5f,0,mk->h-1.001f);int pi=(int)p,qi=(int)q;p-=pi;q-=qi;const uint8_t*z=&mk->d[o+(size_t)qi*mk->w+pi];return ((z[0]*(1-p)+z[1]*p)*(1-q)+(z[mk->w]*(1-p)+z[mk->w+1]*p)*q)/255;};
    if(t==1){k=1-sst(0,1,((a-x0)*dx+(b-y0)*dy)/dd);}
    else if(t==2){float rx=std::max(.005f,std::fabs(dx)),ry=std::max(.005f,std::fabs(dy));float r=std::sqrt((a-x0)*(a-x0)/(rx*rx)+(b-y0)*(b-y0)/(ry*ry));k=1-sst(1-sf,1+sf*.25f,r);}
    else if(ras)k=mk?rs(0):0;else if(t==9)k=tin&&!tin->empty()?pesoColore((*tin)[i*2],(*tin)[i*2+1],L[L_X0],L[L_X1],L[L_Y1]):0;
    if(L[L_LMIN]>0||L[L_LMAX]<255){float l=lum[i]*255;float q=8+sf*40;k*=(L[L_LMIN]>0?sst(L[L_LMIN]-q,L[L_LMIN]+q,l):1)*(L[L_LMAX]<255?1-sst(L[L_LMAX]-q,L[L_LMAX]+q,l):1);}
    if(L[L_INV]>0)k=1-k;if(due){k*=1-rs((size_t)mk->w*mk->h);k=std::max(k,rs(0));}w[i]=k;}}
static void pesoMasch(const Foto&f,const Geo&g,const float*Lv,int nL,int n,double s,int X,int Y,int W,int H,const VF&lum,VF&w,const VF*tin){const float*L=Lv+n*L_N;pesoUno(f,g,L,s,X,Y,W,H,lum,w,tin);int c=(int)L[L_COMB],o=(int)L[L_CON];if(c>0&&o>=0&&o<nL&&o!=n){VF z;pesoUno(f,g,Lv+o*L_N,s,X,Y,W,H,lum,z,tin);for(size_t i=0;i<w.size();i++)w[i]=c==1?std::max(w[i],z[i]):c==2?w[i]*(1-z[i]):std::min(w[i],z[i]);}float op=L[L_OPAC]/100;if(op!=1)for(float&z:w)z*=op;}
static void unisci(const Foto&f,const float*P,const float*L,float*Q){memcpy(Q,L+L_P,sizeof(float)*NPAR);for(int i=DIST;i<=CROP+3;i++)Q[i]=P[i];Q[SPAZIO]=P[SPAZIO];Q[KELVIN]=P[KELVIN];Q[TINTA]=P[TINTA];float k=P[KELVIN]>0?P[KELVIN]:f.kelvin0,t=P[KELVIN]>0?P[TINTA]:f.tinta0;if(L[L_CALDO]!=0||L[L_VERDE]!=0){Q[KELVIN]=cl(1e6f/(1e6f/k-L[L_CALDO]*1.2f),1900,16000);Q[TINTA]=t+L[L_VERDE];}}
static inline uint32_t mesc(uint32_t x){x^=x>>16;x*=0x7feb352d;x^=x>>15;x*=0x846ca68b;x^=x>>16;return x;}
static void tintaLivello(Foto&f,const Geo&g,const float*P,const float*Lv,int nL,int k,double s,int X,int Y,int W,int H,const VF&pm,Pl&a);
static void soloPersona(const Foto&f,const Scontorno&S,const Geo&g,const float*P,double s,int X,int Y,Pl&in,VF&al);
static void sviluppa(Foto&f,const Geo&g,const float*P,const float*Lv,int nL,double s,int X,int Y,int W,int H,int mostra,Pl&acc,VF&mostraW,VF*alfa){double u=std::max(f.w,f.h)/6016.*s;Pl in;campiona(f,g,s,X,Y,W,H,in);rumore(f,P,s,in);if(alfa){auto S=std::atomic_load(&f.scont);if(S)soloPersona(f,*S,g,P,s,X,Y,in,*alfa);}vignetta(f,g,P,s,X,Y,W,H,in);VF lum,tin;bool perCol=false;for(int k=0;k<nL;k++)perCol|=(int)Lv[k*L_N+L_TIPO]==9;
  for(int k=-1;k<nL;k++){float Q[NPAR];VF pm;if(k>=0){const float*L=Lv+k*L_N;int t=(int)L[L_TIPO];bool no=t<=0||(t>6&&t!=9&&t!=10&&t!=11);if(no||t==11||L[L_OPAC]<=0){if(k!=mostra||no)continue;}pesoMasch(f,g,Lv,nL,k,s,X,Y,W,H,lum,pm,&tin);if(k==mostra)mostraW=pm;if(t==11)continue;float mx=0;for(float v:pm)mx=std::max(mx,v);if(mx<.002f)continue;unisci(f,P,L,Q);}else memcpy(Q,P,sizeof Q);
    Prep q;prepara(f,Q,q);Mappe m;mappe(f,g,q,m);Pl o;VF yy;toni(q,&m,s,X,Y,in,o,yy);if(k<0)lum=yy;dettaglio(f,q,m,s,X,Y,o,yy);Col c;preparaCol(Q,c);
    if(k<0&&perCol){tin.resize(yy.size()*2);
      #pragma omp parallel for schedule(static)
      for(size_t i=0;i<yy.size();i++){float r=fpow(std::max(0.f,o.r[i]),2.2f),g1=fpow(std::max(0.f,o.g[i]),2.2f),b=fpow(std::max(0.f,o.b[i]),2.2f);const float*A=c.a;float l=std::cbrt(A[0]*r+A[1]*g1+A[2]*b),m1=std::cbrt(A[3]*r+A[4]*g1+A[5]*b),s1=std::cbrt(A[6]*r+A[7]*g1+A[8]*b);float a=1.9779984951f*l-2.4285922050f*m1+.4505937099f*s1,q1=.0259040371f*l+.7827717662f*m1-.8086757660f*s1;float h=fatan2(q1,a)*57.29578f,C=std::sqrt(a*a+q1*q1),Lq=.5f;if(h<0)h+=360;coloreProfilo(c.prof,Lq,C,h);tin[i*2]=h;tin[i*2+1]=C;}}
    if(c.qual){VF a,b;bool pe=Q[PELLE]>0;if(pe){size_t n=yy.size();a.resize(n);b.resize(n);float tr=1-Q[PELLE_TRAMA]/60;sfoca(&yy[0],&b[0],W,H,std::max(.3f,(float)(3.2*u*tr)));VF A,B;guidato(b,W,H,std::max(2,(int)(20*u)),.0022f,A,B);for(size_t i=0;i<n;i++)a[i]=A[i]*b[i]+B[i];}colore(Q,c,o,pe?&a:nullptr,pe?&b:nullptr);}
    if(k<0){acc=std::move(o);}else{size_t n=pm.size();
      #pragma omp parallel for simd schedule(static)
      for(size_t i=0;i<n;i++){float z=pm[i];acc.r[i]+=(o.r[i]-acc.r[i])*z;acc.g[i]+=(o.g[i]-acc.g[i])*z;acc.b[i]+=(o.b[i]-acc.b[i])*z;}if(Lv[k*L_N+L_COPRE]>0)tintaLivello(f,g,P,Lv,nL,k,s,X,Y,W,H,pm,acc);}}}
static void rifaiMip(Foto&f,int x,int y,int w,int h);
#include "persona.inc"
#include "sfondo.inc"
#include "oggetto.inc"
#include "finitura.inc"
#include "togli.inc"
void rendi(Foto&f,const float*P,const float*Lv,int nL,double s,int x,int y,int w,int h,uint8_t*o8,int stride,uint16_t*o16,int mostra){
  KBIANCO=P[KELVIN]>0?P[KELVIN]:f.kelvin0;Geo g=geo(f,P);std::vector<float>QS(NPAR);if(std::atomic_load(&f.pers)&&luceDelloSfondo(f,g,P,&QS[0]))P=&QS[0];double u=std::max(f.w,f.h)/6016.*s;int mg=(int)std::ceil(8+(s>.6?34:14)*1.0);bool grande=false;for(int k=-1;k<nL;k++){const float*q=k<0?P:Lv+k*L_N+L_P;if(q[CHI]<0||q[PELLE]>0)grande=true;}if(grande)mg=std::max(mg,(int)(60*u)+8);
  if(P[SIL+Z_ON]>0)mg=std::max(mg,(int)(.0230*std::max(g.W,g.H)*s)+3);
  if(finAccesa(P))mg=std::max(mg,(int)std::ceil(finBordo(f,P)*u)+4);
  int X=x-mg,Y=y-mg,W=w+2*mg,H=h+2*mg;Pl acc;VF mostraW,al;bool sf=P[SF+S_TIPO]>0&&std::atomic_load(&f.scont);sviluppa(f,g,P,Lv,nL,s,X,Y,W,H,mostra,acc,mostraW,sf?&al:nullptr);ritocca(f,g,P,Lv,nL,s,X,Y,acc);liscia(f,g,P,Lv,nL,s,X,Y,W,H,acc);Pl dav,dpa;bool dv=P[SIL+Z_ON]>0&&std::atomic_load(&f.pers);if(dv){dv=false;for(int i=0;i<NSOG;i++)dv|=P[LSOG+i*GUN]>0&&P[LSOG+i*GUN+G_FORZA]>0;}if(dv){size_t n=(size_t)W*H;dav.r.assign(n,0);dav.g.assign(n,0);dav.b.assign(n,0);dpa=dav;}
  luci(f,g,P,s,X,Y,W,H,sf?&al:nullptr,acc,dv?&dav:nullptr,&dpa);if(sf)incolla(f,g,P,s,X,Y,W,H,al,acc);if(dietro(P)&&std::atomic_load(&f.pers))velo(f,g,P,s,X,Y,W,H,acc);silhouette(f,g,P,s,X,Y,W,H,acc,dv?&dav:nullptr,&dpa);if(std::atomic_load(&f.pers))obiettivo(f,g,P,s,X,Y,W,H,acc);if(mostra>-2)finitura(f,g,P,s,X,Y,W,H,acc,mostraW);
  if(mostra==-2||mostra==-3){auto S=std::atomic_load(&f.scont);if(S){mostraW.clear();for(int j=0;j<H;j++)for(int t=0;t<W;t++){double a,b;src(g,(X+t+.5)/s,(Y+j+.5)/s,a,b);float z=alfaDi(*S,a/f.w,b/f.h);size_t i=(size_t)j*W+t;if(mostra==-2){acc.r[i]=acc.r[i]*z+.95f*(1-z);acc.g[i]=acc.g[i]*z+.12f*(1-z);acc.b[i]=acc.b[i]*z+.10f*(1-z);}else acc.r[i]=acc.g[i]=acc.b[i]=z;}}}
  // uscita
  int sp=(int)P[SPAZIO];float io[9],M[9];inv3(sp==2?AD_XYZ50:sp==1?P3_XYZ50:SR_XYZ50,io);mul3(io,P3_XYZ50,M);if(sp==1){const float id[9]={1,0,0,0,1,0,0,0,1};memcpy(M,id,36);}
  static float G[2][4097];static std::once_flag fl;std::call_once(fl,[]{for(int i=0;i<=4096;i++){float v=i/4096.f;v*=v;G[0][i]=v<=.0031308f?12.92f*v:1.055f*std::pow(v,1/2.4f)-.055f;G[1][i]=std::pow(v,1/2.19921875f);}});const float*E=G[sp==2];
  float gr=P[GRANA]/100;double gd=std::max(1.,(1+P[GRANA_DIM]/25.)*std::max(f.w,f.h)/6016.);
  #pragma omp parallel for schedule(static)
  for(int j=0;j<h;j++){size_t i=(size_t)(j+mg)*W+mg;uint8_t*a=o8?o8+(size_t)j*stride:nullptr;uint16_t*b=o16?o16+(size_t)j*w*3:nullptr;
    for(int t=0;t<w;t++,i++){float r=acc.r[i],q=acc.g[i],l=acc.b[i];
      if(gr>0){double gx=(x+t+.5)/s/gd,gy=(y+j+.5)/s/gd;int ix=(int)std::floor(gx),iy=(int)std::floor(gy);float fx=gx-ix,fy=gy-iy;auto N=[&](int p,int z){return (mesc((uint32_t)p*73856093u^(uint32_t)z*19349663u)&0xffff)/65535.f-.5f;};float v=(N(ix,iy)*(1-fx)+N(ix+1,iy)*fx)*(1-fy)+(N(ix,iy+1)*(1-fx)+N(ix+1,iy+1)*fx)*fy;float Y=YP[0]*r+YP[1]*q+YP[2]*l;v*=gr*.42f*(.25f+Y*(1-Y)*3)*(s<.6?.55f:1);r+=v;q+=v;l+=v;}
      if(!mostraW.empty()){float z=mostraW[i]*.55f;r=r*(1-z)+z;q*=1-z*.8f;l*=1-z*.8f;}
      r=fpow(r,2.2f);q=fpow(q,2.2f);l=fpow(l,2.2f);float v[3]={M[0]*r+M[1]*q+M[2]*l,M[3]*r+M[4]*q+M[5]*l,M[6]*r+M[7]*q+M[8]*l};
      float Yl=YP[0]*r+YP[1]*q+YP[2]*l;float mn=std::min({v[0],v[1],v[2]});if(mn<0&&Yl>mn){float z=1-.5f*(-mn/(Yl-mn));for(float&e:v)e=Yl+(e-Yl)*z;}
      for(int c=0;c<3;c++){float e=std::sqrt(cl(v[c],0,1))*4096;int k=std::min(4095,(int)e);float z=E[k]+(E[k+1]-E[k])*(e-k);
        if(a){float dt=(mesc((uint32_t)((x+t)*3+c)*2654435761u^(uint32_t)(y+j)*40503u)&255)/255.f;a[t*4+c]=(uint8_t)std::min(255.f,z*255+dt*.8f+.1f);}else b[t*3+c]=(uint16_t)(z*65535+.5f);}
      if(a)a[t*4+3]=255;}}
}
// ---------- strumenti ----------
static void mediaCam(Foto&f,const float*P,float u,float v,float*c){Geo g=geo(f,P);double a,b;src(g,u*g.W,v*g.H,a,b);const Livello&m=f.mip[std::min<int>(1,f.mip.size()-1)];int x=a/f.w*m.w,y=b/f.h*m.h,R=std::max(3,m.w/500);double s[3]={0,0,0};int n=0;for(int j=-R;j<=R;j++)for(int i=-R;i<=R;i++){int X=std::min(m.w-1,std::max(0,x+i)),Y=std::min(m.h-1,std::max(0,y+j));const uint16_t*p=&m.d[((size_t)Y*m.w+X)*3];for(int k=0;k<3;k++)s[k]+=dec(p[k]);n++;}for(int k=0;k<3;k++)c[k]=s[k]/n;}
void contagocce(Foto&f,const float*P,float u,float v,float&K,float&t){float c[3];mediaCam(f,P,u,v,c);float a[3];neutro(f,f.kelvin0,f.tinta0,a);for(int i=0;i<3;i++)c[i]=std::max(1e-5f,c[i])*a[i];float g=c[1];for(float&x:c)x/=g;cercaKT(f,c,K,t);}
void coloreIn(Foto&f,const float*P,float u,float v,float*o){Geo g=geo(f,P);std::vector<uint8_t>b(16*16*4);float Q[NPAR];memcpy(Q,P,sizeof Q);Q[INC_ON]=0;Q[SF]=0;Q[SPAZIO]=1;Q[MOSTRA_COL]=0;Q[F_MOSTRA]=0;for(int k=0;k<FPASSI;k++)Q[FIN+k*2]=0;double s=std::min(1.,900/std::max(g.W,g.H));rendi(f,Q,nullptr,0,s,(int)(u*g.W*s)-8,(int)(v*g.H*s)-8,16,16,&b[0],64,nullptr);float r[3]={0,0,0};for(int i=0;i<256;i++)for(int c=0;c<3;c++)r[c]+=linSp(b[i*4+c]/255.f,0)/256;
  float t[9];mul3(OKM,P3_XYZ65,t);float l[3];ap(t,r,l);for(float&x:l)x=std::cbrt(x);float L=.2104542553f*l[0]+.7936177850f*l[1]-.0040720468f*l[2],a=1.9779984951f*l[0]-2.4285922050f*l[1]+.4505937099f*l[2],q=.0259040371f*l[0]+.7827717662f*l[1]-.8086757660f*l[2];float h=std::atan2(q,a)*57.29578f;o[0]=L;o[1]=std::hypot(a,q);o[2]=h<0?h+360:h;}
static const float PELLE_SU=.34f,PELLE_BENE=.28f; // luce della pelle in pieno: oltre la prima si abbassa, schiarendo ci si ferma alla seconda
void autom(Foto&f,const float*P,float*o){const Livello&m=f.mip.back();float Q[NPAR];memcpy(Q,P,sizeof Q);Q[ESP]=0;Prep q;prepara(f,Q,q);std::vector<float>v;for(size_t i=0;i<(size_t)m.w*m.h;i++){float c[3]={dec(m.d[i*3]),dec(m.d[i*3+1]),dec(m.d[i*3+2])},r[3];ap(q.M,c,r);v.push_back(std::max(1e-5f,YP[0]*r[0]+YP[1]*r[1]+YP[2]*r[2]));}std::sort(v.begin(),v.end());auto pc=[&](double p){return v[(size_t)((v.size()-1)*p)];};
  // se c'e' un viso comanda la sua pelle: la meta' piu' chiara resta sotto una luce giusta, e in controluce non finisce al buio
  float pelle=0;if(auto pe=std::atomic_load(&f.pers)){float gr=0;for(auto&z:pe->visi)gr=std::max(gr,z.lato);static const int PT[]={50,280,205,425,117,346,101,330,36,266,187,411,151,9,4,195,199};for(auto&z:pe->visi){if(z.lato<gr*.5f)continue;const Livello*n=&f.mip[0];for(auto&q:f.mip)if(z.lato*std::max(q.w,q.h)>=60)n=&q;std::vector<float>s;for(int k:PT){int x=z.x[k]*n->w,y=z.y[k]*n->h;for(int b=-1;b<2;b++)for(int a=-1;a<2;a++){if(x+a<0||y+b<0||x+a>=n->w||y+b>=n->h)continue;const auto*d=&n->d[((size_t)(y+b)*n->w+x+a)*3];float c[3]={dec(d[0]),dec(d[1]),dec(d[2])},r[3];ap(q.M,c,r);s.push_back(std::max(1e-5f,YP[0]*r[0]+YP[1]*r[1]+YP[2]*r[2]));}}if(s.size()<20)continue;std::sort(s.begin(),s.end());pelle=std::max(pelle,s[s.size()*6/10]);}}
  float med=std::log2(.17f/pc(.5)),alt=std::log2(.75f/pc(.985));float e=med*.6f;e=std::min(e,alt+.5f);if(pelle>0){float su=std::log2(PELLE_SU/pelle);if(su>0)su=std::max(0.f,std::log2(PELLE_BENE/pelle));e=std::min(std::max(e,std::log2(.10f/pelle)),su);}e=cl(e,-2.5f,2.5f);o[0]=std::round(e*20)/20;float hi=pc(.985)*std::pow(2.f,o[0]),lo=pc(.1)*std::pow(2.f,o[0]);o[1]=-std::round(cl((hi-.62f)*75,0,60));o[2]=std::round(cl((.03f-lo)*1200,0,35));}
// cerotto: copia una zona vicina simile, tenendo la luce del posto
int nCerotti(const Foto&f){return f.toppe.size();}
static void rifaiMip(Foto&f,int x,int y,int w,int h){for(size_t l=1;l<f.mip.size();l++){Livello&n=f.mip[l];const Livello&p=f.mip[l-1];x/=2;y/=2;w=w/2+2;h=h/2+2;for(int j=std::max(0,y-1);j<std::min(n.h,y+h);j++)for(int i=std::max(0,x-1);i<std::min(n.w,x+w);i++)for(int c=0;c<3;c++){float s=0;for(int a=0;a<2;a++)for(int b=0;b<2;b++){float v=p.d[((size_t)(2*j+a)*p.w+2*i+b)*3+c];s+=v*v;}n.d[((size_t)j*n.w+i)*3+c]=(uint16_t)std::sqrt(s*.25f);}}}
bool cerotto(Foto&f,float su,float sv,float rg){Livello&m=f.mip[0];int R=std::max(4,(int)(rg*std::max(m.w,m.h)));int cx=su*m.w,cy=sv*m.h,B=R+std::max(3,R/3);if(cx<0||cy<0||cx>=m.w||cy>=m.h)return false;int st=std::max(1,B/10);auto px=[&](int x,int y)->const uint16_t*{return &m.d[((size_t)std::min(m.h-1,std::max(0,y))*m.w+std::min(m.w-1,std::max(0,x)))*3];};
  double best=1e30;int bx=0,by=0;for(int k=0;k<48;k++){double an=k*2*M_PI/24+(k>=24?.13:0),ds=B*(k<24?2.05:2.9);int dx=std::cos(an)*ds,dy=std::sin(an)*ds;if(cx+dx-B<0||cy+dy-B<0||cx+dx+B>=m.w||cy+dy+B>=m.h)continue;double e=0,md[3]={0,0,0},va=0;int n=0,nr=0;
    for(int y=-B;y<=B;y+=st)for(int x=-B;x<=B;x+=st){int r2=x*x+y*y;if(r2>B*B)continue;const uint16_t*b=px(cx+dx+x,cy+dy+y);if(r2>=R*R){const uint16_t*a=px(cx+x,cy+y);for(int c=0;c<3;c++){double d=(a[c]-b[c])/65535.;e+=d*d;}nr++;}for(int c=0;c<3;c++){double z=b[c]/65535.;md[c]+=z;va+=z*z;}n++;}
    e/=std::max(1,nr);va=va/n;for(int c=0;c<3;c++)va-=md[c]/n*md[c]/n;double t=e+va*.6;if(t<best){best=t;bx=dx;by=dy;}}
  if(best>1e29)return false;Foto::Toppa T;T.x=std::max(0,cx-B);T.y=std::max(0,cy-B);T.w=std::min(m.w,cx+B+1)-T.x;T.h=std::min(m.h,cy+B+1)-T.y;T.d.resize((size_t)T.w*T.h*3);for(int j=0;j<T.h;j++)memcpy(&T.d[(size_t)j*T.w*3],&m.d[((size_t)(T.y+j)*m.w+T.x)*3],T.w*6);
  // differenza sul bordo interpolata dentro (pesi inversi alla distanza)
  const int NA=24;float bd[NA][5];for(int k=0;k<NA;k++){float a=k*2*M_PI/NA;float ex=std::cos(a)*B,ey=std::sin(a)*B;double d[3]={0,0,0};int n=0;int q=std::max(1,B/8);for(int j=-q;j<=q;j++)for(int i=-q;i<=q;i++){const uint16_t*p=px(cx+ex+i,cy+ey+j),*z=px(cx+bx+ex+i,cy+by+ey+j);for(int c=0;c<3;c++)d[c]+=(double)p[c]-z[c];n++;}bd[k][0]=ex;bd[k][1]=ey;for(int c=0;c<3;c++)bd[k][2+c]=d[c]/n;}
  std::vector<uint16_t>N((size_t)T.w*T.h*3);
  #pragma omp parallel for schedule(static)
  for(int j=0;j<T.h;j++)for(int i=0;i<T.w;i++){int x=T.x+i-cx,y=T.y+j-cy;const uint16_t*o=&T.d[((size_t)j*T.w+i)*3];float r=std::sqrt((float)x*x+y*y);float w=1-sst(R*.88f,B,r);float sw=0,dd[3]={0,0,0};for(int k=0;k<NA;k++){float q=(x-bd[k][0])*(x-bd[k][0])+(y-bd[k][1])*(y-bd[k][1])+1;q=1/(q);sw+=q;for(int c=0;c<3;c++)dd[c]+=q*bd[k][2+c];}const uint16_t*z=px(cx+bx+x,cy+by+y);for(int c=0;c<3;c++)N[((size_t)j*T.w+i)*3+c]=(uint16_t)cl(o[c]*(1-w)+(z[c]+dd[c]/sw)*w,0,65535);}
  for(int j=0;j<T.h;j++)memcpy(&m.d[((size_t)(T.y+j)*m.w+T.x)*3],&N[(size_t)j*T.w*3],T.w*6);rifaiMip(f,T.x,T.y,T.w,T.h);f.toppe.push_back(std::move(T));f.giroToppe++;return true;}
void togliCerotti(Foto&f,int q){Livello&m=f.mip[0];while(q-->0&&!f.toppe.empty()){auto&T=f.toppe.back();for(int j=0;j<T.h;j++)memcpy(&m.d[((size_t)(T.y+j)*m.w+T.x)*3],&T.d[(size_t)j*T.w*3],T.w*6);rifaiMip(f,T.x,T.y,T.w,T.h);f.toppe.pop_back();f.giroToppe++;}if(f.toppe.empty()&&f.persTutta){impostaPersona(f,f.persTutta);f.persTutta.reset();}}
// ---------- profilo ICC minimo e TIFF 16 bit ----------
std::vector<uint8_t> icc(int sp){std::vector<uint8_t>o;auto p32=[&](uint32_t v){for(int i=3;i>=0;i--)o.push_back(v>>(8*i));};auto s4=[&](const char*s){for(int i=0;i<4;i++)o.push_back(s[i]);};auto fx=[&](double v){p32((uint32_t)(int32_t)std::lround(v*65536));};
  const char*nm=sp==2?"PeppeRaw Adobe RGB (1998) compat.":sp==1?"PeppeRaw Display P3 compat.":"PeppeRaw sRGB compat.";int nl=strlen(nm)+1;int dl=(90+nl+3)&~3;const float*M=sp==2?AD_XYZ50:sp==1?P3_XYZ50:SR_XYZ50;int nt=9;std::vector<uint8_t>cur;auto c16=[&](int v){cur.push_back(v>>8);cur.push_back(v);};cur.insert(cur.end(),{'c','u','r','v',0,0,0,0});
  if(sp==2){for(int v:{0,0,0,1})cur.push_back(v);c16(563);c16(0);}else{for(int v:{0,0,4,0})cur.push_back(v);for(int i=0;i<1024;i++)c16((int)std::lround(linSp(i/1023.f,0)*65535));}int cl_=cur.size();int crl=24;int off=128+4+12*nt;int oD=off,oC=oD+dl,oW=oC+crl,oR=oW+20,oG=oR+20,oB=oG+20,oT=oB+20,tot=oT+cl_;
  p32(tot);s4("lcms");p32(0x02100000);s4("mntr");s4("RGB ");s4("XYZ ");for(int v:{2026,1,1,0,0,0}){o.push_back(v>>8);o.push_back(v);}s4("acsp");p32(0);p32(0);p32(0);p32(0);p32(0);p32(0);p32(0);fx(.9642);fx(1);fx(.8249);while(o.size()<128)o.push_back(0);
  p32(nt);auto tg=[&](const char*s,int of,int l){s4(s);p32(of);p32(l);};tg("desc",oD,dl);tg("cprt",oC,crl);tg("wtpt",oW,20);tg("rXYZ",oR,20);tg("gXYZ",oG,20);tg("bXYZ",oB,20);tg("rTRC",oT,cl_);tg("gTRC",oT,cl_);tg("bTRC",oT,cl_);
  size_t st=o.size();s4("desc");p32(0);p32(nl);for(int i=0;i<nl;i++)o.push_back(nm[i]);while(o.size()<st+dl)o.push_back(0);st=o.size();s4("text");p32(0);for(const char*q="Pubblico domin";*q;q++)o.push_back(*q);while(o.size()<st+crl)o.push_back(0);
  auto xyz=[&](double a,double b,double c){s4("XYZ ");p32(0);fx(a);fx(b);fx(c);};xyz(.9642,1,.8249);for(int c=0;c<3;c++)xyz(M[c],M[3+c],M[6+c]);o.insert(o.end(),cur.begin(),cur.end());return o;}
bool scriviTiff(Foto&f,const float*P,const float*L,int nL,double s,int fd){int W,H;misure(f,P,W,H);W=std::max(1,(int)(W*s));H=std::max(1,(int)(H*s));auto pr=icc((int)P[SPAZIO]);std::vector<uint8_t>o;auto u2=[&](int v){o.push_back(v);o.push_back(v>>8);};auto u4=[&](uint32_t v){u2(v&65535);u2(v>>16);};
  o.push_back('I');o.push_back('I');u2(42);u4(8);const int nt=13;uint32_t ex=8+2+nt*12+4,obps=ex,ores=ex+6,oicc=ores+8,dat=(oicc+pr.size()+15)&~15u;auto tg=[&](int t,int ty,uint32_t n,uint32_t v){u2(t);u2(ty);u4(n);u4(v);};
  u2(nt);tg(256,4,1,W);tg(257,4,1,H);tg(258,3,3,obps);tg(259,3,1,1);tg(262,3,1,2);tg(273,4,1,dat);tg(277,3,1,3);tg(278,4,1,H);tg(279,4,1,(uint32_t)((uint64_t)W*H*6));tg(282,5,1,ores);tg(283,5,1,ores);tg(296,3,1,2);tg(34675,7,pr.size(),oicc);u4(0);u2(16);u2(16);u2(16);u4(300);u4(1);o.insert(o.end(),pr.begin(),pr.end());while(o.size()<dat)o.push_back(0);
  auto wr=[&](const void*p,size_t n){const char*c=(const char*)p;while(n){ssize_t k=write(fd,c,n);if(k<=0)return false;c+=k;n-=k;}return true;};if(!wr(&o[0],o.size()))return false;const int R=384;std::vector<uint16_t>b((size_t)W*R*3);for(int y=0;y<H;y+=R){int h=std::min(R,H-y);rendi(f,P,L,nL,s,0,y,W,h,nullptr,0,&b[0]);if(!wr(&b[0],(size_t)W*h*6))return false;}return true;}
}
