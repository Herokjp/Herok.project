# page.py : menus vus par un compte MJ et par un compte normal, clavier, 340 px, changement de personnage et de heros, redemarrage
import sys; sys.path[:0]=['/home/claude/env-mj/t-tiers']
from tt import *
from playwright.sync_api import sync_playwright
D='/home/claude/dev/livrable-mj/'; os.makedirs(D,exist_ok=True); err=[]; refus=[]
compte2('zun'); m=entrer('Zmeneur',9,'test'); post=lambda g,r,**k: (http_('POST','/api/'+r,{'perso':g.moi,**k}),time.sleep(.3))[0]
post(m,'niveau',niveau=120); post(m,'teleport',carte=7411); post(m,'metier',id=2,niveau=30); post(m,'metier',id=11,niveau=12); post(m,'kamas',montant=250000); z=entrer('Zun',8,'zun')
COUPE="()=>[...document.querySelectorAll('body :not(#r-lieu)')].filter(e=>e.offsetParent&&e.clientWidth&&!['INPUT','SELECT','TEXTAREA'].includes(e.tagName)&&getComputedStyle(e).display!='inline'&&e.scrollWidth>e.clientWidth+1).map(e=>e.tagName+'|'+e.id+'|'+e.textContent.slice(0,30)+e.scrollWidth+'>'+e.clientWidth)"
MJ=['outils','encyclo','atelier','voyage','heros','admin']; NORMAL=MJ[:5]; T=' - Dofus Retro v1.41.9'
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--no-proxy-server'])
    def ouv(jeu=True,w=340,h=412):
        pg=b.new_context(viewport={'width':w,'height':h},device_scale_factor=2).new_page()
        pg.on('console',lambda x: err.append(x.text) if x.type in('error','warning') else None); pg.on('pageerror',lambda e: err.append(str(e))); pg.on('response',lambda r: refus.append((r.status,r.url)) if r.status>=400 and '/img/' not in r.url else None)
        pg.goto('http://127.0.0.1:8097/'+('?jeu=1' if jeu else '')); pg.wait_for_timeout(2500); return pg
    vus=lambda pg: pg.evaluate("menusVus").split(',')
    onglets=lambda pg: pg.evaluate("[...document.querySelectorAll('[role=tab]')].filter(o=>o.offsetParent).map(o=>o.textContent)")
    actif=lambda pg: pg.evaluate("document.body.dataset.menu+' '+document.querySelector('[role=tab][aria-selected=true]').id")
    def ph(pg,n): pg.wait_for_timeout(600); pg.screenshot(path=D+n+'.png'); c=[k for k in pg.evaluate(COUPE) if 'p-encyclo' not in k and 'e-vue-fiche' not in k]; verif('rien de coupe '+n,not c,c)
    def msg(pg): pg.wait_for_timeout(900); return pg.inner_text('#message')
    pg=ouv(); verif('avant le titre : pas d Admin',vus(pg)==NORMAL,vus(pg)); pg.evaluate("menuFerme()"); pg.evaluate(f"menuTitre('Zmeneur{T}')"); pg.wait_for_timeout(1200); verif('MJ, menu ferme : six menus',vus(pg)==MJ,vus(pg))
    pg.evaluate(f"menuOuvert('Zmeneur{T}','outils')"); pg.wait_for_timeout(900); ph(pg,'1-personnage'); verif('coffre partage',pg.is_visible('#h-coffre') and pg.inner_text('#titre')=='Personnage'); verif('un seul onglet : pas de rangee',onglets(pg)==[],onglets(pg)); verif('aucun don ici',not pg.is_visible('#p-objets') and 'Bûcheron' in pg.inner_text('#e-metiers'),pg.inner_text('#p-etat'))
    pg.evaluate("menuOuvert('Zmeneur','admin')"); pg.wait_for_selector('#o-liste li'); ph(pg,'2-admin-objets'); verif('onglets Admin',onglets(pg)==['Objets','Personnage','Téléportation','PNJ','Serveur'],onglets(pg)); verif('Admin : pas de coffre',not pg.is_visible('#h-coffre'))
    # clavier
    pg.focus('#t-objets'); seq=[]
    for i in range(5): pg.keyboard.press('ArrowRight'); seq.append(pg.evaluate("document.activeElement.id"))
    verif('fleches',seq==['t-perso','t-tp','t-pnj','t-serveur','t-objets'],seq); pg.fill('#o-q','gelano'); pg.keyboard.press('Enter'); pg.wait_for_timeout(500); pg.locator('#o-liste li button:has-text("Donner")').first.focus(); pg.keyboard.press('Enter'); t=msg(pg); verif('donner au clavier','Gelano pour Zmeneur' in t,t)
    pg.focus('#t-objets'); pg.keyboard.press('ArrowRight'); ph(pg,'3-admin-personnage'); pg.focus('#p-niveau'); pg.fill('#p-niveau','130'); pg.keyboard.press('Enter'); t=msg(pg); verif('niveau au clavier','niveau 130' in t,t); pg.evaluate("document.querySelector('#f-metier').scrollIntoView({block:'end'})"); ph(pg,'3b-admin-metiers')
    pg.focus('#t-perso'); pg.keyboard.press('ArrowRight'); ph(pg,'4-admin-teleportation'); pg.fill('#l-q','astrub'); pg.wait_for_timeout(200); pg.locator('#l-liste li button').first.focus(); pg.keyboard.press('Enter'); t=msg(pg); pg.wait_for_timeout(800); verif('teleportation','est arrivé' in t or 'est arrivé' in pg.inner_text('#message'),t); pg.fill('#l-x','4'); pg.fill('#l-y','-19'); pg.keyboard.press('Enter'); pg.wait_for_selector('#l-cartes li'); verif('coordonnees',True)
    pg.click('#t-pnj'); pg.wait_for_selector('#n-ici li, #n-vide:not([hidden])'); ph(pg,'5-admin-pnj'); verif('PNJ sans mode console',not pg.evaluate("perso.console"))
    pg.click('#t-serveur'); ph(pg,'6-admin-serveur'); pg.evaluate("document.querySelector('#s-sauver').scrollIntoView({block:'end'})"); ph(pg,'6b-admin-console'); pg.focus('#n-mj-actif'); pg.keyboard.press('Space'); t=msg(pg); verif('console cochee','est en mode MJ' in t,t); pg.wait_for_timeout(600); pg.focus('#n-mj-actif'); pg.keyboard.press('Space'); t=msg(pg); verif('console decochee','joueur normal' in t and vus(pg)==MJ,t); pg.click('#s-sauver'); t=msg(pg); verif('sauver','Sauvegarde' in t,t)
    pg.fill('#s-fm','3'); pg.click('#f-taux button[value=non]'); t=msg(pg); verif('taux','Taux appliqués' in t,t)
    def fiches(pg,qui,n):
        pg.evaluate(f"menuOuvert('{qui}','encyclo')"); pg.wait_for_timeout(1500); pg.evaluate("ouvrirFiche('objet',2469)"); pg.wait_for_timeout(700); ph(pg,n+'-objet'); a=pg.locator('.mj-seul:visible').count(); pg.evaluate("ouvrirFiche('monstre',101)"); pg.wait_for_timeout(700); ph(pg,n+'-monstre'); return a,pg.locator('.mj-seul:visible').count(),pg.locator('button:visible:has-text("À pied")').count()
    f=fiches(pg,'Zmeneur','7-encyclo-mj'); verif('encyclo MJ : donner et teleporter',f[0]>0 and f[1]>0 and f[2]>0,f)
    # compte normal, autre fenetre
    n=ouv(); n.evaluate(f"menuTitre('Zun{T}')"); n.wait_for_timeout(1200); verif('normal : cinq menus',vus(n)==NORMAL,vus(n)); n.evaluate("menuOuvert('Zun','outils')"); ph(n,'8-normal-personnage'); verif('normal : seulement son personnage',n.evaluate("document.querySelectorAll('#perso option').length")==1 and 'Zun' in n.inner_text('#perso') or not n.is_visible('#perso'))
    f=fiches(n,'Zun','9-encyclo-normal'); verif('encyclo normal : a pied seulement',f[0]==0 and f[1]==0 and f[2]>0,f)
    n.evaluate("menuOuvert('Zun','voyage')"); ph(n,'10-normal-voyage'); verif('voyage : autopilote seul','Téléportation' not in n.inner_text('body') and actif(n)=='voyage t-auto',actif(n)); n.evaluate("menuOuvert('Zun','atelier')"); ph(n,'11-normal-atelier'); n.evaluate("menuOuvert('Zun','heros')"); ph(n,'12-normal-heros'); n.evaluate("menuOuvert('Zun','admin')"); n.wait_for_timeout(500); verif('normal : menu Admin demande de force',actif(n)=='outils t-etat',actif(n)); verif('normal : aucun formulaire Admin visible',n.locator('#p-objets:visible,#p-perso:visible,#p-tp:visible,#p-serveur:visible,#p-pnj:visible').count()==0)
    # tabulation : rien d'admin n'est atteint par un joueur
    n.evaluate("menuOuvert('Zun','outils')"); n.wait_for_timeout(400); ids=set()
    for i in range(30): n.keyboard.press('Tab'); ids.add(n.evaluate("document.activeElement.id"))
    verif('Tab : rien d Admin',not ids&{'t-objets','t-tp','t-serveur','t-pnj','t-perso','o-q'},ids); verif('aucune demande refusee',refus==[],refus[:4])
    # changement de personnage dans la fenetre, menu ferme puis ouvert sur Admin
    n.evaluate("menuFerme()"); n.evaluate(f"menuTitre('Zmeneur{T}')"); n.wait_for_timeout(1200); verif('normal -> MJ, ferme',vus(n)==MJ,vus(n)); n.evaluate("menuOuvert('Zmeneur','admin')"); n.wait_for_timeout(600); verif('ouvert sur Admin',actif(n)=='admin t-objets',actif(n))
    n.evaluate(f"menuTitre('Zun{T}')"); n.wait_for_timeout(1200); verif('MJ -> normal, ouvert : Admin disparait',vus(n)==NORMAL and actif(n)=='outils t-etat',(vus(n),actif(n)))
    n.evaluate("menuFerme()"); n.evaluate("menuTitre('Dofus Retro v1.41.9')"); n.wait_for_timeout(4000); verif('choix du personnage : pas d Admin',vus(n)==NORMAL)
    z.close(); time.sleep(3); n.evaluate(f"menuTitre('Zun{T}')"); time.sleep(1); z=entrer('Zun',8,'zun'); n.wait_for_timeout(3000); verif('titre avant l entree en jeu : relu',n.evaluate("perso?.nom")=='Zun',n.evaluate("perso?.nom")); n.close()
    # heros : la fenetre MJ joue un heros d'un compte normal
    z.close(); time.sleep(3); menu(m,'connecter','Zun'); time.sleep(1); pg.evaluate("menuFerme()"); menu(m,'jouer','Zun'); time.sleep(1); pg.evaluate(f"menuTitre('Zun{T}')"); pg.wait_for_timeout(1500); verif('heros joue par le MJ : Admin reste',vus(pg)==MJ and pg.evaluate("perso.nom")=='Zun',(vus(pg),pg.evaluate("perso?.nom"))); pg.evaluate("menuOuvert('Zun','heros')"); ph(pg,'13-heros-mj'); menu(m,'jouer','Zmeneur'); time.sleep(1); menu(m,'deconnecter','tous'); time.sleep(2)
    m.close(); time.sleep(3); z=entrer('Zun',8,'zun'); menu(z,'connecter','Zmeneur'); time.sleep(1); menu(z,'jouer','Zmeneur'); time.sleep(1); pg.evaluate("menuFerme()"); pg.evaluate(f"menuTitre('Zmeneur{T}')"); pg.wait_for_timeout(1500); verif('fenetre normale jouant le personnage du MJ : pas d Admin',vus(pg)==NORMAL and pg.evaluate("perso.nom")=='Zmeneur',vus(pg)); z.close(); time.sleep(3)
    # navigateur : choix du personnage et rangee de six menus a 340 px
    m=entrer('Zmeneur',9,'test'); z=entrer('Zun',8,'zun'); w=ouv(False); w.select_option('#perso',str(m.moi)); w.wait_for_timeout(500); w.evaluate("actualiser()"); w.wait_for_timeout(800); verif('navigateur : Admin pour le MJ',vus(w)==MJ,vus(w)); w.click('#menus button[data-menu=admin]'); ph(w,'14-navigateur-mj'); w.select_option('#perso',str(z.moi)); w.wait_for_timeout(1000); verif('navigateur : normal choisi',vus(w)==NORMAL and actif(w)=='outils t-etat',(vus(w),actif(w))); ph(w,'15-navigateur-normal'); w.close()
    verif('aucune demande refusee',[r for r in refus if '/api/heros?' not in r[1]]==[],refus[:6]); refus.clear(); print('console',err); verif('console propre',not err,err[:4])
    # redemarrage du serveur, menu ferme
    m.close(); z.close(); time.sleep(2); srv('stop'); srv('start'); m=entrer('Zmeneur',9,'test'); pg.evaluate(f"menuTitre('Zmeneur{T}')"); pg.wait_for_timeout(4000); pg.evaluate(f"menuTitre('Zmeneur{T}')"); pg.wait_for_timeout(1500); verif('redemarrage : page rechargee, Admin revenu',vus(pg)==MJ,vus(pg)); m.close(); b.close()
print('BILAN',bot.OK,'ok',bot.KO,'echecs')
