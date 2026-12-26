// ---------- Finitura: tredici passaggi in fila, ognuno lavora su quello che esce dal precedente ----------
// Valori gia' codificati per lo schermo, come in un programma a livelli; raggi in punti di una foto da 24 MP.
static inline float lumi(float r,float g,float b){return .30f*r+.59f*g+.11f*b;}
/** Stesso colore, altra luminosita': dove esce dai limiti si avvicina al grigio. */
static inline void conLum(float&r,float&g,float&b,float l){float d=l-lumi(r,g,b);r+=d;g+=d;b+=d;float mn=std::min({r,g,b}),mx=std::max({r,g,b});if(mn<0&&l>mn){float k=l/(l-mn);r=l+(r-l)*k;g=l+(g-l)*k;b=l+(b-l)*k;}if(mx>1&&mx>l){float k=(1-l)/(mx-l);r=l+(r-l)*k;g=l+(g-l)*k;b=l+(b-l)*k;}}
static inline float livelli01(float v,float a,float b){return cl((v-a/255)/((b-a)/255),0,1);}
static inline float curva17(const float*c,float x){x=cl(x,0,1)*16;int i=std::min(15,(int)x);x-=i;return c[i]*(1-x)+c[i+1]*x;}
/** Curva dolce per tre punti: 0, (px,py), 1. */
static inline float curva3(float x,float px,float py){float d0=py/px,d1=(1-py)/(1-px),m=2*d0*d1/(d0+d1),m0=(3*d0-m)/2,m1=(3*d1-m)/2;if(x<px){float t=x/px,t2=t*t,t3=t2*t;return (t3-2*t2+t)*px*m0+(-2*t3+3*t2)*py+(t3-t2)*px*m;}float h=1-px,t=(x-px)/h,t2=t*t,t3=t2*t;return (2*t3-3*t2+1)*py+(t3-2*t2+t)*h*m+(-2*t3+3*t2)+(t3-t2)*h*m1;}
/** Pelle e vestiti, e dove su di loro cade davvero la luce. Una volta per foto. */
static std::shared_ptr<Foto::Fin> finDati(Foto&f){auto pe=std::atomic_load(&f.pers);if(!pe)return nullptr;auto S=std::atomic_load(&f.scont);static std::mutex M;std::lock_guard<std::mutex>l(M);if(f.fin&&f.fin->di==pe.get()&&f.fin->sc==S.get())return f.fin;auto R=std::make_shared<Foto::Fin>();R->di=pe.get();R->sc=S.get();std::vector<uint8_t>o;int w=0,h=0;Vista v;vista(f,1024,v);w=v.w;h=v.h;size_t n=(size_t)w*h;R->w=w;R->h=h;R->d.assign(n*6,0.f);VF L(n),Z(n),a,b;for(size_t i=0;i<n;i++)L[i]=std::log2(.02f+fpow(std::max(0.f,lumi(v.cod.r[i],v.cod.g[i],v.cod.b[i])),2.2f));
  float fw=.10f*std::max(w,h);for(auto&q:pe->visi)fw=std::max(fw,(float)std::hypot((q.x[234]-q.x[454])*w,(q.y[234]-q.y[454])*h));fw=std::min(fw,.45f*std::max(w,h));
  VF no(n,0.f);for(auto&q:pe->visi){for(int e=0;e<2;e++){riempi(no,w,h,pol(q,OCC[e],w,h,0,0));riempi(no,w,h,pol(q,SOPR[e],w,h,0,0));}riempi(no,w,h,pol(q,LABE,w,h,0,0));}for(float&z:no)z=std::min(1.f,z);{VF z;maxF(no,z,w,h,std::max(1,(int)std::lround(fw*.018f)));sfoca(&z[0],&no[0],w,h,std::max(.7f,fw*.010f));}
  for(int k=0;k<2;k++){int W,H;if(!maschAuto(f,k?M_VESTITI:M_PELLE,-1,W,H,o)||W!=w||H!=h)continue;double t=0;for(size_t i=0;i<n;i++){Z[i]=o[i]/255.f*(k?1:1-no[i]);t+=Z[i];}if(t<30)continue;if(!k){R->pelle=true;int cw,ch;std::vector<uint8_t>c;if(maschAuto(f,M_CAPELLI,-1,cw,ch,c)&&cw==w&&ch==h)for(size_t i=0;i<n;i++)Z[i]*=1-c[i]/255.f;double m=0,q=1e-6;for(size_t i=0;i<n;i++){m+=Z[i]*L[i];q+=Z[i];}float me=m/q;t=0;
      // la pelliccia ha il colore della pelle ma non e' liscia; i riflessi bianchi in mezzo alla pelle sono ancora pelle
      {VF z(n),q;sfoca(&L[0],&z[0],w,h,cl(fw*.015f,.8f,2.5f));for(size_t i=0;i<n;i++)z[i]=(L[i]-z[i])*(L[i]-z[i]);sfocaPesi(z,Z,q,w,h,std::max(3.f,fw*.05f));for(size_t i=0;i<n;i++)Z[i]*=(1-sst(.15f,.27f,std::sqrt(std::max(0.f,q[i]))))*sst(me-2.7f,me-1.7f,L[i]);VF c1,c2;int R=std::max(2,(int)(fw*.16f));maxF(Z,c1,w,h,R);maxF(c1,c2,w,h,R,true);sfoca(&c2[0],&c2[0],w,h,2);for(size_t i=0;i<n;i++)Z[i]=std::max(Z[i],c2[i]*sst(me+.2f,me+.8f,L[i]));}
      for(size_t i=0;i<n;i++)t+=Z[i];if(t<30)continue;}
    sfocaPesi(L,Z,a,w,h,std::max(1.f,fw*.035f));sfocaPesi(L,Z,b,w,h,fw*.42f);double q=0;for(size_t i=0;i<n;i++){a[i]-=b[i];q+=Z[i]*a[i]*a[i];}float sc=std::max(.30f,1.15f*(float)std::sqrt(q/t));VF m(Z);sfoca(&m[0],&m[0],w,h,std::max(.8f,fw*.010f));
    for(size_t i=0;i<n;i++){float*z=&R->d[i*6+k*3],e=a[i]/sc;z[0]=Z[i];z[1]=std::min(Z[i],m[i])*.80f*sst(.08f,1.4f,e);z[2]=std::min(Z[i],m[i])*.62f*sst(.10f,1.7f,-e);}
    for(int c=1;c<3;c++){VF z(n);for(size_t i=0;i<n;i++)z[i]=R->d[i*6+k*3+c];sfoca(&z[0],&z[0],w,h,std::max(.7f,fw*.012f));for(size_t i=0;i<n;i++)R->d[i*6+k*3+c]=z[i]*std::min(1.f,Z[i]*1.5f);}}
  f.fin=R;return R;}
