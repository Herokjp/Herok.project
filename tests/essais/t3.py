import sys; sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
import bot,random,threading
random.seed(4)
g=jeu('Testdeux',11); print('perso',g.id)
def tp(**k): 
    n=len(g.log); r=http_('POST','/api/teleport',{'perso':g.id,**k}); g.tx('GI'); time.sleep(.25); return r,g.log[n:]
# tous les lieux
cat=http_('GET','/api/catalogue')[1]; rate=[]
for l in cat['lieux']:
    (s,d),recu=tp(lieu=l['cle']); e=etat(g)
    if s!=200 or e['carte']!=l['carte'] or e['cellule']!=l['cellule'] or not any(m.startswith('GDM|%d|'%l['carte']) or m.startswith('GM|') for m in recu): rate.append((l['cle'],s,d,e['carte'],e['cellule'],e['occupe']))
verif('%d lieux atteints'%len(cat['lieux']),not rate,rate)
# dialogue PNJ
tp(carte=7411); n=[m for m in g.log if m.startswith('GM|') and ';537;-4' in m]; pid=re.search(r'\|\+350;1;[^;]*;(-\d+);537',n[-1]) if n else None
print(n[-1][:150] if n else None)
if pid:
    g.tx('DC'+pid.group(1)); time.sleep(.4); s,d=http_('POST','/api/teleport',{'perso':g.id,'carte':4263}); verif('fenetre ouverte refuse',s==409 and 'fenêtre' in d['message'],d)
    s,d=http_('POST','/api/objet',{'perso':g.id,'id':303,'quantite':1}); verif('objet refuse aussi',s==409,d)
    g.tx('DV'); time.sleep(.4); s,d=http_('POST','/api/kamas',{'perso':g.id,'montant':5}); verif('fenetre fermee accepte',s==200,d)
# marche
def h(c): return CH[c//64]+CH[c%64]
DIR={15:1,14:3,-15:5,-14:7}
def marche(dep,delta): g.tx('GA001'+CH[DIR[delta]]+h(dep+delta*2))
e=etat(g); ok=False
for delta in DIR:
    n=len(g.log); marche(e['cellule'],delta); time.sleep(.4)
    m=[x for x in g.log[n:] if x.startswith('GA0;1;')]
    if m: ok=True; print('en marche',m[0]); break
if ok:
    ident=m[0].split(';')[0][2:]
    # l'accuse arrive 1,5 s apres : le menu attend puis teleporte
    threading.Timer(1.5,lambda:g.tx('GKK0')).start(); t=time.time(); s,d=http_('POST','/api/teleport',{'perso':g.id,'carte':4263}); verif('TP en marche attend l arrivee',s==200 and time.time()-t>1.3,(d,round(time.time()-t,1)))
    g.tx('GI'); time.sleep(.3); verif('position juste',etat(g)['carte']==4263,etat(g)['cellule'])
    tp(carte=7411); e=etat(g); marche(e['cellule'],delta); time.sleep(.3); t=time.time(); s,d=http_('POST','/api/teleport',{'perso':g.id,'carte':4263}); print('marche sans fin',s,d,round(time.time()-t,1))
    time.sleep(8); s,d=http_('POST','/api/teleport',{'perso':g.id,'carte':4263}); verif('marche bloquee : debloquee apres 15 s',s==200,d); g.tx('GI'); g.tx('GKK0'); time.sleep(.4); verif('accuse tardif sans effet',etat(g)['carte']==4263)
# combat : se poser a cote d'un groupe et marcher dessus
fini=False
for carte in [1856,951,4739,1242,935,2191,8467,749,1298,1130]:
    n=len(g.log); tp(carte=carte); time.sleep(.3)
    for mob in re.findall(r'\|\+(\d+);\d+;[^;]*;-\d+;[^;]*;-3;',' '.join(g.log[n:])):
        c=int(mob)
        for delta in DIR:
            (s,d),_=tp(carte=carte,cellule=c-delta)
            if s!=200: continue
            g.tx('GA001'+CH[DIR[delta]]+h(c)); time.sleep(.4); g.tx('GKK0'); time.sleep(.8)
            if 'combat' in etat(g)['occupe']: fini=True; break
        if fini: break
    if fini: break
print('combat',fini)
if fini:
    for p,c in [('/api/teleport',{'carte':7411}),('/api/objet',{'id':303,'quantite':1}),('/api/kamas',{'montant':1}),('/api/niveau',{'niveau':50}),('/api/vie',{})]:
        s,d=http_('POST',p,{'perso':g.id,**c}); verif('combat refuse '+p,s==409 and 'combat' in d['message'],d)
    g.tx('GQ'); time.sleep(1); print(etat(g)['occupe'],etat(g)['energie'],etat(g)['carte'])
    s,d=http_('POST','/api/energie',{'perso':g.id}); print('energie',s,d); s,d=http_('POST','/api/vie',{'perso':g.id}); print('vie',s,d,etat(g)['vie'])
print(bot.OK,'ok',bot.KO,'echecs')
