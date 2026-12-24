# divers.py : defaite, coupure et retour, bascule en jeu, refus au compte joueur, retour a pied, redemarrage module coupe
from vrai import *
import hashlib
CONF=E+'/game/game.config.properties'
def conf(): return {l.split()[0]:l.split()[1] for l in open(CONF,encoding='latin1') if '.donjons' in l}
def regle(g,actif,n=4): r=http_('POST','/api/donjons',{'perso':g.moi,'actif':actif,'salles':n}); time.sleep(.3); return r
fort('Zfort','Zporte')
c0=open(CONF,'rb').read(); g=entrer('Zfort')
s,d=http_('GET','/api/etat'); verif('etat : module actif, 4 salles',d.get('donjons')=={'actif':True,'salles':4,'min':2,'max':10},d.get('donjons'))
enc=hashlib.md5(json.dumps(http_('GET','/api/encyclo')[1],sort_keys=True).encode()).hexdigest()
# compte joueur
compte2('zjoueur'); os.environ['MJ']='0'; j=entrer('Zjoueur',9,'zjoueur'); os.environ['MJ']='1'
s,d=regle(j,False); verif('compte joueur refuse',s==403,(s,d)); verif('sans personnage refuse',http_('POST','/api/donjons',{'actif':False,'salles':4})[0] in (400,409)); verif('rien ecrit',open(CONF,'rb').read()==c0); j.close()
for x in (1,11,'a',None): s,d=http_('POST','/api/donjons',{'perso':g.moi,'actif':True,'salles':x}); verif(f'salles={x!r} refuse',s==400,(s,d))
# coupe et remis en plein donjon
s,d=regle(g,False); verif('coupe par le menu',s==200 and conf()=={'system.server.game.module.donjons':'false','system.server.game.module.donjons.salles':'4'},(d,conf()))
verif('encyclopedie inchangee',hashlib.md5(json.dumps(http_('GET','/api/encyclo')[1],sort_keys=True).encode()).hexdigest()==enc)
k=len(g.log); tp(g,1856); donne(g,1568,1); parler(g,174,564); verif('module coupe : pas de message',not phrases(g,k),phrases(g,k))
v=vaincre(g); verif('module coupe : salle 2 d origine',v==2074,v)
s,d=regle(g,True); v=vaincre(g); verif('remis depuis une salle normalement sautee',v==2077,v)
s,d=regle(g,True,3); v=vaincre(g); verif('3 salles : depuis 2077 vers la plus forte',v==2082,v); regle(g,True)
# coupure hors combat, puis en combat, puis fin de combat pendant l'absence
g.close(); time.sleep(3); g=entrer('Zfort'); verif('retour dans la meme salle',ici(g)==2082,ici(g))
tp(g,2077); n=engager(g); time.sleep(.8); g.tx('GR1'); g.att('GTS',10,n); g.close(); time.sleep(3); g=entrer('Zfort'); time.sleep(1)
verif('retour dans le combat',any(x.startswith('GJK') for x in g.log),[x[:30] for x in g.log][-8:]); k=len(g.log); console(g,'ENDFIGHT 1'); g.att('GE',8,k); carte_apres(g,k); time.sleep(.8); verif('puis victoire : bonne salle',ici(g)==2082,ici(g))
tp(g,2077); n=engager(g); time.sleep(.8); g.tx('GR1'); g.att('GTS',10,n); g.close(); time.sleep(2.5)
b=entrer('Zautre',9,'zdeux'); console(b,'ENDFIGHT 1 Zfort'); time.sleep(2); g=entrer('Zfort'); time.sleep(1); verif('combat fini pendant l absence',ici(g)==2082,(ici(g),[x[:60] for x in b.log if x.startswith('BAT')][-2:]))
# retour en arriere a pied
tp(g,7522); v=marcher(g,7531); verif('Bworker : retour a pied',v==7531,v); v=marcher(g,7522); verif('et de nouveau en avant',v==7522,v)
tp(g,9755); v=marcher(g,9754); verif('Bworks : retour dans le labyrinthe',v==9754,v); v=marcher(g,9753); verif('encore en arriere',v==9753,v); v=marcher(g,9756); verif('vers l avant : salle gardee suivante',v==9755,v)
tp(g,9588); v=marcher(g,9580); verif('pont des Craqueleurs garde',v==9580,v)
# Tofu Royal : inchange a 4, la clef est prise par le PNJ
tp(g,9527); donne(g,8142,1); v=parler(g,778,2798)[0]; verif('Tofu Royal : clef et 1re salle',v==9528 and cpt(g,8142).get(1,0)==0,v); v=vaincre(g); verif('Tofu Royal : inchange',v==9531,v)
# vraie defaite
g.close(); b.close(); time.sleep(2.5); fort('Zfaible',faible=True)
g=entrer('Zfaible'); tp(g,2077); eux={g.moi}; sp=sql(f'select savepos from world_players where id={g.moi}')
v,nb,info=gagner(g,eux,180,False); verif('vraie defaite : point de sauvegarde',v is not None and v not in (2082,2079,2077,2083),(v,sp,info))
g.close(); time.sleep(2)
# redemarrage, module coupe puis remis
g=entrer('Zporte'); regle(g,False); g.close(); time.sleep(1); srv('stop'); srv('start'); g=entrer('Zporte'); verif('apres redemarrage : coupe',not http_('GET','/api/etat')[1]['donjons']['actif']); tp(g,2073); v=vaincre(g); verif('donjon d origine',v==2074,v)
regle(g,True,5); g.close(); time.sleep(1); srv('stop'); srv('start'); g=entrer('Zporte'); d=http_('GET','/api/etat')[1]['donjons']; verif('apres redemarrage : 5 salles',d['actif'] and d['salles']==5,d)
g.close(); open(CONF,'wb').write(c0); fini()
