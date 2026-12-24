# page.py : la section Donjons du menu Admin, dans la page elle-meme
from outils import *
from playwright.sync_api import sync_playwright
CONF=E+'/game/game.config.properties'; c0=open(CONF,'rb').read(); err=[]
g=entrer('Zmeneur',9,'zun')
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--no-proxy-server'])
    pg=b.new_context(viewport={'width':340,'height':412},device_scale_factor=2).new_page()
    pg.on('console',lambda m: err.append(m.text) if m.type in('error','warning') else None); pg.on('pageerror',lambda x: err.append(str(x)))
    pg.goto('http://127.0.0.1:8097/?jeu=1'); pg.wait_for_selector('#t-heros',state='attached'); pg.wait_for_timeout(2500)
    pg.evaluate("menuOuvert('Zmeneur','admin')"); pg.wait_for_timeout(600); pg.click('#t-serveur'); pg.wait_for_timeout(500)
    verif('case et nombre',pg.is_checked('#s-donjons') and pg.input_value('#s-donjons-salles')=='4')
    pg.locator('#f-donjons').scroll_into_view_if_needed(); pg.evaluate("document.querySelector('#f-donjons').previousElementSibling.scrollIntoView()"); pg.wait_for_timeout(300); pg.screenshot(path=E+'/res/dj-page.png')
    pg.uncheck('#s-donjons'); pg.wait_for_timeout(6000); verif('la saisie n est pas ecrasee',not pg.is_checked('#s-donjons'))
    pg.click('#f-donjons button'); pg.wait_for_timeout(1200); d=http_('GET','/api/etat')[1]['donjons']; verif('coupe',not d['actif'],(d,pg.inner_text('#message')))
    pg.check('#s-donjons'); pg.fill('#s-donjons-salles','3'); pg.click('#f-donjons button'); pg.wait_for_timeout(1200); d=http_('GET','/api/etat')[1]['donjons']; verif('remis, 3 salles',d['actif'] and d['salles']==3,(d,pg.inner_text('#message')))
    pg.fill('#s-donjons-salles','12'); pg.click('#f-donjons button'); pg.wait_for_timeout(600); verif('12 refuse par la page',http_('GET','/api/etat')[1]['donjons']['salles']==3)
verif('aucune erreur de page',not err,err); g.close(); open(CONF,'wb').write(c0); fini()
