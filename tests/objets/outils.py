import sys,threading; sys.path[:0]=['/home/claude/env-objets/t-tiers']
from tt import *
def post(g,p,**k): s,d=http_('POST','/api/objets-'+p,{'perso':g.moi,**k}); time.sleep(.3); return s,(d.get('message') if isinstance(d,dict) else d)
def fiche(g,id=None,guid=None): return http_('GET','/api/objets-fiche?perso=%d&%s'%(g.moi,f'guid={guid}' if guid else f'id={id}'))[1]
def corps(g,id,**k): # la fiche actuelle, renvoyee avec quelques valeurs changees
    f=fiche(g,id); c=dict(id=id,effets=f['effets'],niveau=f['niveau'],pods=f['pods'],prix=f['prix'],arme=f['arme'] or None,sansConditions=f['sansConditions'],exemplaires=False,parfait=False); c.update(k); return c
def modele(g,id,**k): return post(g,'modele',**corps(g,id,**k))
def le(g,t,pos=None): i=obj(g,t,None,pos); return (i,bag(g)[i]) if i else (None,None)
def As(g): # derniere fiche de personnage recue : vie max, PA, PM, stats de l'equipement
    n=len(g.log); http_('POST','/api/points-sorts',{'perso':g.moi,'points':1}); time.sleep(.4); a=[m for m in g.log[n:] if m.startswith('As')][-1][2:].split('|')
    e=lambda i: int(a[i].split(',')[1]); return dict(vie=int(a[5].split(',')[1]),pa=e(9),pm=e(10),fo=e(11),vi=e(12),po=e(17),ini=int(a[7]),pp=int(a[8]))
def equiper(g,i,pos): return tx(g,f'OM{i}|{pos}',.6)
def nu(st): return {k:v for k,v in st.items() if k!=990}
def ligne_(guid): return sql(f'select quantity,position,stats from world_objects where id={guid}').split('\t')
