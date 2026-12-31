#!/usr/bin/env python3
"""Prepara la versione per computer: prende i sorgenti dell'app, toglie quello che vale solo sul telefono e ci mette lo strato che sta in computer/src.
Uso: python3 computer/prepara.py CARTELLA   -> CARTELLA/java, CARTELLA/parti (icone, modelli, versione)"""
import os,re,sys,shutil
QUI=os.path.dirname(os.path.dirname(os.path.abspath(__file__))); FUORI=os.path.abspath(sys.argv[1]); A=QUI+'/app/src/main/'; J=A+'java/it/pepperaw/'
VIA='Qui Fuori ScattoActivity Suggeritore Scena Ghiera Coppia CoppiaActivity VideoActivity VideoCopia Video Vivo Avvisi Lavoro Rullino Sistema_'.split()
# parole: sul computer non ci sono telefono, Galleria e memoria interna
TESTI=[('Tutte le foto del telefono','Tutta la cartella Immagini'),('Copia nella memoria del telefono','Copia in Immagini'),('Salva: memoria, SD o Drive','Salva'),('Salva nel telefono','Salva sul computer'),
('Per avere i RAW, nella fotocamera del telefono scegli la modalità Pro e il formato RAW. Quelle che hai fatto sono in «Tutta la cartella Immagini».','Per avere i RAW dal telefono, nella sua fotocamera scegli la modalità Pro e il formato RAW, poi copiali qui.'),
('Finisce in Immagini/PeppeRaw, quindi si vede anche in Galleria.','Finisce nella cartella Immagini › PeppeRaw.'),('Resta dentro FotoLuce, in «Esportate» nell\'album da cui viene. Da lì la mandi a Telegram, Instagram o altre app senza passare dalla Galleria.','Resta dentro FotoLuce, in «Esportate» nell\'album da cui viene, fuori dalla cartella Immagini.'),
('Le foto staranno solo dentro FotoLuce, fuori dalla Galleria. Se disinstalli l\'app o cancelli i suoi dati si perdono: tieni una copia degli originali anche altrove.','Le foto staranno solo dentro FotoLuce, fuori dalla cartella Immagini. Tieni una copia degli originali anche altrove.'),
('Usciranno dalla Galleria e dalle altre app: staranno solo dentro FotoLuce. Se disinstalli l\'app o cancelli i suoi dati si perdono, quindi tieni una copia degli originali anche altrove.','Staranno solo dentro FotoLuce, fuori dalle tue cartelle. Tieni una copia degli originali anche altrove.'),
('Quelle riservate in uno interno','Quelle riservate in uno interno'),('tutto sul telefono','tutto sul computer'),(', con l\'impronta come alternativa',''),('DNG del telefono','DNG dei telefoni'),
('Da scheda SD o chiavetta (copia nel telefono)','Da scheda SD, chiavetta o cartella (copia nel cat@logo)'),('Da uno ZIP, anche diviso in pezzi (copia nel telefono)','Da uno ZIP, anche diviso in pezzi (copia nel cat@logo)'),('Foto e video già nel telefono (senza copiarli)','Dalla cartella Immagini (senza copiarle)'),('File da un\'altra app o da Drive','File singoli'),
('lo spazio nel telefono è finito','lo spazio sul disco è finito'),('il telefono non me la lascia togliere da qui','il computer non me la lascia togliere da qui'),('scompattali prima con un\'altra app','scompattali prima con un altro programma'),('vanno scompattati prima con un\'altra app','vanno scompattati prima con un altro programma'),
('In Galleria','In Immagini'),('tornano visibili in Galleria','tornano nella cartella Foto del cat@logo'),('tornano in Galleria','tornano nella cartella Foto del cat@logo'),('Le rimetto in Galleria','Le rimetto nella cartella Foto'),('Le tolgo dalla Galleria','Le tolgo dalle cartelle'),('Originali rimasti in Galleria','Originali rimasti al loro posto'),('gli originali sono ancora visibili in Galleria','gli originali sono ancora nella loro cartella'),
('Manda con un\'altra app','Mostra il file'),('© 2026 Giuseppe Madonia\\n\\n','© 2026 Giuseppe Madonia\\n\\n'),('La scarica il browser. Quando ha finito, aprila per installarla sopra questa.','La scarica il browser. Quando ha finito, chiudi FotoLuce e installala sopra questa.'),
('La scarica il browser. Quando ha finito, aprila per installarla sopra questa: foto, cataloghi e regolazioni restano.','La scarica il browser. Quando ha finito, chiudi FotoLuce e installala sopra questa: foto, cataloghi e regolazioni restano.')]
FERMI=('«Apri un catalogo ricevuto»',)
def progetto(m):
    s=m[0]
    if re.fullmatch(r'"[a-z.|]*"',s) or any(x in s for x in FERMI): return s
    for a,b in (('cataloghi','progetti'),('Cataloghi','Progetti'),('catalogo','progetto'),('Catalogo','Progetto'),('cat@logo','catalogo')): s=s.replace(a,b)
    return s
