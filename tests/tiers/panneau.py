from tt import *
def panneau(*a):
    e=dict(os.environ,NOMJEU='Fusionpanel',ECRAN='1068x825x24',GRAND='1068x825'); e.pop('_JAVA_OPTIONS',None)
    r=subprocess.run(['/home/claude/menujeu-test/essai.sh','sans','',*map(str,a)],env=e,capture_output=True,text=True).stdout
    if 'EXC' in r or 'vivant: oui' not in r: print('PANNEAU',r[-600:])
O=['touche','F9','dort','2','clic',690,251,'dort','2']; F=['clic',799,445]; P_='/home/claude/env-menus/res/'
compte2('zpan'); g=entrer('Fusionpanel',9,'zpan'); P=g.moi
if len(sys.argv)<2:
    http_('POST','/api/niveau',{'perso':P,'niveau':200}); http_('POST','/api/kamas',{'perso':P,'montant':-kam(g)+100000 if kam(g) else 100000})
    H=int(jeu_("select id from item_template where name=\"Bottes d'Hogmeiser\"")); donne(g,H,9); k=kam(g)
    panneau(*O,'photo',P_+'f1.png',*F,'dort','2','photo',P_+'f2.png',*F,'dort',2,*F,'dort',2,'photo',P_+'f3.png')
    verif('panneau : 9 T1 -> 3 T2',cpt(g,H)=={2:3} and k-kam(g)==3*760,(cpt(g,H),k-kam(g)))
    panneau(*O,*F,'dort',2,'photo',P_+'f4.png'); verif('panneau : T2 -> T3',cpt(g,H)=={3:1} and k-kam(g)==3*760+3800,(cpt(g,H),k-kam(g)))
    donne(g,H,3); http_('POST','/api/kamas',{'perso':P,'montant':-(kam(g)-100)})
    panneau(*O,'photo',P_+'f5.png',*F,'dort',2); verif('panneau : pas assez de kamas',cpt(g,H)=={1:3,3:1} and kam(g)==100,cpt(g,H))
    http_('POST','/api/kamas',{'perso':P,'montant':100000})
    A=int(jeu_("select id from item_template where name='Bracelet Magique de Farle'")); donne(g,H,2,False)
    s,d=http_('GET','/api/butin?q=bouftou'); print(d)
else:
    H=int(jeu_("select id from item_template where name=\"Bottes d'Hogmeiser\""))
    s,d=http_('GET',f'/api/fusions?perso={P}'); o=[x for x in d['objets'] if x['modele']==H and x['tier']==1][0]; print(o); verif('runes : confirmation annoncee',o['confirmation']!='',o)
    s,d=fus(g,H,1); verif('runes : refus sans confirmation',s==409 and 'Attention' in d['message'],d); av=cpt(g,H)
    panneau(*O,*F,'dort',1,'photo',P_+'f6.png',*['clic',882,518],'dort',1); verif('panneau : annuler ne fusionne pas',cpt(g,H)==av,cpt(g,H))
    panneau(*O,*F,'dort',1,'clic',752,518,'dort',2,'photo',P_+'f7.png'); verif('panneau : fusion confirmee',cpt(g,H)=={1:av[1]-3,2:1,3:1},(av,cpt(g,H)))
    panneau('touche','F9','dort',2,'clic',724,251,'dort',1,'clic',700,390,'texte','bouftou','touche','Return','dort',2,'photo',P_+'f8.png')
    n,dbl=base(H); sauver(); verif('sac = base',base(H)[0]=={**{1:0,2:0,3:0},**cpt(g,H)} and base(H)[1]==0,(base(H),cpt(g,H)))
g.close(); time.sleep(1); fini()
