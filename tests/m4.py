# m4.py <preloader.js> : carte -> combat -> resultat -> carte, avec de vraies images, et les pannes possibles. Sans serveur de jeu (faux.py).
import sys,subprocess,os,json,time
SRC=sys.argv[1]; T='/home/claude/menus-test/'; A=T+'app/'; R=T+'r4/'; os.makedirs(R,exist_ok=True)
L=open(SRC,encoding='utf8').read().split('\n'); L.insert(1,"require('./espion.js');require('./espion2.js');require('./espion3.js')"); open(A+'preloader.js','w',encoding='utf8').write('\n'.join(L))
s=open('/home/claude/env-menus/essai.py').read(); s=s[s.index("T='/home"):]; exec(s); os.environ.update(IMG='m4-carte',NOMJEU='Testaura')
R=T+'r4/'
F=subprocess.Popen(['python3','/home/claude/env-menus/faux.py'])
def image(n): E(f"V().w.webContents.executeJavaScript(\"document.querySelector('#flashContainer img').src='file:///home/claude/menus-test/m4-{n}.png';0\")")
def titre(t): E(f"V().w.webContents.executeJavaScript(\"document.title='{t}';0\")")
VU="""const {w,barre}=V();const v=w.getBrowserViews().find(b=>b.webContents===barre);const z=await w.webContents.executeJavaScript("(r=>[r.left,r.top,r.width,r.height])(document.getElementById('flashContainer').getBoundingClientRect())");const f=w.webContents.getZoomFactor(),k=Math.min(z[2]*f/742,z[3]*f/556);
let n=-1;try{n=await Promise.race([barre.executeJavaScript('[...document.links].filter(a=>!a.hidden).length'),new Promise(r=>setTimeout(()=>r(-1),1500))])}catch(e){}
if(!v||barre.isCrashed())return null;const b=v.getBounds();return {x:Math.round((b.x-z[0]*f-(z[2]*f-742*k)/2)/k*10)/10,y:Math.round((b.y-z[1]*f-(z[3]*f-556*k)/2)/k*10)/10,n}"""
def vu(): return E(VU)
def pres(v,x): return isinstance(v,dict) and abs(v['x']-x)<1.2 and abs(v['y']-432.5)<1.5 and v['n']==5
def pixels(n): # les boutons se voient-ils vraiment a l'ecran ?
    photo(n); from PIL import Image
    im=Image.open(R+n+'.png').convert('RGB'); g=E("return V().w.getContentBounds()"); v=[b for b in E(GEO)['v'] if b[0].startswith('data:')]
    if not v: return 0
    b=v[0][1]; n=sum(1 for x in range(b['width']) for y in range(b['height']) for p in [im.getpixel((g['x']+b['x']+x,g['y']+b['y']+y))] if max(p)-min(p)>60); print('   pixels colores',n); return n
def garde(nom,sec,x): # jamais absent pendant sec secondes
    t=time.time(); mal=[]
    while time.time()-t<sec:
        v=vu()
        if not (isinstance(v,dict) and v['n']==5): mal.append((round(time.time()-t,1),v))
        time.sleep(.4)
    v=vu(); ok(nom,not mal and pres(v,x),(v,mal[:3]))
def attend(x,s=20):
    t=time.time()
    while time.time()-t<s:
        if pres(vu(),x): return round(time.time()-t,1)
        time.sleep(.3)
