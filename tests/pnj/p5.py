# echanges entre un MJ et un joueur normal, dans les deux sens
from outils import *
compte2('zun'); compte2('zdeux'); a=entrer('Mjun',9,'zun'); b=entrer('Normal',8,'zdeux'); tp(a,7411); tp(b,7411); post(a,'kamas',montant=5000); post(b,'kamas',montant=5000); donne(a,2469,2)
if os.environ.get('MJ')=='1': post(b,'mj',actif=False)
else: post(a,'mj',actif=True)
print(etat(a)['mj'],etat(b)['mj'])
n=len(a.log); b.tx(f'ER1|{a.moi}'); time.sleep(.6); print('normal -> MJ',[x for x in b.log[-3:] if x.startswith('ER')]); verif('un joueur normal ne peut pas proposer (connu)',not any(x.startswith('ERK') for x in a.log[n:]))
n=len(b.log); a.tx(f'ER1|{b.moi}'); time.sleep(.6); verif('MJ -> normal : demande recue',any(x.startswith('ERK') for x in b.log[n:]),b.log[n:][:3])
b.tx('EA'); time.sleep(.6); i=[k for k,(m,q) in sac(a.moi).items() if m==2469]; i=i or list(k for k,o in bag(a).items() if o[0]==2469); a.tx(f'EMO+{i[0]}|1'); time.sleep(.4); b.tx('EMG1000'); time.sleep(2.5); a.tx('EK'); time.sleep(.5); b.tx('EK'); time.sleep(1.5)
verif('echange : kamas',(etat(a)['kamas'],etat(b)['kamas'])==(6000,4000),(etat(a)['kamas'],etat(b)['kamas'])); verif('echange : objet',(qte_:=[(http_('POST','/api/sauver',{}),time.sleep(.4),sum(q for m,q in sac(x.moi).values() if m==2469))[2] for x in (a,b)])==[1,1],qte_)
a.close(); b.close(); fini()
