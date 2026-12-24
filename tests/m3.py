from essai import *
os.environ['NOMJEU']='Heroun'
src=open('/home/claude/env-menus/tests/hh.py').read(); DIR={15:1,14:3,-15:5,-14:7}
def perso(nom,c='zun',cl=9):
    g=entrer(nom,cl,c); http_('POST','/api/niveau',{'perso':g.moi,'niveau':200}); http_('POST','/api/sorts-max',{'perso':g.moi}); i=g.moi; g.close(); time.sleep(1.5); return i
compte2('zun'); compte2('zdeux'); compte2('ztrois')
H3=perso('Herotrois','zdeux'); H2=perso('Herodeux'); z=entrer('Abrutin',8,'ztrois'); g=entrer('Heroun',9); H1=g.moi
http_('POST','/api/niveau',{'perso':H1,'niveau':200}); N={H1:'Heroun',H2:'Herodeux',H3:'Herotrois'}
exec(src[src.index('def monstres'):src.index("m,n=combat(); verif('combat lance'")])
def clicpan(sel): # vrai clic de souris dans le panneau
    r=pan(f"(e=>{{e.scrollIntoView({{block:'center'}});const r=e.getBoundingClientRect();return [r.left+r.width/2,r.top+r.height/2]}})({sel})"); f,b,p=geo(); k=E('return V().pan.getZoomFactor()')
    x('clic',int(f['x']+p['x']+r[0]*k),int(f['y']+p['y']+r[1]*k)); time.sleep(1.3)
def bh(texte,nom): clicpan(f"[...document.querySelectorAll('#p-heros button')].find(b=>b.textContent==='{texte}'&&b.closest('li').textContent.includes('{nom}'))")
def eq(): return {p['nom']:p for p in http_('GET',f'/api/heros?perso={g.moi}')[1]['equipe']}
qui=lambda: pan("perso&&perso.nom")
msg=lambda: pan("document.getElementById('message').textContent+'|'+document.getElementById('message').className")
try:
    lance('1280x900')
    for i in range(60):
        time.sleep(1)
        if i>8 and (E("return V().w.getBrowserViews().length") or 0)==1: break
    time.sleep(4); tp(g,952,250); clic('heros'); time.sleep(1.5); ok('bon personnage malgre une autre fenetre',qui()=='Heroun',qui()); photo('10-heros-avant')
    bh('Connecter','Herodeux'); ok('Connecter (meme compte)','Herodeux' in eq(),msg()); bh('Connecter','Herotrois'); ok('Connecter (autre compte)',len(eq())==3,msg()); photo('11-heros-equipe')
    bh('Passer','Herotrois'); ok('Passer',eq()['Herotrois']['passe'],msg()); bh('Rejouer','Herotrois'); ok('Rejouer',not eq()['Herotrois']['passe'],msg())
    bh('Jouer','Herodeux'); time.sleep(2.5); ok('Jouer : la fenetre du jeu passe au heros',g.moi==H2,g.moi); ok('la page suit',qui()=='Herodeux',qui()); photo('12-heros-joue')
    clic('admin'); time.sleep(.6); c0=sum(q for m,q in sac(H2).values()); pan("document.getElementById('o-q').value='gelano';chercherObjets()"); time.sleep(1); clicpan("document.querySelector('#o-liste li button:last-child')"); ok('objet donne au heros joue','pour Herodeux' in msg() and sum(q for m,q in sac(H2).values())==c0+1,msg())
    x('touche','F9'); dire(g,'.jouer Heroun'); time.sleep(1); clic('heros'); time.sleep(1.5); ok('apres .jouer tape en jeu, menu ferme puis rouvert',g.moi==H1 and qui()=='Heroun',(g.moi,qui()))
    bh('Retirer','Herotrois'); ok('Retirer',len(eq())==2 and qui()=='Heroun',msg()); bh('Connecter','Herotrois'); ok('Reconnecter',len(eq())==3,msg())
    # combat : chaque heros lance un sort de sa classe, menu ouvert
    m,n=combat(); ok('combat',m,m)
    if m:
        time.sleep(1.8); g.tx('GR1'); g.att('GTL',10,n); suivi=[]
        def st(t): time.sleep(3.2) if len(suivi)<4 else None; suivi.append((N[t[-1][0]],qui())) if len(suivi)<4 else None; return False
        t,f=jouer(n,260,True,st); ok('combat fini',f=='fin',f); ok('le menu suit le tour de chaque heros',all(a==b for a,b in suivi) and len(set(suivi))>1,suivi)
        L=g.log[n:]; 
        for i in N:
            s=[k for k,y in enumerate(L) if y.startswith(f'GA;300;{i};161') or (y.startswith('GA') and f';300;{i};161' in y)]
            suite=[y[:60] for k in s[:1] for y in L[k:k+6]]; ok('sort de classe lance par '+N[i],bool(s),suite); print('   ',len(s),'fois',suite)
        time.sleep(3); ok('retour au meneur',g.moi==H1 and qui()=='Heroun',(g.moi,qui()))
    print('console',[l.strip()[:200] for l in open(A+'espion.log') if l.startswith(('CONS','EXC')) and not any(m in l for m in('espion','preload','Security Warning','onRetro'))][:8])
finally: stop(); g.close(); z.close()
print(nb); fini()
