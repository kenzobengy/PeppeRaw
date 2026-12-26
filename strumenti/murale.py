# Murale originale, senza parole: nastri intrecciati in stile wildstyle. Metri sul muro, x -3..3, y 0..2.6
import cairocffi as C, numpy as np, cv2, math, random, sys
S=600; W,H=3600,1560
rnd=random.Random(7); nr=np.random.default_rng(7)
def tela(): 
    s=C.ImageSurface(C.FORMAT_ARGB32,W,H); c=C.Context(s); c.set_antialias(C.ANTIALIAS_BEST); c.scale(S,-S); c.translate(3,-H/S); return s,c
def arr(s): s.flush(); return np.frombuffer(s.get_data(),np.uint8).reshape(H,W,4).copy()
def hexc(h): return tuple(int(h[i:i+2],16)/255 for i in (0,2,4))
def spine(p,n=46):
    p=np.array(p,float); q=np.vstack([2*p[0]-p[1],p,2*p[-1]-p[-2]]); o=[]
    for i in range(1,len(q)-2):
        a,b,c,d=q[i-1:i+3]
        for t in np.linspace(0,1,n,endpoint=False): o.append(.5*((2*b)+(-a+c)*t+(2*a-5*b+4*c-d)*t*t+(-a+3*b-3*c+d)*t**3))
    o.append(q[-2]); o=np.array(o); l=np.r_[0,np.cumsum(np.hypot(*np.diff(o,axis=0).T))]; k=max(60,int(l[-1]*110)); u=np.linspace(0,l[-1],k); return np.c_[np.interp(u,l,o[:,0]),np.interp(u,l,o[:,1])],l[-1]
class Nastro:
    def __init__(s,p,w,col,fine='freccia',inizio='taglio',og=1.0):
        s.sp,s.L=spine(p); n=len(s.sp); t=np.linspace(0,1,n); s.col=col
        d=np.gradient(s.sp,axis=0); d/=np.hypot(d[:,0],d[:,1])[:,None]; s.no=np.c_[-d[:,1],d[:,0]]; s.d=d
        # larghezza viva: penna larga, piu' piena dove scende
        ww=w*(.80+.28*np.abs(s.no@np.array([math.cos(.5),math.sin(.5)]))+.10*np.sin(t*9+p[0][0]*3))
        lf=w*1.35/s.L # lunghezza della punta
        if fine=='freccia':
            m=t>1-lf; ww=np.where(m,0,ww)
        if fine=='coda': ww=ww*np.clip((1-t)/.30,0.0,1)**.75
        if inizio=='coda': ww=ww*np.clip(t/.30,0,1)**.75
        s.w=ww; s.t=t; e=np.argmax(t>1-lf) if fine=='freccia' else n
        a=s.sp[:e]+s.no[:e]*ww[:e,None]/2; b=s.sp[:e]-s.no[:e]*ww[:e,None]/2; pol=list(a)
        if fine=='freccia':
            B=s.sp[e-1]; dd=s.sp[-1]-B; dd/=np.hypot(*dd); nn=np.array([-dd[1],dd[0]]); pol+= [B+nn*w*1.02-dd*w*.30, s.sp[-1]+dd*w*.22, B-nn*w*1.02-dd*w*.30]
        elif fine=='taglio': pol+=[s.sp[-1]+s.no[-1]*ww[-1]*.62+d[-1]*w*.34, s.sp[-1]-s.no[-1]*ww[-1]*.62-d[-1]*w*.06]
        pol+=list(b[::-1])
        if inizio=='taglio': pol+=[s.sp[0]-s.no[0]*ww[0]*.66-d[0]*w*.34, s.sp[0]+s.no[0]*ww[0]*.60+d[0]*w*.02]
        s.pol=pol; s.wm=w
    def via(s,c,dx=0,dy=0):
        c.new_path()
        for i,(x,y) in enumerate(s.pol): (c.move_to if i==0 else c.line_to)(x+dx,y+dy)
        c.close_path()
