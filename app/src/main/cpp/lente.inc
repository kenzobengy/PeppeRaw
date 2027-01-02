// ---------- correzione dell'obiettivo ----------
// Undici nodi dal centro all'angolo: dove guardare nello scatto, il rosso e il blu rispetto al verde, quanta luce manca.
#include "obiettivi_dati.inc"
static inline float nodo(const float*t,float r){float q=r*10;if(q<=0)return t[0];if(q>=10)return t[10]+(t[10]-t[9])*std::min(1.f,q-10);int i=(int)q;return t[i]+(t[i+1]-t[i])*(q-i);}
/** Il pezzo in coda alle notizie della foto: «|L:focale minima,massima,apertura» oppure «|F:» e i numeri scritti dalla Fuji; «|B:» la luce in meno del RAW. */
static std::string coda(const std::string&s,const char*c){size_t p=s.rfind(c);if(p==std::string::npos)return "";p+=strlen(c);size_t e=s.find('|',p);return s.substr(p,e==std::string::npos?e:e-p);}
static std::vector<float> numeri(const std::string&s){std::vector<float>v;const char*p=s.c_str();while(*p){char*e;float x=strtof(p,&e);if(e==p)break;v.push_back(x);p=*e==','?e+1:e;}return v;}
static void trovaLente(Foto&f){f.lente=Lente();Lente&L=f.lente;for(int i=0;i<11;i++){L.d[i]=L.r[i]=L.b[i]=L.v[i]=1;}if(!f.raw)return;
  {auto b=numeri(coda(f.info,"|B:"));if(!b.empty())f.luce=b[0];}
  auto q=numeri(coda(f.info,"|F:"));if(q.size()==44){for(int i=0;i<11;i++){L.d[i]=q[i];L.r[i]=q[11+i];L.b[i]=q[22+i];L.v[i]=q[33+i];}std::string s=f.info;size_t a=s.find('|');a=a==std::string::npos?a:s.find('|',a+1);if(a!=std::string::npos){size_t e=s.find('|',a+1);L.nome=s.substr(a+1,e-a-1);}L.c=true;}
  else{q=numeri(coda(f.info,"|L:"));if(q.size()<3)return;const DatiL*D=nullptr;for(auto&o:OBIETTIVI)if(std::fabs(q[0]-o.fa)<1&&std::fabs(q[1]-o.fb)<2&&std::fabs(q[2]-o.ap)<.15f){D=&o;break;}if(!D)return;
    L.nome=D->nome;L.c=true;float F=f.focale,A=f.diaframma;
    auto tra=[&](auto*t,int n,int&i,float&k){i=0;k=0;if(n<2||F<=t[0][0])return;for(i=0;i<n-1;i++)if(F<=t[i+1][0]){k=(F-t[i][0])/(t[i+1][0]-t[i][0]);return;}i=n-1;};
    float dia=std::sqrt(1+4/9.f)*f.sensore*.5f,lato=12.f*1.f/D->crop;/* mezzo lato corto della misura, mm */float ang=21.633f/D->crop;
    for(int j=0;j<11;j++){float r=j*.1f*dia/lato;int i;float k;
      tra(D->d,D->nd,i,k);auto ds=[&](const float*z){return z[4]!=0?1-z[4]+z[4]*r*r:z[1]*r*r*r+z[2]*r*r+z[3]*r+1-z[1]-z[2]-z[3];};L.d[j]=ds(D->d[i])*(1-k)+ds(D->d[std::min(i+1,D->nd-1)])*k;
      if(D->nc){tra(D->c,D->nc,i,k);auto cr=[&](const float*z,int o){return z[1+o]*r*r+z[2+o]*r+z[3+o];};int i2=std::min(i+1,D->nc-1);L.r[j]=cr(D->c[i],0)*(1-k)+cr(D->c[i2],0)*k;L.b[j]=cr(D->c[i],3)*(1-k)+cr(D->c[i2],3)*k;}
      if(D->nv){float R=std::min(1.f,j*.1f*dia/ang);auto al=[&](float fo){float a0=0,v0=1,a1=0,v1=1;for(int z=0;z<D->nv;z++){const float*x=D->v[z];if(std::fabs(x[0]-fo)>.01f)continue;float c=1+x[2]*R*R+x[3]*R*R*R*R+x[4]*R*R*R*R*R*R;if(x[1]<=A+.01f){a0=x[1];v0=c;}else if(!a1){a1=x[1];v1=c;}}if(!a0)return v1;if(!a1||a1<=a0)return v0;float k=(std::log2(std::max(A,a0))-std::log2(a0))/(std::log2(a1)-std::log2(a0));return v0*(1-k)+v1*k;};
        float f0=D->v[0][0],f1=D->v[D->nv-1][0];for(int z=0;z<D->nv;z++){float x=D->v[z][0];if(x<=F)f0=std::max(f0,x);if(x>=F)f1=std::min(f1,x);}float k=f1>f0?cl((F-f0)/(f1-f0),0,1):0;L.v[j]=cl(al(f0)*(1-k)+al(f1)*k,.25f,1);}}}
  // l'inquadratura piu' larga che non lascia bordi vuoti: comanda il lato lungo se l'obiettivo gonfia, l'angolo se stringe
  float m=0;for(float r=.55f;r<=1.001f;r+=.05f)m=std::max(m,nodo(L.d,r));L.sc=1/std::max(.5f,m);}
