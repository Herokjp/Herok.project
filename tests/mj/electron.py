# electron.py <preloader.js assemble> : vrai client (sans Flash), vrai serveur ; six boutons pour un compte MJ, cinq pour un compte normal, a toutes les tailles
import sys; SRC=sys.argv[1]
s=open('/home/claude/env-mj/essai.py').read(); exec(s)
L=open(SRC,encoding='utf8').read().split('\n'); L.insert(1,"require('./espion.js');require('./espion2.js');require('./espion3.js')"); open(A+'preloader.js','w',encoding='utf8').write('\n'.join(L)); os.environ['NOMJEU']='Zmeneur'; D='/home/claude/dev/livrable-mj/'; R=T+'r5/'; os.makedirs(R,exist_ok=True)
compte2('zun'); m=entrer('Zmeneur',9,'test'); http_('POST','/api/niveau',{'perso':m.moi,'niveau':120}); z=entrer('Zun',8,'zun')
vus=lambda: bar("[...document.links].filter(a=>!a.hidden).map(a=>a.id).join()"); SIX='outils,encyclo,atelier,voyage,heros,admin'; CINQ=SIX[:-6]
def titre(t): E(f"V().w.webContents.executeJavaScript(\"document.title='{t}';0\")")
def image(n): E(f"V().w.webContents.executeJavaScript(\"document.querySelector('#flashContainer img').src='file:///home/claude/menus-test/{n}.png';0\")")
def attend(v,s=12):
    t=time.time()
    while time.time()-t<s:
        if vus()==v: return round(time.time()-t,1)
        time.sleep(.3)
try:
    lance('1920x1080',{'IMG':'m4-etoile'})
    for i in range(60):
        time.sleep(1)
        if i>8 and (E("return V().w.getBrowserViews().length") or 0)==1: break
    d=attend(SIX); ok('MJ : six boutons sans ouvrir le menu',d is not None,vus()); time.sleep(1); photo('barre-mj')
    clic('admin'); time.sleep(1); e=pan(ETAT); ok('clic : menu Admin',e['menu']=='admin' and e['onglets']==['Objets','Personnage','Téléportation','PNJ','Serveur'] and actif()=='admin',e); photo('admin-ouvert'); clic('admin'); ok('second clic ferme',geo()[2] is None)
    titre('Zun - Dofus Retro v1.41.9'); d=attend(CINQ); ok('autre personnage, compte normal : bouton cache, menu ferme',d is not None,vus()); print('   delai',d); time.sleep(1); photo('barre-normal'); clic('outils'); time.sleep(.8); e=pan(ETAT); ok('normal : son personnage',e['menu']=='outils' and pan("perso.nom")=='Zun',e); photo('normal-ouvert')
    titre('Zmeneur - Dofus Retro v1.41.9'); d=attend(SIX); ok('retour au MJ, menu ouvert',d is not None,vus()); print('   delai',d); clic('admin'); time.sleep(.6); titre('Zun - Dofus Retro v1.41.9'); d=attend(CINQ); time.sleep(.5); ok('Admin ouvert puis compte normal : autre menu',d is not None and pan(ETAT)['menu']=='outils' and actif()=='outils',(vus(),pan(ETAT),actif())); x('touche','Escape'); titre('Zmeneur - Dofus Retro v1.41.9'); attend(SIX); clic('admin')
    for w,h in ((742,581),(500,420),(600,490),(680,540),(1000,620),(700,1000),(1500,1000),(1900,1050)):
        E(f"const w=V().w;w.setMinimumSize(1,1);w.setBounds({{x:0,y:0,width:{w},height:{h}}})"); time.sleep(8); f,b,p=geo()
        if not b: print('   pas de boutons a',w,h); photo(f'{w}x{h}'); continue
        r=bar("[...document.links].filter(a=>!a.hidden).map(a=>{const r=a.getBoundingClientRect();return [r.left,r.right,r.top,r.bottom,innerWidth,innerHeight]})"); z_=E("const r=await V().w.webContents.executeJavaScript(\"(r=>[r.left,r.top,r.width,r.height])(document.getElementById('flashContainer').getBoundingClientRect())\");return r.map(v=>v*V().w.webContents.getZoomFactor())"); k=min(z_[2]/742,z_[3]/556); gx=z_[0]+(z_[2]-742*k)/2
        deb=(b['x']-gx)/k; fin=(b['x']+b['width']-gx)/k; ok(f'taille {w}x{h}',len(r)==6 and all(q[0]>=-.5 and q[1]<=q[4]+1 and q[3]<=q[5]+1 for q in r) and all(r[i][1]<=r[i+1][0] for i in range(5)) and 62.5<deb<65 and fin<197 and p,(b,r,round(deb,1),round(fin,1))); print('   unites',round(deb,1),'a',round(fin,1),'zoom',round(k,2)); photo(f'{w}x{h}')
    E("V().w.setBounds({x:0,y:0,width:1068,height:825})"); time.sleep(3); x('touche','Escape')
    for im in ('m4-combat','m4-resultat','m4-retour','m4-etoile'): image(im); time.sleep(9); ok('boutons gardes '+im,geo()[1] is not None and vus()==SIX,(geo(),vus()))
    print('console',[l.strip()[:200] for l in open(A+'espion.log') if l.startswith(('CONS','EXC')) and not any(m_ in l for m_ in('espion','preload','Security Warning','onRetro'))][:8])
finally: stop(); m.close(); z.close()
print('BILAN',nb)
