# Dal rapporto del Mac quando il programma si chiude di colpo: dove era il filo che e' caduto.
import json,sys
t=open(sys.argv[1]).read(); t=t[t.index('\n')+1:]; d=json.loads(t); print('crollo:',d.get('exception'),d.get('termination'),d.get('asi'))
i=d.get('usedImages',[])
for h in d['threads']:
    if h.get('triggered'):
        print('filo',h.get('name'))
        for f in h['frames'][:30]: print('  ',i[f['imageIndex']].get('name'),f.get('symbol'),f.get('symbolLocation'),f.get('imageOffset'))
