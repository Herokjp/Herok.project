# o4.py : forgemagie sur un modele change, fusion d'un exemplaire regle
from outils import *
compte2('zun'); g=entrer('Objetforge',9); P=g.moi; A=lambda p,**k: http_('POST','/api/'+p,{'perso':g.moi,**k}); X=2443
A('niveau',niveau=200); A('kamas',montant=1000000); A('metier',id=63,niveau=100); donne(g,7493,1); equiper(g,obj(g,7493),1); donne(g,1519,40); donne(g,1523,40)
s,m=modele(g,X,effets=[[118,90,100],[125,50,200]]); donne(g,X,1,False); k=obj(g,X); o0=bag(g)[k][3]; print(m,o0)
for cell in (281,280,251,252):
    tp(g,8731,cell); r=tx(g,'GA500266;168',1.2)
    if any(x.startswith('ECK') for x in r): break
verif('atelier ouvert',any(x.startswith('ECK') for x in r)); tx(g,f'EMO+{k}|1'); r=msg(dire(g,'.jets')); print(r[:300]); verif('.jets : maximums du modele change','200' in r and '100' in r and 'au-dessus' not in r,r)
fin=None
for q in ['vita']*8:
    n=len(g.log); dire(g,f'.rune {q}'); time.sleep(1.2); L=[x for x in g.log[n:] if x.startswith('EmKO+')]
    if L: fin=stats(L[-1].split('|')[-1])
verif('runes posees jusqu au nouveau maximum',fin and fin[125]!=o0[125] and fin[125]<=200,(o0,fin)); tx(g,'EV'); time.sleep(.5); sauver()
print('--- fusion d un exemplaire regle'); donne(g,X,3); i=[i for i,o in bag(g).items() if o[0]==X and o[1]>=3][0]; s,m=post(g,'exemplaire',guid=i,effets=[[118,100,100],[125,900,900]]); av=cpt(g,X); s,d=fus(g,X,1); verif('fusion : prevenu, l exemplaire regle compte comme forge',s==409 and 'Attention' in d['message'],d); c=[x for x in http_('GET',f'/api/fusions?perso={P}')[1]['objets'] if x['modele']==X][0]['confirmation']; s,d=fus(g,X,1,c); o=[o for o in bag(g).values() if o[0]==X and tier(o)==2]; verif('le surplus est garde, le bonus porte sur le jet du modele',s==200 and o and o[0][3][125]==900+30 and o[0][3][118]==115,(d,o,av)); c=http_('GET',f'/api/objets-changes?perso={P}')[1]['exemplaires']; verif('l exemplaire regle, fondu ou sorti, quitte la liste',c==[],c); post(g,'annuler',tout=True,confirme=True); g.close(); fini()
