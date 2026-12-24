import sys; sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
from playwright.sync_api import sync_playwright
D='/home/claude/menu/livrable/captures/'
print('taux apres redemarrage',etat()['taux'],etat()['enregistre'])
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--no-proxy-server']); pg=b.new_page(viewport={'width':900,'height':960})
    err=[]; ext=[]; pg.on('console',lambda m: err.append(m.text) if m.type in('error','warning') else None); pg.on('pageerror',lambda e: err.append(str(e)))
    pg.on('request',lambda r: ext.append(r.url) if not r.url.startswith(('http://127.0.0.1:8097/','data:')) else None)
    pg.goto('http://127.0.0.1:8097/'); pg.wait_for_selector('#o-liste li'); pg.wait_for_timeout(300); pg.screenshot(path=D+'0-aucun-personnage.png')
    pg.click('#o-liste li button:last-child'); pg.wait_for_selector('#message.erreur'); print(pg.inner_text('#message'))
    g=jeu(); pg.wait_for_timeout(4000); print('selection auto',pg.inner_text('#perso'))
    pg.fill('#o-q','gelano'); pg.wait_for_timeout(700); n=len(g.log); pg.click('#o-liste button'); pg.wait_for_selector('#message:not(.erreur)'); print(pg.inner_text('#message'),[m[:30] for m in g.log[n:]])
    pg.fill('#o-q','bois'); pg.click('[data-qte="100"]'); pg.wait_for_timeout(700); pg.screenshot(path=D+'1-objets.png')
    pg.click('#t-perso'); pg.wait_for_timeout(6000); pg.click('text=Vie pleine'); pg.wait_for_timeout(600); pg.screenshot(path=D+'2-personnage.png',full_page=True)
    pg.click('button[value="-1"]'); pg.wait_for_timeout(500); print(pg.inner_text('#message'))
    pg.click('#t-tp'); pg.fill('#l-q','bouftou'); pg.wait_for_timeout(200); n=len(g.log); pg.click('#l-liste button'); pg.wait_for_timeout(700); print(pg.inner_text('#message'),[m[:20] for m in g.log[n:]]); g.tx('GI')
    pg.fill('#l-q',''); pg.fill('#l-x','4'); pg.fill('#l-y','-19'); pg.click('text=Voir les cartes'); pg.wait_for_timeout(500); pg.screenshot(path=D+'3-teleportation.png',full_page=True)
    pg.click('#t-serveur'); pg.fill('#s-xp','25'); pg.wait_for_timeout(3500); print('saisie gardee',pg.input_value('#s-xp')); pg.click("text=Appliquer jusqu'au redémarrage"); pg.wait_for_timeout(800); print(etat()['taux']); pg.screenshot(path=D+'4-serveur.png',full_page=True)
    pg.set_viewport_size({'width':520,'height':900})
    for i,t in enumerate(['objets','perso','tp','serveur']):
        pg.click('#t-'+t); pg.wait_for_timeout(200); print(t,'debordement',pg.evaluate('document.documentElement.scrollWidth-innerWidth')); 
        if t=='objets': pg.wait_for_timeout(5000); pg.screenshot(path=D+'5-petite-fenetre.png')
    # attaque depuis une autre origine
    a=b.new_page(); a.goto('http://localhost:8097/menu.css'); 
    print('autre origine lit ?',a.evaluate("fetch('http://127.0.0.1:8097/').then(r=>r.text()).then(t=>t.slice(0,30),e=>'bloque '+e)"))
    print('console',err,'externes',ext); b.close()
