from fen import *
compte2('zpaqa'); compte2('zpaqb')
a=entrer('Paquetun',9,'zpaqa'); b=entrer('Paquetdeux',8,'zpaqb')
for g in (a,b): http_('POST','/api/niveau',{'perso':g.moi,'niveau':200}); http_('POST','/api/kamas',{'perso':g.moi,'montant':100000})
don(a,303,100); don(a,2469,1); don(b,303,7); time.sleep(.5)
def kam(): return sum(int(x) for x in sql('select kamas from world_players').split())+coffre()[0]
K0=kam(); T0=total(303); G0=total(2469)
def ouvrir(g):
    n=len(g.log); dire(g,'.coffre'); return g.log[n:]
r=ouvrir(a); verif('ouverture : ECK5 puis EL',any(x.startswith('ECK5') for x in r) and any(x.startswith('EL') for x in r),r)
def gu(pid,mod): return next((i for i,(m,q) in sac(pid).items() if m==mod),None)
def mv(g,p):
    n=len(g.log); g.tx(p); time.sleep(.5); return [x for x in g.log[n:] if x!='BN']
g1=gu(a.id,303); r=mv(a,f'EMO+{g1}|30'); verif('depot partiel',any(x.startswith('EsKO+') for x in r) and any(x.startswith('OQ') for x in r),r)
c=coffre()[1]; cg=next(i for i,(m,q) in c.items() if m==303); verif('base',c[cg][1]==30 and sac(a.id)[g1][1]==70,c)
r=mv(a,f'EMO+{g1}|999'); verif('depot du reste, fusion',coffre()[1][cg][1]==100 and g1 not in sac(a.id) and 'OR%d'%g1 in r,r)
ge=gu(a.id,2469); r=mv(a,f'EMO+{ge}|1'); verif('depot objet entier',ge in coffre()[1] and ge not in sac(a.id),r)
r=ouvrir(b); verif('deuxieme fenetre voit le contenu',any(x.startswith('EL') and '%x~'%ge in x.lower() for x in r),r)
n=len(a.log); r=mv(b,f'EMO-{ge}|1'); verif('retrait par un autre compte',ge in sac(b.id) and ge not in coffre()[1] and any(x.startswith('OAKO') for x in r),r); verif('premiere fenetre prevenue','EsKO-%d'%ge in a.log[n:],a.log[n:])
r=mv(b,f'EMO-{cg}|40'); verif('retrait partiel fusionne',coffre()[1][cg][1]==60 and sac(b.id)[gu(b.id,303)][1]==47 and any(x.startswith('OQ') for x in r),r)
r=mv(b,f'EMO-{cg}|500'); verif('retrait du reste',cg not in coffre()[1] and sac(b.id)[gu(b.id,303)][1]==107,r)
for p in ('EMO+999999|1','EMO-999999|1',f'EMO-{ge}|1',f'EMO+{gu(b.id,303)}|5',f'EMO+{gu(b.id,303)}|-5'): mv(a,p)
verif('demandes fausses sans effet',coffre()[1]=={} and total(303)==T0,(coffre(),total(303)))
r=mv(a,'EMG5000'); verif('depot kamas',coffre()[0]==5000 and 'EsKG5000' in r,r)
mv(a,'EMG999999999'); k=coffre()[0]; mv(b,'EMG-3000'); mv(b,'EMG-999999999'); verif('kamas',coffre()[0]==0 and k>5000,(k,coffre()))
verif('kamas conserves',kam()==K0)
mv(b,f'EMO+{gu(b.id,303)}|107')
def rafale(g,ids,cids):
    for i in range(150):
        try: g.tx(random.choice([f'EMO-{random.choice(cids)}|{random.randint(1,9)}',f'EMO+{random.choice(ids)}|{random.randint(1,9)}',f'EMG{random.randint(-900,900)}']))
        except OSError: break
        time.sleep(.004)
for tour in range(3):
    cids=list(coffre()[1]) or [1]; ts=[threading.Thread(target=rafale,args=(g,[i for i in sac(g.id)] or [1],cids)) for g in (a,b)]; [t.start() for t in ts]; [t.join() for t in ts]; time.sleep(3)
verif('rafale : fenetres encore la',not a.fin and not b.fin)
verif('rafale : objets conserves',total(303)==T0 and total(2469)==G0,(total(303),T0)); verif('rafale : kamas conserves',kam()==K0)
mv(b,f'EMO-{next((i for i,(m,q) in coffre()[1].items() if m==303),1)}|9999')
x=gu(b.id,303)
for i in range(20): b.tx(f'EMO+{x}|1')
b.close(); time.sleep(2); verif('coupure pendant les depots : objets conserves',total(303)==T0,total(303))
b=entrer('Paquetdeux',8,'zpaqb'); r=ouvrir(b); verif('reouverture apres coupure',any(x.startswith('ECK5') for x in r),r)
r=dire(b,'.coffre'); verif('deja ouvert : refuse',not any(x.startswith('ECK') for x in r),r)
n=len(b.log); b.tx('EV'); time.sleep(.5); verif('fermeture','EV' in b.log[n:]); a.tx('EV'); time.sleep(.3)
print('coffre laisse',coffre(),total(303)); a.close(); b.close(); print(bot.OK,'ok',bot.KO,'echecs')
