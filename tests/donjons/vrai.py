# vrai.py <donjon> <seul|heros> : vrais combats jusqu'au bout, sorts lances par le personnage
from outils import *
import outils
P={}
for l in open(SCR+'plans.tsv',encoding='utf8'):
    f=l.rstrip('\n').split('\t')
    if f[:2]==['P','4']: P[f[2]]=(f[5].split(','),f[3],f[4])
def etatcombat(L):
    pos={}; morts=set()
    for x in L:
        if x.startswith('GM|'):
            for s in x[3:].split('|'):
                f=s[1:].split(';')
                if s[:1]=='+' and len(f)>5: pos[int(f[3])]=int(f[0])
        if x.startswith('GTM|'):
            for s in x[4:].split('|'):
                f=s.split(';')
                if len(f)>1 and f[1]=='1': morts.add(int(f[0]))
                elif len(f)>5 and f[5]: pos[int(f[0])]=int(f[5])
    return pos,morts
def gagner(g,eux,maxi=400,joue=True):
    """vrai combat : fleche magique sur chaque monstre, tour apres tour ; rend carte d'arrivee, nombre de monstres, xp"""
    n=engager(g)
    if n is None: return None,0,'pas de combat'
    time.sleep(1); g.tx('GR1'); g.att('GTL',10,n); vu=n; t0=time.time(); sorts=0; tours=0
    while time.time()-t0<maxi:
        for i in range(vu,len(g.log)):
            x=g.log[i]; vu=i+1
            if x.startswith('GE'):
                pos,_=etatcombat(g.log[n:i]); carte_apres(g,i); time.sleep(1.2); return ici(g),sum(1 for q in pos if q<0),f'{sorts} sorts, {tours} tours'
            if x.startswith('GTS') and int(x[3:].split('|')[0]) in eux:
                tours+=1; time.sleep(.15)
                if joue:
                    pos,morts=etatcombat(g.log[n:])
                    for mid,c in list(pos.items()):
                        if mid<0 and mid not in morts and not any(y.startswith('GE') for y in g.log[i:]):
                            k=len(g.log); g.tx(f'GA300161;{c}'); sorts+=1; g.att(('GAF','GA;0'),1.2,k); time.sleep(.25)
                k=len(g.log)
                for z in range(12):
                    if any(y.startswith(('GTF','GE','GTS')) for y in g.log[k:]): break
                    g.tx('Gt'); [time.sleep(.05) for _ in range(20) if not any(y.startswith(('GTF','GE','GTS')) for y in g.log[k:])]
        time.sleep(.03)
    return None,0,'temps'
def partie(nom,avec,entrer_donjon):
    fort('Zfort','Zfortb')
    g=entrer('Zfort')
    for q in dict.fromkeys((g.moi,)): http_('POST','/api/animations',{'perso':q,'sorts':True,'morts':True})
    eux={g.moi}
    if avec:
        tp(g,952,250); s,m=menu(g,'connecter','Zfortb'); H=int(sql("select id from world_players where name='Zfortb'")); eux.add(H); verif('heros connecte',s==200,m)
    d,av,ap=P[nom]; k=len(g.log); m=entrer_donjon(g)
    vues=[m]; verif('entree, premiere salle',str(m) in d[0],(m,d)); verif('message',phrases(g,k)==[f'cs<b></b>Donjon court : {av} salles sur {ap}.'] or any(f'Donjon court : {av} salles sur {ap}.' in x for x in phrases(g,k)),phrases(g,k))
    for i,x in enumerate(d):
        if x[0]=='!':
            v=marcher(g,next(dm for t,a,dm,dc in A[vues[-1]] if t=='pied' and str(dm) in ','.join(d))) if any(t=='pied' for t,*_ in A[vues[-1]]) else None
            vues.append(v); continue
        t0=time.time(); v,nb,info=gagner(g,eux); vues.append(v)
        http_('POST','/api/sauver',{}); time.sleep(.5); cartes=[int(carte(q)) for q in eux]
        verif(f'{nom} salle {vues[-2]} : {nb} monstres, {info}, {time.time()-t0:.0f} s',v is not None and set(cartes)=={v},(v,cartes))
        if v is None: break
        http_('POST','/api/vie',{'perso':g.moi})
    att=[x.lstrip('!').split('/') for x in d]
    verif(f'{nom} : suite des salles',len(vues)==len(d)+1 and all(str(a) in b for a,b in zip(vues,att)) and str(vues[-1]) not in sum(att,[]),vues)
    return g,eux