CALDO=['ffe23a','ff9d1c','ff3f6e','c81e8c']; FREDDO=['c9fff2','3fe0dc','1696d6','2b3fb0']; VERDE=['f2ff7a','8fe04a','1fae7a','0b6e74']
N=[
 Nastro([(-2.75,.62),(-2.20,.60),(-1.82,1.02),(-2.20,1.42),(-2.02,1.90),(-1.42,2.06)],.27,CALDO),
 Nastro([(-1.98,2.30),(-1.62,1.62),(-1.42,1.00),(-1.00,.58),(-.42,.62)],.24,FREDDO),
 Nastro([(-1.22,.42),(-.98,1.10),(-1.12,1.66),(-.66,2.12),(-.02,2.12)],.28,CALDO),
 Nastro([(-.92,1.02),(-.42,1.46),(.10,1.34),(.36,.86),(.02,.50),(-.40,.40)],.23,VERDE,'coda'),
 Nastro([(-.38,1.76),(.20,1.98),(.68,1.66),(.58,1.08),(.96,.62),(1.50,.60)],.28,CALDO),
 Nastro([(.98,2.40),(1.10,1.78),(.98,1.22),(1.40,.92),(1.80,1.28),(1.62,1.76),(2.06,2.16)],.24,FREDDO),
 Nastro([(1.44,.34),(1.98,.74),(2.30,1.28),(2.06,1.66),(1.62,1.52)],.25,CALDO,'coda'),
 Nastro([(2.86,2.06),(2.42,1.72),(2.52,1.08),(2.78,.62)],.26,VERDE),
 Nastro([(-2.86,1.62),(-2.50,1.96),(-2.10,1.72),(-1.55,1.36),(-1.30,1.86)],.17,VERDE,'freccia','coda'),
]
SOPRA=[(1,0),(8,0)]
def unione(dx=0,dy=0,passi=1):
    s,c=tela(); c.set_source_rgb(1,1,1)
    for n in N:
        for k in range(passi): n.via(c,dx*(k+1)/passi,dy*(k+1)/passi); c.fill()
    return arr(s)[...,3]
def dil(m,r): r=int(r*S); return cv2.dilate(m,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(2*r+1,2*r+1)))
def rum(f,o=4,seed=1):
    g=np.random.default_rng(seed); a=np.zeros((H,W),np.float32); k=1; t=0
    for _ in range(o): z=g.random((int(H/S*f*k)+3,int(W/S*f*k)+3),dtype=np.float32); a+=cv2.resize(z,(W,H),interpolation=cv2.INTER_CUBIC)/k; t+=1/k; k*=2
    return a/t
img=np.zeros((H,W,4),np.float32) # rgb non premoltiplicato + alfa
def metti(col,al):
    al=np.clip(al,0,1)[...,None]; col=np.asarray(col,np.float32); a0=img[...,3:]; a=al+a0*(1-al); img[...,:3]=(col*al+img[...,:3]*a0*(1-al))/np.maximum(a,1e-4); img[...,3:]=a
u8=lambda m:m.astype(np.float32)/255
yy=(H-np.arange(H)[:,None]-.5)/S; xx=((np.arange(W)[None]+.5)/S-3)
def spruzzo(col,x,y,r,f): # nuvola con grana
    d=((xx-x)**2+(yy-y)**2)/(r*r); a=np.exp(-d*1.6)*f; metti(col,a*(1+.8*(GR-.5)*(1-a)))
GR=rum(90,2,3); LE=rum(2.2,4,4)
U=unione(); ES=cv2.max(unione(-.13,-.15,26),U)
# 1 nuvola di fondo: bolle con bordo
s,c=tela(); 
for i in range(74):
    t=i/73; x=-2.95+5.9*t+rnd.uniform(-.1,.1); y=1.30+rnd.choice([-1,1])*rnd.uniform(.35,.86)*(1-.25*abs(2*t-1)); r=rnd.uniform(.16,.34); c.arc(x,y,r,0,7); c.fill()
c.rectangle(-2.2,.62,4.4,1.3); c.fill()
for i in range(26): c.arc(rnd.choice([-1,1])*rnd.uniform(2.2,2.7),rnd.uniform(.75,1.85),rnd.uniform(.2,.33),0,7); c.fill()
NU=arr(s)[...,3]; bo=dil(NU,.022)
metti(hexc('10142e'),u8(bo)*.93); 
g=np.clip((yy-.3)/2.0+.35*(LE-.5),0,1)[...,None]; metti(np.array(hexc('243a9e'))*(1-g)+np.array(hexc('4fb7e8'))*g,u8(NU)*.97)
s,c=tela() # bolle dentro la nuvola, ad anelli
for i in range(150):
    x=rnd.uniform(-3,3); y=rnd.uniform(.25,2.4); r=rnd.uniform(.02,.12)
    c.set_source_rgba(.75,.93,1,rnd.uniform(.10,.30)); c.arc(x,y,r,0,7); c.fill(); c.set_source_rgba(1,1,1,.55); c.set_line_width(.008); c.arc(x,y,r*.72,1.8,3.0); c.stroke()