static inline void leggiN(const float*d,int w,int h,int c,float u,float v,float*o){float x=cl(u*w-.5f,0,w-1.001f),y=cl(v*h-.5f,0,h-1.001f);int i=(int)x,j=(int)y;x-=i;y-=j;const float*a=d+((size_t)j*w+i)*c,*b=a+(size_t)w*c;for(int k=0;k<c;k++)o[k]=(a[k]*(1-x)+a[k+c]*x)*(1-y)+(b[k]*(1-x)+b[k+c]*x)*y;}
static inline float leggiM(const Maschera&m,float u,float v){if(m.w<2||m.h<2||m.d.empty()||u<0||v<0||u>1||v>1)return 0;float x=cl(u*m.w-.5f,0,m.w-1.001f),y=cl(v*m.h-.5f,0,m.h-1.001f);int i=(int)x,j=(int)y;x-=i;y-=j;const uint8_t*a=&m.d[(size_t)j*m.w+i],*b=a+m.w;return ((a[0]*(1-x)+a[1]*x)*(1-y)+(b[0]*(1-x)+b[1]*x)*y)/255;}
static bool finAccesa(const float*P){for(int k=0;k<FPASSI;k++)if(P[FIN+k*2]>0)return true;return false;}
/** Quanto guardano intorno i passaggi accesi, in punti a piena misura. */
static float finBordo(const float*P){static const float B[FPASSI]={104,0,28,0,34,0,150,0,60,0,95,0,0};float s=0;for(int k=0;k<FPASSI;k++)if(P[FIN+k*2]>0)s+=B[k];return s;}
static void finitura(Foto&f,const Geo&g,const float*P,double s,int X,int Y,int W,int H,Pl&a,VF&mostraW){int mo=(int)P[F_MOSTRA];if(!finAccesa(P)&&mo<=0)return;size_t n=(size_t)W*H;float u=(float)(std::max(f.w,f.h)/6016.*s);auto on=[&](int k){return P[FIN+k*2]>0&&P[FIN+k*2+1]>0;};auto Q=[&](int k){return cl(P[FIN+k*2+1]/100,0,1);};
  for(size_t i=0;i<n;i++){a.r[i]=cl(a.r[i],0,1);a.g[i]=cl(a.g[i],0,1);a.b[i]=cl(a.b[i],0,1);}VF L(n),t(n),b(n),A,B;auto lum=[&](VF&o){o.resize(n);
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++)o[i]=lumi(a.r[i],a.g[i],a.b[i]);};
  // maschere legate alla foto: pennelli (0 falso profilo, 1 ritocco, 2 schiarisci, 3 scurisci, 4 togli, 5 mappa aggiungi, 6 mappa togli), pelle, luce vera
  auto D=(on(F_FREQ)||on(F_DB)||on(F_MAPPA)||mo>=10)?finDati(f):nullptr;VF pen[7],zone[6];bool sv=D!=nullptr;for(int k=0;k<7;k++){bool serve=!f.finPen[k].d.empty()&&(k==0?on(F_FALSO):k==1?on(F_RITOCCO):k<5?on(F_DB):on(F_MAPPA));if(serve||mo>=10&&!f.finPen[k].d.empty()){pen[k].assign(n,0.f);sv=true;}}if(D)for(auto&z:zone)z.assign(n,0.f);
  std::shared_ptr<Tela>V;int lato=std::min(3,std::max(0,(int)P[F_DBLATO]));VF gl,go;if(D&&on(F_DB)&&lato>0){V=volume(f);if(V){gl.assign(n,0.f);go=gl;}}
  float dax=0,day=0;if(V){static const float DR[4][2]={{0,0},{-.86f,-.50f},{.86f,-.50f},{0,-1}};double p,q,p1,q1;src(g,g.W/2,g.H/2,p,q);src(g,g.W/2+DR[lato][0]*10,g.H/2+DR[lato][1]*10,p1,q1);double m=std::max(1e-6,std::hypot(p1-p,q1-q));dax=(p1-p)/m;day=(q1-q)/m;} // la direzione si dice guardando la foto finita
  if(sv){
    #pragma omp parallel for schedule(dynamic,16)
    for(int y=0;y<H;y++)for(int x=0;x<W;x++){size_t i=(size_t)y*W+x;double p,q;src(g,(X+x+.5)/s,(Y+y+.5)/s,p,q);float c=p/f.w,e=q/f.h;for(int k=0;k<7;k++)if(!pen[k].empty())pen[k][i]=leggiM(f.finPen[k],c,e);if(D&&c>=0&&e>=0&&c<=1&&e<=1){float z[6];leggiN(&D->d[0],D->w,D->h,6,c,e,z);for(int k=0;k<6;k++)zone[k][i]=z[k];
        if(V){float m[5];leggiN(&V->d[0],V->w,V->h,5,c,e,m);float d=m[0]*dax+m[1]*day;gl[i]=z[0]*sst(.10f,.75f,d);go[i]=z[0]*sst(.10f,.75f,-d);}}}}
  // 1. Double Focus: due maschere di contrasto sulla luminosita' (500% r1, 55% r25), piu' forti nello scuro, solo attorno ai contorni
  if(on(F_FOCUS)){VF m(n);lum(L);
    #pragma omp parallel for schedule(static)
    for(int y=0;y<H;y++)for(int x=0;x<W;x++){int x0=std::max(0,x-1),x1=std::min(W-1,x+1),y0=std::max(0,y-1),y1=std::min(H-1,y+1);auto p=[&](int i,int j){return L[(size_t)j*W+i];};float gx=p(x1,y0)+2*p(x1,y)+p(x1,y1)-p(x0,y0)-2*p(x0,y)-p(x0,y1),gy=p(x0,y1)+2*p(x,y1)+p(x1,y1)-p(x0,y0)-2*p(x,y0)-p(x1,y0);m[(size_t)y*W+x]=livelli01(std::min(1.f,std::sqrt(gx*gx+gy*gy)),40,180);}
    maxF(m,t,W,H,(int)std::lround(3*u));sfoca(&t[0],&m[0],W,H,std::max(.4f,8.5f*u));for(size_t i=0;i<n;i++)m[i]=fpow(livelli01(m[i],62,255),1/.88f)*Q(F_FOCUS);
    VF K(n);
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float yl=YP[0]*fpow(a.r[i],2.2f)+YP[1]*fpow(a.g[i],2.2f)+YP[2]*fpow(a.b[i],2.2f);L[i]=yl>.008856f?1.16f*std::cbrt(yl)-.16f:9.033f*yl;K[i]=L[i];}
    auto usm=[&](float q,float r){sfoca(&K[0],&b[0],W,H,std::max(.12f,r));
      #pragma omp parallel for schedule(static)
      for(size_t i=0;i<n;i++){float d=K[i]-b[i];K[i]=cl(K[i]+d*q*sst(1/255.f,3/255.f,std::fabs(d))*(1-cl(L[i],0,1)),0,1);}};if(u>.2f)usm(5.f*sst(.2f,.75f,u),u);usm(.55f,25*u);
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){if(m[i]<=0)continue;float v=L[i]+(K[i]-L[i])*m[i];auto lin=[](float l){return l>.08f?(l+.16f)*(l+.16f)*(l+.16f)/1.560896f:l/9.033f;};float k=fpow(cl((lin(v)+1e-4f)/(lin(L[i])+1e-4f),.05f,8.f),1/2.2f);a.r[i]=cl(a.r[i]*k,0,1);a.g[i]=cl(a.g[i]*k,0,1);a.b[i]=cl(a.b[i]*k,0,1);}}
  // 2. Falso profilo ombre: gli stessi numeri letti con gamma 1,30 invece di 2,2; solo luminosita', col pennello
  if(on(F_FALSO)&&!pen[0].empty()){
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float w=pen[0][i]*Q(F_FALSO);if(w<=0)continue;const float e=1.30078f/2.19922f;float l=lumi(a.r[i],a.g[i],a.b[i]),z=lumi(fpow(a.r[i],e),fpow(a.g[i],e),fpow(a.b[i],e));conLum(a.r[i],a.g[i],a.b[i],l+(z-l)*w);}}
  // 3. Moltiplica: recupera le luci, con la foto stessa come maschera
  if(on(F_MOLT)){lum(L);for(size_t i=0;i<n;i++)t[i]=livelli01(L[i],15,190);sfoca(&t[0],&b[0],W,H,std::max(.4f,8.5f*u));
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float w=b[i]*Q(F_MOLT);a.r[i]*=1-w+w*a.r[i];a.g[i]*=1-w+w*a.g[i];a.b[i]*=1-w+w*a.b[i];}}
  // 4. Canali pelle: il rosso, che e' il piu' pulito, dentro verde e blu; solo luminosita'
  if(on(F_CANALI)){
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float r=a.r[i],l=lumi(r,a.g[i],a.b[i]),z=lumi(r,.3f*a.g[i]+.7f*r,.3f*a.b[i]+.7f*r);conLum(a.r[i],a.g[i],a.b[i],l+(z-l)*Q(F_CANALI));}}
  auto agg=[&](size_t i,float d){a.r[i]=cl(a.r[i]+d,0,1);a.g[i]=cl(a.g[i]+d,0,1);a.b[i]=cl(a.b[i]+d,0,1);};
  // 5. Rumore ombre: riduzione del rumore solo dove e' scuro (pieno sotto 154, niente sopra 201)
  if(on(F_RUMORE)){lum(L);int r=std::max(1,(int)std::lround(5*u));guidato(L,W,H,r,.0011f,A,B);
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float w=(1-cl((L[i]-154/255.f)/(47/255.f),0,1))*Q(F_RUMORE);if(w>0)agg(i,(A[i]*L[i]+B[i]-L[i])*w);}}
  // 6. Maschere di luce: nove curve, ognuna pesata sulla luminosita' (o il suo contrario) moltiplicata per se stessa 1, 2, 4, 8, 16 volte
  if(on(F_LUCE)||mo>=1&&mo<=9){lum(L);float q=on(F_LUCE)?Q(F_LUCE):0;static const int E[9]={4,3,2,1,0,0,1,2,3};bool za[9];for(int k=0;k<9;k++){const float*c=P+F_CUR+k*17;za[k]=P[F_ZONE+k]!=0;for(int j=0;j<17;j++)za[k]|=std::fabs(c[j]-j/16.f)>.001f;}if(mo>=1&&mo<=9)mostraW.assign(n,0.f);
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++)for(int k=0;k<9;k++){if(!za[k]&&mo!=k+1)continue;float m=k<5?1-L[i]:L[i];for(int j=0;j<E[k];j++)m*=m;if(mo==k+1)mostraW[i]=m;if(!za[k]||q<=0)continue;const float*c=P+F_CUR+k*17;float sp=P[F_ZONE+k]/100*.15f*4;for(VF*z:{&a.r,&a.g,&a.b}){float v=(*z)[i],e=curva17(c,v);e+=sp*e*(1-e);(*z)[i]=cl(v+(e-v)*m*q,0,1);}}}
  // 7. Separazione frequenze: via le macchie di mezza grandezza dalla pelle, restano trama e volume
  if(on(F_FREQ)&&D){lum(L);VF hi(n),lo(n);guidato(L,W,H,std::max(1,(int)std::lround(7*u)),.0009f,A,B);for(size_t i=0;i<n;i++)hi[i]=A[i]*L[i]+B[i];guidato(hi,W,H,std::max(2,(int)std::lround(36*u)),.0065f,A,B);for(size_t i=0;i<n;i++)lo[i]=A[i]*hi[i]+B[i];
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float w=zone[0][i]*Q(F_FREQ);if(w>0)agg(i,(lo[i]-hi[i])*w);}}
  // 8. D&B: dove la luce cade davvero si rinforza, dove manca si approfondisce; poi il pennello. Curve 107->152 e 154->99, in luminosita'
  if(on(F_DB)&&(D||!pen[2].empty()||!pen[3].empty())){float ql=P[F_DBL]/100*Q(F_DB),qo=P[F_DBO]/100*Q(F_DB);bool ve=P[F_DBV]>0;
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float w=0,o=0;if(D){w=zone[1][i];o=zone[2][i];if(V){w=std::max(w,gl[i]);o=std::max(o,go[i]);float m=std::min(w,o);w-=m;o-=m;}if(ve){w=std::max(w,zone[4][i]);o=std::max(o,zone[5][i]);}}float to=pen[4].empty()?1:1-pen[4][i];w=w*ql*to;o=o*qo*to;if(!pen[2].empty())w=std::min(1.f,w+pen[2][i]*.45f*Q(F_DB));if(!pen[3].empty())o=std::min(1.f,o+pen[3][i]*.45f*Q(F_DB));if(w<=0&&o<=0)continue;float l=lumi(a.r[i],a.g[i],a.b[i]),z=l+(curva3(l,107/255.f,152/255.f)-l)*w;z+=(curva3(z,154/255.f,99/255.f)-z)*o;conLum(a.r[i],a.g[i],a.b[i],z);}}
  // 9. Ritocco pelle rapido: riduzione rumore molto forte, solo dove passa il pennello
  if(on(F_RITOCCO)&&!pen[1].empty()){lum(L);VF h(n);guidato(L,W,H,std::max(1,(int)std::lround(7*u)),.0030f,A,B);for(size_t i=0;i<n;i++)h[i]=A[i]*L[i]+B[i];guidato(h,W,H,std::max(1,(int)std::lround(14*u)),.0022f,A,B);
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float w=pen[1][i]*Q(F_RITOCCO);if(w>0)agg(i,(A[i]*h[i]+B[i]+(L[i]-h[i])*.13f-L[i])*w);}}
  // 10 e 12 lavorano in Lab
  auto inLab=[&](size_t i,float*o){float r=fpow(a.r[i],2.2f),q=fpow(a.g[i],2.2f),l=fpow(a.b[i],2.2f);auto F=[](float t){return t>.008856f?std::cbrt(t):7.787f*t+16/116.f;};float x=F((P3_XYZ65[0]*r+P3_XYZ65[1]*q+P3_XYZ65[2]*l)/.95047f),y=F(P3_XYZ65[3]*r+P3_XYZ65[4]*q+P3_XYZ65[5]*l),z=F((P3_XYZ65[6]*r+P3_XYZ65[7]*q+P3_XYZ65[8]*l)/1.08883f);o[0]=116*y-16;o[1]=500*(x-y);o[2]=200*(y-z);};
  if(on(F_LAB)){float iv[9];inv3(P3_XYZ65,iv);static const float cx[5]={0,62/255.f,127/255.f,195/255.f,1},cy[5]={0,44/255.f,128/255.f,215/255.f,1};float d[4],m[5];for(int k=0;k<4;k++)d[k]=(cy[k+1]-cy[k])/(cx[k+1]-cx[k]);m[0]=d[0];m[4]=d[3];for(int k=1;k<4;k++)m[k]=2*d[k-1]*d[k]/(d[k-1]+d[k]);
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float o[3];inLab(i,o);float l=cl(o[0]/100,0,1);int k=0;while(k<3&&l>cx[k+1])k++;float h=cx[k+1]-cx[k],t=(l-cx[k])/h,t2=t*t,t3=t2*t,z=(2*t3-3*t2+1)*cy[k]+(t3-2*t2+t)*h*m[k]+(-2*t3+3*t2)*cy[k+1]+(t3-t2)*h*m[k+1];const float ks=1.41f;float fy=(z*100+16)/116,fx=fy+o[1]*ks/500,fz=fy-o[2]*ks/200;auto G=[](float v){return v>6/29.f?v*v*v:(v-16/116.f)/7.787f;};float x=G(fx)*.95047f,y=G(fy),zz=G(fz)*1.08883f,q=Q(F_LAB);for(int c=0;c<3;c++){VF&v=c?c==1?a.g:a.b:a.r;float e=fpow(std::max(0.f,iv[c*3]*x+iv[c*3+1]*y+iv[c*3+2]*zz),1/2.2f);v[i]=cl(v[i]+(e-v[i])*q,0,1);}}}
  // 11. Ombre e luci: guarda la luce attorno (raggio 30) e tocca solo chi e' scuro o chiaro; a 20 sono i valori dell'azione (3 e 10)
  if(on(F_OMBLUCI)){lum(L);guidato(L,W,H,std::max(1,(int)std::lround(30*u)),.02f,A,B);float q=Q(F_OMBLUCI)*5;
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float m=cl(A[i]*L[i]+B[i],0,1),o=1-sst(0,.5f,m),l=sst(.5f,1,m),e=std::exp2(.03f*q*o*2.2f-.10f*q*l*.55f);a.r[i]=cl(a.r[i]*e,0,1);a.g[i]=cl(a.g[i]*e,0,1);a.b[i]=cl(a.b[i]*e,0,1);}}
  // 12. Contrasto coi canali a e b, in Luce soffusa
  if(on(F_AB)){
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float o[3];inLab(i,o);float q=Q(F_AB);for(int k=1;k<3;k++){float s2=cl((o[k]+128)/255.f,0,1);for(VF*z:{&a.r,&a.g,&a.b}){float v=(*z)[i],e=s2<.5f?2*v*s2+v*v*(1-2*s2):2*v*(1-s2)+std::sqrt(v)*(2*s2-1);(*z)[i]=v+(e-v)*q;}}}}
  // 13. Mappa sfumata: tre colori di pelle secondo la luminosita', si prende solo il colore
  VF mp;if(on(F_MAPPA)||mo==10){mp.assign(n,1.f);bool so=P[F_MPELLE]>0;for(size_t i=0;i<n;i++){float w=so?D?zone[0][i]:0:1;if(!pen[5].empty())w=std::max(w,pen[5][i]);if(!pen[6].empty())w*=1-pen[6][i];mp[i]=w;}}
  if(on(F_MAPPA)){const float*c=P+F_COL;
    #pragma omp parallel for schedule(static)
    for(size_t i=0;i<n;i++){float w=mp[i]*Q(F_MAPPA);if(w<=0)continue;float l=lumi(a.r[i],a.g[i],a.b[i]),t=l<.5596f?l/.5596f:(l-.5596f)/(1-.5596f);const float*p=l<.5596f?c:c+3;float r=p[0]*(1-t)+p[3]*t,q=p[1]*(1-t)+p[4]*t,z=p[2]*(1-t)+p[5]*t;conLum(r,q,z,l);a.r[i]+=(r-a.r[i])*w;a.g[i]+=(q-a.g[i])*w;a.b[i]+=(z-a.b[i])*w;}}
  if(mo==10)mostraW=mp;else if(mo==11&&D){bool ve=P[F_DBV]>0;for(size_t i=0;i<n;i++){float w=std::max(zone[1][i],V?gl[i]:0),o=std::max(zone[2][i],V?go[i]:0);if(V){float m=std::min(w,o);w-=m;o-=m;}if(ve){w=std::max(w,zone[4][i]);o=std::max(o,zone[5][i]);}float to=pen[4].empty()?1:1-pen[4][i];w*=to;o*=to;if(!pen[2].empty())w=std::max(w,pen[2][i]);if(!pen[3].empty())o=std::max(o,pen[3][i]);w*=.75f;o*=.75f;float l=lumi(a.r[i],a.g[i],a.b[i])*.8f;a.r[i]=(l*(1-w)+1.f*w)*(1-o)+.10f*o;a.g[i]=(l*(1-w)+.80f*w)*(1-o)+.35f*o;a.b[i]=(l*(1-w)+.25f*w)*(1-o)+.95f*o;}}else if(mo==12&&!pen[1].empty())mostraW=pen[1];else if(mo==13&&!pen[0].empty())mostraW=pen[0];else if(mo==14&&D)mostraW=zone[0];
}
