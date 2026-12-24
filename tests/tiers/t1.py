from tt import *
compte2('zun'); compte2('zdeux'); sql("update world_accounts set subscribe=4102444800000 where account='zun'"); g=entrer('Tierun',9); P=g.moi
http_('POST','/api/niveau',{'perso':P,'niveau':200}); http_('POST','/api/kamas',{'perso':P,'montant':1000000})
H=int(jeu_("select id from item_template where name=\"Bottes d'Hogmeiser\"")); print('bottes',H)
print('--- fusion normale')
donne(g,H,2); r=dire(g,'.fusion'); verif('2 exemplaires : liste vide, « plus qu un »','Rien' in msg(r) and "Plus qu'un" in msg(r),msg(r))
s,d=fus(g,H,1); verif('pas assez : refus',s==409 and 'Il faut 3' in d['message'],d)
donne(g,H,1); r=dire(g,'.fusion'); verif('liste','1. ' in msg(r) and '760' in msg(r),msg(r))
k=kam(g); r=dire(g,'.fusion 1'); verif('fusion T1 -> T2','réussie' in msg(r) and cpt(g,H)=={2:1},(msg(r),r))
o=bag(g)[obj(g,H,2)][3]; verif('stats T2 exactes',{x:o.get(x) for x in (124,119,115,121,182,125)}=={124:48,119:48,115:6,121:5,182:1,125:48} and o[990]=='Tier II',o)
verif('cout',k-kam(g)==760,(k,kam(g))); n,dbl=base(H); verif('base = sac',n=={1:0,2:1,3:0} and dbl==0,(n,dbl))
print('--- refus')
time.sleep(1.7); donne(g,H,2); s,d=fus(g,H,1); verif('tiers melanges : refus',s==409 and 'Il faut 3' in d['message'] and cpt(g,H)=={1:2,2:1},(d,cpt(g,H)))
i=obj(g,H,1); r=tx(g,f'OM{i}|5'); eqp=obj(g,H,1,5); print('equipe',eqp)
if eqp: donne(g,H,1); s,d=fus(g,H,1); verif('exemplaire equipe non compte',s==409,(d,[o for o in bag(g).values() if o[0]==H])); tx(g,f'OM{eqp}|-1'); verif('desequipe : pile de 3',cpt(g,H)=={1:3,2:1},cpt(g,H))
else: donne(g,H,1)
K=kam(g); http_('POST','/api/kamas',{'perso':P,'montant':-(K-759)}); s,d=fus(g,H,1); verif('759 kamas : refus',s==409 and '760' in d['message'] and cpt(g,H)=={1:3,2:1} and kam(g)==759,d)
http_('POST','/api/kamas',{'perso':P,'montant':1000000}); dire(g,'.banque'); 
if any(m.startswith('ECK5') for m in g.log[-12:]): r=dire(g,'.fusion Bottes d\'Hogmeiser'); verif('banque ouverte : refus','fenêtre' in msg(r) and cpt(g,H)=={1:3,2:1},msg(r)); s,d=fus(g,H,1); verif('banque ouverte, menu : refus',s==409,d); tx(g,'EV')
dire(g,'.coffre'); r=dire(g,'.fusion Bottes'); verif('coffre ouvert : refus','fenêtre' in msg(r) and cpt(g,H)=={1:3,2:1},msg(r)); tx(g,'EV')
for b in ({'modele':999999,'tier':1},{'modele':H,'tier':9},{'modele':H,'tier':0},{'modele':H,'tier':'x'},{'tier':1}): s,d=http_('POST','/api/fusion',{'perso':P,**b}); verif(f'demande fausse {b}',s>=400 and cpt(g,H)=={1:3,2:1},(s,d))
for t in ('.fusion 0','.fusion 99','.fusion oui','.fusion zzz','.fusion -1','.fusion 1 1'): r=dire(g,t); verif(t,cpt(g,H)=={1:3,2:1} and msg(r),msg(r))
print('--- double demande')
donne(g,H,3); R=[]
ts=[threading.Thread(target=lambda:R.append(fus(g,H,1))) for _ in range(5)]
for x in ts: x.start()
for _ in range(3): g.tx("BM*|.fusion bottes d'hogmeiser|")
for x in ts: x.join()
time.sleep(1); verif('8 demandes ensemble : une seule fusion',sum(s==200 for s,_ in R)<=1 and cpt(g,H)=={1:3,2:2},(R,cpt(g,H)))
time.sleep(1.6); s,d=fus(g,H,1); verif('T2 x3',s==200 and cpt(g,H)=={2:3},d); time.sleep(1.6)
s,d=fus(g,H,2); o=bag(g)[obj(g,H,3)][3]; verif('T2 -> T3',s==200 and cpt(g,H)=={3:1} and {x:o.get(x) for x in (124,119,115,121,182,125)}=={124:60,119:60,115:6,121:5,182:1,125:60},(d,o))
s,d=fus(g,H,3); verif('T3 ne monte plus',s>=400 and cpt(g,H)=={3:1},d)
n,dbl=base(H); verif('9 T1 = 1 T3 en base',n=={1:0,2:0,3:1} and dbl==0,(n,dbl))
s,d=http_('GET',f'/api/fusions?perso={P}'); print('api',s,str(d)[:200])
print('--- jets differents : le meilleur sert de base')
A=int(jeu_("select id from item_template where name='Bracelet Magique de Farle'")); donne(g,A,1); 
for _ in range(4): donne(g,A,1,False)
L=[o[3] for o in bag(g).values() if o[0]==A for _ in range(o[1])]; m=max(L,key=lambda s:s.get(125,0)+s[118]); best=[s for s in L if s[125]==50][0]
s,d=fus(g,A,1); o=bag(g)[obj(g,A,2)][3]; verif('base = exemplaire parfait, 2 autres restent',s==200 and o[125]==58 and o[118]==35 and o[213]==5 and cpt(g,A)=={1:2,2:1},(d,o,cpt(g,A)))
print('--- reconnexion'); av={i:o for i,o in bag(g).items() if o[0] in (H,A)}
g.close(); time.sleep(2); g=entrer('Tierun',9); ap={i:o for i,o in bag(g).items() if o[0] in (H,A)}; verif('reconnexion identique',av==ap,(av,ap))
print('--- piles, banque, coffre, echange')
donne(g,H,9)
for _ in range(3): fus(g,H,1); time.sleep(1.7)
donne(g,H,2)
E0=eq(base(H)[0]); A0=eq(base(A)[0])
def mouv(nom,p): 
    r=tx(g,p,.7); return r