a=arr(s); al=u8(a[...,3]); metti(np.where(al[...,None]>0,a[...,2::-1]/255/np.maximum(al,1e-3)[...,None],0),al*u8(NU))
# 2 alone chiaro, spessore, contorno
E2=dil(ES,.050); metti(hexc('ffffff'),u8(cv2.GaussianBlur(dil(ES,.10),(0,0),22))*.35); metti((.97,.97,.95),u8(E2)); metti(hexc('0d0a18'),u8(dil(ES,.022)))
g=np.clip(yy/2.4,0,1)[...,None]; metti(np.array(hexc('3a1266'))*(1-g)+np.array(hexc('7a2bb5'))*g,u8(ES))
s,c=tela(); c.set_source_rgba(.80,.55,1,.55); c.set_line_width(.007) # tratteggio dello spessore
for i in range(-60,900,3): c.move_to(-3.4+i*.012,0); c.line_to(-3.4+i*.012+2.6*.87,2.6); c.stroke()
metti(hexc('c79bff'),u8(arr(s)[...,3])*u8(ES)*np.clip(1.1-yy/1.6,0,1)*.7)
# 3 nastri, uno sopra l'altro
def rampa(cols,t):
    c=np.array([hexc(h) for h in cols]); p=np.linspace(0,1,len(c)); return np.stack([np.interp(t,p,c[:,k]) for k in range(3)],-1).astype(np.float32)
def disegna(n,cl=None):
    s,c=tela(); c.set_source_rgb(1,1,1); n.via(c); c.fill(); m=arr(s)[...,3]
    mi=m; CL=1.
    if cl is not None: cl=cv2.GaussianBlur(cl,(0,0),2); CL=u8(cl); m=cv2.min(m,cl)
    ys,xs=np.where(m>0); 
    om=u8(cv2.GaussianBlur(dil(mi,.03),(0,0),15)); metti((.03,.01,.08),om*u8(U)*.60*CL) # ombra su chi sta sotto
    metti(hexc('0d0a18'),u8(dil(mi,.020))*CL)
    y0,y1=min(p[1] for p in n.pol),max(p[1] for p in n.pol); t=1-np.clip((yy-y0)/(y1-y0),0,1)+.30*(LE-.5)+.04*(GR-.5); M=u8(m); metti(rampa(n.col,np.clip(t,0,1)),M)
    di=cv2.distanceTransform((mi>127).astype(np.uint8),cv2.DIST_L2,5)/S/(n.wm/2)
    # volume: chiaro in alto a sinistra, scuro in basso a destra
    b=cv2.GaussianBlur(np.minimum(di,1),(0,0),9); gx=cv2.Sobel(b,cv2.CV_32F,1,0); gy=cv2.Sobel(b,cv2.CV_32F,0,1); l=(gx+gy)*30/ .3; metti((1,1,.96),np.clip(l*.10,0,.42)*M); metti((.10,.0,.22),np.clip(-l*.12,0,.52)*M)
    # disegni interni
    s,c=tela(); n.via(c); c.clip(); k=len(n.sp); r=random.Random(int(n.sp[0][0]*1000))
    c.set_source_rgba(*hexc(n.col[0]),.95); q=.0
    f0=r.uniform(.2,.6)
    for i in range(26): # bolle che si diradano
        z=int(np.clip(r.gauss(f0,.10),0,.99)*k); o=r.uniform(-.40,.40); R=n.wm*r.uniform(.03,.13)*(1-abs(z/k-f0)*2); p=n.sp[z]+n.no[z]*n.w[z]*o
        if R>.003: c.arc(p[0],p[1],R,0,7); c.fill()
    c.set_source_rgba(.06,.03,.12,.85); c.set_line_width(.011) # crepe e tagli di stile
    for z0 in (r.uniform(.62,.70),r.uniform(.74,.82)):
        z=int(z0*k); a=n.sp[z]+n.no[z]*n.w[z]*.55; b2=n.sp[min(k-1,z+6)]+n.no[z]*n.w[z]*.10; e=n.sp[max(0,z-5)]-n.no[z]*n.w[z]*.12; c.move_to(*a); c.line_to(*b2); c.line_to(*e); c.stroke()
    a=arr(s); al=u8(a[...,3]); metti(np.where(al[...,None]>0,a[...,2::-1]/255/np.maximum(al,1e-3)[...,None],0),al*M)
    # riflesso: linea interna che segue il bordo in luce, interrotta
    s,c=tela(); c.set_source_rgba(1,1,1,.96); c.set_line_cap(C.LINE_CAP_ROUND); sg=np.sign(n.no@np.array([-.6,.8])); 
    for a0,a1,lw in ((.07,.20,.020),(.225,.25,.020),(.38,.52,.016),(.70,.80,.016),(.82,.835,.016)):
        pr=False
        for z in range(int(a0*k),int(a1*k)):
            if n.w[z]<n.wm*.5: pr=False; continue
            p=n.sp[z]+n.no[z]*sg[z]*n.w[z]*.33
            if pr and sg[z]==sg[z-1]: c.line_to(*p)
            else: c.move_to(*p)
            pr=True
        c.set_line_width(lw); c.stroke()
    metti((1,1,1),u8(arr(s)[...,3])*M)
