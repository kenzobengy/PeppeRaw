// ---------- profili colore: curva di base e correzioni per tonalita' ----------
struct Prof{float t[17];float c[24][3];}; // t: curva sulla luminosita' codificata; c ogni 15 gradi: gradi in piu', croma, luminosita'
static const Prof PROFILI[6]={
#include "profili_dati.inc"
};
static inline float tonoProfilo(int n,float x,float y){if(n<=0||n>5)return y;if(n==4)return std::pow(cl(x*.80f,0.f,1.f),1/2.2f);const float*t=PROFILI[n].t;float q=cl(y,0.f,1.f)*16;int i=std::min(15,(int)q);float a=q-i;auto p=[&](int k){return t[std::max(0,std::min(16,k))];};float m0=(p(i+1)-p(i-1))*(i?.5f:1),m1=(p(i+2)-p(i))*(i<15?.5f:1),a2=a*a,a3=a2*a;return cl((2*a3-3*a2+1)*p(i)+(a3-2*a2+a)*m0+(-2*a3+3*a2)*p(i+1)+(a3-a2)*m1,0.f,1.f);}
static inline void coloreProfilo(int n,float&L,float&C,float&h){if(n<=0||n>5||n==4)return;float q=h/15;int i=(int)q%24;float a=q-std::floor(q);const float*u=PROFILI[n].c[i],*v=PROFILI[n].c[(i+1)%24];float k=std::min(1.f,C/.03f);h+=(u[0]+(v[0]-u[0])*a)*k;L*=1+(u[2]+(v[2]-u[2])*a-1)*std::min(1.f,C/.10f);C*=u[1]+(v[1]-u[1])*a;if(h<0)h+=360;else if(h>=360)h-=360;}
