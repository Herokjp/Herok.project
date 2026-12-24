from outils import *
import time
CF=E+'/game/game.config.properties'
def relance(): srv('stop'); srv('start'); bot.JET=None; time.sleep(1)
def etats(g,i=None):
    tp(g,7411); tp(g,10120); last=max(j for j,x in enumerate(g.log) if x.startswith('GDM|10120')); a=gms(g.log[last:]); n=a.get(1053); S=shop(g,n[0]) if n else None; ferme(g); return {k:v[1:] for k,v in a.items()},S
compte2('zun'); g=entrer('Heroun',9,'zun'); post(g,'niveau',niveau=200); post(g,'mj',actif=True); v0=ouvre_jeu()
base=etats(g); print(base[0]); c=[298,240,254,226,212,268,282,311,325,339,353,200,186]
ok=[x for x in c if tp(g,10120,x)[0]==200][:3]; print(ok)
tp(g,10120,ok[0]); print(post(g,'pnj-poser',pnj=100)); tp(g,10120,ok[1]); print(post(g,'pnj-place',pnj=1053,geste='ici')); print(post(g,'pnj-place',pnj=537,geste='retirer',confirme=True))
post(g,'pnj-vente',pnj=1053,partout=True,geste='ajouter',objet=2469); post(g,'pnj-vente',pnj=1053,geste='retirer',objet=6980)
print(post(g,'pnj-dit',pnj=790,partout=True,texte='Bonjour toi',reponses=[dict(texte='Phrase inédite 1',action='fermer')],confirme=True))
av=etats(g); L=liste(g)['changes']; print(av[0],L); v1=ouvre_jeu()
post(g,'kamas',montant=12345); k=etat(g)['kamas']; V=open(W+'versions_fr.txt').read()
relance(); verif('arret du serveur : le MJ connecte est enregistre',sql(f"select kamas,groupe from world_players where name='Heroun'")==f'{k}\t1',(k,sql("select kamas,groupe from world_players where name='Heroun'")))
verif('rien refabrique au redemarrage',open(W+'versions_fr.txt').read()==V)
g=entrer('Heroun',9,'zun'); verif('toujours MJ',etat(g)['mj']); ap=etats(g); verif('tout est relu',ap==av,ap); verif('changements',liste(g)['changes']==L)
i=num(g,790)[0]; q,p,r=dq(parle(g,i)); verif('dialogue relu',(q,p)==(10001,'Bonjour toi') and r[0]>10107,(q,p,r)); g.tx('DV'); time.sleep(.2)
# annuler un seul
s,m=post(g,'pnj-annuler',carte=10120,pnj=1053); x=etats(g); verif('annuler un',x[0][1053]==base[0][1053] and 6980 in x[1] and 2469 in x[1] and 100 in x[0],(m,x[0])); s,m=post(g,'pnj-annuler',tout=True); verif('tout annuler : question',s==428,m)
# vieux client : versions lues avant le module
open(W+'vu_fr.txt','w').write(open('/home/claude/env-menu/web/lang/versions_fr.txt').read()); q,p,r=dq(L2:=parle(g,i)); verif('client pas relance : repli',(q,p,r)==(1701,'Heroun',[1010]) and any('Bonjour toi' in x for x in L2),L2); g.tx('DV'); time.sleep(.2); os.remove(W+'vu_fr.txt'); q,p,r=dq(parle(g,i)); verif('sans vu_fr.txt : repli',q==1701,q); g.tx('DV'); time.sleep(.2)
# module coupe
post(g,'pnj-vente',pnj=1053,geste='prix',objet=6980,prix=600000); av=etats(g); post(g,'mj',actif=False); verif('retour joueur',sql("select groupe from world_players where name='Heroun'")=='-1' and any(x.startswith('BAIC') for x in g.log)); g.close(); time.sleep(1)
C=open(CF).read(); open(CF,'w').write(C.rstrip('\n')+'\nsystem.server.game.module.pnj false\n'); relance()
O=open('/home/claude/env-menu/web/lang/versions_fr.txt').read(); verif('coupe : textes d origine',open(W+'versions_fr.txt').read()==O)
g=entrer('Heroun',9,'zun'); x=etats(g); verif('coupe : jeu d origine',x==base,x); s,m=post(g,'mj',actif=True); verif('coupe : MJ refuse',s==409,m); s,d=http_('GET','/api/catalogue'); verif('coupe : onglet cache',d['modules']['pnj'] is False); s,m=post(g,'pnj-poser',pnj=100); verif('coupe : poser refuse',s==409,m); i=num(g,790)[0]; q,p,r=dq(parle(g,i)); verif('coupe : dialogue d origine',q<10000,q); g.close(); time.sleep(1)
open(CF,'w').write(C); relance(); g=entrer('Heroun',9,'zun'); post(g,'mj',actif=True); x=etats(g); verif('remis : changements revenus',x==av,x); v=ouvre_jeu(); verif('version toujours plus grande',v['dialog']>v1['dialog'],(v0['dialog'],v1['dialog'],v['dialog']))
s,m=post(g,'pnj-annuler',tout=True,confirme=True); x=etats(g); verif('tout annuler',x==base and liste(g)['changes']==[],m); print(sql('select carte,modele,genre from module_pnj where genre not in ("texte")','starloco_game'))
# deux demandes en meme temps
import threading; R=[]; tp(g,10120,ok[0]); T=[threading.Thread(target=lambda: R.append(http_('POST','/api/pnj-poser',{'perso':g.moi,'pnj':100})[0])) for _ in range(6)]; [t.start() for t in T]; [t.join() for t in T]; time.sleep(.5); verif('6 poses en meme temps : une seule',sorted(R)==[200]+[409]*5 and sum(p['modele']==100 for p in liste(g)['presents'])==1,R)
s,m=http_('POST','/api/pnj-poser',{'perso':g.moi,'pnj':1},tete={'Origin':'http://mechant.example'}); verif('origine etrangere refusee',s==403,m); s,m=http_('POST','/api/mj',{'perso':g.moi,'actif':False},tete={'X-Menu-Jeton':'x'}); verif('sans jeton refuse',s==401,m); s,m=http_('POST','/api/mj',{'perso':g.moi,'actif':False},host='192.168.1.5:8097'); verif('autre Host refuse',s==403,m)
g.close(); fini()
