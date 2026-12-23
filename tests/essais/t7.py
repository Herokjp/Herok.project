import sys; sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
import bot
CFG='/home/claude/env-menus/game/game.config.properties'; orig=open(CFG,'rb').read()
T=dict(xp=7,drop=1,kamas=1,job=1,fm=1,honor=1,zaaps=False,garder=True)
# fins de ligne Windows, signe egal, octets accentues, pas de saut final, cle absente
v=orig.replace(b'\n',b'\r\n').replace(b'rate.drop ',b'rate.drop = ').replace(b'#Game server',b'#Serveur \xe9\xe0 $1 \\x').rstrip(b'\r\n')
v=b'\r\n'.join(l for l in v.split(b'\r\n') if b'rate.fm' not in l)
open(CFG,'wb').write(v); s,d=http_('POST','/api/taux',T); w=open(CFG,'rb').read()
la,lb=v.split(b'\r\n'),w.split(b'\r\n'); diff=[(a,b) for a,b in zip(la,lb) if a!=b]
verif('format Windows',s==200 and lb[len(la):]==[b'system.server.game.rate.fm 1',b''] and all(b'rate.' in a or b'allZaap' in a for a,b in diff) and b'\n' not in w.replace(b'\r\n',b''),diff)
verif('relu',etat()['enregistre']=={**{k:str(x) for k,x in T.items() if k not in('zaaps','garder')},'zaaps':False},etat()['enregistre'])
open(CFG,'wb').write(orig)
import os; os.rename(CFG,CFG+'.x'); s,d=http_('POST','/api/taux',{**T,'xp':9}); verif('fichier absent : rien ne change',s==500 and etat()['taux']['xp']==7,(s,d)); os.rename(CFG+'.x',CFG)
# secrets absents des reponses et des journaux du menu
sec=[l.split(None,1)[1].strip() for l in orig.decode().splitlines() if ('.key' in l or '.pass' in l) and len(l.split())>1]
out=open('/home/claude/menu/game.out').read(); allr=json.dumps([etat(),http_('GET','/api/catalogue')[1]])+page()[1]
verif('aucun secret',not [x for x in sec if len(x)>4 and (x in out or x in allr)],f'{len(sec)} secrets controles')
verif('jeton pas dans les journaux',bot.JET not in out)
g=jeu(); g.tx('GI'); s,d,_=act(g,'/api/teleport',dict(lieu='ville-1913'),('GDM|1913',)); 
act(g,'/api/niveau',dict(niveau=200),('AN200','As','SL')); act(g,'/api/xp',dict(montant=5),(),409); act(g,'/api/kamas',dict(montant=10**9),('As',)); act(g,'/api/kamas',dict(montant=1),(),409); act(g,'/api/kamas',dict(montant=-10**9),('As',)); act(g,'/api/kamas',dict(montant=-1),(),409)
act(g,'/api/objet',dict(id=7806,quantite=2,parfait=True),('OAKO',)); act(g,'/api/objet',dict(id=1711,quantite=2,parfait=True)); act(g,'/api/objet',dict(id=7806,quantite=11),(),409); act(g,'/api/objet',dict(id=12658,quantite=1),(),409)
g.close(); time.sleep(1.5); g=jeu(); e=etat(g); verif('niveau 200 garde',e['niveau']==200 and e['kamas']==0,e)
print(bot.OK,'ok',bot.KO,'echecs')
