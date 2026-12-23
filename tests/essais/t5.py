# un echantillon de chaque type d'objet, jets parfaits et non
import sys; sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
import bot,random
random.seed(1); g=jeu('Testobjets',5); types=http_('GET','/api/catalogue')[1]['types']; bad=[]; n=0; donnes=[]
for t in types:
    tot=http_('GET',f'/api/objets?type={t["id"]}')[1]['total']
    ch=[]
    for deb in {0,max(0,tot//2),max(0,tot-60)}: 
        o=http_('GET',f'/api/objets?type={t["id"]}&debut={deb}')[1]['objets']; ch+=random.sample(o,min(3,len(o)))
    for o in {x['id']:x for x in ch}.values():
        q=1 if n%2 else 2; k=len(g.log)
        s,d=http_('POST','/api/objet',{'perso':g.id,'id':o['id'],'quantite':q,'parfait':n%3>0}); n+=1
        if s!=200 : bad.append((t['nom'],o['nom'],o['id'],s,d['message']))
        else: donnes.append(o['id'])
time.sleep(1); print(n,'essais',len(bad),'refus'); [print(b) for b in bad]
print('paquets',sum(m.startswith('OAKO') for m in g.log),sum(m.startswith('OQ') for m in g.log)); e=etat(g); print(e['pods'],e['podsMax'])
if g.fin: print('CLIENT COUPE')
g.close(); time.sleep(1.5); g=jeu('Testobjets',5); ids={int(x.split('~')[1],16) for x in g.ask.split('|')[-1].split(';') if '~' in x}
verif('tous presents apres reconnexion',set(donnes)<=ids,(len(set(donnes)),len(ids),list(set(donnes)-ids)[:10]))
