from outils import *
v=ouvre_jeu(); print(v['dialog'],v['npc']); T=textes(v['dialog']); O=swflang.run(W+'swf/dialog_fr_1166.swf')
verif('fichier dialog : version ecrite dedans',T['VERSION']==v['dialog'],T['VERSION']); verif('rien de perdu dans le fichier',all(T['D'][k][i]==x for k in 'qa' for i,x in O['D'][k].items()) and T.get('FILE_END') is True)
print({k:x for k,x in T['D']['a'].items() if k not in O['D']['a']},{k:x for k,x in T['D']['q'].items() if k not in O['D']['q']})
compte2('zun'); g=entrer('Heroun',9,'zun'); http_('POST','/api/niveau',{'perso':g.moi,'niveau':200}); post(g,'kamas',montant=1000000)
s,d=get(g,'pnj'); verif('joueur normal refuse',s==403,d); s,m=post(g,'pnj-poser',pnj=100); verif('poser refuse sans MJ',s==403,m)
n=len(g.log); g.tx('BAADDNPC 100'); time.sleep(.4); verif('commande MJ ignoree',not any(x.startswith('BAT') for x in g.log[n:]) and not g.fin)
n=len(g.log); s,m=post(g,'mj',actif=True); verif('mode MJ',s==200 and any(x.startswith('BAIO') for x in g.log[n:]),(m,[x[:60] for x in g.log[n:]])); verif('enregistre',sql(f'select groupe from world_players where id={g.id}')=='1'); verif('etat',etat(g)['mj'])
n=len(g.log); g.tx('BAHELP ADDNPC'); time.sleep(.5); verif('console repond',any(x.startswith('BAT') for x in g.log[n:]),[x[:80] for x in g.log[n:]][:3])
tp(g,10120,298) if False else tp(g,10120); L=liste(g); print(str(L)[:600]); verif('PNJ liste',any(p['modele']==1053 for p in L['presents']))
i,c,s0=num(g,1053); base=shop(g,i); ferme(g); print(base)
# --- boutique
k0=etat(g)['kamas']; o=694
s,m=post(g,'pnj-vente',pnj=1053,partout=False,geste='prix',objet=o,prix=77); print(s,m)
if s==428: s,m=post(g,'pnj-vente',pnj=1053,partout=False,geste='prix',objet=o,prix=77,confirme=True); print(s,m)
s,m=post(g,'pnj-vente',pnj=1053,partout=False,geste='ajouter',objet=2469); verif('ajouter',s==200,m)
s,m=post(g,'pnj-vente',pnj=1053,partout=False,geste='ajouter',objet=2469); verif('ajouter deux fois refuse',s==409,m)
s,m=post(g,'pnj-vente',pnj=1053,partout=False,geste='prix',objet=2469,prix=1); verif('prix sous la revente : question',s==428,m)
s,m=post(g,'pnj-vente',pnj=1053,partout=False,geste='prix',objet=2469,prix=50000); verif('prix',s==200,m)
s,m=post(g,'pnj-vente',pnj=1053,partout=False,geste='retirer',objet=737); verif('retirer',s==200,m)
for p in (0,-5,1000000001,1.5,'3',None): s,m=post(g,'pnj-vente',pnj=1053,geste='prix',objet=2469,prix=p); verif(f'prix {p} refuse',s==400,m)
s,m=post(g,'pnj-vente',pnj=1053,geste='ajouter',objet=99999999); verif('objet inconnu refuse',s==400,m)
S=shop(g,i); verif('vitrine',S[2469][0]==50000 and 737 not in S and S[694][0]==77 and len(S)==len(base),S)
q0=qte(g,2469); r=ach(g,2469,3); verif('achat 3',r==['EBK'],r); verif('150 000 kamas, 3 objets',etat(g)['kamas']==k0-150000 and qte(g,2469)==q0+3,(k0-etat(g)['kamas'],qte(g,2469)-q0))
r=ach(g,737,1); verif('objet retire : refuse, rien paye',r==['EBE'] and etat(g)['kamas']==k0-150000,r)
r=ach(g,2469,1000); verif('trop cher : refuse',r==['EBE'] and etat(g)['kamas']==k0-150000 and qte(g,2469)==q0+3,r)
gid=[a for a,(m,q) in sac(g.id).items() if m==2469][0]; prix=int(jeu_('select prix from item_template where id=2469') or 0) if False else None
k1=etat(g)['kamas']; g.tx(f'ES{gid}|1'); time.sleep(.5); f=[x for x in fiche_v] if False else None; print('revente',etat(g)['kamas']-k1); verif('revente comptee',qte(g,2469)==q0+2 or qte(g,2469)==q0+3-1,qte(g,2469)); 
s,m=post(g,'pnj-vente',pnj=1053,geste='ajouter',objet=2469); verif('refuse pendant une boutique ouverte',s==409,m); ferme(g)
R=[x for x in fiche(g,1053)['ventes'] if x['id']==2469][0]; verif('prix de revente affiche = recu',R['revente']==etat(g)['kamas']-k1,(R,etat(g)['kamas']-k1))
# --- partout / ici
s,m=post(g,'pnj-vente',pnj=1053,partout=True,geste='prix',objet=2469,prix=60000); verif('partout',s==200,m); S=shop(g,i); ferme(g); verif('ici passe avant',S[2469][0]==50000)
s,m=post(g,'pnj-vente',pnj=1053,geste='origine',objet=2469); S=shop(g,i); ferme(g); verif('puis partout',S[2469][0]==60000,m)
s,m=post(g,'pnj-vente',pnj=1053,partout=True,geste='toutorigine'); s,m=post(g,'pnj-vente',pnj=1053,geste='toutorigine'); S=shop(g,i); ferme(g); verif('boutique d origine',S==base,m)
# --- places
s,m=post(g,'pnj-poser',pnj=1053); verif('doublon refuse',s==409,m)
n=len(g.log); s,m=post(g,'pnj-place',pnj=1053,geste='tourner'); a=gms(g.log[n:]); verif('tourner visible',a.get(1053,(0,0,0))[1:]==(c,3) and any(x==f'GM|-{i}' for x in g.log[n:]),(m,a))
n=len(g.log); s,m=post(g,'pnj-place',pnj=1053,geste='ici'); a=gms(g.log[n:]); cel=etat(g)['cellule']; verif('deplacer visible',a[1053][1]==cel and a[1053][2]%2==1,(m,a,cel))
s,m=post(g,'pnj-poser',pnj=100); verif('case prise refusee',s==409,m)
tp(g,10120,cel-1) ; n=len(g.log); s,m=post(g,'pnj-poser',pnj=100); a=gms(g.log[n:]); print(s,m,a,etat(g)['cellule'])
if s!=200:
    for d in (1,14,15,29,-14,-15,-29,28,30): 
        if tp(g,10120,cel+d)[0]==200:
            n=len(g.log); s,m=post(g,'pnj-poser',pnj=100); a=gms(g.log[n:])
            if s==200: break
