# place.py <nb de personnages> : placement de toute l'equipe avant un combat
from fen import *
NB=int(sys.argv[1]); PREP=len(sys.argv)>2; DIR={15:1,14:3,-15:5,-14:7}; N={}
def niveau(g,v): http_('POST','/api/niveau',{'perso':g.moi,'niveau':v})
def monstres(L):
    v={}
    for x in L:
        if x.startswith('GM|'):
            for s in x[3:].split('|'):
                f=s[1:].split(';')
                if s[:1]=='+' and len(f)>5 and f[5].startswith('-3'): v[f[3]]=int(f[0])
    return v
def combat(cartes=(7411,7410,7409,7427,7443,7444,7395,7396,7412)):
    for m in cartes:
        _,_,L=tp(g,952,250); _,_,L=tp(g,m)
        for c in monstres(L).values():
            for dl in DIR:
                if not 0<c-dl<450: continue
                s,d,_=tp(g,m,c-dl)
                if s!=200: continue
                n=len(g.log); g.tx('GA001'+CH[DIR[dl]]+h(c)); time.sleep(1.5)
                if any(x.startswith('GJK') for x in g.log[n:]): return m,n
    return None,len(g.log)
def etatcombat(n):
    pos={}; morts=set()
    for x in g.log[n:]:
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
def jouer(n,maxi=60,agir=True,stop=None):
    vu=n; tours=[]; t0=time.time()
    while time.time()-t0<maxi:
        for i in range(vu,len(g.log)):
            x=g.log[i]; vu=i+1
            if x.startswith('GE'): return tours,'fin'
            if x.startswith('GTS'):
                q=int(x[3:].split('|')[0]); time.sleep(.3)
                if q in N:
                    tours.append((q,g.moi))
                    if stop and stop(tours): return tours,'stop'
                    pos,morts=etatcombat(n)
                    if agir and len(tours)>NB:
                        for mid,c in pos.items():
                            if mid<0 and mid not in morts:
                                for k in range(3): g.tx(f'GA300161;{c}'); time.sleep(.7)
                                break
                    k=len(g.log)
                    for z in range(20):
                        time.sleep(.5); g.tx('Gt'); [time.sleep(.1) for _ in range(25) if not any(y.startswith(('GTF','GE','GTS')) for y in g.log[k:])]
                        if any(y.startswith(('GTF','GE','GTS')) for y in g.log[k:]): break
        time.sleep(.05)
    return tours,'temps'

def soin():
    http_('POST','/api/energie',{'perso':g.moi}); http_('POST','/api/vie',{'perso':g.moi})
D={c:i for i,c in enumerate(CH)}
def departs(n):
    x=[x for x in g.log[n:] if x.startswith('GP')][0][2:].split('|'); t=x[int(x[2])]
    return [D[t[i]]*64+D[t[i+1]] for i in range(0,len(t),2)]
def cases(n,f=None):
    p={}
    for x in (f or g).log[n:]:
        if x.startswith('GM|'):
            for s in x[3:].split('|'):
                q=s[1:].split(';')
                if s[:1]=='+' and len(q)>5: p[int(q[3])]=int(q[0])
        if x.startswith('GIC|'):
            for s in x[4:].split('|'):
                q=s.split(';')
                if len(q)>1: p[int(q[0])]=int(q[1])
    return p
def clic(c,att=.45):
    k=len(g.log); t=time.time(); g.tx(f'Gp{c}')
    while time.time()-t<3 and not any(x.startswith('GIC') for x in g.log[k:]) and c not in cases(k and 0).values(): time.sleep(.02)
    if time.time()-t>.3: print('   lent',round(time.time()-t,2))
    time.sleep(att); return g.log[k:]
def anim(coupe):
    for i in list(N): 
        with open('/dev/null','w'): dire(g,'.jouer '+N[i]); time.sleep(.8); print(http_('POST','/api/animations',{'perso':g.moi,'sorts':coupe,'morts':coupe})[1].get('message'))
    dire(g,'.jouer Zpmeneur'); time.sleep(1)
def drapeau(c): k=len(g.log); g.tx(f'Gf{c}'); time.sleep(.5); return g.log[k:]
def libre(n,rang=0):
    p=set(cases(n).values()); l=[c for c in departs(n) if c not in p]; return l[rang] if len(l)>rang else None
def depart(n):
    """case de chacun selon le serveur : le GIC complet envoye juste avant GS"""
    k=next(i for i in range(n,len(g.log)) if g.log[i]=='GS'); 
    return next({int(s.split(';')[0]):int(s.split(';')[1]) for s in x[4:].split('|') if s} for x in reversed(g.log[n:k]) if x.startswith('GIC|') and x.count('|')>2),k
def debut(nom,n,prevu):
    g.att('GTL',12,n); time.sleep(.6); s,k=depart(n); verif(nom+' : cases du serveur = cases placees',all(s.get(i)==c for i,c in prevu.items() if i in s) and all(i in s for i in N),(s,prevu))
    a=[m for q,m in g.asks if q<=k+1]; b=[m for q,m in g.asks if q>k+1]; verif(nom+' : meneur affiche au debut',a[-1]==M and (not b or M in b),(a[-3:],b))
