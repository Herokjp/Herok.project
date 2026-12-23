import sys; sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
import bot,subprocess,hashlib,os
g=jeu(); print('perso',g.id,g.ask[:60]); e=etat(g); print(e)
def reco():
    global g
    g.close(); time.sleep(1.5); verif('deconnecte de la liste',etat(g) is None); g=jeu(); return g
def inv(): # guid~template(hex)~qte(hex)~pos~stats
    return {x.split('~')[0]:x.split('~')[1:] for x in g.ask.split('|')[-1].split(';') if '~' in x}
# objets
act(g,'/api/objet',dict(id=2469,quantite=1,parfait=True),('OAKO','Ow','Im021'))
act(g,'/api/objet',dict(id=303,quantite=10,parfait=False),('OAKO','Ow'))
act(g,'/api/objet',dict(id=303,quantite=5,parfait=False),('OQ','Ow'))
for q in (0,-5,10001,99999999999999999999,'5',1.5,None,True): act(g,'/api/objet',dict(id=303,quantite=q,parfait=False),(),400)
act(g,'/api/objet',dict(id=99999999,quantite=1),(),400)
act(g,'/api/objet',dict(id=8378,quantite=1),(),409)
act(g,'/api/objet',dict(id=303,quantite=10000),(),409)
# points etc
act(g,'/api/xp',dict(montant=5000),('As','AN'))
act(g,'/api/xp',dict(montant=-1),(),400); act(g,'/api/xp',dict(montant=10**18),(),400)
act(g,'/api/niveau',dict(niveau=150),('AN150','As','SL')); act(g,'/api/niveau',dict(niveau=100),(),409); act(g,'/api/niveau',dict(niveau=201),(),400)
act(g,'/api/kamas',dict(montant=250000),('As','Im045')); act(g,'/api/kamas',dict(montant=-50000),('As','Im046')); act(g,'/api/kamas',dict(montant=0),(),400)
act(g,'/api/kamas',dict(montant=2**63),(),400)
a=etat(g)
act(g,'/api/caracteristiques',dict(points=300),('As',)); act(g,'/api/points-sorts',dict(points=60),('As',))
act(g,'/api/caracteristiques',dict(points=10000),(),409)
b=etat(g); verif('points comptes',b['capital']==a['capital']+300 and b['pointsSorts']==a['pointsSorts']+60)
act(g,'/api/vie',{},('As',)); act(g,'/api/energie',{},('As',))
act(g,'/api/sort',dict(id=369),('SL','Im03')); act(g,'/api/sort',dict(id=369),(),409); act(g,'/api/sort',dict(id=5000),(),400)
act(g,'/api/sorts-max',{},('SL','As')); act(g,'/api/sorts-max',{},(),409)
for j in (24,28,2): act(g,'/api/metier',dict(id=j,niveau=100),('JS','JX','Ow'))
act(g,'/api/metier',dict(id=26,niveau=10),(),409)
act(g,'/api/metier',dict(id=44,niveau=60),('JS','JX')); act(g,'/api/metier-oublier',dict(id=2),('JR2',)); act(g,'/api/metier',dict(id=26,niveau=50),('JS','JX')); act(g,'/api/metier',dict(id=26,niveau=80),('JS','JX','JN'))
act(g,'/api/metier',dict(id=1,niveau=80),(),400)
act(g,'/api/zaaps',{}); act(g,'/api/zaaps',{})
# TP
act(g,'/api/teleport',dict(lieu='ville-4263'),('GDM|4263','GA;2'))
g.tx('GI'); time.sleep(.5)
act(g,'/api/teleport',dict(lieu='donjon-1856'),('GDM|1856',)); g.tx('GI')
act(g,'/api/teleport',dict(carte=7411,cellule=311),('GDM|7411',)); g.tx('GI'); time.sleep(.3)
act(g,'/api/teleport',dict(carte=7411),('GM|',))
act(g,'/api/teleport',dict(carte=999999),(),400); act(g,'/api/teleport',dict(carte=7411,cellule=99999),(),400); act(g,'/api/teleport',dict(carte=7411,cellule=0),(),400); act(g,'/api/teleport',dict(carte=7411,cellule=5000),(),400); act(g,'/api/teleport',dict(lieu='nimporte'),(),400)
print(http_('GET','/api/cartes?x=13&y=26'))
avant=etat(g); print(avant); g=reco(); apres=etat(g); i=inv()
diff={k:(avant[k],apres[k]) for k in avant if avant[k]!=apres[k]}; verif('identique apres reconnexion',not diff or set(diff)<= {'vie'},diff)
hx=lambda n:'%x'%n
verif('gelano garde, jet parfait',any(v[0]==hx(2469) for v in i.values()),[v for v in i.values() if v[0]==hx(2469)])
verif('15 bois gardes',any(v[0]==hx(303) and v[1]==hx(15) for v in i.values()),i)
# fenetre ouverte / combat
s,d=http_('POST','/api/sauver',{}); verif('sauvegarde',s==200,d); 
verif('paquets sauvegarde',any(m.startswith('Im1164') for m in g.log) and any(m.startswith('Im1165') for m in g.log))
print(bot.OK,'ok',bot.KO,'echecs')
