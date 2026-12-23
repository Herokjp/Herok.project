from tt import *
compte2('zun'); g=entrer('Tieranneau',9); P=g.moi; T=8466; http_('POST','/api/niveau',{'perso':P,'niveau':200}); http_('POST','/api/kamas',{'perso':P,'montant':1000000})
donne(g,T,3); fus(g,T,1); time.sleep(.5); i=obj(g,T,2); o=bag(g)[i][3]; av=carac(g); r=tx(g,f'OM{i}|2'); ap=carac(g); verif('anneau T2 equipe, stats exactes',bag(g)[i][2]==2 and all(ap[k]-av[k]==o.get(k,0) for k in av),(o,av,ap,r[:3]))
g.close(); time.sleep(1.5); g=entrer('Tieranneau',9); verif('equipe apres reconnexion',bag(g)[i][2]==2 and carac(g)==ap and bag(g)[i][3]==o); tx(g,f'OM{i}|-1'); verif('desequipe',carac(g)==av); g.close(); fini()
