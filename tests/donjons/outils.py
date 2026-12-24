# outils.py : entrer dans une salle, combattre, suivre les cartes. Banc : tests/donjons/banc.sh
import sys; sys.path[:0]=['/home/claude/env-donjons/t-tiers']
import os; os.environ['MJ']='1'
from tt import *
DIR={15:1,14:3,-15:5,-14:7}
SCR='/home/claude/dc/out/'
import pickle
A,_,_=pickle.load(open(SCR+'graphe.pkl','rb'))
def ici(g): return next((x['carte'] for x in http_('GET','/api/etat')[1]['persos'] if x['id']==g.moi),None)
for c in ("zun","zdeux"): compte2(c)
def fort(*noms,compte='zun',faible=False):
    """personnages niveau 200, tres forts ; le serveur garde les fiches en memoire : on ecrit en base serveur arrete"""
    for nom in noms:
        if sql(f"select count(*) from world_players where name='{nom}'")=='0':
            g=entrer(nom,9,compte); http_('POST','/api/niveau',{'perso':g.moi,'niveau':1 if faible else 200}); time.sleep(.5); g.close(); time.sleep(2)
    v=0 if faible else 12000; srv('stop')
    for nom in noms: sql(f"update world_players set vitalite={v*5},intelligence={v},agilite={v},`force`={v},chance={v},sagesse=0,energy=10000,pdvper=100,xp=if({v},7407232000,0),level=if({v},199,1) where name='{nom}'")
    srv('start')
def monstres(L):
    v={}
    for x in L:
        if x.startswith('GM|'):
            for s in x[3:].split('|'):
                f=s[1:].split(';')
                if s[:1]=='+' and len(f)>5 and f[5].startswith('-3'): v[f[3]]=(int(f[0]),f[4])
                if s[:1]=='-' and s[1:] in v: v.pop(s[1:])
    return v
def engager(g):
    """se poser a cote du groupe de la salle et marcher dessus"""
    m=ici(g); d=max((i for i,x in enumerate(g.log) if x.startswith('GDM|')),default=0); L=[]
    for _ in range(20):
        L=list(monstres(g.log[d:]).values())
        if L: break
        time.sleep(.5)
    for c,_n in L:
        for dl in DIR:
            if not 0<c-dl<700: continue
            s,r=http_('POST','/api/teleport',{'perso':g.moi,'carte':m,'cellule':c-dl}); time.sleep(.5)
            if any(x.startswith('GJK') for x in g.log[d:]): return d
            if s!=200: continue
            n=len(g.log); g.tx('GA001'+CH[DIR[dl]]+h(c))
            if g.att('GJK',2.5,n): return n
    return None
def console(g,t): g.tx('BA'+t)
def carte_apres(g,n,t=12):
    f=time.time()+t
    while time.time()<f:
        l=[x for x in g.log[n:] if x.startswith('GDM|')]
        if l and g.pos>=len(g.log)-1: time.sleep(.8); return [int(x.split('|')[1]) for x in g.log[n:] if x.startswith('GDM|')]
        time.sleep(.1)
    return []
def vaincre(g,camp=1):
    """combat declenche normalement, fini par la console (les monstres meurent d'un coup) ; rend la carte d'arrivee"""
    n=engager(g)
    if n is None: return None
    time.sleep(.5); g.tx('GR1'); g.att('GTS',10,n); time.sleep(.5); k=len(g.log); console(g,f'ENDFIGHT {camp}')
    if not g.att('GE',10,k): return 'pas de fin'
    carte_apres(g,k); time.sleep(.7); return ici(g)
def parler(g,npc_gab,rep):
    d=max(i for i,x in enumerate(g.log) if x.startswith('GDM|')); i=None
    for x in g.log[d:]:
        if x.startswith('GM|'):
            for s in x[3:].split('|'):
                f=s[1:].split(';')
                if len(f)>5 and f[5]=='-4' and f[4]==str(npc_gab): i=f[3]
    n=len(g.log); g.tx(f'DC{i}'); q=g.att('DQ',5,n); k=len(g.log); g.tx(f'DR{q[2:].split("|")[0].split(";")[0] if q else 0}|{rep}'); time.sleep(1.5); return ici(g),i,q
def marcher(g,vers):
    """prendre a pied, depuis la carte, un passage vers « vers »"""
    m=ici(g); n0=len(g.log)
    for t,c,dm,dc in A[m]:
        if t!='pied' or dm!=vers: continue
        for dl in DIR:
            if not 0<c-dl<700: continue
            s,_=http_('POST','/api/teleport',{'perso':g.moi,'carte':m,'cellule':c-dl}); time.sleep(.4)
            if s!=200: continue
            g.tx('GA001'+CH[DIR[dl]]+h(c)); time.sleep(1.8)
            if ici(g)!=m or any(x.startswith('GDM|') for x in g.log[n0:]): return ici(g)
    return m
def phrases(g,n=0): return [re.sub('<[^>]+>','',x) for x in g.log[n:] if 'onjon court' in x]
