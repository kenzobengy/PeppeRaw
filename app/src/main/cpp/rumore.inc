// ---------- Riduci rumore AI: i punti grezzi del sensore ripuliti da una rete, prima di ogni sviluppo ----------
// Il risultato e' di nuovo un mosaico, uno solo per foto: si tiene in un file e all'apertura si mescola al RAW con la quantita' scelta. Il RAW non si tocca.
std::atomic<int> rumFatto{0},rumTot{0};std::atomic<bool> rumStop{false};
struct TestaR{char m[4];int32_t ver,w,h,per,righe;int64_t orma;int32_t strisce,res;};static const int RIG=64;static const float RZ=3000,RS=60000;
struct Mosaico{const ushort*d;int st,w,h;bool xt;unsigned bl[4],c0,c1;const unsigned*pat;float mx;LibRaw*R;
  Mosaico(LibRaw&R):R(&R){auto&S=R.imgdata.sizes;auto&C=R.imgdata.color;d=R.imgdata.rawdata.raw_image;w=S.iwidth;h=S.iheight;st=S.raw_pitch/2;if(!st)st=S.raw_width;if(d)d+=(size_t)S.top_margin*st+S.left_margin;xt=R.imgdata.idata.filters==9;for(int i=0;i<4;i++)bl[i]=C.black+C.cblack[i];c0=C.cblack[4];c1=C.cblack[5];pat=C.cblack+6;mx=C.maximum;}
  bool va()const{auto f=R->imgdata.idata.filters;return d&&w>300&&h>300&&R->imgdata.idata.colors==3&&(f==9||f>1000)&&mx>bl[1]+100;}
  int col(int y,int x)const{return R->COLOR(y,x);}
  float nero(int y,int x,int c)const{float b=bl[c];if(c0&&c1)b+=pat[(y%c0)*c1+x%c1];return b;}
  float a(int y,int x)const{int c=col(y,x);float b=nero(y,x,c);return(d[(size_t)y*st+x]-b)/(mx-b);}};
/** Quanta grana c'e' davvero, detta come ISO di una reflex a pieno formato: un sensore piccolo ne fa di piu' a parita' di ISO. */
static float isoVera(const Mosaico&M){int gy=0,gx=0;if(M.col(0,0)==1||M.col(0,0)==3);else gx=1;const int B=8;std::vector<float>q;int py=std::max(B*2,M.h/260/2*2),px=std::max(B*2,M.w/340/2*2);for(int y=gy;y+B*2<M.h;y+=py)for(int x=gx;x+B*2<M.w;x+=px){float g[B][B],s=0;for(int j=0;j<B;j++)for(int i=0;i<B;i++)s+=g[j][i]=M.a(y+j*2,x+i*2);s/=B*B;if(s<.02f||s>.6f)continue;float v[2];for(int k=0;k<2;k++){float m=0,n=0;for(int j=0;j<B-1;j++)for(int i=0;i<B-1;i++){float e=k?g[j][i+1]-g[j+1][i]:g[j][i]-g[j+1][i+1];m+=e;n+=e*e;}float c=(B-1)*(B-1);m/=c;v[k]=(n/c-m*m)/2;}q.push_back(std::min(v[0],v[1])/s);}
  if(q.size()<50)return 0;std::nth_element(q.begin(),q.begin()+q.size()*15/100,q.end());return q[q.size()*15/100]*8e6f;}
