from outils import *
compte2('zun'); g=entrer('Herodeux',9,'zun'); B=g.moi; g.close(); time.sleep(1.5); g=entrer('Heroun',9,'zun'); A=g.moi; tp(g,7411); post(g,'mj',actif=True); r=dire(g,'.connecter Herodeux'); time.sleep(1)
def ba(c): n=len(g.log); g.tx('BA'+c); time.sleep(.6); return [x for x in g.log[n:] if x.startswith('BAT')]
verif('console du premier heros',ba('HELP ADDNPC')!=[]); print(menu(g,'jouer','Herodeux')); time.sleep(1.5); verif('fenetre au second',g.moi==B,(g.moi,A,B))
verif('second heros pas MJ : commande ignoree, pas exclu',ba('HELP ADDNPC')==[] and not g.fin); s,m=post(g,'mj',actif=True); verif('second MJ',s==200,m); http_('POST','/api/mj',{'perso':B,'actif':True})
menu(g,'jouer','Heroun'); time.sleep(1.5); post(g,'mj',actif=False); menu(g,'jouer','Herodeux'); time.sleep(1.5); verif('commandes pour le heros joue, meme si l autre n est plus MJ',ba('HELP ADDNPC')!=[] and not g.fin,g.moi)
# rôles
import collections; c=collections.Counter(); s,x=get(g,'pnj-cherche',q=''); print(x['total'],[ (p['nom'],p['roles']) for p in x['pnj'][:12]])
for q in ('banq','forgeron','chasseur','maitre','gard','marchand'):
    print(q,[(p['nom'],p['modele'],p['roles']) for p in get(g,'pnj-cherche',q=q)[1]['pnj'][:8]])
g.close(); fini()
