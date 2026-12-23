from essai import *
import os
mode=sys.argv[1]
compte2('zun'); g=entrer('Encyclun',3); P=g.moi
print('modules',http_('GET','/api/catalogue')[1]['modules'],'heros',http_('GET','/api/heros?perso=0')[1]['heros'])
def vus(): return bar("[...document.links].filter(a=>!a.hidden).map(a=>a.id).join()")
def attend(n=60):
    for i in range(n):
        time.sleep(1)
        if i>8 and (E("return V().w.getBrowserViews().length") or 0)>=1: break
    time.sleep(3.5)
try:
    lance('1920x1080'); attend()
    if mode=='heros':
        ok('cinq boutons',vus()=='outils,encyclo,atelier,voyage,heros',vus())
        clic('heros'); time.sleep(1); e=pan(ETAT); ok('ouvre heros',geo()[2] and e['menu']=='heros' and e['onglets']==[] and actif()=='heros',e); photo('4-heros')
        x('touche','F9'); time.sleep(.3); ok('F9 ferme',geo()[2] is None); x('touche','F9'); time.sleep(.4); ok('F9 rouvre heros',geo()[2] and pan(ETAT)['menu']=='heros'); clic('heros'); ok('second clic ferme',geo()[2] is None)
        T=E("""const {barre,pan}=V(),r=[];for(const m of ['encyclo','outils','voyage','atelier','encyclo','heros']){const t=Date.now();barre.executeJavaScript(`document.getElementById('${m}').click()`,true);let e;do{await new Promise(f=>setTimeout(f,3));e=await pan.executeJavaScript("document.body.dataset.menu")}while(e!==m&&Date.now()-t<3000);const im=(await pan.capturePage()).toBitmap();let b=0,n=0;for(let i=0;i<im.length;i+=404){n++;if(im[i]>250&&im[i+1]>250&&im[i+2]>250)b++}r.push([m,Date.now()-t+' ms','blanc '+Math.round(100*b/n)+' %'])}return r"""); print('changement',T)
        ok('changement rapide',isinstance(T,list) and all(int(t[1].split()[0])<700 and int(t[2].split()[1])<30 for t in T),T)
        clic('encyclo'); time.sleep(1); pan("ouvrirFiche('objet',2411)"); time.sleep(1); print('boutons fiche',pan("[...document.querySelectorAll('#e-fiche .e-don button')].map(b=>b.textContent)")); pan("document.querySelector('#e-fiche .e-don button').click()"); time.sleep(1.2); m=pan("document.getElementById('message').textContent+'|'+document.getElementById('message').className"); ok('encyclo : donner',m.endswith('|') and len(m)>1,m)
        print('taille mini du client',E('return [V().w.getMinimumSize(),V().w.isResizable()]'))
        for w,h in ((742,581),(500,420),(600,490),(680,540),(1000,620),(700,1000),(1500,1000),(1900,1050)):
            E(f"const w=V().w;w.setMinimumSize(1,1);w.setBounds({{x:0,y:0,width:{w},height:{h}}})"); time.sleep(7); f,b,p=geo()
            if not b: print('   pas de boutons a',w,h,E('return V().w.getBounds()')); photo(f'5-{w}x{h}'); continue
            r=bar("[...document.links].map(a=>a.getBoundingClientRect().right)"); k=min(f['width']/742,f['height']/556)
            z=E("const r=await V().w.webContents.executeJavaScript(\"(r=>[r.left,r.top,r.width,r.height])(document.getElementById('flashContainer').getBoundingClientRect())\");return r.map(v=>v*V().w.webContents.getZoomFactor())"); k=min(z[2]/742,z[3]/556); gx=z[0]+(z[2]-742*k)/2
            fin=(b['x']+max(r)-gx)/k; deb=(b['x']-gx)/k; ok(f'taille {w}x{h}',62.5<deb<65 and fin<200 and p,(f,b,p,'unites',round(deb,1),round(fin,1))); print('   unites',round(deb,1),'a',round(fin,1),'zoom',round(k,2)); photo(f'5-{w}x{h}')
        E("V().w.setBounds({x:0,y:0,width:1068,height:800+25})"); time.sleep(3); x('touche','Escape')
        for im in ('jeu2','combat','vide'):
            E(f"V().w.webContents.executeJavaScript(\"document.querySelector('#flashContainer img').src='file:///home/claude/menus-test/{im}.png';0\")"); time.sleep(10); f,b,p=geo(); print(im,b); photo('6-'+im)
    else:
        print('boutons',vus()); ok('modules coupes : atelier absent',vus()=='outils,encyclo,voyage',vus())
        clic('voyage'); time.sleep(.5); e=pan(ETAT); ok('voyage sans autopilote',e['menu']=='voyage' and e['onglets']==[] and e['titre']=='Voyage',e); photo('7-coupe')
        clic('voyage')
        # ancien preloader : la page garde sa rangee
        pan("menuOuvert('Encyclun - Dofus')"); ok('repli ancien preloader',pan(ETAT)['ligne']); pan("menuFerme()")
        # serveur arrete puis relance
        subprocess.run(['bash','-c','kill $(cat /home/claude/env-menus/game.pid)']); time.sleep(6); clic('outils'); time.sleep(1.5); photo('8-serveur-arrete'); print('avis',pan("document.getElementById('avis').textContent")); x('touche','Escape')
    print('console',[l.strip()[:200] for l in open(A+'espion.log') if l.startswith(('CONS','EXC')) and not any(m in l for m in('espion','preload','Security Warning','onRetro'))][:8])
finally: stop(); g.close()
print(nb); fini()
