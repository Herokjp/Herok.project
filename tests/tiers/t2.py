from tt import *
compte2('zun'); compte2('zdeux'); g=entrer('Tierforge',9); P=g.moi; b=entrer('Tieramie',8,'zdeux')
for x in (g,b): http_('POST','/api/niveau',{'perso':x.moi,'niveau':200}); http_('POST','/api/kamas',{'perso':x.moi,'montant':1000000})
T,nom,st=jeu_("select id,name,statsTemplate from item_template where type in (1,9) and level between 25 and 120 and conditions not regexp 'PG|PJ|Ps|C' and statsTemplate regexp '(^|,)76#' and statsTemplate regexp '(^|,)7d#' and statsTemplate not regexp '(^|,)(98|99|9a|9b|9c|9d|9f|74|a[0-9a-f]|6f|80)#' and id in (select id from crafts) and panoplie not between 81 and 92 and panoplie not between 201 and 212 order by level desc limit 1").split('\t'); T=int(T); print(T,nom,st)
print('--- equiper / desequiper')
donne(g,T,9); base1=dict(bag(g)[obj(g,T)][3])
for _ in range(3): fus(g,T,1); time.sleep(1.7)
fus(g,T,2); time.sleep(.5); i=obj(g,T,3); o=bag(g)[i][3]; print('T3',o)
av=carac(g); r=tx(g,f'OM{i}|0'); time.sleep(.5); ap=carac(g); verif('equipe',obj(g,T,3,0)==i,r)
verif('stats portees exactes',all(ap[k]-av[k]==o.get(k,0) for k in av),(av,ap)); donne(g,T,2); s,d=fus(g,T,1); verif('avec equipe : refus',s==409,d)
tx(g,f'OM{i}|-1'); time.sleep(.5); verif('desequipe : stats revenues',carac(g)==av and tier(bag(g)[i])==3)
print('--- echange entre joueurs')
donne(g,T,1); [tp(x,7411,250) for x in (g,b)]
AV=cpt(g,T)
tx(g,f'ER1|{b.moi}',1); tx(b,'EA',1); 
for j in [j for j,x in bag(g).items() if x[0]==T]: r=tx(g,f'EMO+{j}|1')
vu=[m for m in b.log if m.startswith('EmKO+')][-2:]; verif('echange : tier vu par l autre',any('Tier III' in m for m in vu),vu)
time.sleep(4); tx(g,'EK',1); tx(b,'EK',1.5); verif('echange : T3 arrive, stats exactes',cpt(b,T).get(3)==1 and bag(b)[obj(b,T,3)][3]==o and cpt(g,T)=={1:AV[1]-1},(cpt(g,T),cpt(b,T)))
tx(b,f'ER1|{g.moi}',1); tx(g,'EA',1)
for j in [j for j,x in bag(b).items() if x[0]==T]: tx(b,f'EMO+{j}|1')
time.sleep(4); tx(b,'EK',1); tx(g,'EK',1.5); verif('retour',cpt(g,T)==AV and cpt(b,T)=={},(cpt(g,T),cpt(b,T))); b.close()
print('--- forgemagie')
s,d=http_('POST','/api/metier',{'perso':P,'id':63,'niveau':100}); donne(g,7493,1); tx(g,f'OM{obj(g,7493)}|1'); donne(g,1519,60); donne(g,1523,60); donne(g,1557,20)
ok=False
for cell in (281,280,251,252):
    s,d,_=tp(g,8731,cell); r=tx(g,'GA500266;168',1.2)
    if any(x.startswith('ECK') for x in r): ok=True; break
verif('atelier ouvert',ok)
k=obj(g,T,3); tx(g,f'EMO+{k}|1'); r=dire(g,'.jets'); print(msg(r)[:300]); verif('.jets : maximum du tier 3, rien au-dessus','au-dessus' not in msg(r),msg(r))
def cur(): return bag(g)[obj(g,T,3)][3] if obj(g,T,3) else None
hist=[cur()]
# bag() ne voit pas EmKO : on relit l'objet de l'atelier
def etabli():
    L=[m for m in g.log if m.startswith('EmKO+')]
    return stats(L[-1].split('|')[-1]) if L else None
R=[]
for q in ['fo']*10+['vita']*6+['pa']*2:
    n=len(g.log); r=dire(g,f'.rune {q}'); time.sleep(1.2); L=[m for m in g.log[n:] if m.startswith('EmKO+')]; e=stats(L[-1].split('|')[-1]) if L else None; R.append((q,e,msg(g.log[n:])[-90:]))
for x in R: print('  ',x)
faits=[e for q,e,_ in R if e]; verif('essais faits, tier garde a chaque fois',len(faits)>=15 and all(e.get(990)=='Tier III' for e in faits),len(faits))
fin=faits[-1]; verif('reste au-dessus du maximum normal (pas ramene)',fin.get(125,0)>base1[125] or fin.get(118,0)>base1[118],(o,fin))
tx(g,'EV'); time.sleep(.5); sauver(); g.close(); time.sleep(1.5); g=entrer('Tierforge',9); verif('apres reconnexion : tier et stats forges',cpt(g,T).get(3)==1 and bag(g)[obj(g,T,3)][3]==fin,(fin,bag(g).get(obj(g,T,3))))
print('--- fusion avec runes')
http_('POST','/api/kamas',{'perso':P,'montant':1000000}); tier3=cpt(g,T); [tx(g,f'OM{i}|-1') for i,x in bag(g).items() if x[2]==1]
F=[i for i,x in bag(g).items() if x[0]==T and tier(x)==1]; q=cpt(g,T)[1]; print('T1',q); donne(g,7493,1); tx(g,f'OM{obj(g,7493)}|1'); http_('POST','/api/sauver',{})
for cell in (281,280,251,252):
    tp(g,8731,cell); r=tx(g,'GA500266;168',1.2)
    if any(x.startswith('ECK') for x in r): break
tx(g,f'EMO+{F[0]}|1'); e=None
for _ in range(25):
    n=len(g.log); dire(g,'.rune fo'); time.sleep(1); L=[m for m in g.log[n:] if m.startswith('EmKO+')]; e=stats(L[-1].split('|')[-1]) if L else e
    if e and e.get(118,0)>base1[118]: break
tx(g,'EV'); g.close(); time.sleep(1.5); g=entrer('Tierforge',9); print('T1 forge',e)
s,d=fus(g,T,1); c=[x for x in http_('GET',f'/api/fusions?perso={P}')[1]['objets'] if x['modele']==T and x['tier']==1][0]; verif('runes : confirmation demandee',s==409 and 'Attention' in d['message'] and c['confirmation'] and cpt(g,T).get(1)==q,(d,c))
s,d=fus(g,T,1,'1-2-3'); verif('mauvaise confirmation refusee',s==409 and cpt(g,T).get(1)==q,d)
r=dire(g,'.fusion '+nom); verif('.fusion : attention','Attention' in msg(r),msg(r)); r=dire(g,'.fusion oui'); o2=bag(g)[obj(g,T,2)][3] if obj(g,T,2) else {}; verif('.fusion oui : fait, surplus de rune garde','réussie' in msg(r) and o2.get(118)==-(-base1[118]*115//100)+e[118]-base1[118],(msg(r),o2,base1,e))
g.close(); time.sleep(1); sauver(); fini()
