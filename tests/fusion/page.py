# page.py : la page a la taille de la fenetre du jeu (340 x 410 unites). Images dans env-fusion/res
import sys; sys.path[:0]=['/home/claude/env-fusion/t-tiers']
from tt import *
from playwright.sync_api import sync_playwright
D=E+'/res/'; err=[]; compte2('zpage'); g=entrer('Fuspage',9,'zpage'); P=g.moi
if not kam(g): http_('POST','/api/niveau',{'perso':P,'niveau':200}); http_('POST','/api/kamas',{'perso':P,'montant':500000})
no=lambda n: int(jeu_(f'select id from item_template where name="{n}"')); H,A,G=no("Bottes d'Hogmeiser"),no('Bracelet Magique de Farle'),no('Gelano')
for _ in range(9): donne(g,A,1,False)
donne(g,G,1); donne(g,no('Coiffe du Bouftou'),2,False); donne(g,no('Marteau du Bouftou'),1,False) if jeu_('select 1 from item_template where name="Marteau du Bouftou"') else None
while cpt(g,H).get(2,0)<6: donne(g,H,3); fus(g,H,1); time.sleep(1.6)
reste=eq(base(H)[0])-eq({**{1:0,2:0,3:0},**cpt(g,H)}) # bottes des autres personnages
COUPE="()=>[...document.querySelectorAll('#p-fusion *')].filter(e=>!e.classList.contains('u-place')&&e.offsetParent&&e.clientWidth&&getComputedStyle(e).display!='inline'&&!['u-sac','u-fiche','u-cercle'].includes(e.id)&&e.scrollWidth>e.clientWidth+1).map(e=>e.className+'|'+e.id+'|'+e.textContent.slice(0,30)+e.scrollWidth+'>'+e.clientWidth)"
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--no-proxy-server'],ignore_default_args=['--hide-scrollbars'])
    def ouv(k=2,**o):
        pg=b.new_context(viewport={'width':340,'height':410},device_scale_factor=k,**o).new_page(); pg.on('console',lambda m: err.append(m.text) if m.type in('error','warning') and '409' not in m.text and '404' not in m.text else None); pg.on('pageerror',lambda e: err.append(str(e)))
        pg.goto('http://127.0.0.1:8097/?jeu=1'); pg.wait_for_timeout(2000); pg.evaluate("menuOuvert('Fuspage','atelier')"); pg.wait_for_selector('.u-ex'); pg.wait_for_timeout(500); return pg
    def ph(pg,x): pg.wait_for_timeout(300); pg.screenshot(path=D+x+'.png'); print(x,'coupes',pg.evaluate(COUPE))
    ex=lambda pg,m,t: pg.locator('.u-groupe',has_text=m).filter(has_text=t).first.locator('.u-ex')
    pg=ouv(); ph(pg,'1-vide')
    e=pg.locator('.u-groupe',has_text='Bracelet').locator('.u-ex'); e.nth(2).click(); pg.wait_for_timeout(500); ph(pg,'2-un'); verif('un pose, ses stats',pg.locator('.u-croix').count()==1 and 'jet à' in pg.inner_text('#u-fiche')); verif('sac : seulement ce qui va avec',pg.locator('.u-groupe').count()==1)
    e.nth(4).click(); e.nth(6).click(); pg.wait_for_timeout(700); ph(pg,'3-apercu'); verif('trois poses, apercu',pg.is_enabled('#u-fusionner') and '→' in pg.inner_text('#u-fiche'),pg.inner_text('#u-fiche'))
    e.nth(4).click(); pg.wait_for_timeout(400); verif('reclic : enleve',pg.locator('.u-croix').count()==2 and pg.is_disabled('#u-fusionner')); pg.locator('.u-croix').first.click(); pg.wait_for_timeout(300); verif('croix : enleve',pg.locator('.u-croix').count()==1); pg.click('#u-vider'); pg.wait_for_timeout(300); verif('vider',pg.locator('.u-groupe').count()>2)
    q=pg.locator('.u-groupe',has_text='Tier II').first; q.locator('header button').click(); pg.wait_for_timeout(700); ph(pg,'4-risque'); pg.locator('.u-case').nth(1).click(); pg.wait_for_timeout(400); ph(pg,'5-stats-place'); pg.click('#u-v-apres')
    av=cpt(g,H); pg.click('#u-fusionner'); 
    for i,t in enumerate((120,140,130,130,130,130,130)): pg.wait_for_timeout(t); pg.screenshot(path=D+f'6-anim{i}.png')
    pg.wait_for_selector('#message:not(:empty)'); ph(pg,'7-resultat'); print(pg.inner_text('#message')); ap=cpt(g,H); verif('page = serveur',(ap.get(3,0)==av.get(3,0)+1)==('réussie' in pg.inner_text('#message')) and ap[2]<av[2],(av,ap))
    # jusqu'a voir l'autre issue, chaque fois avec un double clic
    vu={'réussie' in pg.inner_text('#message')}
    for n in range(30):
        if len(vu)==2: break
        while cpt(g,H).get(2,0)<3: donne(g,H,3); fus(g,H,1); time.sleep(1.6)
        pg.wait_for_timeout(1700); pg.evaluate("document.getElementById('u-vider').click()"); pg.wait_for_timeout(1500); pg.locator('.u-groupe',has_text='Tier II)').first.locator('header button').click(); pg.wait_for_timeout(500); av=cpt(g,H); pg.evaluate("document.getElementById('message').textContent=''"); pg.dblclick('#u-fusionner'); 
        for t in range(8): pg.wait_for_timeout(110); pg.screenshot(path=D+f'8-tour{t}.png')
        pg.wait_for_selector('#message:not(:empty)'); ok='réussie' in pg.inner_text('#message'); vu.add(ok); ap=cpt(g,H); verif('double clic : une seule fusion',av[2]-ap.get(2,0)==(3 if ok else 2),(av,ap))
    ph(pg,'9-autre'); verif('les deux issues vues',len(vu)==2)
    # fermer pendant l'animation, passer d'un clic, animations reduites
    pg.wait_for_timeout(1700); pg.locator('.u-groupe',has_text='Bracelet').locator('header button').first.click(); pg.wait_for_timeout(600); av=cpt(g,A); pg.click('#u-fusionner'); pg.wait_for_timeout(300); pg.evaluate('menuFerme()'); pg.wait_for_timeout(400); pg.evaluate("menuOuvert('Fuspage','atelier')"); pg.wait_for_timeout(1500); ap=cpt(g,A); verif('ferme pendant l animation : fait une fois',ap=={1:av[1]-3,2:av.get(2,0)+1} and pg.locator('.u-eclat').count()==0,(av,ap)); ph(pg,'10-rouvert')
    pg.wait_for_timeout(800); pg.locator('.u-groupe',has_text='Bracelet').filter(has_text='niv').first.locator('header button').click(); pg.wait_for_timeout(600); pg.click('#u-fusionner'); pg.wait_for_selector('.u-eclat',state='attached'); t=time.time(); pg.mouse.click(90,120); pg.wait_for_selector('.u-eclat',state='detached'); verif('un clic passe l animation',time.time()-t<.4,time.time()-t); verif('trois restent ensuite',cpt(g,A)[2]==ap[2]+1)
    pg.click('#u-vider') if pg.is_visible('#u-vider') else None; donne(g,no('Coiffe du Bouftou'),1,False); i=next(i for i,o in bag(g).items() if o[0]==no('Coiffe du Bouftou')); print(http_('POST','/api/objets-exemplaire',{'perso':P,'guid':i,'effets':[[118,2,2],[125,2,2],[126,60,60]]})); pg.wait_for_timeout(1700); q=pg.locator('.u-groupe',has_text='Coiffe du Bouftou').locator('header button').click(); pg.wait_for_timeout(500); av=cpt(g,no('Coiffe du Bouftou')); pg.click('#u-fusionner'); ph(pg,'13-runes'); verif('runes : question',pg.is_visible('#u-accord')); pg.click('#u-non'); verif('annuler : rien',cpt(g,no('Coiffe du Bouftou'))==av); pg.click('#u-fusionner'); pg.click('#u-oui'); pg.wait_for_selector('.u-eclat',state='attached'); pg.wait_for_selector('.u-eclat',state='detached'); ph(pg,'14-runes-fait'); verif('runes : fait',cpt(g,no('Coiffe du Bouftou')).get(2)==1)
    r=ouv(1,reduced_motion='reduce'); r.locator('.u-groupe',has_text='Bracelet').first.locator('.u-ex').first.click(); r.wait_for_timeout(500); ph(r,'11-petit'); r.click('#u-vider'); r.wait_for_timeout(300); r.evaluate("document.getElementById('u-sac').scrollTop=9999; document.querySelector('#u-sac details').open=true; document.getElementById('u-sac').scrollTop=9999"); ph(r,'12-refuses')
    verif('aucune erreur dans la page',not err,err); b.close()
sauver(); n,dbl=base(H); verif('sac = base',eq(n)-reste==eq({**{1:0,2:0,3:0},**cpt(g,H)}) and dbl==0,(n,reste,cpt(g,H)))
g.close(); fini()