static inline int rifl(int i,int n){if(i<0)i=-i;if(i>=n)i=2*(n-1)-i;return i<0?0:i>=n?n-1:i;}
/** Malvar 2004: i colori che mancano, da un riquadro con due punti di margine. o: NxNx3 */
static void malvar(const float*a,const uint8_t*c,int P,int N,float*o){for(int y=0;y<N;y++)for(int x=0;x<N;x++){const float*p=a+(size_t)(y+2)*P+x+2;const uint8_t*k=c+(size_t)(y+2)*P+x+2;float z=*p,o1=p[-1]+p[1],v1=p[-P]+p[P],o2=p[-2]+p[2],v2=p[-2*P]+p[2*P],d=p[-P-1]+p[-P+1]+p[P-1]+p[P+1];float*q=o+((size_t)y*N+x)*3;
    if(*k!=1){q[*k]=z;q[1]=(4*z+2*(o1+v1)-(o2+v2))/8;q[2-*k]=(6*z+2*d-1.5f*(o2+v2))/8;}else{q[1]=z;float ho=(5*z+4*o1-o2-d+.5f*v2)/8,ve=(5*z+4*v1-v2-d+.5f*o2)/8;int co=k[1];q[co]=ho;q[2-co]=ve;}}}
bool riduciRumore(const uint8_t*buf,size_t n,const Blob&rete,const Blob&retex,int fili,int64_t orma,int fd,std::string&err){
  rumFatto=0;rumTot=0;auto pr=std::make_unique<LibRaw>();LibRaw&R=*pr;auto&O=R.imgdata.params;O.use_camera_wb=0;O.use_auto_wb=0;O.output_color=0;O.output_bps=16;O.no_auto_bright=1;O.gamm[0]=O.gamm[1]=1;O.user_flip=0;O.no_auto_scale=1;O.user_qual=3;for(int i=0;i<4;i++)O.user_mul[i]=1;
  int e=R.open_buffer((void*)buf,n);if(e||(e=R.unpack())){err=std::string("Non riesco a leggere il RAW: ")+libraw_strerror(e);return false;}Mosaico M(R);if(!M.va()){err="Questo RAW e' di un tipo su cui la riduzione AI non funziona";return false;}
  const int W=M.w,H=M.h,N=256,Q=32,S=N-Q;float cond=0;float A[9]={1,0,0,0,1,0,0,0,1},I[9]={1,0,0,0,1,0,0,0,1},sc=1;
  if(M.xt){/* la rete per X-Trans vuole la foto gia' a colori, nei colori del sensore */if((e=R.dcraw_process())){err=libraw_strerror(e);return false;}}
  else{auto&C=R.imgdata.color;float x2c[9];bool ok=false;for(int i=0;i<9;i++){x2c[i]=C.cam_xyz[i/3][i%3];ok|=x2c[i]!=0;}if(!ok){int k=C.dng_color[0].illuminant==21?0:C.dng_color[1].illuminant==21?1:0;for(int i=0;i<9;i++){x2c[i]=C.dng_color[k].colormatrix[i/3][i%3];ok|=x2c[i]!=0;}}if(!ok){err="Manca la descrizione dei colori del sensore";return false;}
    static const float X2R[9]={1.7166511880f,-.3556707838f,-.2533662814f,-.6666843518f,1.6164812366f,.0157685458f,.0176398574f,-.0427706133f,.9421031212f};float c2x[9];inv3(x2c,c2x);mul3(X2R,c2x,A);inv3(A,I);
    float iso=R.imgdata.other.iso_speed,v=isoVera(M);if(iso>=50)v=cl(v,iso,iso*6);cond=cl(v,100,65535)/6400;
    std::vector<float>l;for(int y=2;y+4<H;y+=16)for(int x=2;x+4<W;x+=16){float r[3]={0,0,0},o[3];for(int j=0;j<2;j++)for(int i=0;i<2;i++){int c=M.col(y+j,x+i);r[c==3?1:c]+=M.a(y+j,x+i)*(c==1||c==3?.5f:1);}ap(A,r,o);l.push_back(std::max({o[0],o[1],o[2]}));}size_t k=l.size()*9995/10000;std::nth_element(l.begin(),l.begin()+k,l.end());sc=std::max(1.f,l[k]*1.05f);}
  auto r=apriRumore(M.xt?retex:rete,err);if(!r)return false;std::vector<float>out((size_t)W*H,0.f);int nx=(W+Q-1)/S+1,ny=(H+Q-1)/S+1;rumTot=nx*ny;std::atomic<bool>ko{false};std::string er;float fi[256];for(int i=0;i<N;i++)fi[i]=i<Q?(i+1)/(Q+1.f):i>=S?(N-i)/(Q+1.f):1;
  #pragma omp parallel num_threads(fili>0?fili:1)
  {std::vector<float>t((size_t)N*N*3),c((size_t)N*N*3),g;std::vector<uint8_t>k;const int P=N+4;if(!M.xt){g.resize(P*P);k.resize(P*P);}std::vector<float>u((size_t)N*N);
  #pragma omp for schedule(dynamic,1)
  for(int b=0;b<nx*ny;b++){if(ko||rumStop)continue;int X=b%nx*S-Q,Y=b/nx*S-Q;
    if(M.xt){for(int y=0;y<N;y++)for(int x=0;x<N;x++){const ushort*p=R.imgdata.image[(size_t)rifl(Y+y,H)*W+rifl(X+x,W)];for(int q=0;q<3;q++)c[((size_t)y*N+x)*3+q]=p[q]/M.mx;}}
    else{for(int y=0;y<P;y++)for(int x=0;x<P;x++){int yy=rifl(Y+y-2,H),xx=rifl(X+x-2,W),q=M.col(yy,xx);k[y*P+x]=q==3?1:q;g[y*P+x]=cl(M.a(yy,xx),0,1);}malvar(&g[0],&k[0],P,N,&c[0]);}
    for(int i=0;i<N*N;i++){float o[3];ap(A,&c[i*3],o);for(int q=0;q<3;q++)t[(size_t)q*N*N+i]=cl(o[q]/sc,0,1);}
    try{if(!giraRumore(r.get(),&t[0],cond)){ko=true;continue;}}catch(std::exception&x){
      #pragma omp critical(rumErr)
      er=x.what();ko=true;continue;}
    for(int y=0;y<N;y++){int yy=Y+y;if(yy<0||yy>=H)continue;for(int x=0;x<N;x++){int xx=X+x;if(xx<0||xx>=W)continue;size_t i=(size_t)y*N+x;float o[3]={t[i]*sc,t[i+N*N]*sc,t[i+2*N*N]*sc},v[3];ap(I,o,v);int q=M.col(yy,xx);if(q==3)q=1;const float*z=&c[i*3];float ch=std::max({z[0],z[1],z[2]}),m=cl((ch-.955f)/.035f,0,1);/* dove il sensore e' pieno resta il RAW */u[i]=v[q]*(1-m)+z[q]*m;if(M.xt){float nb=M.nero(yy,xx,1);u[i]*=M.mx/(M.mx-nb);}}}
    #pragma omp critical(rumOut)
    for(int y=0;y<N;y++){int yy=Y+y;if(yy<0||yy>=H)continue;for(int x=std::max(0,-X);x<N&&X+x<W;x++)out[(size_t)yy*W+X+x]+=fi[y]*fi[x]*u[(size_t)y*N+x];}
    rumFatto++;}}
  if(rumStop){err="Fermato";return false;}if(ko){err=er.empty()?"La rete non ha risposto":er;return false;}
  r.reset();int per=M.xt?6:2,ns=(H+RIG-1)/RIG;std::vector<std::vector<uint8_t>>z(ns);
  #pragma omp parallel for schedule(dynamic,1)
  for(int s=0;s<ns;s++){int y0=s*RIG,y1=std::min(H,y0+RIG);size_t m=(size_t)(y1-y0)*W,i=0;std::vector<uint8_t>a(m*2);for(int y=y0;y<y1;y++){int p[6]={0,0,0,0,0,0};for(int x=0;x<W;x++,i++){int v=(int)cl(out[(size_t)y*W+x]*RS+RZ+.5f,0,65535),d=(int16_t)(v-p[x%per]);p[x%per]=v;uint32_t q=(uint32_t)((d<<1)^(d>>31))&65535;a[i]=q&255;a[m+i]=(uint8_t)(q>>8);}}uLongf l=compressBound(a.size());z[s].resize(l);compress2(&z[s][0],&l,&a[0],a.size(),1);z[s].resize(l);}
  TestaR T{};memcpy(T.m,"PRUM",4);T.ver=1;T.w=W;T.h=H;T.per=per;T.righe=RIG;T.orma=orma;T.strisce=ns;if(!tutto(fd,&T,sizeof T,true)){err="Spazio insufficiente";return false;}std::vector<uint32_t>l(ns);for(int s=0;s<ns;s++)l[s]=z[s].size();bool ok=tutto(fd,&l[0],ns*4,true);for(auto&s:z)ok=ok&&tutto(fd,&s[0],s.size(),true);if(!ok)err="Spazio insufficiente";return ok;}