def leggi(p): return open(p,encoding='utf-8').read()
def scrivi(p,t): os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'w',encoding='utf-8').write(t)
if os.path.isdir(FUORI+'/java'): shutil.rmtree(FUORI+'/java')
shutil.copytree(QUI+'/computer/src',FUORI+'/java')
for f in sorted(os.listdir(J)):
    n=f[:-5]
    if n in VIA: continue
    t=leggi(J+f)
    for a,b in TESTI: t=t.replace(a,b)
    # sul computer «catalogo» è quello su disco, come in Capture One: quelli che sul telefono sono cataloghi qui si chiamano progetti
    t=re.sub(r'"(?:[^"\\\n]|\\.)*"',progetto,t)
    t=re.sub(r'System\.loadLibrary\(("\w+")\)',r'Computer.libreria(\1)',t) # accanto al programma, non nelle cartelle del sistema
    scrivi(FUORI+'/java/it/pepperaw/'+f,t)
# la tabella dei colori e le misure restano quelle dell'app
def righe(f,*inizi):
    r=leggi(J+f).split('\n'); o=[]
    for i,n in inizi:
        k=[x for x,l in enumerate(r) if i in l]; assert k,(f,i); o+=r[k[0]:k[0]+n]
    return '\n'.join(o)
for f,s,x in (('Vivo','@@VIVO@@',righe('Vivo.java',('static synchronized int[] ordine()',1),('static byte[] tabella(',2))),('Rullino','@@RULLINO@@',righe('Rullino.java',('static int mezzo(',1),('static float esposizione(',2)))):
    p=FUORI+'/java/it/pepperaw/'+f+'.java'; t=leggi(p); assert s in t; scrivi(p,t.replace(s,x))
# i numeri delle risorse
R={}; n=1; b=A+'res/'
for d in sorted(os.listdir(b)):
    k=d.split('-')[0]
    for f in sorted(os.listdir(b+d)):
        if k=='values':
            for m in re.finditer(r'<(style|string|color|dimen|bool|integer)\s+name="([^"]+)"',leggi(b+d+'/'+f)): R.setdefault(m[1],set()).add(m[2].replace('.','_'))
        else: R.setdefault(k,set()).add(f.split('.')[0])
s='package it.pepperaw; public final class R {'; nomi=[]
for k in sorted(R):
    s+='public static final class %s {'%k
    for x in sorted(R[k]):
        s+='public static final int %s=%d;'%(x,n)
        if k=='drawable': nomi.append('case %d: return "%s";'%(n,x))
        n+=1
    s+='}'
scrivi(FUORI+'/java/it/pepperaw/R.java',s+' public static String nome(int r){ switch(r){ '+' '.join(nomi)+' } return null; } }\n')
P=FUORI+'/parti/'; os.makedirs(P+'icone',exist_ok=True); os.makedirs(P+'modelli',exist_ok=True)
for f in os.listdir(A+'res/drawable'): shutil.copy(A+'res/drawable/'+f,P+'icone/'+f)
from PIL import Image
for f in os.listdir(A+'assets'):
    if f.endswith('.webp'): Image.open(A+'assets/'+f).convert('RGB').save(P+'modelli/'+f,'JPEG',quality=95,subsampling=0)
    else: shutil.copy(A+'assets/'+f,P+'modelli/'+f)
g=leggi(QUI+'/app/build.gradle'); scrivi(P+'versione.txt',re.search(r"versionName '([^']+)'",g)[1]+' '+re.search(r'versionCode (\d+)',g)[1])
ic=Image.open(QUI+'/computer/icona.png')
for n in (32,64,256): ic.resize((n,n),Image.LANCZOS).save(P+'icona%d.png'%n)
ic.save(FUORI+'/icona.ico',sizes=[(16,16),(24,24),(32,32),(48,48),(64,64),(128,128),(256,256)]); ic.save(FUORI+'/icona.icns')
print('pronto:',len(os.listdir(FUORI+'/java/it/pepperaw')),'sorgenti,',len(nomi),'icone')