for n in [N[8],N[1],N[3],N[0],N[5],N[7],N[2],N[6],N[4]]: disegna(n)
def tratto(n,a,b): # maschera del pezzo di nastro fra a e b, per farlo ripassare sopra
    s,c=tela(); k=len(n.sp); c.set_source_rgb(1,1,1); c.set_line_width(n.wm*1.9); 
    for z in range(int(a*k),int(b*k)): (c.move_to if z==int(a*k) else c.line_to)(*n.sp[z])
    c.stroke(); return arr(s)[...,3]
for i,a,b in ((1,.30,.52),(3,.02,.22),(5,.50,.66),(3,.44,.60)): disegna(N[i],tratto(N[i],a,b))
# 4 stelle di luce, colature, pochi schizzi mirati
s,c=tela(); c.set_source_rgb(1,1,1)
for x,y,r in ((-1.98,1.98,.16),(-.74,2.16,.14),(.62,1.80,.17),(1.66,1.86,.13),(2.44,1.78,.13),(-1.52,1.44,.10),(-.30,1.47,.11)):
    for k in range(4):
        an=k*math.pi/2+.18; rr=r*(1 if k%2 else .72); c.move_to(x+math.cos(an)*rr,y+math.sin(an)*rr); c.line_to(x+math.cos(an+math.pi/2)*r*.07,y+math.sin(an+math.pi/2)*r*.07); c.line_to(x-math.cos(an+math.pi/2)*r*.07,y-math.sin(an+math.pi/2)*r*.07); c.close_path(); c.fill()
st=arr(s)[...,3]; metti((1,1,1),u8(cv2.GaussianBlur(dil(st,.02),(0,0),16))*.55); metti((1,1,1),u8(st))
s,c=tela(); c.set_line_cap(C.LINE_CAP_ROUND)
for n in N:
    r=random.Random(int(n.sp[3][0]*999)); 
    for _ in range(3):
        z=int(r.uniform(.05,.9)*len(n.sp)); p=n.sp[z]-np.array([0,n.w[z]*.40]); L=r.uniform(.08,.42); c.set_source_rgba(*hexc(n.col[r.choice([1,2,3])]),.95); c.set_line_width(r.uniform(.009,.017)); c.move_to(*p); c.line_to(p[0]+r.uniform(-.004,.004),p[1]-L); c.stroke(); c.arc(p[0],p[1]-L,.011,0,7); c.fill()
for _ in range(150):
    n=rnd.choice(N); p=n.sp[rnd.randrange(len(n.sp))]; an=rnd.uniform(0,6.28); d=rnd.uniform(.16,.44); c.set_source_rgba(*hexc(rnd.choice(n.col)),.95); c.arc(p[0]+math.cos(an)*d,p[1]+math.sin(an)*d,.003+.016*rnd.random()**3,0,7); c.fill()
a=arr(s); al=u8(a[...,3]); metti(np.where(al[...,None]>0,a[...,2::-1]/255/np.maximum(al,1e-3)[...,None],0),al)
# 5 mano libera: bordi leggermente mossi, morbidi come lo spray, e nebbia di vernice attorno
dx=(rum(5,3,11)-.5)*16; dy=(rum(5,3,12)-.5)*16; X,Y=np.meshgrid(np.arange(W,dtype=np.float32),np.arange(H,dtype=np.float32)); pm=img.copy(); pm[...,:3]*=pm[...,3:]; pm=cv2.remap(pm,X+dx,Y+dy,cv2.INTER_LINEAR,borderMode=cv2.BORDER_CONSTANT); pm=cv2.GaussianBlur(pm,(0,0),1.5)
ne=cv2.GaussianBlur(pm,(0,0),26); k=np.clip(rum(110,1,13)*1.5-.45,0,1)[...,None]; pm=pm+ne*(1-pm[...,3:])*.55*k
o=np.clip(pm,0,1); al=o[...,3:]; rgb=np.clip(o[...,:3]/np.maximum(al,1e-3),0,1); out=np.dstack([rgb[...,::-1],al]); out=(out*255+.5).astype(np.uint8); cv2.imwrite('murale.png',out)
b=np.full((H,W,3),(70,92,150),np.float32); A=out[...,3:].astype(np.float32)/255; cv2.imwrite('v.jpg',cv2.resize(b*(1-A)+out[...,:3]*A,(1800,780),interpolation=cv2.INTER_AREA),[1,90])

from PIL import Image
q=Image.fromarray(np.dstack([out[...,2::-1],out[...,3]]).astype(np.uint8)); q.save('../app/src/main/assets/murale.webp',quality=88,method=5); np.array(Image.open('../app/src/main/assets/murale.webp').convert('RGBA')).tofile('murale.rgba')
