import sys; sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
import bot,subprocess,os,stat,random
from concurrent.futures import ThreadPoolExecutor
CFG='/home/claude/env-menus/game/game.config.properties'
g=jeu(); e=etat(g); verif('garde apres redemarrage du serveur',(e['niveau'],e['capital'],e['pointsSorts'],e['metiers'])==(150,1045,209,{'24':100,'28':100,'26':80,'44':60}),{k:e[k] for k in('niveau','kamas','capital','pointsSorts','metiers','pods')})
verif('objets gardes','~9a5~1~~6f#1###0d0+1' in g.ask and '~12f~' in g.ask,g.ask[-120:])
# taux
av=open(CFG,'rb').read(); st=os.stat(CFG).st_mode
T=dict(xp=10,drop=5,kamas=3,job=20,fm=2,honor=4,zaaps=True)
s,d=http_('POST','/api/taux',{**T,'garder':False}); verif('taux a chaud',s==200 and etat()['taux']==T,(d,etat()['taux'])); verif('fichier intact',open(CFG,'rb').read()==av)
s,d=http_('POST','/api/taux',{**T,'garder':True}); ap=open(CFG,'rb').read(); verif('enregistre',s==200,d)
la,lb=av.splitlines(True),ap.splitlines(True); diff=[(a,b) for a,b in zip(la,lb) if a!=b]; verif('seules 7 lignes changent',len(la)==len(lb) and len(diff)==7 and all(b'rate.' in a or b'allZaap' in a for a,b in diff),diff)
verif('droits du fichier',os.stat(CFG).st_mode==st); verif('pas de temporaire',not [f for f in os.listdir(os.path.dirname(CFG)) if f.endswith('.tmp')])
print('zaaps donnes par l option',http_('POST','/api/zaaps',{'perso':g.id}))
# concurrence : dons en parallele pendant que le client bombarde le serveur
stop=False
import threading
def bruit():
    while not stop: g.tx('BD'); g.tx('GI'); time.sleep(.01)
threading.Thread(target=bruit,daemon=True).start()
k0=etat(g)['kamas']
with ThreadPoolExecutor(12) as x: r=list(x.map(lambda i: http_('POST','/api/kamas' if i%2 else '/api/objet',{'perso':g.id,'montant':7} if i%2 else {'perso':g.id,'id':16414 if False else 289,'quantite':3}),range(200)))
stop=True; time.sleep(.5); verif('200 actions en parallele',all(s==200 for s,_ in r),[x for x in r if x[0]!=200][:3]); verif('kamas exacts',etat(g)['kamas']==k0+700)
g.close(); time.sleep(1); g=jeu(); m=re.search(r'~121~([0-9a-f]+)~',g.ask); verif('300 objets exacts',m and int(m.group(1),16)==300,m and int(m.group(1),16))
print(bot.OK,'ok',bot.KO,'echecs')
