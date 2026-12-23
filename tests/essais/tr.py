from fen import *
T=10207
a=entrer('Paquetun',9,'zpaqa')
print('ouvre',[x[:60] for x in dire(a,'.coffre')]); av=coffre()
for g,(m,q) in sac(a.id).items():
    if m==T:
        n=len(a.log); a.tx(f'EMO+{g}|1'); time.sleep(.6); print([x[:120] for x in a.log[n:]])
        verif('trousseau refuse',g in sac(a.id) and coffre()==av)
        break
else: print('PAS DE TROUSSEAU',sac(a.id))
a.tx('EV'); a.close()
s,d=http_('GET','/api/heros?perso=0'); print(s,str(d)[:200])
p=page(); print('page',len(str(p)),'Coffre et h' in str(p))
print(bot.OK,bot.KO)
