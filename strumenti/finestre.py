# Dieci finestre originali per le silhouette. Valori lineari; x -2.4..2.4 m, y 2.9..-0.6 m
import numpy as np, cv2, math, sys
from PIL import Image
S=340; W,H=1632,1190; nr=np.random.default_rng(5)
xx=((np.arange(W,dtype=np.float32)+.5)/S-2.4)[None].repeat(H,0); yy=(2.9-(np.arange(H,dtype=np.float32)+.5)/S)[:,None].repeat(W,1)
G=lambda a,s:cv2.GaussianBlur(a,(0,0),s*S)
sst=lambda a,b,x:(lambda t:t*t*(3-2*t))(np.clip((x-a)/(b-a),0,1))
def rum(f,o=4,seed=1,ax=1.,ay=1.):
    g=np.random.default_rng(seed); a=np.zeros((H,W),np.float32); k=1; t=0
    for _ in range(o): z=g.random((int(3.5*f*k*ay)+4,int(4.8*f*k*ax)+4),dtype=np.float32); a+=cv2.resize(z,(W,H),interpolation=cv2.INTER_CUBIC)/k; t+=1/k; k*=2
    return a/t
def hx(h,g=1.): return np.array([(int(h[i:i+2],16)/255)**2.2*g for i in (0,2,4)],np.float32)
def grad(st): # [(y,colore)]
    st=sorted(st,key=lambda q:q[0]); y=[q[0] for q in st]; return np.stack([np.interp(yy,y,[q[1][k] for q in st]) for k in range(3)],-1).astype(np.float32)
def mix(a,b,m): return a*(1-m[...,None])+b*m[...,None]
def ret(x0,y0,x1,y1,s=.004): return sst(x0-s,x0+s,xx)*(1-sst(x1-s,x1+s,xx))*sst(y0-s,y0+s,yy)*(1-sst(y1-s,y1+s,yy))
def linea(x0,y0,x1,y1,w,s=.003):
    vx,vy=x1-x0,y1-y0; t=np.clip(((xx-x0)*vx+(yy-y0)*vy)/(vx*vx+vy*vy),0,1); d=np.hypot(xx-x0-t*vx,yy-y0-t*vy); return 1-sst(w/2-s,w/2+s,d)