def passe(nom,ouvre):
    dire(g,ouvre); av=cpt(g,H); st={tier(o):o[3] for o in bag(g).values() if o[0]==H}
    if not any(m.startswith('ECK') for m in g.log[-15:]): verif(nom+' ouvert',False,g.log[-5:]); return
    for i in [i for i,o in bag(g).items() if o[0]==H]: r=tx(g,f'EMO+{i}|{1 if bag(g)[i][1]>1 else 1}')
    c=[m for m in g.log if m.startswith('EsKO+')][-3:]; verif(nom+' : depot vu avec son tier',sum('Tier' in m for m in c)==2,c)
    tx(g,'EV'); n=len(g.log); dire(g,ouvre); el=next(m for m in g.log[n:] if m.startswith('EL'))
    ids=[int(x.split('~')[0].lstrip('EL').lstrip('O'),16) for x in el[2:].split(';') if len(x.split('~'))>1 and int(x.split('~')[1],16)==H]; verif(nom+' : 3 lignes distinctes',len(ids)==3 and el.count('Tier II,')==1 and el.count('Tier III')==1,el[:300])
    for i in ids: tx(g,f'EMO-{i}|9')
    tx(g,'EV'); verif(nom+' : tout revient identique',cpt(g,H)==av and {tier(o):o[3] for o in bag(g).values() if o[0]==H}==st,(av,cpt(g,H)))
passe('coffre partage','.coffre'); passe('banque','.banque')
g.close(); time.sleep(1); sauver(); n,dbl=base(H); verif('comptage',eq(n)==E0 and dbl==0,(n,dbl,E0)); fini()
