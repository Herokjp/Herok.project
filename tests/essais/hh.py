from fen import *
compte2('zun'); compte2('zdeux'); g=entrer('Herotrois',9,'zdeux'); http_('POST','/api/niveau',{'perso':g.moi,'niveau':200}); g.close(); time.sleep(1)
g=entrer('Herodeux',9); http_('POST','/api/niveau',{'perso':g.moi,'niveau':200}); H2=g.id; g.close(); time.sleep(1.5)
g=entrer('Heroun',9); H1=g.id; http_('POST','/api/niveau',{'perso':g.moi,'niveau':200}); H3=int(sql("select id from world_players where name='Herotrois'"))
N={H1:'Heroun',H2:'Herodeux',H3:'Herotrois'}; DIR={15:1,14:3,-15:5,-14:7}
r=dire(g,'.heros'); verif('.heros',any('Herodeux' in x and 'Herotrois' in x for x in r),r)
tp(g,7411); r=dire(g,'.connecter Herodeux'); time.sleep(1); verif('connecter (meme compte)',any('Herodeux est connect' in x for x in r) and any(x.startswith('PCK') for x in r),[x[:150] for x in r])
s,m=menu(g,'connecter','Herotrois'); verif('connecter (autre compte, menu)',s==200 and 'Herotrois' in m,m)
s,d=http_('GET',f'/api/heros?perso={g.moi}'); verif('menu',len(d['equipe'])==3,d)
s,m=menu(g,'connecter','Inconnu'); verif('inconnu refuse',s==409,m); s,m=menu(g,'connecter','Herodeux'); verif('deux fois refuse',s==409,m)
def ou(): http_('POST','/api/sauver',{}); return [carte(i) for i in N]
n=len(g.log); tp(g,952,250); time.sleep(1); c=ou(); verif('teleportation suivie',c==['952']*3,c)
verif('heros visibles',all(any(';%s;'%N[i] in x for x in g.log[n:] if x.startswith('GM|')) for i in (H2,H3)))
ok=False
for dl in DIR:
    s,d,_=tp(g,9638,41-dl)
    if s!=200: continue
    n=len(g.log); g.tx('GA001'+CH[DIR[dl]]+h(41)); time.sleep(2.5); ok=any(x.startswith('GDM|9626|') for x in g.log[n:]); break
c=ou(); verif('changement de carte a pied suivi',ok and c==['9626']*3,c)
nb=lambda pid:sum(q for m,q in sac(pid).values() if m==303)
tp(g,952,250); U=nb(H1),nb(H2); don(g,303,11); n=len(g.log); r=dire(g,'.jouer Herodeux'); time.sleep(2); verif('.jouer : fenetre au heros',g.moi==H2 and any(x.startswith('GDM|952|') for x in g.log[n:]) and any(x.startswith('SL') for x in g.log[n:]),[x[:60] for x in g.log[n:]][:30])
don(g,303,5); time.sleep(.5); verif('objets donnes au perso joue',nb(H2)==U[1]+5 and nb(H1)==U[0]+11,(sac(H1),sac(H2)))
dire(g,'.coffre'); p=next(i for i,(m,q) in sac(H2).items() if m==303); c0=sum(q for m,q in coffre()[1].values() if m==303); g.tx(f'EMO+{p}|5'); time.sleep(.5); verif('coffre depuis le heros',sum(q for m,q in coffre()[1].values() if m==303)==c0+5)
r=dire(g,'.jouer Heroun'); verif('changement refuse coffre ouvert',g.moi==H2,r); g.tx('EV'); time.sleep(.5)
tp(g,7411); time.sleep(1); c=ou(); verif('le principal suit le heros joue',c==['7411']*3,c)
dire(g,'.jouer Heroun'); time.sleep(2); verif('retour au principal',g.moi==H1); dire(g,'.coffre'); cg=next(i for i,(m,q) in coffre()[1].items() if m==303); g.tx(f'EMO-{cg}|5'); time.sleep(.5); g.tx('EV'); time.sleep(.4)
verif('objet passe du heros au principal',nb(H1)==U[0]+16,sac(H1))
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
                    if agir:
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
m,n=combat(); verif('combat lance',m,m)
if m:
    time.sleep(1.8); pos,_=etatcombat(n); verif('heros entres dans le combat',all(i in pos for i in N),pos)
    r=dire(g,'.jouer Herodeux'); verif('placement : fenetre au heros',g.moi==H2,[x[:80] for x in r]); dire(g,'.jouer Heroun')
    g.tx('GR1'); g.att('GTL',10,n); verif('combat commence',any(x.startswith('GTL') for x in g.log[n:]))
    t,f=jouer(n,300); verif('fin du combat',f=='fin',(f,len(t))); verif('chaque tour de heros est joue par la fenetre',t and all(a==b for a,b in t) and set(a for a,b in t)==set(N),t)
    k=max(i for i,x in enumerate(g.log) if x.startswith('GE') or i==0); time.sleep(3); verif('la fenetre revient au meneur',g.moi==H1,g.asks[-3:]); verif('retour sur la carte',any(x.startswith('GDM|') for x in g.log[k:]),[x[:50] for x in g.log[k:]][:20])
    verif('pas de carte rechargee pendant le combat',not any(x.startswith('GDM|') for x in g.log[n+5:k])); print(g.log[k][:600])
    c=ou(); verif('tous au meme endroit apres combat',len(set(c))==1,c)
    s,d,_=tp(g,952,250); time.sleep(1); c=ou(); verif('toujours suivi apres combat',c==['952']*3,(d,c))
