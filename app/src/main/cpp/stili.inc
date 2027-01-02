// ---------- stili colore ----------
// Tabelle 17x17x17: entra il P3 lineare (asse in stop), esce il P3 codificato 1/2,2. Le prime 7 vengono dalla D750, le 10 dopo dalla X-T10, le ultime 6 sono nostre.
static const int16_t STILI[23][17*17*17*3]={
#include "stili_dati.inc"
};
/** Da che parte arriva la foto: 0 D750, 1 X-T10, 2 D7100, 3 le altre. Gli stop portano la luce della macchina su quella delle tabelle. */
static int famiglia(const Foto&f){return f.info.find("Nikon|D750|")!=std::string::npos?0:f.info.find("Fujifilm|")!=std::string::npos?1:f.info.find("Nikon|D7100|")!=std::string::npos?2:3;}
static const float STOPN[4]={-1.07f,-1.235f,-1.07f,-1.229f},STOPF[4]={-.65f,-.815f,-.65f,-.809f};
struct Stile{const int16_t*t=nullptr;float g=1;bool bn=false;};
static Stile stileDi(const Foto&f,int n){Stile s;int c=famiglia(f),k=-1;if(n<10)return s;bool nik=c==0||c==2||f.info.find("Nikon|")!=std::string::npos;
  switch(n){case 10:k=nik?0:c==1?7:17;break;case 11:k=nik?1:18;break;case 12:k=nik?2:19;break;case 13:k=nik?3:20;break;case 14:k=nik?4:21;break;case 15:k=nik?5:22;break;
    case 16:case 17:case 18:case 19:case 20:k=n-16;break;case 27:k=5;break; // gli stili Nikon sulle altre macchine
    case 21:k=7;break;case 22:k=8;break;case 23:k=9;break;case 24:k=10;break;case 25:k=11;break;case 26:k=12;break;case 30:k=nik?6:13;break;case 31:k=14;break;case 32:k=15;break;case 33:k=16;break;}
  if(k<0)return s;s.t=STILI[k];s.bn=n>=30;
  // le nostre sono gia' nella luce delle «altre»
  float e=k<7?STOPN[c]:k<17?STOPF[c]:c==1?STOPF[1]-STOPF[3]:nik?STOPN[c]-STOPN[3]:0;s.g=std::pow(2.f,e+f.luce);return s;}
static inline void leggiStile(const int16_t*T,const float*v,float*o){int i[3];float a[3];for(int k=0;k<3;k++){float q=(flog2((v[k]>0?v[k]:0)+4.8828125e-4f)+11.f)*(16/11.6f);q=q<0?0:q>15.9999f?15.9999f:q;i[k]=(int)q;a[k]=q-i[k];}
  const int16_t*p=T+((i[0]*17+i[1])*17+i[2])*3;const int A=17*17*3,B=17*3,C=3;float x=a[0],y=a[1],z=a[2];
  float w0=(1-x)*(1-y),w1=(1-x)*y,w2=x*(1-y),w3=x*y,u=1-z;for(int c=0;c<3;c++){const int16_t*q=p+c;o[c]=(w0*(q[0]*u+q[C]*z)+w1*(q[B]*u+q[B+C]*z)+w2*(q[A]*u+q[A+C]*z)+w3*(q[A+B]*u+q[A+B+C]*z))*(1/16384.f);}}
static const float FABBRICA[9]={1.3222383f,-0.0863842f,-0.2357270f,-0.1216741f,1.5293261f,-0.4076691f,0.0258170f,-0.2906964f,1.2646621f}; // D750: macchina -> P3 con la matrice di LibRaw
