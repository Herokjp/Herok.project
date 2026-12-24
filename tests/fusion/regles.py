# regles.py : exemplaires choisis, apercu = resultat, refus, demandes simultanees, comptage avant, apres et apres redemarrage
import sys; sys.path[:0]=['/home/claude/env-fusion/t-tiers']
from tt import *
compte2('zun'); compte2('zdeux'); g=entrer('Fusun',9); P=g.moi; z=entrer('Fusdeux',8,'zdeux')
for x in (g,z): http_('POST','/api/niveau',{'perso':x.moi,'niveau':200}); http_('POST','/api/kamas',{'perso':x.moi,'montant':3000000})
H=int(jeu_("select id from item_template where name=\"Bottes d'Hogmeiser\"")); A=int(jeu_("select id from item_template where name='Bracelet Magique de Farle'"))
def lis(q,p=P): return http_('GET',f'/api/{q}perso={p}' if q.endswith('?') else f'/api/{q}&perso={p}')
def apercu(ids,p=P): return lis('fusion-apercu?exemplaires='+','.join(map(str,ids)),p)
def fait(ids,conf='',p=P): return http_('POST','/api/fusion',{'perso':p,'exemplaires':ids,'confirmation':conf})
def photo(): return {i:(o[1],o[2],str(sorted(o[3].items(),key=str))) for i,o in bag(g).items()},kam(g),sql(f"select objets,kamas from world_players where id={P}"),sql("select count(*),sum(quantity),max(id) from world_objects")
def ids(t,ti=1): return [i for i,o in bag(g).items() if o[0]==t and tier(o)==ti for _ in range(o[1])]
def pause(): time.sleep(1.6)
print('--- choix et apercu')
for _ in range(9): donne(g,A,1,False)
sauver(); L=ids(A); verif('9 bracelets',len(L)==9,L); S={i:bag(g)[i][3] for i in L}
D=[x for x in lis('fusions?')[1]['objets'] if x['modele']==A][0]; ordre=[e['id'] for e in D['exemplaires']]; print('jets',[(e['id'],e['jet'],e['quantite']) for e in D['exemplaires']])
verif('liste : tous mes exemplaires',sorted(ordre)==sorted(set(L)) and D['possible'] and D['auto'][0]==ordre[0])
s,f=lis(f'fusion-objet?id={ordre[0]}'); o=S[ordre[0]]; verif('fiche = objet du client',s==200 and {x['valeur'] for x in f['stats']}>={o[125],o[118]} and all(x['min']<=x['valeur']<=x['max'] for x in f['stats'] if 'min' in x),(f,o))
trio=[i for i in L if i!=ordre[0]][1:4]; av=photo(); s,a=apercu(trio); print('   ',a.get('nom'),[(x['nom'],x['avant'],x['apres']) for x in a.get('stats',[])]); verif('apercu',s==200 and a['tier']==2 and a['chance']==100 and a['empeche']=='',a)
for _ in range(5): apercu(trio)
sauver(); verif('apercu : rien ne change',photo()==av,(av,photo()))
s,r=fait(trio); verif('fusion des trois choisis',s==200 and r['reussi'] and r['objet']['tier']==2,r); ap=bag(g)
verif('les trois choisis partis, les autres intacts',all(ids(A).count(i)==L.count(i)-trio.count(i) for i in set(L)) and len(ids(A))==6 and cpt(g,A)=={1:6,2:1},(cpt(g,A)))
verif('resultat = apercu',[x['apres'] for x in a['stats']]==[x['valeur'] for x in r['objet']['stats']] and ap[r['objet']['id']][3][125] in [x['apres'] for x in a['stats']],(a,r))
n,dbl=base(A); verif('base = sac',n=={1:6,2:1,3:0} and dbl==0,(n,dbl))
print('--- refus'); pause(); L=ids(A); donne(g,H,5); h=ids(H); t2=ids(A,2)[0]; dz=[]; http_('POST','/api/objet',{'perso':z.moi,'id':A,'quantite':3,'parfait':False}); time.sleep(.4); dz=[i for i,o in bag(z).items() if o[0]==A for _ in range(o[1])]
av=photo()
for nom,x in (('un exemplaire deux fois',[L[0],L[0],L[1]] if L.count(L[0])==1 else [L[0]]*3),('objets differents',[L[0],L[1],h[0]]),('tiers differents',[L[0],L[1],t2]),('objets d un autre',dz[:3]),('un seul d un autre',[L[0],L[1],dz[0]]),('inconnu',[L[0],L[1],2147483000])):
    s,d=apercu(x); s2,d2=fait(x); verif('refus : '+nom,s==s2==409 and photo()==av,(s,d,s2,d2)); print('       ',d2['message'])
