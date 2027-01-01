// ---------- togli una persona o un oggetto: lo sfondo si ricostruisce ----------
/** masc: w*h, 255 = da togliere. Il risultato e' una toppa sui dati del sensore, prima di ogni regolazione. */
static bool togliL(Foto&f,const Blob&rete,int w,int h,const uint8_t*masc,float largo,bool specchio,bool&nascosto,float opac,std::string&err){
  Livello&m=f.mip[0];const int N=512;double M=std::max(m.w,m.h);int x0=w,y0=h,x1=-1,y1=-1;for(int y=0;y<h;y++)for(int x=0;x<w;x++)if(masc[(size_t)y*w+x]>127){x0=std::min(x0,x);x1=std::max(x1,x);y0=std::min(y0,y);y1=std::max(y1,y);}if(x1<0){err="Non c'e' niente di selezionato";return false;}
  float kx=m.w/(float)w,ky=m.h/(float)h;float bx0=x0*kx,bx1=(x1+1)*kx,by0=y0*ky,by1=(y1+1)*ky,sb=std::max(4.f,(float)M*.0035f);
  float L=std::max({bx1-bx0,by1-by0,160.f})+2*sb;L=std::max(L*largo,std::min(512.f,(float)std::min(m.w,m.h)));
  float cx=(bx0+bx1)/2,cy=(by0+by1)/2,ox=cx-L/2,oy=cy-L/2;if(L<=m.w)ox=cl(ox,0,m.w-L);else ox=(m.w-L)/2;if(L<=m.h)oy=cl(oy,0,m.h-L);else oy=(m.h-L)/2;
  float st=L/N;int sub=std::max(1,std::min(8,(int)std::ceil(st)));
  auto spec=[](int v,int n){if(n<2)return 0;int p=2*n-2;v=((v%p)+p)%p;return v<n?v:p-v;};
  std::vector<float>c((size_t)N*N*3);
  #pragma omp parallel for schedule(static)
  for(int y=0;y<N;y++)for(int x=0;x<N;x++){float s[3]={0,0,0};for(int j=0;j<sub;j++)for(int i=0;i<sub;i++){int X=spec((int)std::floor(ox+(x+(i+.5f)/sub)*st),m.w),Y=spec((int)std::floor(oy+(y+(j+.5f)/sub)*st),m.h);const uint16_t*p=&m.d[((size_t)Y*m.w+X)*3];for(int q=0;q<3;q++)s[q]+=dec(p[q]);}for(int q=0;q<3;q++)c[((size_t)y*N+x)*3+q]=s[q]/(sub*sub);}
  // maschera nel quadrato, allargata: deve coprire anche il bordo sfumato e un filo d'ombra
  std::vector<float>k((size_t)N*N,0.f),kl,pe((size_t)N*N,0.f);auto P=std::atomic_load(&f.pers);
  for(int y=0;y<N;y++)for(int x=0;x<N;x++){float X=spec((int)std::floor(ox+(x+.5f)*st),m.w),Y=spec((int)std::floor(oy+(y+.5f)*st),m.h);k[(size_t)y*N+x]=masc[(size_t)std::min(h-1,(int)(Y/ky))*w+std::min(w-1,(int)(X/kx))]>127;if(P)pe[(size_t)y*N+x]=P->d[(size_t)std::min(P->h-1,(int)(Y*P->h/m.h))*P->w+std::min(P->w-1,(int)(X*P->w/m.w))]/255.f;}
  int al=std::max(2,(int)std::lround(sb/st));VF k0=k;maxF(k,kl,N,N,al);k=kl;
  // chi sta davanti: persona fuori dalla selezione, senza le briciole rimaste attorno a chi si toglie. Non si tocca, e si nasconde alla rete se no ne trascina il colore
  VF av((size_t)N*N,0.f),t1;if(P){for(size_t i=0;i<av.size();i++)av[i]=pe[i]>.5f&&k0[i]<.5f;{int r2=std::max(6,2*al+2);maxF(av,t1,N,N,r2,true);maxF(t1,av,N,N,r2);}for(size_t i=0;i<av.size();i++)if(k0[i]>.5f||pe[i]<.35f)av[i]=0;}
  VF an;maxF(k,an,N,N,std::max(4,al));double r0=0,r1=0;for(size_t i=0;i<k.size();i++)if(an[i]>.5f&&k0[i]<.5f){r0++;r1+=av[i]>.5f;}
  bool nascondi=P&&r0>0&&r1/r0<.85&&r1/r0>.01;if(nascondi&&!nascosto){nascosto=true;return false;}std::vector<uint8_t>via((size_t)N*N);VF pl;if(nascondi){maxF(av,pl,N,N,3);for(size_t i=0;i<k.size();i++)if(av[i]>.5f)k[i]=0;}
  // dove davanti non c'e' nessuno si allarga ancora un po': il bordo sfumato di chi si toglie non deve lasciare un filo
  {int a2=std::max(al+1,(int)std::lround(std::max(6.f,(float)M*.0068f)/st));VF q,v;maxF(k0,q,N,N,a2);VF pd((size_t)N*N,0.f);if(P)for(size_t i=0;i<pd.size();i++)pd[i]=std::max(av[i],pe[i]>.5f&&k0[i]<.5f&&k[i]<.5f?1.f:0.f);maxF(pd,v,N,N,a2+2);for(size_t i=0;i<k.size();i++)if(v[i]<.5f)k[i]=std::max(k[i],q[i]);}
  double nv=0;for(size_t i=0;i<via.size();i++){bool v=k[i]>.5f||(nascondi&&pl[i]>.5f);via[i]=v;nv+=v;}if(nv>.88*N*N)for(size_t i=0;i<via.size();i++)via[i]=k[i]>.5f;
  std::vector<float>lu;for(size_t i=0;i<via.size();i+=5)if(!via[i])lu.push_back(std::max({c[i*3],c[i*3+1],c[i*3+2]}));if(lu.size()<200){err="La selezione prende quasi tutta la foto";return false;}std::nth_element(lu.begin(),lu.begin()+lu.size()*97/100,lu.end());float gain=.9f/std::max(1e-4f,lu[lu.size()*97/100]);
  // grana forte (notte, controluce schiarito): la rete la scambia per cose e disegna strappi neri o macchie. Le si mostra la zona ripulita, e la grana torna dopo, presa da li' attorno
  bool grana=false;float basso[3]={0,0,0},alto[3]={1e9f,1e9f,1e9f};{auto vede=[&](size_t i,int q){return std::pow(cl(c[i*3+q]*gain,0,1),1/2.2f);};std::vector<float>s;for(int y=2;y<N-2;y+=3)for(int x=2;x<N-2;x+=3){size_t i=(size_t)y*N+x;if(via[i]||via[i-1]||via[i+1]||via[i-N]||via[i+N])continue;float v=vede(i,1);if(v>.97f)continue;s.push_back(std::fabs(v-(vede(i-1,1)+vede(i+1,1)+vede(i-N,1)+vede(i+N,1))/4));}
    if(s.size()>500){std::nth_element(s.begin(),s.begin()+s.size()/2,s.end());float sg=s[s.size()/2]*1.326f;if(sg>.016f||gain>25)grana=true;}}
  auto liscia=[&]{{{float r=largo<2?3.6f:2.2f;VF a((size_t)N*N);for(int q=0;q<3;q++){for(size_t i=0;i<a.size();i++)a[i]=std::sqrt(std::max(0.f,c[i*3+q]));sfoca(&a[0],&a[0],N,N,r);for(size_t i=0;i<a.size();i++)c[i*3+q]=a[i]*a[i];}
      // e non si esce dalle luci e dalle ombre che ci sono li' attorno
      VF z;maxF(k,z,N,N,std::max(24,N/12));std::vector<float>v;for(int q=0;q<3;q++){v.clear();for(size_t i=0;i<via.size();i++)if(z[i]>.5f&&!via[i])v.push_back(c[i*3+q]);if(v.size()<200)continue;std::nth_element(v.begin(),v.begin()+v.size()*2/100,v.end());basso[q]=v[v.size()*2/100];std::nth_element(v.begin(),v.begin()+v.size()*98/100,v.end());alto[q]=v[v.size()*98/100];}}}};
  std::vector<uint8_t>in((size_t)N*N*3),out;auto otto=[&]{for(size_t i=0;i<in.size();i++)in[i]=(uint8_t)(255*std::pow(cl(c[i]*gain,0,1),1/2.2f)+.5f);};if(grana)liscia();otto();
  auto gira=[&](std::vector<uint8_t>&v,int c){for(int y=0;y<N;y++)for(int x=0;x<N/2;x++)for(int q=0;q<c;q++)std::swap(v[((size_t)y*N+x)*c+q],v[((size_t)y*N+N-1-x)*c+q]);};if(specchio){gira(in,3);gira(via,1);}
  if(!grana){if(!ricostruisci(rete,N,&in[0],&via[0],out,err))return false;
    // controllo: se dentro ci sono strappi molto piu' scuri (o accesi) di tutto quello che c'e' attorno, se li e' inventati
    VF vv((size_t)N*N),z;for(size_t i=0;i<vv.size();i++)vv[i]=via[i];maxF(vv,z,N,N,N/5);double n=0,ma=0;int lo[3],hi[3];for(int q=0;q<3;q++){int is[256]={0};double tot=0;for(size_t i=0;i<via.size();i++)if(!via[i]&&z[i]>.5f){is[in[i*3+q]]++;tot++;}double a=0;lo[q]=0;while(lo[q]<255&&(a+=is[lo[q]])<tot*.01)lo[q]++;a=0;hi[q]=255;while(hi[q]>0&&(a+=is[hi[q]])<tot*.01)hi[q]--;}
    for(size_t i=0;i<via.size();i++)if(via[i]){n++;int giu=0;bool su=false;for(int q=0;q<3;q++){giu+=out[i*3+q]<lo[q]-28;su|=out[i*3+q]>hi[q]+45;}ma+=giu>1||su;}
    if(n>0&&ma/n>.003){grana=true;if(specchio)gira(in,3);liscia();otto();if(specchio)gira(in,3);}}
  if(grana){
    // rimpicciolita (e ripetuta a specchio tutt'attorno) la grana sparisce, e quello che manca lo ricostruisce senza inventare
    const int R=largo<2?4:2,H=N/R,p0=(N-H)/2;std::vector<float>b((size_t)H*H*3,0.f);std::vector<uint8_t>bv((size_t)H*H,0),gi((size_t)N*N*3),gv((size_t)N*N),go;
    for(int y=0;y<H;y++)for(int x=0;x<H;x++){float s[3]={0,0,0};int n=0;for(int j=0;j<R;j++)for(int i=0;i<R;i++){size_t z=(size_t)(y*R+j)*N+x*R+i;if(via[z]){bv[(size_t)y*H+x]=1;continue;}n++;for(int q=0;q<3;q++)s[q]+=in[z*3+q];}for(int q=0;q<3;q++)b[((size_t)y*H+x)*3+q]=n?s[q]/n:128;}
    // la rete lascia un filo scuro sul bordo del buco: glielo si fa un po' piu' largo, e fuori resta la foto
    std::vector<uint8_t>bl=bv;for(int y=0;y<H;y++)for(int x=0;x<H;x++)for(int j=-2;j<3;j++)for(int i=-2;i<3;i++){int X=x+i,Y=y+j;if(X>=0&&Y>=0&&X<H&&Y<H&&bv[(size_t)Y*H+X])bl[(size_t)y*H+x]=1;}
    for(int y=0;y<N;y++)for(int x=0;x<N;x++){size_t z=(size_t)spec(y-p0,H)*H+spec(x-p0,H),w=(size_t)y*N+x;gv[w]=bl[z];for(int q=0;q<3;q++)gi[w*3+q]=(uint8_t)(b[z*3+q]+.5f);}
    if(!ricostruisci(rete,N,&gi[0],&gv[0],go,err))return false;out.resize(in.size());for(int y=0;y<H;y++)for(int x=0;x<H;x++)if(!bv[(size_t)y*H+x]){size_t w=((size_t)(y+p0)*N+x+p0)*3;for(int q=0;q<3;q++)go[w+q]=gi[w+q];}
    for(int y=0;y<N;y++)for(int x=0;x<N;x++){float u=p0+(x+.5f)/R-.5f,z=p0+(y+.5f)/R-.5f;int i=(int)u,j=(int)z;u-=i;z-=j;const uint8_t*a=&go[((size_t)j*N+i)*3];for(int q=0;q<3;q++)out[((size_t)y*N+x)*3+q]=(uint8_t)((a[q]*(1-u)+a[3+q]*u)*(1-z)+(a[N*3+q]*(1-u)+a[N*3+3+q]*u)*z+.5f);}}
  if(specchio){gira(in,3);gira(via,1);gira(out,3);}
  // il dettaglio piu' fine di quanto la rete veda si prende da dove l'immagine le somiglia di piu'
  std::vector<int>da((size_t)(N/8)*(N/8),-1);std::vector<float>qu(da.size(),0.f);std::vector<int>noti;for(int y=8;y<N-16;y+=3)for(int x=8;x<N-16;x+=3){bool b=true;for(int j=-4;j<12&&b;j+=5)for(int i=-4;i<12&&b;i+=5)b=!via[(size_t)(y+j)*N+x+i];float X=ox+(x-4)*st,Y=oy+(y-4)*st;if(b&&X>=0&&Y>=0&&X+16*st<m.w&&Y+16*st<m.h)noti.push_back(y*N+x);}
  bool fine=(st>1.05f||grana)&&noti.size()>60;if(fine){
    #pragma omp parallel for schedule(dynamic,4)
    for(int by=1;by<N/8-1;by++){unsigned se=by*7919+13;int prima=-1;for(int bx=1;bx<N/8-1;bx++){bool t=false;for(int j=0;j<8;j+=7)for(int i=0;i<8;i+=7)t|=k[(size_t)(by*8+j)*N+bx*8+i]>.5f;if(!t)continue;const uint8_t*A=&out[((size_t)by*8*N+bx*8)*3];float me=1e30f;int mi=-1;auto prova=[&](int p){const uint8_t*B=&in[(size_t)p*3];float e=0;/* anche attorno: il pezzo si sfuma sui vicini fino a quattro punti piu' in la' */ for(int j=-3;j<12&&e<me;j+=2)for(int i=-3;i<12;i+=2)for(int q=0;q<3;q++){float d=(float)A[(j*N+i)*3+q]-B[(j*N+i)*3+q];e+=d*d;}if(e<me){me=e;mi=p;}};
        for(int g=0;g<260;g++){se=se*1103515245u+12345u;prova(noti[(se>>8)%noti.size()]);}if(prima>=0){int p=prima+8;if(p%N<N-16&&!via[p]&&!via[p+7*N+7]&&!via[p+7])prova(p);}/* se niente le somiglia davvero, meglio liscio che un pezzo d'altro */ da[(size_t)by*(N/8)+bx]=mi;qu[(size_t)by*(N/8)+bx]=grana?1.f:cl(2.2f-std::sqrt(me/192)/40,0,1);prima=mi;}}}
  // toppa a piena definizione
  int tx0=std::max(0,(int)(bx0-3*sb)),ty0=std::max(0,(int)(by0-3*sb)),tx1=std::min(m.w,(int)(bx1+3*sb)+1),ty1=std::min(m.h,(int)(by1+3*sb)+1);Foto::Toppa T;T.x=tx0;T.y=ty0;T.w=tx1-tx0;T.h=ty1-ty0;if(T.w<1||T.h<1)return false;T.d.resize((size_t)T.w*T.h*3);for(int j=0;j<T.h;j++)memcpy(&T.d[(size_t)j*T.w*3],&m.d[((size_t)(T.y+j)*m.w+T.x)*3],T.w*6);
  VF am=k;sfoca(&am[0],&am[0],N,N,std::max(.7f,al*.45f));std::vector<float>o3((size_t)N*N*3);for(size_t i=0;i<o3.size();i++)o3[i]=cl(std::pow(out[i]/255.f,2.2f)/gain,basso[i%3],alto[i%3]);
  // le letture del dettaglio vengono da zone note, che non cambiano: si puo' scrivere sul posto
  auto campo=[&](const std::vector<float>&v,float u,float z,int q){u=cl(u,0,N-1.001f);z=cl(z,0,N-1.001f);int i=(int)u,j=(int)z;u-=i;z-=j;const float*p=&v[((size_t)j*N+i)*3+q];return (p[0]*(1-u)+p[3]*u)*(1-z)+(p[N*3]*(1-u)+p[N*3+3]*u)*z;};
  if(grana){VF a((size_t)N*N);for(int q=0;q<3;q++){for(size_t i=0;i<a.size();i++)a[i]=c[i*3+q];sfoca(&a[0],&a[0],N,N,4.5f);for(size_t i=0;i<a.size();i++)c[i*3+q]=a[i];}}
  #pragma omp parallel for schedule(static)
  for(int y=0;y<T.h;y++)for(int x=0;x<T.w;x++){float u=(tx0+x+.5f-ox)/st-.5f,z=(ty0+y+.5f-oy)/st-.5f;float g=bil(am,N,N,u,z);g=sst(.12f,.50f,g)*opac;if(g<=.002f)continue;float r[3];for(int q=0;q<3;q++)r[q]=campo(o3,u,z,q);
    if(fine){float hf[3]={0,0,0},pp=0;float U=(u+.5f)/8-.5f,Z=(z+.5f)/8-.5f;int I=(int)std::floor(U),J=(int)std::floor(Z);for(int j=0;j<2;j++)for(int i=0;i<2;i++){int X=I+i,Y=J+j;if(X<0||Y<0||X>=N/8||Y>=N/8)continue;int p=da[(size_t)Y*(N/8)+X];if(p<0)continue;float pw=(i?U-I:1-(U-I))*(j?Z-J:1-(Z-J));pw=pw*pw;if(grana)pw=pw*pw*pw;float su=p%N+(u-X*8),sz=p/N+(z-Y*8);float fx=ox+(su+.5f)*st,fy=oy+(sz+.5f)*st;if(fx<0||fy<0||fx>=m.w||fy>=m.h)continue;int iu=(int)cl(su+.5f,0,N-1),iz=(int)cl(sz+.5f,0,N-1);if(via[(size_t)iz*N+iu])continue;const uint16_t*s=&m.d[((size_t)fy*m.w+(int)fx)*3];float qz=pw*qu[(size_t)Y*(N/8)+X];for(int q=0;q<3;q++){float b=campo(c,su,sz,q);hf[q]+=qz*(dec(s[q])-b)/std::max(1e-4f,b);}pp+=pw;}
      if(pp>(grana?1e-4f:.05f))for(int q=0;q<3;q++)r[q]*=grana?cl(1+hf[q]/pp,.05f,4.f):cl(1+hf[q]/pp,.35f,2.2f);}
    uint16_t*d=&m.d[((size_t)(ty0+y)*m.w+tx0+x)*3];for(int q=0;q<3;q++)d[q]=cod(dec(d[q])*(1-g)+r[q]*g);}
  rifaiMip(f,T.x,T.y,T.w,T.h);f.toppe.push_back(std::move(T));f.giroToppe++;f.chiaveTela.clear();return true;}
