import sys; sys.path[:0]=['/home/claude/env-creation/t-tiers']
from tt import *
from playwright.sync_api import sync_playwright
D='/home/claude/env-creation/res/'; err=[]
compte2('zun'); sql("delete p from world_players p join world_accounts a on a.guid=p.account where a.account='zun'")
g=entrer('Zmeneur',9); http_('POST','/api/niveau',{'perso':g.moi,'niveau':150}); tp(g,7411)
n=lambda: int(sql("select count(*) from world_players p join world_accounts a on a.guid=p.account where a.account='zun'"))
COUPE="()=>[...document.querySelectorAll('#p-heros *')].filter(e=>e.offsetParent&&e.clientWidth&&e.tagName!='INPUT'&&getComputedStyle(e).display!='inline'&&e.scrollWidth>e.clientWidth+1).map(e=>e.className+'|'+e.id+'|'+e.textContent.slice(0,30)+e.scrollWidth+'>'+e.clientWidth)"
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--no-proxy-server'])
    def ouv(k,w=340,h=412):
        pg=b.new_context(viewport={'width':w,'height':h},device_scale_factor=k).new_page(); pg.on('console',lambda m: err.append(m.text) if m.type in('error','warning') else None); pg.on('pageerror',lambda e: err.append(str(e)))
        pg.goto('http://127.0.0.1:8097/?jeu=1'); pg.wait_for_selector('#t-heros',state='attached'); pg.wait_for_timeout(2500); pg.evaluate("menuOuvert('Zmeneur','heros')"); pg.wait_for_timeout(700); return pg
    ph=lambda pg,x: (pg.wait_for_timeout(400),pg.screenshot(path=D+'c-'+x+'.png'),print(x,'coupes',pg.evaluate(COUPE),'haut',pg.evaluate("(m=>[m.clientHeight,m.scrollHeight])(document.querySelector('main'))")))
    pg=ouv(2); ph(pg,'1-liste'); pg.click('#c-ouvrir'); ph(pg,'2-formulaire'); verif('nom en focus',pg.evaluate("document.activeElement.id")=='c-nom')
    pg.click('#c-hasard'); pg.wait_for_timeout(300); verif('au hasard',len(pg.input_value('#c-nom'))>2,pg.input_value('#c-nom'))
    # tout au clavier : nom, hasard, classe, sexe, couleur, palette, case, creer
    pg.fill('#c-nom','zclavier'); pg.keyboard.press('Tab'); pg.keyboard.press('Tab'); pg.keyboard.press('ArrowRight'); pg.keyboard.press('ArrowRight'); pg.keyboard.press('Tab'); pg.keyboard.press('ArrowRight'); pg.keyboard.press('Tab')
    pg.keyboard.press('Tab'); 
    for i in range(12): pg.keyboard.press('Tab')
    pg.keyboard.press('Enter'); verif('clavier : couleur 1',pg.evaluate("document.querySelector('#c-palette [aria-pressed=true]').title")=='rouge',pg.evaluate("document.activeElement.title"))
    ph(pg,'3-clavier'); pg.focus('#c-nom'); pg.keyboard.press('Enter'); pg.wait_for_selector('#message:not(:empty)'); print(pg.inner_text('#message')); time.sleep(.5)
    verif('Entree cree',sql("select class,sexe,color1,color2 from world_players where name='Zclavier'")=='10\t1\t14691115\t-1',sql("select class,sexe,color1,color2 from world_players where name='Zclavier'")); ph(pg,'4-cree'); verif('retour aux listes',pg.is_visible('#h-listes') and 'Zclavier' in pg.inner_text('#h-equipe'))
    pg.click('#c-ouvrir'); pg.fill('#c-nom','Zclavier'); pg.click('#c-creer'); pg.wait_for_selector('#message.erreur'); ph(pg,'5-nom-pris'); verif('formulaire garde',pg.input_value('#c-nom')=='Zclavier')
    k=n(); pg.fill('#c-nom','Zclic'); pg.dblclick('#c-creer'); pg.wait_for_timeout(1500); verif('double clic : un seul',n()==k+1,(k,n())); print(pg.inner_text('#message'))
    # chaque classe et sexe a une image
    pg.click('#c-ouvrir'); manque=pg.evaluate("""async()=>{const r=[];for(let c=1;c<13;c++)for(const s of [0,1]){const i=new Image();i.src=`/img/perso/${c}-${s}-ff0000-x-0000ff.svg`;try{await i.decode()}catch(e){r.push([c,s])}}for(let c=1;c<13;c++){const i=new Image();i.src=`/img/classe/${c}.svg`;try{await i.decode()}catch(e){r.push(c)}}return r}"""); verif('24 personnages et 12 emblemes',manque==[],manque)
    for u in ('/img/perso/13-0-x-x-x.svg','/img/perso/8-2-x-x-x.svg','/img/perso/8-0-x-x.svg','/img/classe/13.svg','/img/classe/0.svg','/img/perso/../8-0-x-x-x.svg'): verif('image refusee '+u,http_('GET',u)[0]==404)
    # sans images : pictogramme
    q=ouv(1.5,325,390); q.evaluate("catalogue.images=false"); q.click('#c-ouvrir'); q.click("#c-palette [title='bleu']"); ph(q,'6-sans-client')
    # plein
    while n()<8: http_('POST','/api/heros-creer',{'perso':g.moi,'nom':'Zp'+'abcdefgh'[n()],'classe':3,'sexe':0,'couleur1':-1,'couleur2':-1,'couleur3':-1,'appeler':False})
    q=ouv(2); ph(q,'7-plein'); verif('bouton coupe quand plein',q.is_disabled('#c-ouvrir'))
    b.close()
print('console',err); g.close(); time.sleep(1.5)
k=n(); i=0
c=C(450); key=c.att('HC')[2:]; c.tx('1.41.9e'); time.sleep(.3); c.tx('zun\n'+enc('test',key)); c.tx('Af'); time.sleep(1.2); c.tx('Ax'); time.sleep(.5); c.tx('AX601'); t=c.att(('AYK','AXK')); tok=t.split(';')[-1] if ';' in t else t[14:]
q=C(5555); q.att('HG'); q.tx('AT'+tok); time.sleep(.5); q.tx('AV'); q.tx('AL'); q.att('ALK'); q.tx('AAZneuf|8|0|-1|-1|-1'); verif('client : compte plein',q.att('AAEf')=='AAEf' and n()==k==8); q.close(); c.close()
print(bot.OK,'ok',bot.KO,'echecs')