for x in ([L[0]]*2,[L[0]]*4,[],['a','b','c'],[1.5,2,3],[-1,0,1],'1,2,3',None,[str(L[0]),L[1],L[2]]): s,d=fait(x); verif(f'demande fausse {x}',s in (400,409) and photo()==av,(s,d))
for q in ('fusion-apercu?exemplaires=1,2','fusion-apercu?exemplaires=1,2,99999999999','fusion-apercu?exemplaires=a,b,c','fusion-apercu?x=1','fusion-objet?id=x','fusion-objet?x=1'): s,d=lis(q); verif('lecture fausse '+q,s in (400,409),(s,d))
s,d=lis(f'fusion-objet?id={dz[0]}'); verif('fiche d un autre : refus',s==409,(s,d))
i=h[0]; tx(g,f'OM{i}|5'); eqp=obj(g,H,1,5); verif('bottes equipees',eqp is not None); reste=[x for x in ids(H) if x!=eqp]; s,d=apercu([eqp]+reste[:2]); s2,d2=fait([eqp]+reste[:2]); verif('refus : equipe',s==s2==409 and 'équipé' in d2['message'],d2)
M=[x for x in lis('fusions?')[1]['autres'] if x['id']==eqp]; verif('liste : raison donnee',M and 'équipé' in M[0]['raison'],M); tx(g,f'OM{eqp}|-1')
dire(g,'.coffre'); s,d=fait(L[:3]); verif('refus : coffre ouvert',s==409 and cpt(g,A)=={1:6,2:1},d); s,a=apercu(L[:3]); verif('apercu : dit pourquoi',s==200 and a['empeche'],a); tx(g,'EV')
s,a=apercu(L[:3]); verif('apercu avant de jeter',s==200); tx(g,f'OD{L[1]}|1'); s,d=fait(L[:3]); verif('jete entre-temps : refus propre',s==409 and 'plus dans ton sac' in d['message'] and len(ids(A))==5,(d,cpt(g,A)))
k=kam(g); http_('POST','/api/kamas',{'perso':P,'montant':-(k-5)}); s,a=apercu(ids(A)[:3]); s2,d=fait(ids(A)[:3]); verif('kamas manquants',a['empeche'] and s2==409 and kam(g)==5 and len(ids(A))==5,(a,d)); http_('POST','/api/kamas',{'perso':P,'montant':3000000})
print('--- double clic et demandes simultanees')
sauver(); donne(g,H,4); h=ids(H); print('   piles',{i:bag(g)[i][1] for i in set(h)}); verif('9 bottes',len(h)==9); k=kam(g); R=[]; ts=[threading.Thread(target=lambda: R.append(fait([h[0]]*3))) for _ in range(6)]; [t.start() for t in ts]; [t.join() for t in ts]
verif('6 demandes pour la meme pile : une fusion',sum(s==200 for s,_ in R)==1 and cpt(g,H)=={1:6,2:1} and k-kam(g)==760,([s for s,_ in R],cpt(g,H),k-kam(g)))
pause(); L=ids(A)[:3]; R=[]; ts=[threading.Thread(target=lambda: R.append(fait(L))) for _ in range(6)]; [t.start() for t in ts]; [t.join() for t in ts]; verif('6 demandes pour trois exemplaires : une fusion',sum(s==200 for s,_ in R)==1 and cpt(g,A)=={1:2,2:2},([d for _,d in R],cpt(g,A)))
print('--- II vers III, essais jusqu a un echec et une reussite'); sauver(); vu=set(); tours=0
while vu!={True,False} and tours<30:
    tours+=1
    while cpt(g,H).get(2,0)<3:
        donne(g,H,3); h=[i for i in ids(H)][:1]; pause(); s,d=fait(h*3); assert s==200,d
    pause(); t=ids(H,2)[:3]; s,a=apercu(t); av=cpt(g,H); k=kam(g); s,r=fait(t); ap=cpt(g,H); b=bag(g)[r['objet']['id']]; vu.add(r['reussi'])
    if r['reussi']: ok=ap.get(2,0)==av[2]-3 and ap.get(3,0)==av.get(3,0)+1 and tier(b)==3 and [x['apres'] for x in a['stats']]==[x['valeur'] for x in r['objet']['stats']]
    else: ok=ap.get(2,0)==av[2]-2 and ap.get(3,0)==av.get(3,0) and tier(b)==2 and [x['avant'] for x in a['stats']]==[x['valeur'] for x in r['objet']['stats']]
    verif(f'essai {tours} : {"reussi" if r["reussi"] else "rate"}, compte juste',ok and a['chance']==25 and k-kam(g)==a['cout'],(av,ap,r,a))
