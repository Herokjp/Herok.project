# nom-page.py : le formulaire de la fiche, a la taille de la fenetre du jeu
from outils import *
from playwright.sync_api import sync_playwright
err=[]; compte2('zun'); g=entrer('Heroun',9,'zun'); tp(g,10120)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--no-proxy-server']); pg=b.new_context(viewport={'width':340,'height':412},device_scale_factor=2).new_page()
    pg.on('console',lambda m: err.append(m.text) if m.type in('error','warning') else None); pg.on('pageerror',lambda e: err.append(str(e)))
    pg.goto('http://127.0.0.1:8097/?jeu=1'); pg.wait_for_timeout(2500); pg.evaluate("menuTitre('Heroun')"); pg.wait_for_timeout(1200); pg.evaluate("menuOuvert('Heroun','admin')"); pg.wait_for_timeout(700); pg.click('#t-pnj'); pg.click('#n-ici li:has-text("Vendeur de Dofus") button'); pg.wait_for_selector('#n-ventes li')
    verif('nom actuel propose',pg.input_value('#n-nouveau')=='Vendeur de Dofus' and not pg.is_visible('#n-nom-origine')); pg.click('#n-ecrire'); pg.fill('#n-phrase','En cours')
    pg.fill('#n-nouveau','Tonton  Dodu'); pg.press('#n-nouveau','Enter'); pg.wait_for_timeout(900); print(pg.inner_text('#message'),'|',pg.inner_text('#n-nom-info')); pg.screenshot(path=E+'/res/nom.png')
    verif('renomme',pg.inner_text('#n-nom')==pg.input_value('#n-nouveau')=='Tonton Dodu' and 'Ferme et rouvre' in pg.inner_text('#n-nom-info')); verif('dialogue en cours garde',pg.input_value('#n-phrase')=='En cours')
    pg.click('#n-nom-origine'); pg.wait_for_timeout(900); verif('origine',pg.input_value('#n-nouveau')=='Vendeur de Dofus' and not pg.is_visible('#n-nom-origine'),pg.inner_text('#message')); verif('aucune erreur dans la page',not err,err); b.close()
g.close(); fini()
