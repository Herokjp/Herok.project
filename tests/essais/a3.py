exec(open('/home/claude/env-menus/tests/auto.py').read())
g=jeu(); c=Client(g); g.tx('GI'); time.sleep(1)
def pause(): time.sleep(2.5)
def go(carte):
    MARCHE[0]=0.05; ACK[0]=True
    for i in range(6):
        time.sleep(1.5); s,d=tp(g,carte)
        if s==200: return
    print('TP impossible',d)
def lance(cmd):
    pause(); n=len(c.msgs); dire(g,cmd); m=attendre(c,'.',20,n); return n,m
# 1. grands trajets
for depart,dest in [(7411,'brakmar'),(5295,'astrub'),(7411,'village amakna'),(951,'bonta'),(4263,'4 -19')]:
    go(depart); pause()
    d,r,nc,nm,dt,e=trajet(g,c,'.auto '+dest,t=200)
    verif(f'trajet {dest}',r and 'arrivé' in r,f'{d} / {r} / {nc} cartes {nm} marches {dt:.1f}s ({e["x"]},{e["y"]}) combat={c.combat}')
ec=sorted(c.ecarts)
print('attente GKK->marche suivante ms : n=%d med=%d p95=%d max=%d'%(len(ec),ec[len(ec)//2]*1000,ec[len(ec)*95//100]*1000,ec[-1]*1000))
def calme(n=2.5):
    k=len(c.marches); time.sleep(n); return len(c.marches)==k
def long_(marche=1.0):
    go(7411); MARCHE[0]=marche; n,m=lance('.auto -2 0'); assert m and 'vers' in m,m
    time.sleep(marche*1.5); return n
# 2. stop
n=long_(); dire(g,'.auto stop'); m=attendre(c,'arrêté',8,n); verif('.auto stop',m and calme(3) and etat_(g)['auto']=='',(m,etat_(g)['carte']))
# 3. clic manuel
n=long_(); g.tx('GA001'+'bad'); m=attendre(c,'repris la main',8,n); verif('clic manuel',m and calme(3),m)
# 4. GKE (le client interrompt la marche)
go(7411); ACK[0]=False; n,m=lance('.auto -2 0'); time.sleep(1); ga=[x for x in g.log if x.startswith('GA') and x.split(';')[1:2]==['1'] and x.split(';')[2]==str(g.id)][-1]
cell=etat_(g)['cellule']; g.tx(f'GKE{ga.split(";")[0][2:]}|{cell}'); m=attendre(c,'repris la main',8,n); verif('GKE',m and calme() and etat_(g)['cellule']==cell,m)
# 5. jamais d'accuse
go(7411); ACK[0]=False; n,m=lance('.auto -2 0'); m=attendre(c,'pas confirmé',25,n); verif('pas de GKK',m and calme() and etat_(g)['carte']==7411,m)
# 6. banque en route
n=long_(); dire(g,'.banque'); m=attendre(c,'arrêté',8,n)
if not m: print('   (banque refusée ?)',c.msgs[n:][-3:])
verif('banque en route',m and 'fenêtre' in m and calme(3),m); g.tx('EV'); time.sleep(1)
# 7. teleportation en route
n=long_(); s,d=tp(g,951); m=attendre(c,'arrêté',8,n); verif('téléport en route',m and calme(3) and etat_(g)['carte']==951,(s,d,m))
# 8. menu
go(7411); s,d=http_('POST','/api/autopilote',{'perso':g.id,'x':-2,'y':0}); verif('menu x y',s==200 and 'vers' in d['message'],d)
time.sleep(1); e=etat_(g); verif('menu état',e['auto'].startswith('En route'),e['auto'])
s,d=http_('POST','/api/autopilote',{'perso':g.id,'stop':True}); verif('menu stop',s==200 and calme(3),d)
go(7411); cat=http_('GET','/api/catalogue')[1]; cle=[l['cle'] for l in cat['lieux'] if l['nom']=='Astrub' or 'Tofus' in l['nom']]
z=[l for l in cat['lieux'] if l['groupe']=='zaap' and l['carte']!=7411][0]
s,d=http_('POST','/api/autopilote',{'perso':g.id,'lieu':z['cle']}); verif('menu lieu',s==200 and 'Autopilote' in d['message'],(z['nom'],d))
http_('POST','/api/autopilote',{'perso':g.id,'stop':True}); time.sleep(3)
for corps,code in [({'x':9999,'y':0},400),({'lieu':'nope'},400),({'x':'a','y':0},400)]:
    s,d=http_('POST','/api/autopilote',{'perso':g.id,**corps}); verif(f'menu refus {corps}',s==code,(s,d))
s,d=http_('POST','/api/autopilote',{'perso':g.id,'stop':True},tete={'X-Menu-Jeton':None}); verif('menu sans jeton',s==401,s)
s,d=http_('POST','/api/autopilote',{'perso':g.id,'stop':True},tete={'Origin':'https://mechant.example'}); verif('menu origine',s==403,s)
r,b=page(); verif('page',"f-auto" in b,'')
# 9. double-clic carte du monde (compte MJ sans groupe)
go(7411); pause(); n=len(c.msgs); g.tx('BaM-2,0'); m=attendre(c,'vers|arriv|imposs|aucun',10,n); verif('BaM',m and 'vers' in m,m); m=attendre(c,'arrivé|arrêté',90,n); verif('BaM arrive',m and 'arrivé' in m,m)
# 10. deconnexion en route
n=long_(); g.close(); c.fin=True; time.sleep(5)
g=jeu(); c=Client(g); g.tx('GI'); time.sleep(2)
e=etat_(g); verif('reconnexion : aucun trajet, personne ne bouge',e['auto']=='' and calme(3),(e['auto'],e['carte'],e['occupe']))
s,d=tp(g,7411); verif('reconnexion : libre',s==200,d)
print('OK',bot.OK,'KO',bot.KO,'combat',c.combat)
g.close()
