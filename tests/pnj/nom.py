# nom.py : renommer, ce que le client telecharge, redemarrage, nom d'origine
from outils import *
import shutil
P,NOM,VIEUX='1053',"Marchand d'œufs".replace('œ','oe')+' Éloi','Vendeur de Dofus'
O=swflang.run(W+'swf/npc_fr_1162.swf')['N']; V0=open(W+'versions_fr.txt').read()
def client(): v=ouvre_jeu()['npc']; return v,textes(v,'npc')
def info(g): return fiche(g,int(P))
compte2('zdeux'); z=entrer('Normal',8,'zdeux'); s,m=post(z,'pnj-nom',pnj=int(P),nom='Pirate'); verif('compte normal refuse',s==403,m); z.close(); time.sleep(1)
compte2('zun'); g=entrer('Heroun',9,'zun'); tp(g,10120); v0,T=client(); verif('client au depart : nom d origine',(v0,T['N']['d'][P]['n'])==(1162,VIEUX),v0)
for x in ('','   ','a|b','a;b','a,b','a~b','<b>x</b>','a#1','a&b','`SRVT:x`','...','x'*41,'日本'): s,m=post(g,'pnj-nom',pnj=int(P),nom=x); verif(f'refus {x[:12]!r}',s==409,(s,m))
s,m=post(g,'pnj-nom',pnj=int(P),nom=5); verif('refus nombre',s==400,m); s,m=post(g,'pnj-nom',pnj=int(P),origine=True); verif('deja d origine',s==409,m)
s,m=post(g,'pnj-nom',pnj=int(P),nom="  Marchand\n d’oeufs\t Éloi "); verif('renommer, espaces et retours ligne nettoyes',s==200 and NOM in m,m)
f=info(g); verif('fiche : attend une ouverture du jeu',(f['nom'],f['nomOrigine'],f['nomVu'])==(NOM,VIEUX,False),f['nom'])
s,m=post(g,'pnj-nom',pnj=int(P),nom=NOM); verif('meme nom refuse',s==409,m)
s,m=post(g,'pnj-vente',pnj=int(P),partout=True,geste='ajouter',objet=2469); print(m)
v1,T=client(); D=T['N']['d']; verif('le client recoit le nouveau nom',D[P]['n']==NOM and T['VERSION']==v1>v0,(v1,D[P]))
verif('rien d autre ne change',T['N']['a']==O['a'] and D.keys()==O['d'].keys() and all(D[k]==x for k,x in O['d'].items() if k!=P) and sorted(D[P]['a'])==sorted(O['d'][P]['a']) and T['FILE_END'] is True)
verif('fiche : nom vu',info(g)['nomVu']); verif('liste et recherche',[p['nom'] for p in liste(g)['presents'] if p['modele']==1053]==[NOM] and all(1053 in [p['modele'] for p in get(g,'pnj-cherche',q=q)[1]['pnj']] for q in ('eloi','vendeur de dofus')))
i=num(g,1053)[0]; verif('la boutique s ouvre',shop(g,i)); ferme(g); o=info(g)['ventes'][0]['id']; s,e=http_('GET',f'/api/encyclo-objet?perso={g.moi}&id={o}'); verif('encyclopedie',NOM in str(e.get('vendeurs')),str(e.get('vendeurs'))[:200])
V=open(W+'versions_fr.txt').read(); g.close(); time.sleep(1); shutil.copy(E+'/game.out',E+'/res/jeu.out'); srv('stop'); srv('start'); time.sleep(1)
g=entrer('Heroun',9,'zun'); tp(g,10120); v2,T=client(); verif('redemarrage : nom garde, fichier pas refait',info(g)['nom']==NOM and T['N']['d'][P]['n']==NOM and v2==v1 and open(W+'versions_fr.txt').read()==V,(v1,v2))
post(g,'pnj-vente',pnj=int(P),partout=True,geste='toutorigine'); s,m=post(g,'pnj-nom',pnj=int(P),origine=True); v3,T=client(); verif('nom d origine remis',s==200 and T['N']['d'][P]['n']==VIEUX and v3==1162 and info(g)['nomOrigine']=='' and liste(g)['changes']==[],(m,v3))
s,m=post(g,'pnj-nom',pnj=int(P),nom='Second nom'); v4,T=client(); verif('second nom : version neuve',T['N']['d'][P]['n']=='Second nom' and v4>v1,(v1,v4)); s,m=post(g,'pnj-annuler',tout=True,confirme=True); verif('tout annuler',info(g)['nom']==VIEUX and client()[0]==1162,m)
print(sql('select * from module_pnj where genre<>"texte"','starloco_game')); g.close(); fini()