if PREP:
    sql("delete from world_players where name like 'Zp%'"); compte2('zun'); compte2('zami')
    g=entrer('Zpami',9,'zami'); niveau(g,200); g.close(); g=entrer('Zpmeneur',9); niveau(g,200); tp(g,7411)
    for i in range(NB-1): print(http_('POST','/api/heros-creer',{'perso':g.moi,'nom':'Zp'+'abcdefgh'[i]+'ros','classe':9,'sexe':0,'couleur1':-1,'couleur2':-1,'couleur3':-1,'appeler':True})[1].get('message')); time.sleep(.6)
    for i in range(NB-1): dire(g,'.jouer Zp'+'abcdefgh'[i]+'ros'); time.sleep(1); niveau(g,200)
    g.close(); time.sleep(2); sys.exit()
g=entrer('Zpmeneur',9); M=g.id; tp(g,7411)
n=0
m,n=combat(); verif('seul : combat',m)
if m:
    c0=cases(n)[M]; c=libre(n); r=clic(c); verif('seul : Gp comme avant',cases(n)[M]==c!=c0 and not any(x.startswith('ASK') for x in r) and not any('Place maintenant' in x for x in r),r)
    r=drapeau(c); verif('seul : drapeau comme avant',any(x.startswith('Gf') for x in r),r); g.tx('GQ'); time.sleep(3)
soin(); print(tp(g,7411)[:2]); time.sleep(1)
for i in range(NB-1):
    print([x[:60] for x in dire(g,'.connecter Zp'+'abcdefgh'[i]+'ros') if 'connect' in x])
for l in sql("select id,name from world_players where name like 'Zp%' order by id").split('\n'): N[int(l.split('\t')[0])]=l.split('\t')[1]
N.pop(int(sql("select id from world_players where name='Zpami'")),None)
dire(g,'.jouer Zpmeneur'); time.sleep(1.5); verif('equipe de %d'%NB,len(N)==NB and g.moi==M,N)
ORDRE=[M]+[i for i in N if i!=M]
def suivant(i): return ORDRE[(ORDRE.index(i)+1)%NB]
b=entrer('Zpami',9,'zami'); A=b.id
soin(); m,n=combat(); verif('combat 1',m)
time.sleep(1.8); p=cases(n); verif('tous entres',all(i in p for i in N),p); L=departs(n); print('cases de depart',len(L))
prevu={}
if NB<len(L):
    for i in ORDRE:
        c=libre(n); verif('fenetre sur '+N[i],g.moi==i,g.moi); r=clic(c); prevu[i]=c
        verif(N[i]+' place, main au suivant',cases(n)[i]==c and g.moi==suivant(i) and any('Place maintenant <b>'+N[suivant(i)] in x for x in r),(c,cases(n).get(i),g.moi,[x[:70] for x in r][:6]))
        q=[x for x in r if x.startswith('ASK')]; verif('un seul ASK, sorts et stats du suivant',len(q)==1 and any(x.startswith('SL') for x in r) and any(x.startswith('As') for x in r),len(q))
    time.sleep(.8); c=libre(n); v=cases(n)[M]; av=dict(cases(n)); g.tx(f'Gp{c}'); g.tx(f'Gp{c}'); time.sleep(.6); prevu[M]=c
    p=cases(n); verif('double clic : seul le premier bouge',p[M]==c and all(p[i]==av[i] for i in N if i!=M) and g.moi==ORDRE[1],(av,p,g.moi))
    x=ORDRE[-1]; r=drapeau(cases(n)[x]); verif('drapeau : choisit le heros',g.moi==x and cases(n)==p and not any(y.startswith('Gf') for y in r),(g.moi,[y[:50] for y in r]))
else:
    x=ORDRE[1]; p=cases(n); drapeau(p[x]); q=cases(n); verif('drapeau, plus de case libre : echange',q[M]==p[x] and q[x]==p[M],(p,q)); prevu=dict(q); x=ORDRE[-1]