/** Fuji scrive nel RAF le sue correzioni: distorsione, aberrazione e caduta di luce. */
static std::string lenteFuji(const uint8_t*b,size_t n){if(n<200||memcmp(b,"FUJIFILM",8))return "";auto B=[&](size_t p){return p+4<=n?(uint32_t)b[p]<<24|b[p+1]<<16|b[p+2]<<8|b[p+3]:0u;};size_t t=B(100);if(!t||t+8>n)return "";bool le=b[t]=='I';
  auto u2=[&](size_t p)->uint32_t{return p+2<=n?le?b[p]|b[p+1]<<8:b[p]<<8|b[p+1]:0;};auto u4=[&](size_t p)->uint32_t{return p+4<=n?le?b[p]|b[p+1]<<8|b[p+2]<<16|(uint32_t)b[p+3]<<24:B(p):0;};if(u2(t+2)!=42)return "";
  auto cerca=[&](size_t d,uint32_t tag)->size_t{uint32_t c=u2(d);if(c>200)return 0;for(uint32_t i=0;i<c;i++)if(u2(d+2+i*12)==tag)return d+2+i*12;return 0;};size_t e=cerca(t+u4(t+4),0xf000);if(!e)return "";size_t d=t+u4(e+8);
  auto leggi=[&](uint32_t tag){std::vector<float>v;size_t e=cerca(d,tag);if(!e)return v;uint32_t c=u4(e+4);if(c<3||c>64)return v;size_t p=t+u4(e+8);for(uint32_t i=0;i<c;i++){int32_t x=(int32_t)u4(p+i*8),y=(int32_t)u4(p+i*8+4);v.push_back(y?(float)x/y:0);}return v;};
  auto D=leggi(0xf00b),C=leggi(0xf00f),V=leggi(0xf010);float o[44];for(float&x:o)x=1;bool ok=false;
  auto tab=[&](const std::vector<float>&v,int k,int q,float r,float c0)->float{/* k nodi da v[1], poi i valori del gruppo q */const float*x=&v[1],*y=&v[1+k*(q+1)];if(x[0]>0&&r<x[0])return c0+(y[0]-c0)*r/x[0];for(int i=0;i<k-1;i++)if(r<=x[i+1]+1e-4f)return y[i]+(y[i+1]-y[i])*(r-x[i])/std::max(1e-6f,x[i+1]-x[i]);return y[k-1];};
  if(D.size()>=5&&D.size()%2==1){int k=(D.size()-1)/2;for(int j=0;j<11;j++)o[j]=1+tab(D,k,0,j*.1f,0)/100;ok=true;}
  if(C.size()>=7&&C.size()%3<=2){int k=(C.size()-1)/3;for(int j=0;j<11;j++){o[11+j]=1+tab(C,k,0,j*.1f,0);o[22+j]=1+tab(C,k,1,j*.1f,0);}}
  if(V.size()>=5&&V.size()%2==1){int k=(V.size()-1)/2;for(int j=0;j<11;j++)o[33+j]=cl(tab(V,k,0,j*.1f,100)/100,.25f,1);ok=true;}
  if(!ok)return "";std::string s="|F:";char w[24];for(int i=0;i<44;i++){snprintf(w,24,i?",%.6g":"%.6g",o[i]);s+=w;}return s;}