def soin(): http_('POST','/api/energie',{'perso':g.moi}); http_('POST','/api/vie',{'perso':g.moi})
soin(); m,n=combat(); verif('combat 2 lance',m)
if m:
    time.sleep(1.5); g.tx('GR1'); t,f=jouer(n,90,False,lambda t:t[-1][0]==H2); verif('tour du heros',f=='stop',t); n=len(g.log); g.tx('GQ'); time.sleep(4)
    verif('abandon pendant le tour du heros : tout le monde sort',g.moi==H1 and any(x=='GV' or x.startswith('GE') for x in g.log[n:]),[x[:40] for x in g.log[n:]][:25])
    s,d=http_('GET','/api/etat'); verif('meneur libre',[p for p in d['persos'] if p['id']==H1][0]['occupe']=='',d['persos'][0]['occupe'])
soin(); m,n=combat(); verif('combat 3 lance',m)
if m:
    time.sleep(1.5); g.tx('GR1'); t,f=jouer(n,90,False,lambda t:t[-1][0]==H3); verif('tour du 3e',f=='stop',t); g.close(); time.sleep(4)
    g=entrer('Heroun',9); verif('retour dans le combat avec le principal',g.moi==H1 and any(x.startswith('GJK') for x in g.log),(g.moi,[x[:40] for x in g.log][-10:]))
    t,f=jouer(0,300); verif('apres coupure les heros sont rejoues',f=='fin' and len(set(a for a,b in t))>1 and all(a==b for a,b in t[1:]),(f,t))
    time.sleep(3); verif('fin : principal',g.moi==H1)
s,m=menu(g,'deconnecter','Herodeux'); verif('deconnecter un',s==200,m); verif('hors ligne en base',sql(f'select logged from world_players where id={H2}')=='0')
dire(g,'.connecter Herodeux'); r=dire(g,'.jouer Herodeux'); time.sleep(1.5); verif('rejoue',g.moi==H2,r)
g.close(); time.sleep(2); l=sql('select sum(logged) from world_players'); verif('fenetre fermee en jouant un heros : tous partis',l=='0',l)
g=entrer('Herodeux',9); verif('perso rejouable normalement',g.moi==H2); s,d=http_('GET',f'/api/heros?perso={g.moi}'); verif('equipe vide',len(d['equipe'])==1,d)
dire(g,'.connecter Herotrois'); b=entrer('Herotrois',9,'zdeux'); s,d=http_('GET',f'/api/heros?perso={g.moi}'); verif('heros repris dans une vraie fenetre',len(d['equipe'])==1 and b.moi==H3,d)
s,m=menu(g,'connecter','Herotrois'); verif('compte deja connecte : refuse',s==409,m)
print(bot.OK,'ok',bot.KO,'echecs')
