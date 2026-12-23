# TOUS les objets proposes : donner, controler le paquet, detruire ; un lot est garde pour la reconnexion
import sys; sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
import bot,random,collections
from concurrent.futures import ThreadPoolExecutor
g=jeu('Testdeux',11); tous=[]; d=0
while True:
    r=http_('GET',f'/api/objets?debut={d}')[1]; tous+=r['objets']; d+=60
    if d>=r['total']: break
print(len(tous),flush=True); bad=[]; t=time.time(); garde=set(); recus=0
random.seed(7); random.shuffle(tous); ex=ThreadPoolExecutor(6)
def don(a): k,o=a; return o,http_('POST','/api/objet',{'perso':g.id,'id':o['id'],'quantite':1,'parfait':bool(k%2)})
for deb in range(0,len(tous),60):
    g.log.clear(); lot=list(enumerate(tous[deb:deb+60],deb)); res=list(ex.map(don,lot)); time.sleep(.1)
    for o,(s,d) in res:
        if s!=200: bad.append((o['type'],o['nom'],o['id'],s,d['message'][:60]))
        elif len(garde)<1500 and o['pods']<=3: garde.add(o['id'])
    for m in list(g.log):
        if m.startswith('OAKO'):
            recus+=1; f=m[4:].split('~')
            if int(f[1],16) not in garde: g.tx('Od%d|1'%int(f[0],16))
    if deb%1500==0: print(deb,round(time.time()-t),etat(g)['pods'],flush=True)
print(len(bad),'refus',recus,'recus',round(time.time()-t),'s'); print(collections.Counter((b[3],b[4]) for b in bad)); print(bad)
time.sleep(1); g.close(); time.sleep(4); g=jeu('Testdeux',11); ids={int(x.split('~')[1],16) for x in g.ask.split('|')[-1].split(';') if x.count('~')>3}
verif('lot present apres reconnexion',garde<=ids,(len(garde),len(ids),list(garde-ids)[:10]))