/** variante 0..2: tre soluzioni diverse. Con qualcuno davanti serve guardare piu' largo. Le ultime restano pronte: cambiare soluzione o aggiungere un cerotto non rifa' il conto. */
bool togli(Foto&f,const Blob&rete,int w,int h,const uint8_t*masc0,int variante,float opac,std::string&err){int v=std::max(0,std::min(2,variante));Livello&m=f.mip[0];std::vector<uint8_t>masc(masc0,masc0+(size_t)w*h);
  // i buchi chiusi dentro la selezione ne fanno parte
  {VF a((size_t)w*h),b,c;for(size_t i=0;i<a.size();i++)a[i]=masc[i]>110;int r=std::max(1,std::max(w,h)/260);maxF(a,b,w,h,r);maxF(b,c,w,h,r,true);std::vector<uint8_t>fu((size_t)w*h,0);std::vector<int>st;auto q=[&](int i){if(!fu[i]&&c[i]<.5f){fu[i]=1;st.push_back(i);}};for(int x=0;x<w;x++){q(x);q((h-1)*w+x);}for(int y=0;y<h;y++){q(y*w);q(y*w+w-1);}while(!st.empty()){int z=st.back();st.pop_back();int x=z%w,y=z/w;if(x)q(z-1);if(x<w-1)q(z+1);if(y)q(z-w);if(y<h-1)q(z+w);}for(size_t i=0;i<masc.size();i++)masc[i]=fu[i]?0:255;}
  int x0=w,y0=h,x1=-1,y1=-1;unsigned long long k=1469598103934665603ull;auto mi=[&](unsigned long long z){k=(k^z)*1099511628211ull;};for(int y=0;y<h;y++)for(int x=0;x<w;x++)if(masc[(size_t)y*w+x]){x0=std::min(x0,x);x1=std::max(x1,x);y0=std::min(y0,y);y1=std::max(y1,y);mi((unsigned long long)y*w+x);}if(x1<0){err="Non c'e' niente di selezionato";return false;}
  mi(v);mi((int)(opac*1000));{int L=std::max(x1-x0,y1-y0);int a=std::max(0,(x0-L))*(double)m.w/w,b=std::min(w,x1+L)*(double)m.w/w,c=std::max(0,(y0-L))*(double)m.h/h,d=std::min(h,y1+L)*(double)m.h/h;int p=std::max(3,(b-a)/300);for(int y=c;y<d;y+=p)for(int x=a;x<b;x+=p)mi(m.d[((size_t)y*m.w+x)*3+1]);}
  auto viaPersona=[&]{auto P=std::atomic_load(&f.pers);if(!P||opac<.5f)return;auto Q=std::make_shared<Persona>(*P);bool c=false;for(int y=0;y<Q->h;y++)for(int x=0;x<Q->w;x++){uint8_t&z=Q->d[(size_t)y*Q->w+x];if(z&&masc[(size_t)std::min(h-1,y*h/Q->h)*w+std::min(w-1,x*w/Q->w)]){z=0;c=true;}}if(!c)return;if(!f.persTutta)f.persTutta=P;impostaPersona(f,Q);};
  for(auto&z:f.fatte)if(z.chiave==k){auto&N=z.t;Foto::Toppa T=N;for(int j=0;j<T.h;j++){uint16_t*r=&m.d[((size_t)(T.y+j)*m.w+T.x)*3];memcpy(&T.d[(size_t)j*T.w*3],r,T.w*6);memcpy(r,&N.d[(size_t)j*T.w*3],T.w*6);}rifaiMip(f,T.x,T.y,T.w,T.h);f.toppe.push_back(std::move(T));f.giroToppe++;f.chiaveTela.clear();viaPersona();return true;}
  bool n=false;static const float LA3[2][3]={{2.4f,2.4f,1.6f},{2.4f,2.4f,3.2f}};bool r=togliL(f,rete,w,h,&masc[0],LA3[0][v],v==1,n,opac,err);if(!r&&n&&err.empty())r=togliL(f,rete,w,h,&masc[0],LA3[1][v],v==1,n,opac,err);if(!r)return false;
  Foto::Toppa N=f.toppe.back();for(int j=0;j<N.h;j++)memcpy(&N.d[(size_t)j*N.w*3],&m.d[((size_t)(N.y+j)*m.w+N.x)*3],N.w*6);size_t tot=N.d.size();for(auto&z:f.fatte)tot+=z.t.d.size();while(!f.fatte.empty()&&(f.fatte.size()>=6||tot>45000000)){tot-=f.fatte.front().t.d.size();f.fatte.erase(f.fatte.begin());}if(tot<=45000000)f.fatte.push_back({k,std::move(N)});viaPersona();return true;}