r=dire(g,'.jouer '+N[x]); r=dire(g,'.jouer Zpmeneur'); verif('.jouer au placement',g.moi==M and any('Place maintenant' in y for y in r),[y[:60] for y in r])
time.sleep(.5); y=ORDRE[1]; p=cases(n); r=clic(p[y]); q=cases(n); verif('case occupee par un des siens : echange',q[M]==p[y] and q[y]==p[M] and g.moi==y,(p,q)); prevu.update({M:q[M],y:q[y]})
r=clic(5); verif('hors des cases de depart : refuse',cases(n)==q and g.moi==y,r)
s,d=http_('GET',f'/api/heros?perso={g.moi}'); verif('menu : placement',d.get('placement') is True,d); s,t=menu(g,'placer',N[x]); verif('menu : Placer',s==200 and g.moi==x,(s,t)); s,t=menu(g,'placer','Zpami'); verif('menu : ami refuse',s==409,(s,t))
s,t=menu(g,'deconnecter',N[y]); verif('menu : retirer refuse en combat',s==409,(s,t))
if NB<len(L):
    mid=N and M; tp(b,m); k=len(b.log); f=[y for y in b.log if y.startswith('Gc+')][-1][3:].split(';')[0]; b.tx(f'GA903{f};{M}'); time.sleep(1.5); pa=cases(n).get(A); verif('ami entre',pa is not None,[y[:60] for y in b.log[k:]][:8])
    if pa:
        av=dict(cases(n)); r=clic(pa); verif('case de l ami : rien ne bouge',cases(n)==av and g.moi==x,r); r=drapeau(pa); verif('drapeau sur l ami : drapeau normal',any(y.startswith('Gf') for y in r) and g.moi==x,[y[:50] for y in r])
        k=len(b.log); b.tx(f'Gp{av[M]}'); time.sleep(.5); verif('l ami ne bouge pas mes personnages',cases(n)==av and g.moi==x); c=libre(n)
        if c: b.tx(f'Gp{c}'); time.sleep(.5); verif('l ami se place',cases(n)[A]==c and g.moi==x)
        prevu[A]=cases(n)[A]; b.tx('GR1'); time.sleep(.3)
g.tx('GR1'); time.sleep(.2); verif('Pret : meneur affiche',g.moi==M,g.moi); av=cases(n); g.tx(f'Gp{libre(n) or 0}'); time.sleep(.3); verif('pret : plus de deplacement',cases(n)==av)
debut('combat 1',n,prevu)
if A in prevu: threading.Thread(target=lambda:[(time.sleep(.6),b.tx('Gt')) for _ in range(300) if not b.fin],daemon=True).start()
t,f=jouer(n,400); verif('combat 1 joue jusqu au bout',f=='fin' and t and all(a==c for a,c in t),(f,len(t),[z for z in t if z[0]!=z[1]][:5])); verif('tout le monde a joue',NB>3 or set(a for a,c in t)==set(N),len(set(a for a,c in t)))
time.sleep(3); verif('fin : meneur, carte',g.moi==M); b.close(); anim(True)
soin(); time.sleep(1); m,n=combat(); verif('combat 2 (sans Pret)',m)
if m:
    time.sleep(1.8); prevu={}
    for i in ORDRE[:2]:
        c=libre(n)
        if c: clic(c); prevu[i]=c
    if not prevu: dire(g,'.jouer '+N[ORDRE[1]])
    verif('un heros est affiche',g.moi!=M,g.moi); g.att('GTL',60,n); debut('combat 2, temps ecoule',n,prevu)
    t,f=jouer(n,120,False,lambda t:len(t)>=NB+1); verif('combat 2 : tours normaux',f in('stop','fin') and all(a==c for a,c in t),(f,t)); g.tx('GQ'); time.sleep(4); verif('abandon : meneur',g.moi==M)
soin(); m,n=combat(); verif('combat 3 (coupure)',m)
if m:
    time.sleep(1.8); c=libre(n); prevu={}
    if c: clic(c); prevu[M]=c
    else: dire(g,'.jouer '+N[ORDRE[1]])
    verif('un heros est affiche',g.moi!=M,g.moi); g.close(); time.sleep(3); g=entrer('Zpmeneur',9); time.sleep(1); verif('retour au placement avec le principal',g.moi==M and any(x.startswith('GJK2') for x in g.log) and any(x.startswith('GP') for x in g.log),(g.moi,[x[:40] for x in g.log][-12:]))
    p=cases(0); verif('cases gardees',all(p.get(i)==c for i,c in prevu.items()) and all(i in p for i in N),p); c=libre(0)
    if c: clic(c); prevu[M]=c; verif('placement repris',cases(0)[M]==c and g.moi==ORDRE[1],g.moi)
    g.tx('GR1'); debut('combat 3',0,prevu); t,f=jouer(0,400); verif('combat 3 joue',f=='fin' and all(a==c for a,c in t),(f,len(t))); time.sleep(3); verif('fin 3 : meneur',g.moi==M)
soin(); m,n=combat(); verif('combat 4 (coupure sans retour immediat)',m)
if m:
    time.sleep(1.8); dire(g,'.jouer '+N[ORDRE[1]]); g.close(); time.sleep(52); g=entrer('Zpmeneur',9); time.sleep(1); t,f=jouer(0,400); verif('combat parti sans moi, repris',f=='fin' and any(a==c for a,c in t),(f,len(t),t[:4])); time.sleep(3)
s,t=menu(g,'placer',N[ORDRE[1]]); verif('hors combat : Placer refuse',s==409,(s,t))
s,t=menu(g,'deconnecter','tous'); verif('tous partis',s==200,(s,t)); g.close(); time.sleep(2); l=sql('select sum(logged) from world_players'); verif('personne en ligne',l=='0',l)
print(bot.OK,'ok',bot.KO,'echecs')