/** Mescola nel RAW appena letto i punti ripuliti. Falso se il file non e' di questa foto: si sviluppa il RAW com'e'. */
static bool mettiRumore(LibRaw&R,const uint8_t*b,size_t n,int64_t orma,float k){TestaR T;if(!b||n<sizeof T)return false;memcpy(&T,b,sizeof T);Mosaico M(R);if(memcmp(T.m,"PRUM",4)||T.ver!=1||!M.va()||T.w!=M.w||T.h!=M.h||(T.per!=2&&T.per!=6)||T.righe!=RIG||T.strisce!=(T.h+RIG-1)/RIG||(orma&&T.orma&&T.orma!=orma))return false;size_t p=sizeof T;if(p+(size_t)T.strisce*4>n)return false;std::vector<uint32_t>l(T.strisce);memcpy(&l[0],b+p,(size_t)T.strisce*4);p+=(size_t)T.strisce*4;std::vector<size_t>da(T.strisce);for(int s=0;s<T.strisce;s++){da[s]=p;p+=l[s];if(p>n)return false;}
  auto&C=R.imgdata.color;int sc=std::max(1,(int)(65535/M.mx));std::atomic<bool>ok{true};ushort*d=const_cast<ushort*>(M.d);std::vector<std::vector<uint8_t>>z(T.strisce);
  #pragma omp parallel for schedule(dynamic,1)
  for(int s=0;s<T.strisce;s++){size_t m=(size_t)(std::min(T.h,(s+1)*RIG)-s*RIG)*T.w;z[s].resize(m*2);uLongf q=m*2;if(uncompress(&z[s][0],&q,b+da[s],l[s])!=Z_OK||q!=m*2)ok=false;}
  if(!ok)return false;
  #pragma omp parallel for schedule(dynamic,1)
  for(int s=0;s<T.strisce;s++){int y0=s*RIG,y1=std::min(T.h,y0+RIG);size_t m=(size_t)(y1-y0)*T.w,i=0;const auto&a=z[s];for(int y=y0;y<y1;y++){int pr[6]={0,0,0,0,0,0};ushort*r=d+(size_t)y*M.st;for(int x=0;x<T.w;x++,i++){uint32_t e=a[i]|(uint32_t)a[m+i]<<8;int q=(int)(e>>1)^-(int)(e&1);int v=(pr[x%T.per]+q)&65535;pr[x%T.per]=v;int c=M.xt?1:M.col(y,x);float ne=M.nero(y,x,c),f=(v-RZ)/RS*(M.mx-ne)+ne;r[x]=(ushort)cl((r[x]*(1-k)+f*k)*sc+.5f,0,65535);}}}
  (void)C;for(auto*q:{&R.imgdata.color,&R.imgdata.rawdata.color}){/* lo sviluppo riparte dalla seconda copia */q->black*=sc;for(int i=0;i<4;i++)q->cblack[i]*=sc;for(unsigned i=0;i<M.c0*M.c1&&i+6<LIBRAW_CBLACK_SIZE;i++)q->cblack[6+i]*=sc;q->maximum*=sc;q->data_maximum*=sc;for(int i=0;i<4;i++)q->linear_max[i]*=sc;}return true;}
