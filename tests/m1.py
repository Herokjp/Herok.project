from essai import *
compte2('zun'); g=entrer('Encyclun',3); P=g.moi; http_('POST','/api/niveau',{'perso':P,'niveau':100}); http_('POST','/api/kamas',{'perso':P,'montant':1000000})
donne(g,2411,3); donne(g,2469,1)
print('modules',http_('GET','/api/catalogue')[1]['modules'],'heros',http_('GET','/api/heros?perso=0')[1])
try:
    lance(); 
    for i in range(60):
        time.sleep(1)
        if i>8 and (E("return V().w.getBrowserViews().length") or 0)==1: break
    t0=i; time.sleep(4); f,b,p=geo(); print('barre apres',t0,'s',f,b,p)
    print('boutons',bar("[...document.links].map(a=>[a.id,a.hidden,a.title,Math.round(a.getBoundingClientRect().left*10)/10,a.getBoundingClientRect().width])"))
    photo('00-barre')
    ok('panneau charge avant ouverture',(pan(ETAT) or {}).get('menu')=='outils'); print('visibilite',pan('[document.hidden,ouvert]'))
    ATT={'outils':[],'encyclo':[],'atelier':['Fusion','Forgemagie','Apparats'],'voyage':[],'heros':[],'admin':['Objets','Personnage','Téléportation','PNJ','Serveur']}
    for m,o in ATT.items():
        clic(m); time.sleep(.8); e=pan(ETAT); f,b,p=geo(); ok('ouvre '+m,p and e['menu']==m and e['onglets']==o and not e['ligne'] and actif()==m,e); photo('1-'+m)
    clic('admin'); f,b,p=geo(); ok('second clic ferme',p is None and actif()=='')
    x('touche','F9'); time.sleep(.5); ok('F9 rouvre le dernier',geo()[2] and pan(ETAT)['menu']=='admin' and actif()=='admin')
    x('touche','Escape'); time.sleep(.4); ok('Echap ferme',geo()[2] is None)
    # chaque onglet
    for m,ts in (('admin',['objets','perso','tp','pnj','serveur']),('atelier',['fusion','forge','apparat']),('voyage',['auto'])):
        clic(m)
        for t in ts: pan(f"document.getElementById('t-{t}').click()"); time.sleep(1.3); e=pan(ETAT); ok('onglet '+t,e['page']==['p-'+t],e); photo('2-'+t)
    # memoire
    clic('admin'); pan("document.getElementById('t-objets').click();document.getElementById('o-q').value='bouftou';chercherObjets()"); time.sleep(.8); pan("document.querySelector('main').scrollTop=333")
    clic('encyclo'); time.sleep(1); pan("document.getElementById('e-q').value='boufton';filtrer()"); time.sleep(.3); pan("document.querySelector('main').scrollTop=150"); h=pan(ETAT)['haut']
    clic('voyage'); ok('voyage garde Autopilote',pan(ETAT)['actif']=='t-auto'); clic('admin'); e=pan(ETAT); ok('admin garde recherche et place',e['actif']=='t-objets' and e['haut']==333 and pan("document.getElementById('o-q').value")=='bouftou',e)
    clic('encyclo'); time.sleep(.4); e=pan(ETAT); ok('encyclo garde recherche et place',e['haut']==h>0 and pan("document.getElementById('e-q').value")=='boufton',(e['haut'],h))
    x('touche','F9'); time.sleep(.3); x('touche','F9'); time.sleep(.6); e=pan(ETAT); ok('fermer/rouvrir garde la place',e['haut']==h and e['menu']=='encyclo',(e['haut'],h))
    # clavier
    clic('atelier'); x('touche','Tab'); a=pan("document.activeElement.id||document.activeElement.className||document.activeElement.tagName"); x('touche','Tab'); a2=pan("document.activeElement.id||document.activeElement.className||document.activeElement.tagName"); ok('Tab',a!=a2,(a,a2))
    pan("document.getElementById('t-apparat').click();document.getElementById('t-apparat').focus()"); x('touche','Right'); ok('fleche droite boucle dans le menu',pan(ETAT)['actif']=='t-fusion')
    pan("document.getElementById('fermer').click()"); time.sleep(.3); ok('croix ferme',geo()[2] is None)
    # une action par menu, par de vrais clics de page
    msg=lambda: pan("document.getElementById('message').textContent+'|'+document.getElementById('message').className")
    clic('admin'); time.sleep(.5); pan("document.querySelector('#o-liste li button:last-child').click()"); time.sleep(1.2); m=msg(); ok('admin : donner',m.endswith('|') and len(m)>1,m)
    clic('atelier'); pan("document.getElementById('t-fusion').click()"); time.sleep(1.5); print('fusion',pan("[document.getElementById('u-nom').textContent,document.getElementById('u-fusionner').disabled]")); pan("document.getElementById('u-fusionner').click()"); time.sleep(1.5); m=msg(); ok('atelier : fusionner',m.startswith('Fusion'),m); photo('3-fusion')
    clic('encyclo'); time.sleep(.5); pan("ouvrirFiche('objet',2411)"); time.sleep(1); photo('3-fiche'); pan("[...document.querySelectorAll('#e-fiche button')].find(b=>/donner/.test(b.textContent)).click()"); time.sleep(1); m=msg(); ok('encyclo : donner',m.endswith('|') and len(m)>1,m)
    pan("ouvrirFiche('monstre',101)"); time.sleep(1); n=len(g.log); pan("[...document.querySelectorAll('#e-fiche button')].find(b=>/Téléporter/.test(b.textContent)).click()"); time.sleep(1.5); m=msg(); ok('encyclo : teleporter',any(z.startswith('GDM') for z in g.log[n:]),m)
    clic('admin'); pan("document.getElementById('t-tp').click()"); time.sleep(.3); n=len(g.log); pan("document.querySelector('#l-liste button').click()"); time.sleep(1.5); ok('admin : teleporter',any(z.startswith('GDM') for z in g.log[n:]),msg())
    print('console',[l for l in open(A+'espion.log') if l.startswith(('CONS','EXC'))][:8])
    print('ressources',E("return require('electron').app.getAppMetrics().map(m=>[m.type,Math.round(m.memory.workingSetSize/1024),m.cpu.percentCPUUsage.toFixed(1)])"))
finally: stop(); g.close()
print(nb); fini()
