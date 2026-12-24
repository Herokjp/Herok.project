from outils import *
import time
CF=E+'/game/game.config.properties'
def relance(): srv('stop'); srv('start'); bot.JET=None; time.sleep(1)
def etats(g,i=None):
    tp(g,7411); tp(g,10120); last=max(j for j,x in enumerate(g.log) if x.startswith('GDM|10120')); a=gms(g.log[last:]); n=a.get(1053); S=shop(g,n[0]) if n else None; ferme(g); return {k:v[1:] for k,v in a.items()},S
compte2('zun'); g=entrer('Heroun',9,'zun'); post(g,'niveau',niveau=200); post(g,'mj',actif=True); v0=ouvre_jeu(); base=etats(g); ok=[298,240]
tp(g,10120,298); post(g,'pnj-poser',pnj=100); post(g,'pnj-dit',pnj=790,partout=True,texte='Bonjour toi',reponses=[dict(texte='Phrase inédite 1',action='fermer')],confirme=True); v1=ouvre_jeu(); i=num(g,790)[0]
# module coupe
post(g,'pnj-vente',pnj=1053,geste='prix',objet=6980,prix=600000); av=etats(g); post(g,'mj',actif=False); verif('retour joueur',sql("select groupe from world_players where name='Heroun'")=='-1' and any(x.startswith('BAIC') for x in g.log)); g.close(); time.sleep(1)
C=open(CF).read(); open(CF,'w').write(C.rstrip('\n')+'\nsystem.server.game.module.pnj false\n'); relance()
O=open('/home/claude/env-menu/web/lang/versions_fr.txt').read(); verif('coupe : textes d origine',open(W+'versions_fr.txt').read()==O)
g=entrer('Heroun',9,'zun'); x=etats(g); verif('coupe : jeu d origine',x==base,x); s,m=post(g,'mj',actif=True); verif('coupe : le mode MJ (console) ne depend pas du module',s==200,m); s,d=http_('GET','/api/catalogue'); verif('coupe : onglet cache',d['modules']['pnj'] is False); s,m=post(g,'pnj-poser',pnj=100); verif('coupe : poser refuse',s==409,m); i=num(g,790)[0]; r=parle(g,i); verif('coupe : dialogue d origine',not any(x.startswith('DQ1000') for x in r) and r[0].startswith('DCK'),r); g.close(); time.sleep(1)
open(CF,'w').write(C); relance(); g=entrer('Heroun',9,'zun'); post(g,'mj',actif=True); x=etats(g); verif('remis : changements revenus',x==av,x); v=ouvre_jeu(); verif('version toujours plus grande',v['dialog']>v1['dialog'],(v0['dialog'],v1['dialog'],v['dialog']))
s,m=post(g,'pnj-annuler',tout=True,confirme=True); x=etats(g); verif('tout annuler',x==base and liste(g)['changes']==[],m); print(sql('select carte,modele,genre from module_pnj where genre not in ("texte")','starloco_game'))
# deux demandes en meme temps
import threading; R=[]; tp(g,10120,ok[0]); T=[threading.Thread(target=lambda: R.append(http_('POST','/api/pnj-poser',{'perso':g.moi,'pnj':100})[0])) for _ in range(6)]; [t.start() for t in T]; [t.join() for t in T]; time.sleep(.5); verif('6 poses en meme temps : une seule',sorted(R)==[200]+[409]*5 and sum(p['modele']==100 for p in liste(g)['presents'])==1,R)
s,m=http_('POST','/api/pnj-poser',{'perso':g.moi,'pnj':1},tete={'Origin':'http://mechant.example'}); verif('origine etrangere refusee',s==403,m); s,m=http_('POST','/api/mj',{'perso':g.moi,'actif':False},tete={'X-Menu-Jeton':'x'}); verif('sans jeton refuse',s==401,m); s,m=http_('POST','/api/mj',{'perso':g.moi,'actif':False},host='192.168.1.5:8097'); verif('autre Host refuse',s==403,m)
g.close(); fini()
