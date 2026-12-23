from fen import *
import os,signal
ROM=['','Tier I','Tier II','Tier III','Tier IV','Tier V']
E='/home/claude/env-menus'
def srv(a): subprocess.run([E+'/srv.sh',a],capture_output=True); bot.JET=None
def jeu_(q): return sql(q,'starloco_game')
def lignes(q): return [l.split('\t') for l in sql(q).split('\n') if l]
def tx(g,m,t=.6):
    n=len(g.log); g.tx(m); time.sleep(t); return g.log[n:]
def stats(t):
    d={}
    for e in t.split(','):
        f=e.split('#')
        if len(f)>1: d[int(f[0],16)]=f[4] if int(f[0],16)==990 else int(f[1] or '0',16)
    return d
def bag(g):
    d={}
    def aj(t):
        for e in t.split(';'):
            f=e.split('~')
            if len(f)>=5: d[int(f[0],16)]=[int(f[1],16),int(f[2],16),int(f[3],16) if f[3] else -1,stats(f[4])]
    L=list(g.log)
    for m in L[max(i for i,m in enumerate(L) if m.startswith('ASK|')):]:
        if m.startswith('ASK|'): d.clear(); aj(m.split('|')[10])
        elif m.startswith('OAKO'): aj(m[4:].lstrip('O'))
        elif m.startswith('OCO'): aj(m[3:])
        elif m.startswith('OQ'):
            i,q=m[2:].split('|')[:2]
            if int(i) in d: d[int(i)][1]=int(q)
        elif m.startswith('OM'):
            f=m[2:].split('|')
            if f[0].isdigit() and int(f[0]) in d: d[int(f[0])][2]=int(f[1]) if len(f)>1 and f[1] else -1
        elif re.match(r'OR\d+$',m): d.pop(int(m[2:]),None)
    return d
def tier(o): return ROM.index(o[3].get(990,'Tier I'))
def cpt(g,t): # {tier: quantite} vu par le client
    r={}
    for o in bag(g).values():
        if o[0]==t: r[tier(o)]=r.get(tier(o),0)+o[1]
    return r
def obj(g,t,ti=None,pos=None): return next((i for i,o in bag(g).items() if o[0]==t and (ti is None or tier(o)==ti) and (pos is None or o[2]==pos)),None)
def base(t): # tout ce qui est possede, en base, en « equivalent tier 1 » (3 par tier) + doublons de reference
    refs=[]
    for o in lignes("select objets from world_players"): refs+=[x for x in (o[0] if o else '').split('|') if x and x!='NULL']
    refs+=[x for o in lignes("select objets from module_coffre") for x in (o[0] if o else '').split('|') if x]
    for l in jeu_("select * from banks").split('\n'):
        refs+=[x for x in (l.split('\t')[-1] if l else '').split('|') if x.isdigit()]
    dbl=len(refs)-len(set(refs)); n={1:0,2:0,3:0}
    if refs:
        for i,q,s in lignes(f"select id,quantity,stats from world_objects where template={t} and id in ({','.join(set(refs))})"):
            m=re.search(r'3de#[^,]*(Tier [IV]+)',s); n[ROM.index(m.group(1)) if m else 1]+=int(q)
    return n,dbl
def eq(n): return n[1]+3*n[2]+9*n[3]
def msg(r): return ' '.join(re.sub('<[^>]+>','',x) for x in r if x.startswith(('cs','Im','cMK')))
def kam(g): return etat(g)['kamas']
def donne(g,t,q,parfait=True):
    s,d=http_('POST','/api/objet',{'perso':g.moi,'id':t,'quantite':q,'parfait':parfait}); time.sleep(.3); assert s==200,d
def sauver(): http_('POST','/api/sauver',{}); time.sleep(.5)
def fus(g,t,ti,conf=''): return http_('POST','/api/fusion',{'perso':g.moi,'modele':t,'tier':ti,'confirmation':conf})
def carac(g):
    n=len(g.log); http_('POST','/api/vie',{'perso':g.moi}); http_('POST','/api/points-sorts',{'perso':g.moi,'points':1}); time.sleep(.4)
    a=[m for m in g.log if m.startswith('As')][-1][2:].split('|')
    return {k:int(a[i].split(',')[1]) for k,i in {118:11,125:12,124:13,123:14,119:15,126:16}.items()}
def fini(): print(bot.OK,'ok',bot.KO,'echecs',flush=True)