verif('un echec et une reussite vus',vu=={True,False},tours)
t3=ids(H,3)[0]; s,d=fait([t3,t3,t3]); verif('refus : Tier III',s==409,d)
print('--- runes'); L=ids(A)[:3] if len(ids(A))>2 else None
for _ in range(3): donne(g,A,1,False)
sauver(); L=ids(A)[:3]; s,d=http_('POST','/api/objets-exemplaire',{'perso':P,'guid':L[0],'effets':[[118,90,90],[125,40,40]]}); time.sleep(.5); print('   ',d.get('message')); L=ids(A)[-3:] if L[0] not in ids(A) else ids(A)[:3]; pause()
s,a=apercu(L); s2,d=fait(L); verif('runes : accord demande, rien de fait',a['confirmation'] and s2==409 and 'Attention' in d['message'] and all(i in ids(A) for i in L),(a,d)); s2,d=fait(L,'1-2-3'); verif('runes : mauvais accord',s2==409,d); s2,d=fait(L,a['confirmation']); verif('runes : accord donne, resultat = apercu',s2==200 and [x['apres'] for x in a['stats']]==[x['valeur'] for x in d['objet']['stats']],(a,d))
print('--- compte normal'); compte2('zsimple'); y=entrer('Fussimple',8,'zsimple'); verif('compte normal',http_('POST','/api/kamas',{'perso':y.moi,'montant':5})[0]==403)
s,d=lis('fusions?',y.moi); s2,d2=apercu(L,y.moi); s3,d3=fait(L,'',y.moi); s4,d4=lis(f'fusion-objet?id={L[1]}',y.moi); verif('ses propres objets seulement',(s,s2,s3,s4)==(200,409,409,409),(s,s2,s3,s4)); y.close()
print('--- ancien choix automatique'); donne(g,H,3); pause(); av=cpt(g,H); r=dire(g,".fusion bottes d'hogmeiser"); verif('.fusion marche toujours',cpt(g,H).get(2,0)==av.get(2,0)+1,msg(r))
print('--- redemarrage'); av={i:o for i,o in bag(g).items() if o[0] in (A,H)}; nA,nH=cpt(g,A),cpt(g,H); k=kam(g); sauver()
for t,c in ((A,nA),(H,nH)): n,dbl=base(t); verif('base = sac',n[1]-(3 if t==A else 0)==c.get(1,0) and n[2]==c.get(2,0) and n[3]==c.get(3,0) and dbl==0,(n,c,dbl))
g.close(); z.close(); time.sleep(2); srv('stop'); srv('start'); g=entrer('Fusun',9); ap={i:o for i,o in bag(g).items() if o[0] in (A,H)}
verif('apres redemarrage : memes objets, memes stats, memes kamas',ap==av and kam(g)==k,(len(av),len(ap),k,kam(g))); g.close(); fini()