verif('banquier pose',s==200 and 100 in a,(m,a)); print(fiche(g,100)['roles'],liste(g)['presents'])
b=a[100][0]; L=parle(g,b); q,p,r=dq(L); verif('dialogue d origine du banquier',(q,r)==(318,[259,329]),L)
R=rep(g,q,259); verif('banque ouverte',any(x.startswith('ECK5') for x in R),[x[:50] for x in R]); ferme(g)
n=len(g.log); s,m=post(g,'pnj-place',pnj=1053,geste='retirer'); 
if s==428: print(m); s,m=post(g,'pnj-place',pnj=1053,geste='retirer',confirme=True)
verif('retirer',s==200 and any(x.startswith('GM|-') for x in g.log[n:]) and [x['modele'] for x in liste(g)['retires']]==[1053],m)
verif('retire : plus de boutique',fiche(g,1053).get('ok') is False)
tp(g,7411); tp(g,10120); n0=len(g.log); 
last=max(j for j,x in enumerate(g.log) if x.startswith('GDM|10120')); a=gms(g.log[last:]); verif('carte rechargee',100 in a and 1053 not in a,a)
s,m=post(g,'pnj-place',pnj=1053,geste='remettre'); verif('remettre',s==200 and [x for x in liste(g)['presents'] if x['modele']==1053][0]['notes']==[],m); a=gms(g.log[-30:]); verif('place d origine',a[1053][1:]==(c,s0),a)
s,m=post(g,'pnj-place',pnj=1053,geste='remettre'); print('remettre sans changement',s,m)
s,m=post(g,'pnj-place',pnj=100,geste='remettre'); verif('remettre un ajoute refuse',s==409,m)
# --- dialogues
tp10=dict(texte='Emmène-moi.',action='teleporter',a=7411,b=-1)
D=dict(pnj=100,partout=False,texte="Salut [nom], ça va, l'ami ? On paie cher, très cher, ici !",reponses=[tp10,dict(texte='Soigne-moi.',action='soigner'),dict(texte='Montre-moi ce que tu vends.',action='boutique'),dict(texte='Ouvre ma banque.',action='banque'),dict(texte='Un texte tout neuf, à moi !',action='donner',a=2469,b=2),dict(texte="Dis-m'en plus.",action='dire',phrase='Plus rien, vraiment.')])
s,m=post(g,'pnj-dit',**D); verif('banquier : question',s==428,m)
s,m=post(g,'pnj-dit',**D,confirme=True); verif('dialogue enregistre',s==200,m)
b=num(g,100)[0]; L=parle(g,b); q,p,r=dq(L); aff=affiche(T,q,p); verif('phrase telle quelle',aff=="Salut Heroun, ça va, l'ami ? On paie cher, très cher, ici !",aff)
verif('reponses',[T['D']['a'].get(str(x)) for x in r]==['Emmène-moi.','Soigne-moi.','Montre-moi ce que tu vends.','Ouvre ma banque.','Continuer',"Dis-m'en plus."],(r,[T['D']['a'].get(str(x)) for x in r]))
v2=ouvre_jeu(); T2=textes(v2['dialog']); verif('nouvelle version',v2['dialog']>v['dialog'],(v,v2) and v2['dialog'])
g.tx('DV'); time.sleep(.3); L=parle(g,b); q,p,r=dq(L); verif('apres relance du jeu : mon texte',T2['D']['a'][str(r[4])]=='Un texte tout neuf, à moi !',r)
R=rep(g,q,r[5]); q2,p2,r2=dq(R); verif('dire',affiche(T2,q2,p2)=='Plus rien, vraiment.' and r2==[],R); g.tx('DV'); time.sleep(.3)
L=parle(g,b); q0=qte(g,2469); g.tx('DV'); time.sleep(.2); parle(g,b); R=rep(g,q,r[4]); verif('donner',qte(g,2469)==q0+2 and 'DV' in R,[x[:60] for x in R])
parle(g,b); R=rep(g,q,r[3]); verif('banque',any(x.startswith('ECK5') for x in R),[x[:50] for x in R]); ferme(g)
post(g,'pnj-vente',pnj=100,geste='ajouter',objet=2469); parle(g,b); R=rep(g,q,r[2]); verif('boutique par le dialogue',f'ECK0|{b}' in R and any(x.startswith('EL2469;') for x in R),[x[:60] for x in R]); k=etat(g)['kamas']; x=ach(g,2469,1); verif('achat',x==['EBK'] and etat(g)['kamas']<k,x); ferme(g)
v3=ouvre_jeu(); A=textes(v3['npc'],'npc')['N']['d']['100']['a']; verif('Acheter propose pour le banquier',sorted(A)==[1,3],A)
parle(g,b); R=rep(g,q,r[1]); verif('soigner',any(x.startswith('As') for x in R)); 
parle(g,b); R=rep(g,q,9999); verif('reponse inconnue : ferme',R==['DV'],R); 
parle(g,b); R=rep(g,q,r[0]); time.sleep(1); verif('teleporter',etat(g)['carte']==7411,etat(g)['carte'])
tp(g,10120)
for k,x in [('texte',''),('texte','a;b'),('texte','a|b'),('texte','<b>x</b>'),('texte',','.join('abcdefghij')),('texte','x'*501),('reponses',[tp10,tp10]),('reponses',[tp10]*7),('reponses',[dict(texte='x',action='pirate')]),('reponses',[dict(texte='x',action='donner',a=2469,b=0)]),('reponses',[dict(texte='x',action='teleporter',a=123456789,b=1)]),('reponses',[dict(texte='a`b',action='fermer')])]:
    s,m=post(g,'pnj-dit',**{**D,k:x},confirme=True); verif(f'refus {k} {str(x)[:30]}',s in(400,409),m)
# --- commandes
n=len(g.log); g.tx('BAADDNPCITEM 1053 2469 90000'); time.sleep(.5); print([x for x in g.log[n:]]); g.tx('BAADDNPCITEM 1053 2469 1'); g.tx('BADELNPCITEM 1053 737'); g.tx('BAADDNPCITEM x'); time.sleep(.6); print(g.log[n:]); S=shop(g,num(g,1053)[0]); ferme(g); verif('ADDNPCITEM DELNPCITEM',S[2469][0]==90000 and 737 not in S,S)
s,h_=http_('GET','/img/pnj/1053.svg'); verif('image',s==200,s); s,h_=http_('GET','/img/pnj/99999.svg'); verif('image inconnue',s==404)
s,x=get(g,'pnj-cherche',q='banqu'); print(str(x)[:400]); s,x=get(g,'pnj-phrases',q='merci'); print(x)
http_('POST','/api/sauver',{}); print(sql('select carte,modele,genre,valeur from module_pnj','starloco_game'))
g.close(); fini()
