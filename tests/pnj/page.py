from outils import *
from playwright.sync_api import sync_playwright
D='/home/claude/dev/livrable-pnj/'; os.makedirs(D,exist_ok=True); err=[]
compte2('zun'); g=entrer('Heroun',9,'zun'); post(g,'niveau',niveau=200); post(g,'kamas',montant=100000); tp(g,10120)
COUPE="()=>[...document.querySelectorAll('#p-pnj *,#n-mj *')].filter(e=>e.offsetParent&&e.clientWidth&&!['INPUT','SELECT','TEXTAREA'].includes(e.tagName)&&getComputedStyle(e).display!='inline'&&e.scrollWidth>e.clientWidth+1).map(e=>e.tagName+'|'+e.id+'|'+e.textContent.slice(0,30)+e.scrollWidth+'>'+e.clientWidth)"
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--no-proxy-server'])
    pg=b.new_context(viewport={'width':340,'height':412},device_scale_factor=2).new_page(); pg.on('console',lambda m: err.append(m.text) if m.type in('error','warning') else None); pg.on('pageerror',lambda e: err.append(str(e)))
    pg.goto('http://127.0.0.1:8097/?jeu=1'); pg.wait_for_timeout(2500); pg.evaluate("menuOuvert('Heroun','outils')"); pg.wait_for_timeout(700)
    ph=lambda x: (pg.wait_for_timeout(500),pg.screenshot(path=D+x+'.png'),print(x,'coupes',pg.evaluate(COUPE)))
    msg=lambda: (pg.wait_for_timeout(700),pg.inner_text('#message'))[1]
    verif('onglet cache sans MJ',not pg.is_visible('#t-pnj')); pg.click('#t-serveur'); pg.evaluate("document.querySelector('#n-mj').scrollIntoView()"); ph('1-mode-mj')
    pg.focus('#n-mj-actif'); pg.keyboard.press('Space'); print(msg()); pg.wait_for_timeout(1500); verif('onglet visible',pg.is_visible('#t-pnj'))
    pg.click('#t-pnj'); pg.wait_for_selector('#n-ici li'); ph('2-carte'); verif('images',pg.evaluate("[...document.querySelectorAll('#n-ici img')].every(i=>i.naturalWidth>0)"))
    # tout au clavier : ajouter
    pg.focus('#n-ajouter'); pg.keyboard.press('Enter'); verif('curseur dans la recherche',pg.evaluate("document.activeElement.id")=='n-q'); pg.keyboard.type('banq'); pg.wait_for_timeout(700); ph('3-ajouter')
    pg.keyboard.press('Tab'); pg.keyboard.press('Enter'); print(msg()); pg.wait_for_selector('#n-vue-liste:not([hidden])'); verif('pose au clavier','Banquier' in pg.inner_text('#n-ici'),pg.inner_text('#n-ici'))
    pg.click('#n-ici li:has-text("Vendeur de Dofus") button'); pg.wait_for_selector('#n-ventes li'); ph('4-fiche')
    pg.fill('#n-objet input','gelano'); pg.wait_for_selector('#n-objet li button'); ph('5-objet'); pg.click('#n-objet li button'); print(msg()); verif('ajoute','Gelano' in pg.inner_text('#n-ventes'))
    pr=pg.locator('#n-ventes li:has-text("Gelano") input'); pr.fill('5'); pr.press('Enter'); pg.wait_for_selector('#n-accord:not([hidden])'); ph('6-prix-trop-bas'); verif('curseur sur Annuler',pg.evaluate("document.activeElement.id")=='n-non'); pg.keyboard.press('Enter'); pg.wait_for_timeout(600); verif('prix garde',pr.input_value()=='10000',pr.input_value())
    pr.fill('25000'); pr.press('Enter'); print(msg()); pg.locator('#n-ventes li').nth(1).locator('button').click(); print(msg()); pg.evaluate("document.querySelector('#n-ventes .n-enleve').scrollIntoView({block:'end'})"); ph('7-boutique')
    pg.click('#n-ecrire'); pg.fill('#n-phrase',"Bonjour [nom], j'ai du neuf, et c'est pas cher !"); r=pg.locator('.n-reponse'); r.nth(0).locator('select').first.select_option('boutique'); verif('phrase proposee',r.nth(0).locator('input').first.input_value()=='Montre-moi ce que tu vends.')
    pg.click('#n-reponse'); r.nth(1).locator('select').first.select_option('teleporter'); r.nth(1).locator('.n-suite select').select_option(label='Astrub'); pg.click('#n-reponse'); r.nth(2).locator('select').first.select_option('donner'); r.nth(2).locator('.n-suite input').fill('pain'); pg.wait_for_selector('.n-suite li button'); r.nth(2).locator('.n-suite li button').first.click(); r.nth(2).locator('input').first.fill('Un petit cadeau pour moi ?'); pg.wait_for_timeout(500)
    pg.evaluate("document.querySelector('#n-dit').scrollIntoView()"); ph('8-dialogue'); pg.click('#n-enregistrer'); m=msg(); print(m); 
    if pg.is_visible('#n-accord'): print(pg.inner_text('#n-question')); pg.click('#n-oui'); m=msg(); print(m)
    verif('dialogue enregistre','Dialogue enregistr' in m); pg.wait_for_timeout(400); pg.evaluate("document.querySelector('#n-dit').scrollIntoView()"); ph('9-dialogue-enregistre'); verif('relu',pg.locator('.n-reponse').count()==3)
    pg.click('[name=n-portee][value=partout]'); pg.wait_for_timeout(300); verif('partout : autre dialogue',pg.is_visible('#n-ecrire'),pg.inner_text('#n-dit-info')); pg.click('[name=n-portee][value=ici]')
    pg.evaluate("document.querySelector('main').scrollTop=0"); pg.click('[data-geste=retirer]'); print(msg()); ph('10-retires'); pg.click('#n-changes-titre'); pg.evaluate("document.querySelector('#n-changes-bloc').scrollIntoView()"); ph('11-changements')
    pg.click('#n-tout'); pg.wait_for_selector('#n-accord:not([hidden])'); ph('12-tout-annuler'); pg.click('#n-oui'); print(msg()); verif('vide',not pg.is_visible('#n-changes-bloc'))
    pg.click('#t-serveur'); pg.click('#n-mj-actif'); print(msg()); pg.wait_for_timeout(1500); verif('onglet reparti',not pg.is_visible('#t-pnj'))
    # sans client : pictogrammes ; etroit
    pg.click('#n-mj-actif'); pg.wait_for_timeout(1500); pg.evaluate("catalogue.images=false"); pg.click('#t-pnj'); pg.wait_for_timeout(500); ph('13-sans-images'); b.close()
print('console',err); g.close(); fini()
