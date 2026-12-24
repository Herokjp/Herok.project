"""Parcourt chaque donjon, normal et court, avec les vrais scripts Lua et les choix du vrai module Java (DonjonsVerif) :
victoire -> teleportation, sinon passage a pied (case atteignable) ou PNJ. Finit au boss puis dehors.
parcours.py <scripts decompresses> <sortie de DonjonsVerif>"""
from table import *
w=Monde(sys.argv[1]); w.L.execute("MODE={tout=true}")
P={};RR=defaultdict(dict)
for l in open(sys.argv[2],encoding='utf8'):
    f=l.rstrip('\n').split('\t')
    if f[0]=='P': P[int(f[1]),f[2]]=(int(f[3]),int(f[4]),f[5])
    else: RR[int(f[1])][int(f[2]),int(f[3])]=(int(f[4]),int(f[5]))
KO=[]; nb=0
@functools.lru_cache(None)
def zone(m,c): return w.zone(m,c)
def sorties(m,c,rang,special):
    """destinations demandees par les scripts depuis la carte m, le personnage etant sur la case c"""
    d=w.maps[m]; g=[x for x in A.get(m,[]) if x[0]=='combat']
    if g:
        if m==8545: return [('victoire',*((8543,403) if special==0 else (8547,393)))]
        if len(g)!=1: KO.append((m,'plusieurs fins de combat'))
        return [('victoire',g[0][2],g[0][3])]
    z=zone(m,c)
    r=[('a pied',dm,dc) for t,cc,dm,dc in A.get(m,[]) if t=='pied' and cc in z]
    return r+[('PNJ',dm,dc) for t,cc,dm,dc in A.get(m,[]) if t.startswith('pnj')]
def suivre(nom,suite,n,choix):
    """rend les cartes combattues ; suite = [(cartes, force, libre)]"""
    global nb
    rang={}
    for i,(ms,f,_) in enumerate(suite):
        for m in ms: rang[m]=i
    m=suite[0][0][choix%len(suite[0][0])]; c=CELL[m]; vu=[];comb=[];passages=0;special=0
    for _ in range(60):
        nb+=1
        if not w.libre(m,c): KO.append((nom,n,m,c,'arrivee non praticable')); return comb
        z=zone(m,c)
        if len(z)<4: KO.append((nom,n,m,c,'arrivee enfermee',len(z)))
        if R[m]['fe']:
            comb.append(m)
            gc=[x[1] for x in w.maps[m].staticGroups.values() if isinstance(x[1],int) and x[1]>0] # 8545 : une moitie de salle par groupe
            if gc and not any(abs(g-y) in(0,14,15) for y in z for g in gc): KO.append((nom,n,m,c,'monstres hors d atteinte',gc))
        if rang.get(m)==len(suite)-1:
            s=sorties(m,c,rang,special)
            if not s: KO.append((nom,n,m,'boss sans issue')); return comb
            _,dm,dc=s[0]; 
            if RR[n].get((m,dm)): KO.append((nom,n,m,'sortie detournee'))
            if not w.libre(dm,dc): KO.append((nom,n,dm,dc,'sortie non praticable'))
            return comb,dm
        s=sorties(m,c,rang,special)
        if m==8545: special=1
        # avancer : la sortie qui mene le plus loin sans sauter une etape gardee ; les cartes hors table (trous, detours) sont ignorees
        av=[(rang[dm],h,dm,dc) for h,dm,dc in s if dm in rang and (rang[dm]>rang[m] or m in(8545,8546))]
        if not av: # labyrinthe hors table : a pied jusqu'a la prochaine salle de la suite
            f=deque((dm,dc) for _,dm,dc in s if dm not in rang); vus=set(f)
            while f and not av:
                a,b=f.popleft()
                for h,dm,dc in sorties(a,b,rang,0):
                    if rang.get(dm,-1)>rang[m]: av=[(rang[dm],'labyrinthe',dm,dc)]; break
                    if dm not in rang and (dm,dc) not in vus: vus.add((dm,dc)); f.append((dm,dc))
            if av: m,c=av[0][2:]; continue
        if not av:
            KO.append((nom,n,m,c,'aucune sortie vers la suite',s[:5])); return comb
        ordre=sorted(set(av)); h=ordre[choix%len(ordre)] if len({x[0] for x in ordre})==1 else ordre[0]
        dm,dc=h[2],h[3]; t=RR[n].get((m,dm)) if n else None
        if m==8545: t=None
        vu.append((m,h[1])); m,c=t or (dm,dc)
    KO.append((nom,n,'boucle',vu[-6:])); return comb
CELL={}; S={}
for l in open('/home/claude/dev/donjons-courts/jeu/src/resources/module/donjons.txt',encoding='utf8'):
    if l.startswith('#'): continue
    n,s=l.rstrip().split(' | '); q=[]
    for t in s.split():
        b,f=t.lstrip('!~').split('='); ms=[]
        for x in b.split('/'):
            a,cc=x.split(':'); CELL[int(a)]=int(cc); ms.append(int(a))
        q.append((ms,int(f),t[0]))
    S[n]=q
# on ne sort jamais d'un combat a pied vers l'avant : aucune salle gardee ne peut etre evitee
for n in RR:
    for (de,vers),(m,c) in RR[n].items():
        if R[de]['fe'] and any(x[0]=='pied' and x[2]==vers for x in A.get(de,[])): KO.append(('raccourci a pied',n,de,vers,m))
for (n,de,vers),(m,c) in [((n,*k),v) for n in RR for k,v in RR[n].items()]:
    if not w.libre(m,c): KO.append(('redirection',n,de,vers,m,c,'non praticable'))
if __name__=='__main__':
    print('| Donjon | Salles avant | Salles après | Salles gardées (cartes) | XP des monstres gardée |'); print('|---|---|---|---|---|')
    for nom,q in S.items():
        tot=sum(f>0 for _,f,_ in q)
        for choix in range(4):
            a=suivre(nom,q,0,choix)
            if len(a)!=2 : KO.append((nom,'normal pas fini',a)); continue
            if len(a[0])!=tot: KO.append((nom,'normal',a[0],tot))
            for n in range(2,11):
                b=suivre(nom,q,n,choix)
                if len(b)!=2: KO.append((nom,n,'court pas fini',b)); continue
                p=P.get((n,nom)); att=p[0] if p else tot
                if len(b[0])!=att or b[1]!=a[1]: KO.append((nom,n,'attendu',att,b,a[1]))
                if p:
                    voulues=[x.split('/') for x in p[2].split(',') if x[0]!='!']
                    if any(str(m) not in v for m,v in zip(b[0],voulues)): KO.append((nom,n,'salles',b[0],voulues))
                if n==4 and choix==0:
                    F={m:f for ms,f,_ in q for m in ms}
                    print('|',nom,'|',tot,'|',len(b[0]),'|',', '.join(map(str,b[0])) if p else 'inchangé','|',f'{100*sum(F[m] for m in b[0])/sum(F[m] for m in a[0]):.0f} % |')
    print(nb,'arrivees verifiees ;',len(KO),'defauts'); [print('KO',k) for k in KO[:40]]