CAP="const {w}=V(),c=w.webContents;global.vraie=global.vraie||c.capturePage;global.nb=0;c.capturePage=function(...a){global.nb++;%s};return 1"
try:
    lance('1280x900',{'IMG':'m4-carte'}); r=None
    for i in range(40):
        time.sleep(1)
        if pres(vu(),63.7): r=i; break
    ok('place au depart',r is not None,vu()); print('titre',E('return V().w.getTitle()'),'| setTopBrowserView',E('return typeof V().w.setTopBrowserView')); ok('visibles',pixels('1-carte')>150)
    E(CAP%"return global.vraie.apply(c,a)"); time.sleep(16); n=E('return global.nb'); ok('lectures en 16 s <= 9',n<=9,n); print('   lectures',n)
    for m in ('heros','atelier','heros'): # ouvrir et refermer, par le bouton, F9 et la croix
        clic(m); time.sleep(.8); ok('ouvre '+m,geo()[2] is not None and pres(vu(),63.7),vu())
        if m=='atelier': x('touche','F9')
        else: clic(m)
        garde('ferme '+m+' : boutons gardes',6,63.7)
    ok('visibles apres fermeture',pixels('2-ferme')>150)
    E("const {w,barre}=V();w.removeBrowserView(w.getBrowserViews().find(b=>b.webContents===barre));return 1"); d=attend(63.7,6); ok('vue detachee : remise',d is not None,vu()); print('   delai',d)
    for tour in (1,2):
        image('combat'); ok(f'combat {tour} : place de la chaise',attend(41.6) is not None,vu()); 
        if tour==1: ok('visibles en combat',pixels('2-combat')>150)
        image('resultat'); d=attend(63.7); ok(f'resultat {tour} : a droite de la chaise',d is not None,vu()); print('   delai',d)
        if tour==1: ok('visibles, resultat',pixels('3-resultat')>150)
        image('retour'); garde(f'retour carte {tour}',6,63.7)
        if tour==1: ok('visibles, retour',pixels('4-retour')>150)
    image('noir'); garde('ecran noir 12 s',12,63.7); image('carte'); garde('apres ecran noir',6,63.7); ok('visibles apres noir',pixels('5-apres-noir')>150)
    E(CAP%"return Promise.resolve(require('electron').nativeImage.createEmpty())"); garde('capture vide',12,63.7)
    E(CAP%"return Promise.reject(new Error('x'))"); garde('capture en erreur',8,63.7)
    E(CAP%"return new Promise(()=>{})"); time.sleep(6); E('const c=V().w.webContents;c.capturePage=global.vraie;return 1'); image('combat'); d=attend(41.6,25); ok('capture jamais rendue : reprise',d is not None,vu()); print('   delai',d); image('carte'); attend(63.7)
    E("V().w.hide()"); time.sleep(5); E("V().w.show()"); time.sleep(5); ok('fenetre cachee puis montree',pres(vu(),63.7),vu())
    E("V().w.minimize()"); time.sleep(4); E("V().w.restore()"); time.sleep(5); ok('reduite puis rouverte',pres(vu(),63.7) and pixels('6-restauree')>150,vu())
    E("V().barre.forcefullyCrashRenderer()"); time.sleep(1); d=attend(63.7,12); ok('boutons plantes : relances',d is not None and pixels('7-relance')>150,vu()); 
    E("V().pan.forcefullyCrashRenderer()"); time.sleep(4); ok('panneau plante : boutons intacts',pres(vu(),63.7),vu()); x('touche','F9'); time.sleep(2.5); ok('F9 apres plantage du panneau',geo()[2] is not None,geo()); x('touche','F9'); time.sleep(.5); ok('F9 referme',geo()[2] is None)
    # detection perdue pour de bon mais toujours en jeu, puis vraie deconnexion
    image('noir'); time.sleep(5); x('touche','F9'); time.sleep(1); ok('F9 sans barre lisible',geo()[2] is not None); x('touche','F9')
    titre('Dofus Retro v1.41.9'); image('persos'); time.sleep(10); ok('retour au choix du personnage : caches',vu() is None,vu()); image('connexion'); time.sleep(6); ok('connexion : caches',vu() is None,vu())
    image('carte'); titre('Testaura - Dofus Retro v1.41.9'); d=attend(63.7); ok('reconnexion : boutons revenus',d is not None and pixels('8-reconnexion')>150,vu()); print('   delai',d)
    time.sleep(1); print('journal'); J=T+'../boutons-menus.txt'; print(open(J).read() if os.path.exists(J) else 'absent',[l for l in open(T+'el.log') if 'rror' in l][:4])
    print('console',[l.strip()[:200] for l in open(A+'espion.log') if l.startswith('EXC')][:5])
finally: stop(); F.kill()
print(nb)