def sole(x,y,R,c,k): r=np.hypot(xx-x,yy-y); return (k*np.exp(-(r/R)**2)+k*.22*np.exp(-r/(R*3.2)))[...,None]*c
def colline(im,y,am,c,seed,f=.7):
    h=y+am*(rum(f,4,seed)[H//2]-.5)*2; return mix(im,c,1-sst(-.006,.006,yy-h[None]))
def citta(im,y,c,seed,luci=None,h0=.10,h1=.42):
    g=np.random.default_rng(seed); x=-2.6
    while x<2.6:
        w=g.uniform(.08,.26); h=g.uniform(h0,h1); m=ret(x,-1,x+w,y+h,.002); im=mix(im,c*g.uniform(.7,1.3),m)
        if luci is not None:
            for _ in range(int(w*h*190)):
                a=x+g.uniform(.01,w-.01); b=y+g.uniform(0,h-.01); q=ret(a,b,a+.012,b+.016,.002); im=mix(im,luci*g.uniform(.4,1.3),q)
        x+=w+g.uniform(-.02,.03)
    return im
def foglie(im,n,cols,seed,x0=-1.4,x1=1.4,y0=.5,y1=2.6,dens=None,r=(.02,.05)):
    g=np.random.default_rng(seed)
    for i in range(n):
        x=g.uniform(x0,x1); y=g.uniform(y0,y1)
        if dens is not None and g.random()>dens(x,y): continue
        a=g.uniform(*r); b=a*g.uniform(.35,.6); th=g.uniform(0,180); c=cols[g.integers(len(cols))]*g.uniform(.6,1.4); X=int((x+2.4)*S); Y=int((2.9-y)*S); R=int(a*S)+3
        if X-R<0 or Y-R<0 or X+R>=W or Y+R>=H: continue
        t=np.zeros((2*R,2*R),np.float32); cv2.ellipse(t,(R,R),(max(1,int(a*S)),max(1,int(b*S))),th,0,360,1.,-1,cv2.LINE_AA); z=im[Y-R:Y+R,X-R:X+R]; z[:]=z*(1-t[...,None]*.92)+c*t[...,None]*.92
    return im
def tenda(im,L,sx,dx,tr,col,pieghe,seed,scuro=.02,orlo=.0,luce=None):
    """stoffa fra i bordi sx(y) e dx(y): si vede la luce L che la attraversa, a pieghe"""
    a,b=sx(yy),dx(yy); m=sst(0,.006,xx-a)*sst(0,.006,b-xx); u=(xx-a)/np.maximum(.05,b-a); g1=np.random.default_rng(seed); q=lambda:cv2.resize(g1.random((1,int(pieghe*2.2)+5),dtype=np.float32),(W,1),interpolation=cv2.INTER_CUBIC)-.5; tb=sst(2.9,-.3,yy); n=q()*(1-tb)+q()*tb; p=u*pieghe*(1+.05*np.sin(yy*1.1+seed))+n*1.7
    f=.5+.5*np.sin(p*6.283); f2=.5+.5*np.sin(p*6.283*2.37+1.7+n*5); f3=.5+.5*np.sin(p*6.283*5.3+n*9); fo=np.clip(.52*f**1.5+.30*f2+.18*f3,0,1); tess=.94+.12*rum(120,1,seed+3)*rum(26,1,seed+4,3,.4)*2-.06
    tt=(tr*(.42+.86*fo)*tess)[...,None]; c=G(L,.018)*tt*col+scuro*col*(.3+fo[...,None]); return mix(im,c.astype(np.float32),m),m
def telaio(im,x0,y0,x1,y1,vx,hy,c,w=.055,b=.024,lato=None):
    m=np.zeros((H,W),np.float32)
    for x in vx: m=np.maximum(m,ret(x-b/2,y0,x+b/2,y1))
    for y in hy: m=np.maximum(m,ret(x0,y-b/2,x1,y+b/2))
    m=np.maximum(m,ret(x0,y0,x1,y1)-ret(x0+w,y0+w,x1-w,y1-w)); im=mix(im,c,np.clip(m,0,1)); return im,m
def muro(c,apertura,fuori,spill=.05,seed=3):
    t=.75+.5*rum(2.2,4,seed); w=(t[...,None]*c*.45).astype(np.float32); return mix(w,fuori,apertura)
def alone(im,k,s=(.05,.18,.5),p=(.5,.3,.2)):
    v=np.minimum(im,6.); return im+k*sum(q*G(v,z) for q,z in zip(p,s))
O={}
def salva(n,im,gr=0):
    im=np.maximum(im,0); e=1-np.exp(-im*1.25); e=np.where(im<.35,im*1.0,np.maximum(.35+(1-.35)*(1-np.exp(-(im-.35)/.62)),0)); v=np.clip(e,0,1)**(1/2.2); v=(v*255+nr.random(v.shape)*.9).clip(0,255).astype(np.uint8); O[n]=v; Image.fromarray(v).save(f'/home/claude/pepperaw/app/src/main/assets/finestra{n}.webp',quality=90,method=5)
K=lambda *a:np.array(a,np.float32)
buio=K(.0035,.0030,.0028)
def f1(): # tende al tramonto
    sk=grad([(-.6,hx('c9702a',.5)),(1.0,hx('ff9a3a',1.3)),(1.35,hx('ffc873',1.9)),(1.9,hx('ffe9bd',2.0)),(2.9,hx('ffeccb',1.6))]); sk+=sole(.46,1.52,.055,hx('ffe2a0'),9.)
    sk=colline(sk,1.17,.10,hx('c9803f',.75),11); sk=colline(sk,1.02,.08,hx('8a4a22',.6),12); sk=citta(sk,.86,hx('5e2c16',.5),13,None,.03,.16); sk=colline(sk,.86,.02,hx('3d1a10',.5),14); sk=G(sk,.006)
    ap=ret(-1.02,.62,1.02,2.55); im=muro(K(.012,.006,.004),ap,sk); im,_=telaio(im,-1.02,.62,1.02,2.55,[-.36],[],K(.012,.005,.003),.05,.05)
    for y in (.86,): im=mix(im,K(.010,.005,.003),ret(-1.02,y-.02,1.02,y+.02))
    for x in np.arange(-1,1.05,.125): im=mix(im,K(.010,.005,.003),ret(x-.007,.6,x+.007,.86))
    L=G(sk*ap[...,None],.05)+G(sk*ap[...,None],.25)*.55
    im,_=tenda(im,L,lambda y:0*y-1.75,lambda y:-.60-.24*sst(2.5,1.1,y)+.10*sst(1.1,.1,y),.60,K(1,.52,.24),6.5,21,.010)
    im,_=tenda(im,L,lambda y:.66+.20*sst(2.5,1.1,y)-.08*sst(1.1,.1,y),lambda y:0*y+1.80,.66,K(1,.50,.22),6.5,22,.010)
    salva(1,alone(im,.17))
def velo(n,sky,tint,tr): # finestra coperta dal velo
    sk=grad(sky); sk=colline(sk,1.05,.10,sk[H-300,0]*.55,31); sk=citta(sk,.95,sk[H-300,0]*.45,32,None,.05,.25); sk=G(sk,.02); ap=ret(-1.45,.35,1.45,2.62); im=muro(K(.0045,.0042,.0042),ap,sk); im,_=telaio(im,-1.45,.35,1.45,2.62,[-.98,-.48,.48,.98,0],[1.02,1.0],K(.05,.05,.05),.06,.045); im,_=telaio(im,-1.45,.35,1.45,2.62,[],[.86],K(.06,.06,.06),.06,.03)
    L=im.copy(); im,_=tenda(im,L*.95,lambda y:0*y-1.36,lambda y:.10+.05*np.sin(y*3),tr,tint,10,33,.004); im,_=tenda(im,L*.95,lambda y:.06+.05*np.sin(y*3+.4),lambda y:0*y+1.36,tr,tint,10,34,.004)
    im,_=tenda(im,G(L,.10)*.35,lambda y:0*y-2.4,lambda y:-1.30+.02*np.sin(y*4),.030,tint,8,35,.0012); im,_=tenda(im,G(L,.10)*.35,lambda y:1.30+.02*np.sin(y*4),lambda y:0*y+2.4,.030,tint,8,36,.0012); salva(n,alone(im,.10))
def f2(): velo(2,[(-.6,K(.45,.46,.42)),(1.0,K(.75,.78,.74)),(1.5,K(1.3,1.32,1.30)),(2.9,K(1.5,1.52,1.55))],K(1,.99,.96),.78)
def f3(): # vetrata blu
    sk=grad([(-.6,K(.16,.42,.58)),(1.0,K(.35,.80,1.0)),(2.0,K(.95,1.6,1.8)),(2.9,K(1.2,1.8,2.0))]); 
    for i,(x,w,h) in enumerate([(-1.0,.30,2.0),(-.55,.22,1.6),(.10,.34,2.2),(.62,.26,1.75),(1.0,.3,2.35)]): sk=mix(sk,K(.20,.52,.68)*(1+.15*i%2),ret(x-w/2,-1,x+w/2,h)); 
    for i in range(140): x=nr.uniform(-1.3,1.3); y=nr.uniform(.3,2.1); sk=mix(sk,K(.5,.95,1.1),ret(x,y,x+.02,y+.03)*.5)
    sk=G(sk,.022)+sole(-.62,2.05,.20,K(.9,1.2,1.3),2.2); ap=ret(-1.25,.05,1.05,2.75); im=muro(K(.0025,.006,.009),ap,sk); fr=K(.006,.022,.032)
    im,_=telaio(im,-1.25,.05,1.05,2.75,[],[],fr,.05); im=mix(im,fr,ret(-.36,.05,-.24,2.75)); im=mix(im,fr,ret(-.14,.05,-.05,2.75)); im=mix(im,fr,ret(-.14,.05,1.05,.34)); im=mix(im,K(.02,.06,.08),ret(-.115,.05,-.108,2.75)); im=mix(im,K(.015,.05,.07),linea(-.09,1.22,.10,1.22,.03)); im=mix(im,fr,ret(.92,.05,1.05,2.75)); im=mix(im,fr,ret(-1.25,.98,-.30,1.01)*.9)
    L=G(im,.09)*.9; im,_=tenda(im,L,lambda y:1.00+.015*np.sin(y*3),lambda y:0*y+1.62,.16,K(.55,.85,1),5,41,.004); im,_=tenda(im,L,lambda y:0*y-1.75,lambda y:-1.08+.02*np.sin(y*4),.30,K(.6,.88,1),6,42,.004); salva(3,alone(im,.20))
def f4(): # crepuscolo
    sk=grad([(-.6,hx('20101a',.4)),(.78,hx('8a3a2c',.8)),(.98,hx('ff8a4a',.75)),(1.18,hx('e8806a',.62)),(1.5,hx('8a6fae',.58)),(2.0,hx('5a62b4',.52)),(2.9,hx('2c3a86',.45))]); sk=colline(sk,.93,.05,hx('24121c',.5),51); sk=citta(sk,.80,hx('150b14',.5),52,hx('ffca7a',.9),.02,.12)
    for x,y in ((.56,.93),(.64,.95),(-.58,.90)): sk+=sole(x,y,.016,K(1,.95,.85),2.2)
    for k in range(9): sk=mix(sk,hx('1a0d18',.6),linea(-.50-.03*(1-k/9),.95+k*.05,-.50+.03*(1-(k+1)/9),1.0+k*.05,.005)+linea(-.50+.03*(1-k/9),.95+k*.05,-.50-.03*(1-(k+1)/9),1.0+k*.05,.005))
    sk=G(sk,.003); ap=np.maximum(ret(-.98,.55,-.26,2.60),ret(-.06,.55,.98,2.60)); im=muro(K(.0012,.0010,.0012),ap,sk); 
    for y in (1.02,1.32,.78): im=mix(im,K(.001,.001,.001),ret(-1,y-.014,1,y+.014))
    im=mix(im,K(.001,.001,.001),ret(.72,.5,.76,2.6)); salva(4,alone(im,.05))
def f5(): # finestra sul verde
    sk=grad([(-.6,hx('3c5a3a',.4)),(1.1,hx('7fa3a0',.7)),(1.5,hx('9cc4d4',.8)),(2.1,hx('b5d6e4',.95)),(2.9,hx('8fbcd6',.85))]); cl=rum(1.3,5,61,1,2.2); sk+=(sst(.52,.75,cl)*sst(1.6,2.0,yy))[...,None]*.35; sk=colline(sk,1.62,.10,hx('58808e',.55),62); sk=G(sk,.02); g=[hx('5c7a34',.5),hx('86a04a',.6),hx('3a5228',.4),hx('a7b45a',.6),hx('2b3f22',.35)]
    sk=foglie(sk,5200,g,63,-1.3,1.3,.45,2.3,lambda x,y:np.clip(1.25-(y-.9)/(.75+.35*math.sin(x*3+1)+.2*abs(x)),0,1),(.02,.05)); sk=G(sk,.010); sk=foglie(sk,260,[hx('f2ecd2',.9),hx('ffffff',.9)],64,-1.3,1.3,.6,1.9,None,(.02,.035)); sk=G(sk,.012)
    ap=ret(-1.10,.62,1.10,2.42); im=muro(K(.0022,.0026,.0028),ap,sk); fr=K(.012,.020,.022); im,_=telaio(im,-1.10,.62,1.10,2.42,[],[],fr,.045); im=mix(im,K(.05,.10,.12),ret(-1.10,.62,1.10,.632)+ret(1.055,.64,1.063,2.4)); 
    a=xx-.80; pe=ret(.80,.70+0,1.055,2.36)*1.; im=mix(im,K(.03,.055,.062),pe)
    for y in np.arange(.80,2.28,.055): im=mix(im,K(.008,.014,.016),ret(.83,y,1.03,y+.022)*pe)
    salva(5,alone(im,.07))
def f6(): # riquadri in bianco e nero
    sk=grad([(-.6,K(.18,.18,.18)),(1.0,K(.42,.42,.42)),(1.5,K(.85,.85,.85)),(2.9,K(.75,.75,.75))]); cl=rum(1.0,5,71,1,1.9); sk*=(.72+.6*sst(.35,.72,cl))[...,None]
    sk=citta(sk,.80,K(.30,.30,.30),72,K(.10,.10,.10),.35,.80); sk=foglie(sk,1500,[K(.10,.10,.10),K(.2,.2,.2),K(.06,.06,.06)],73,-1.2,1.2,.5,1.15,lambda x,y:np.clip(1.3-(y-.6)/.45,0,1)); sk=G(sk,.007); ap=ret(-1.0,.50,1.0,2.70); im=muro(K(.010,.010,.010),ap,sk); fr=K(.006,.006,.006); im,_=telaio(im,-1.0,.50,1.0,2.70,[-.66,-.33,.33,.66],[.94,1.38,1.82,2.26],fr,.06,.026); im=mix(im,fr,ret(-.055,.5,.055,2.7)); im=mix(im,K(.05,.05,.05),ret(-1.10,.44,1.10,.50)); im=mix(im,K(.022,.022,.022),ret(-1.08,.5,-1.0,2.78)+ret(1.0,.5,1.08,2.78)+ret(-1.08,2.70,1.08,2.78)); salva(6,alone(im,.06))
def f7(): # arco
    sk=grad([(-.6,K(.5,.49,.52)),(1.2,K(.92,.90,.95)),(2.9,K(1.15,1.12,1.2))]); sk*=(.78+.35*rum(1.4,4,81))[...,None]; sk=mix(sk,K(.30,.29,.31),ret(-.62,.5,-.58,2.0)*.7+ret(-.3,1.86,.9,1.90)*.5); sk=foglie(sk,900,[K(.16,.16,.16),K(.28,.27,.28)],82,.15,.9,.5,1.15,lambda x,y:np.clip(1.2-(y-.5)/(.2+.6*x),0,1)); sk=G(sk,.016)
    r=np.hypot(xx/.82,(yy-1.72)/.82); arco=np.where(yy>1.72,1-sst(.995,1.005,r),ret(-.82,.58,.82,1.73)); r2=np.hypot(xx/.90,(yy-1.72)/.90); est=np.where(yy>1.72,1-sst(.995,1.005,r2),ret(-.90,.54,.90,1.73)); im=muro(K(.0030,.0030,.0032),est,np.zeros_like(sk)+K(.10,.10,.105)*(.6+.8*rum(9,3,83))[...,None]); im=mix(im,sk,arco); fr=K(.012,.012,.012)
    for x in (-.0,): im=mix(im,fr,ret(x-.022,.58,x+.022,2.6)*arco)
    for y in (1.74,1.16): im=mix(im,fr,ret(-.82,y-.022,.82,y+.022)*arco)
    rm=np.abs(np.where(yy>1.72,r*.82,np.maximum(np.abs(xx),0))-.80); im=mix(im,fr,(1-sst(.018,.024,rm))*arco); salva(7,alone(im,.08))
def f8(): # grande cerchio
    c=hx('ffe9c0',1.5); r=np.hypot(xx,yy-1.52); sk=(1-sst(.79,.803,r))[...,None]*c*1.3+K(.10,.060,.028); ap=ret(-.86,.52,.86,2.52); im=muro(K(.010,.0062,.0034),ap,sk); fr=K(.006,.0036,.002); im,_=telaio(im,-.86,.52,.86,2.52,[-.43,0,.43],[.92,1.42,1.95],fr,.05,.022); 
    for s in (-1,1):
        for t in (0,1): im=mix(im,fr,linea(s*.62,.92-.28 if t==0 else 1.95+.30,s*.86,.52 if t==0 else 2.52,.012)*ap)
    im=mix(im,K(.12,.075,.035),ret(-.93,.45,.93,.52)+ret(.86,.52,.93,2.58)*.7+ret(-.93,2.52,.93,2.58)*.5)
    def proietta(cx,sk_,w,sg): # luce della finestra sui muri di lato
        m=np.zeros((H,W),np.float32); 
        for i in range(3):
            for j in range(4):
                a=cx+i*w*.36; b=.55+j*.40+sg*0; u=(xx-a)/(w*.32); v=(yy-(b+sk_*(xx-cx)))/.35; m=np.maximum(m,sst(0,.06,u)*sst(0,.06,1-u)*sst(0,.05,v)*sst(0,.05,1-v))
        return G(m,.010)
    im+=proietta(-1.85,.55,.62,1)[...,None]*K(.085,.052,.024)*sst(-2.2,-1.2,xx)[...,None]; im+=proietta(1.24,-.55,.62,1)[...,None]*K(.050,.030,.014)*(1-sst(1.3,2.2,xx))[...,None]
    fl=(yy<.0); z=1/np.maximum(.05,.0-yy+.12); X=xx*z*.16; pv=((np.abs(((X*3.4)%1)-.5)<.46)&(np.abs(((z*.9)%1)-.5)<.46)).astype(np.float32); im=np.where(fl[...,None],(.006+.12*G(pv,.006)*np.exp(-(xx/1.1)**2))[...,None]*K(1,.62,.30),im).astype(np.float32); salva(8,alone(im,.13))
def f9(): # luce della finestra sul muro
    im=np.ones((H,W,3),np.float32)*K(.0045,.0032,.0018); m=np.zeros((H,W),np.float32); sh=.62
    for i in range(6):
        for j in range(5):
            a=-1.35+i*.42+(.10 if i>2 else 0); b=.10+j*.40; u=(xx-a)/.385; v=(yy-(b+sh*(xx+.2)))/.365; m=np.maximum(m,sst(0,.05,u)*sst(0,.05,1-u)*sst(0,.04,v)*sst(0,.04,1-v))
    m=G(m,.011)*(.55+.45*sst(-1.3,.7,xx)); t=.62+.6*rum(3,4,91)*(.7+.6*rum(1.3,3,92)); im+=(m*t)[...,None]*K(1.05,.80,.42); im+=G(m,.30)[...,None]*K(.05,.034,.016); salva(9,alone(im,.12))
def f10(): # porta col fumo dorato
    f=.45+.9*rum(1.0,4,101,1,.8); im=np.ones((H,W,3),np.float32)*K(.0022,.0022,.0010); ap=ret(-.80,-.6,.62,2.75); gl=np.exp(-((xx+.35)**2/.55+(yy-1.55)**2/.60)); sk=(gl*f*.62+.012)[...,None]*K(1,.86,.32); an=np.arctan2(yy-3.0,xx+5.0); ra=0
    for k,(a,w,q) in enumerate([(-.36,.025,.7),(-.30,.016,.5),(-.245,.030,.9),(-.185,.014,.5),(-.43,.020,.45),(-.13,.02,.4)]): ra=ra+q*np.exp(-((an-a)/w)**2)
    r=np.hypot(xx+5,yy-3.0); be=ra*np.exp(-r*.42)*3.2*(.5+.7*f); im=mix(im,sk,ap); im+=(be*(.35+.65*(1-sst(.62,.9,xx))))[...,None]*K(.30,.24,.070)*(1-sst(.62,.70,xx))[...,None]
    im=mix(im,K(.46,.27,.055)*1.,ret(-.90,-.6,-.80,2.9)*.75); im=mix(im,K(.40,.22,.045),ret(.62,-.6,.675,2.9)*.8); im=mix(im,K(.22,.17,.045),ret(-1.36,-.6,-1.352,2.9)*.8); salva(10,alone(im,.12))
for f in (f1,f2,f3,f4,f5,f6,f7,f8,f9,f10): f()
R=[cv2.resize(O[i][...,::-1],(544,397),interpolation=cv2.INTER_AREA) for i in range(1,11)]; cv2.imwrite('/tmp/o/fin.jpg',np.vstack([np.hstack(R[:4]),np.hstack(R[4:8]),np.hstack(R[8:]+[R[0]*0]*2)]),[1,90])
