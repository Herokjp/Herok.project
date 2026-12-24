# routes.py : chaque route des deux cotes (compte MJ, compte normal), heros, groupe, double-clic. Banc : tests/mj/mj.sh
import sys; sys.path[:0]=['/home/claude/env-mj/t-tiers']
from tt import *
import hashlib
SRC=os.path.dirname(os.path.abspath(__file__))+'/../../jeu/src/org/starloco/locos/menu/'
lu=lambda f,n: set(re.findall(r'"(/api/[a-z-]+)"',re.search(r'Set<String> '+n+r' = (.*?);',open(SRC+f,encoding='utf8').read(),re.S).group(1)))
LECT=lu('MenuActions.java','READS')|lu('MenuPnj.java','READS')|lu('MenuObjets.java','READS'); ACTE=lu('MenuActions.java','ACTIONS')|lu('MenuPnj.java','ACTIONS')|lu('MenuObjets.java','ACTIONS'); JOUEUR=lu('MenuActions.java','JOUEUR')
T1=dict(xp=10,drop=5,kamas=3,job=20,fm=2,honor=4,zaaps=True)
B={'/api/objet':dict(id=2469,quantite=1),'/api/xp':dict(montant=10),'/api/niveau':dict(niveau=60),'/api/kamas':dict(montant=5),'/api/caracteristiques':dict(points=1),'/api/points-sorts':dict(points=1),
 '/api/vie':{},'/api/energie':{},'/api/sort':dict(id=370),'/api/sorts-max':{},'/api/metier':dict(id=2,niveau=5),'/api/metier-oublier':dict(id=2),'/api/zaaps':{},'/api/teleport':dict(carte=10120),'/api/taux':T1,'/api/sauver':{},'/api/donjons':dict(actif=True,salles=4),
 '/api/mj':dict(actif=True),'/api/pnj-poser':dict(pnj=100),'/api/pnj-place':dict(pnj=100,geste='tourner'),'/api/pnj-vente':dict(pnj=100,geste='ajouter',objet=2469),'/api/pnj-dit':dict(pnj=100,texte='Salut',reponses=[],confirme=True),'/api/pnj-nom':dict(pnj=100,nom='Essai'),'/api/pnj-annuler':dict(tout=True,confirme=True),
 '/api/objets-modele':dict(id=303,niveau=5,pods=2,prix=7),'/api/objets-exemplaire':dict(guid=1,effets=[]),'/api/objets-annuler':dict(tout=True,confirme=True),
 '/api/autopilote':dict(stop=True),'/api/heros-action':dict(action='passer',nom='Personne'),'/api/heros-creer':dict(nom='ab',classe=1,sexe=0,couleur1=-1,couleur2=-1,couleur3=-1),'/api/animations':dict(sorts=False,morts=False),
 '/api/forge-rune':dict(rune=1),'/api/apparat':{'case':'coiffe','source':1},'/api/apparat-retirer':{'case':'coiffe'},'/api/fusion':dict(modele=2469,tier=1)}
L={'/api/objets':'q=gelano','/api/fusion-objet':'id=1','/api/fusion-apercu':'exemplaires=1,2,3','/api/objets-fiche':'id=2469','/api/cartes':'x=4&y=-19','/api/pnj-fiche':'pnj=100','/api/pnj-cherche':'q=ban','/api/pnj-phrases':'q=merci','/api/encyclo-objet':'id=2469','/api/encyclo-monstre':'id=101'}
verif('toutes les actions essayees',set(B)==ACTE,set(B)^ACTE); verif('joueur : routes connues',JOUEUR<=LECT|ACTE,JOUEUR-LECT-ACTE)
def appel(r,perso,**k):
    if r in LECT: return http_('GET',f'{r}?perso={perso}&'+L.get(r,''))
    return http_('POST',r,{'perso':perso,**B[r],**k})
def etat_(p): return next((x for x in http_('GET','/api/etat')[1]['persos'] if x['id']==p),None)
CONF=E+'/game/game.config.properties'
def fige(g): # l'action vide enregistre d'abord le personnage (trousseau de clefs recu a l'entree)
    http_('POST','/api/heros-action',{'perso':g.moi,'action':'passer','nom':'x'}); return (sql(f"select name,level,xp,kamas,capital,spellboost,spells,jobs,zaaps,map,cell,groupe,objets,energy,pdvper from world_players where id={g.moi}"),hashlib.md5(open(CONF,'rb').read()).hexdigest(),jeu_('select count(*) from module_pnj'))
def bam(g,x,y): # double-clic sur la carte du monde
    e=etat_(g.moi); c=e['carte']; x,y=e['x']+x,e['y']+y; n=len(g.log); g.tx(f'BaM{x},{y}'); time.sleep(1.5); e=etat_(g.moi); t=[re.sub('<[^>]+>','',m)[:90] for m in g.log[n:] if m.startswith(('cs','cMK','Im'))]; return (e['x'],e['y'])==(x,y) and e['carte']!=c and not any('Autopilote' in m for m in t),t
def console(g): n=len(g.log); g.tx('BAHELP KAMAS'); time.sleep(.6); return any(m.startswith('BAT') for m in g.log[n:])
MODE=sys.argv[1]
for c in ('zun','zgm'): compte2(c)
if MODE=='cle':
    m=entrer('Zmeneur',9,'test'); z=entrer('Zun',8,'zun'); verif('etat : mj',(etat_(m.moi)['mj'],etat_(z.moi)['mj'])==(True,False)); verif('compte MJ : aucun groupe',not etat_(m.moi)['console'] and sql(f'select groupe from world_players where id={m.moi}')in ('-1','0'))
    post=lambda g,r,**k: (http_('POST',r,{'perso':g.moi,**k}),time.sleep(.3))[0]
    print('=== compte normal'); time.sleep(3); av=fige(z)
    for r in sorted(LECT|ACTE):
        s,d=appel(r,z.moi); mj=r not in JOUEUR
        verif(f'normal {"MJ    " if mj else "joueur"} {r} {s}',(s==403 and 'comptes MJ' in d.get('message','')) if mj else s in ((200,) if r in LECT and not r.startswith('/api/fusion-') else (200,400,409)),str(d)[:150])
    ap=fige(z); verif('normal : rien n a change',ap==av,[(a,b) for x,y in zip(av,ap) for a,b in zip(x.split('\t'),y.split('\t')) if a!=b])
    aide,bot._mj=bot._mj,lambda: None # l'aide des essais complete sinon la demande
    for r in sorted((LECT|ACTE)-JOUEUR): # sans personnage, ou avec un numero qui n'est pas en jeu : jamais accepte
        for p in (999999,0,-1,None,'x',str(m.moi) if r in ACTE else 0): s,d=appel(r,p); verif(f'refus {r} perso={p!r}',s in (400,409),(s,str(d)[:80]))
        s,d=(http_('GET',r) if r in LECT else http_('POST',r,{k:v for k,v in B[r].items()})); verif(f'refus {r} sans perso',s in (400,409),(s,str(d)[:80]))
    bot._mj=aide; print('=== compte MJ'); http_('POST','/api/teleport',{'perso':m.moi,'carte':7411}); time.sleep(1)
    for r in ['/api/niveau','/api/objet','/api/xp','/api/kamas','/api/caracteristiques','/api/points-sorts','/api/vie','/api/energie','/api/sort','/api/sorts-max','/api/metier','/api/metier-oublier','/api/zaaps','/api/teleport','/api/taux','/api/sauver','/api/pnj','/api/pnj-poser','/api/pnj-fiche','/api/pnj-cherche','/api/pnj-phrases','/api/pnj-place','/api/pnj-vente','/api/pnj-dit','/api/pnj-annuler','/api/objets','/api/cartes','/api/objets-fiche','/api/objets-sac','/api/objets-changes','/api/objets-modele','/api/objets-exemplaire','/api/objets-annuler','/api/mj']+sorted(JOUEUR):
        s,d=appel(r,m.moi); time.sleep(.3); verif(f'MJ     {r} {s}',s in ((200,) if r in LECT and not r.startswith('/api/fusion-') else (200,409,400)) and (r in JOUEUR or s!=400),str(d)[:150]); r in ACTE and r not in JOUEUR and print('        ',d.get('message','')[:110])
    post(m,'/api/teleport',carte=7411); time.sleep(1); verif('mode console : coche',etat_(m.moi)['console'] and console(m)); verif('double-clic en mode console : teleporte',bam(m,2,1)[0]); s,d=post(m,'/api/mj',actif=False); verif('decoche, toujours MJ',s==200 and etat_(m.moi)['mj'] and not etat_(m.moi)['console'] and 'disparaît' not in d['message'],d)
    verif('sans console : commande ignoree',not console(m)); b=bam(m,2,-1); verif('compte MJ sans console : autopilote, pas de teleportation',not b[0] and b[1],b); post(m,'/api/autopilote',stop=True)
    b=bam(z,1,1); verif('compte normal : double-clic = autopilote',not b[0],b); verif('compte normal : console ignoree',not console(z) and not z.fin); post(z,'/api/autopilote',stop=True)
    print('=== protections'); J={'perso':m.moi,**B['/api/kamas']}
    for nom,t,h_,att in (('jeton absent',{'X-Menu-Jeton':None},None,401),('jeton faux',{'X-Menu-Jeton':'x'},None,401),('origine',{'Origin':'http://evil.example'},None,403),('site',{'Sec-Fetch-Site':'cross-site'},None,403),('hote',{},'evil.example:8097',403)): s,d=http_('POST','/api/kamas',J,t,host=h_); verif(nom,s==att and 'comptes MJ' not in str(d),(s,d))
    s,d=http_('POST','/api/inconnue',{'perso':m.moi}); verif('route inconnue',s==404); r=subprocess.run([E+'/shell.sh','ss','-ltn'],capture_output=True,text=True).stdout; verif('127.0.0.1 seulement',re.findall(r'(\S+):8097 ',r) in (['127.0.0.1'],['[::ffff:127.0.0.1]']),r)
    print('=== heros : fenetre MJ, heros d un compte normal'); z.close(); time.sleep(3)
    print(post(m,'/api/teleport',carte=7411)); s,d=menu(m,'connecter','Zun'); verif('Zun appele',s==200 and 'connecté' in d,d); zid=int(sql("select id from world_players where name='Zun'")); mid=m.moi
    s,d=appel('/api/kamas',zid); verif('heros derriere la fenetre : refuse',s==409,(s,d)); s,d=menu(m,'jouer','Zun'); time.sleep(1.5); verif('joue Zun',m.moi==zid,(s,d)); verif('fenetre MJ : le heros joue est MJ',etat_(zid)['mj']); s,d=appel('/api/kamas',zid); verif('admin sur le heros joue',s==200,d); s,d=appel('/api/kamas',mid); verif('meneur en retrait : refuse',s==409,(s,d))
    s,d=appel('/api/mj',zid); verif('console refusee au personnage d un compte normal',s==403 and sql(f'select groupe from world_players where id={zid}') in ('-1','0'),(s,d)); menu(m,'jouer','Zmeneur'); time.sleep(1); menu(m,'deconnecter','tous'); time.sleep(1); verif('retour',m.moi==mid and etat_(mid)['mj'],etat_(mid))
    print('=== heros : fenetre normale, heros du compte MJ, avec un groupe'); s,d=post(m,'/api/mj',actif=True); print(d); post(m,'/api/sauver'); m.close(); time.sleep(3)
    z=entrer('Zun',8,'zun'); time.sleep(1); verif('redevenu normal dans sa fenetre',not etat_(zid)['mj']); s,d=menu(z,'connecter','Zmeneur'); verif('Zmeneur appele',s==200 and 'connecté' in d,d); verif('reste normal',not etat_(zid)['mj']); s,d=appel('/api/kamas',mid); verif('numero du MJ en retrait : refuse',s==409,(s,d))
    s,d=menu(z,'jouer','Zmeneur'); time.sleep(1.5); verif('joue le MJ',z.moi==mid,(s,d)); e=etat_(mid); verif('fenetre normale : pas MJ',not e['mj'] and e['console'],(e['mj'],e['console']))
    for r in sorted((LECT|ACTE)-JOUEUR): s,d=appel(r,mid); verif(f'refus {r}',s==403,(s,d))
    verif('console refusee',not console(z) and not z.fin); b=bam(z,1,1); verif('double-clic : pas de teleportation',not b[0],b); post(z,'/api/autopilote',stop=True); z.close(); time.sleep(3)
    m=entrer('Zmeneur',9,'test'); verif('dans sa fenetre, il retrouve tout',etat_(m.moi)['mj'] and console(m)); post(m,'/api/mj',actif=False); m.close()
else: # cle absente ou vide : personne, sauf un personnage qui a deja un groupe
    m=entrer('Zmeneur',9,'test'); s,d=appel('/api/kamas',m.moi); verif('compte test : joueur',s==403 and not etat_(m.moi)['mj'],(s,d)); verif('taux non donnes','taux' not in http_('GET','/api/etat')[1]); s,d=appel('/api/mj',m.moi); verif('ne peut pas se nommer MJ',s==403,(s,d)); m.close()
    g=entrer('Zgm',8,'zgm'); i=g.moi; g.close(); time.sleep(2); srv('stop'); sql(f'update world_players set groupe=1 where id={i}'); srv('start'); g=entrer('Zgm',8,'zgm')
    verif('groupe deja la : MJ',etat_(i)['mj'] and etat_(i)['console'] and appel('/api/kamas',i)[0]==200); verif('sa console',console(g)); s,d=http_('POST','/api/mj',{'perso':i,'actif':False}); verif('il le quitte : averti',s==200 and 'disparaît' in d['message'] and not etat_(i)['mj'],d); s,d=http_('POST','/api/mj',{'perso':i,'actif':True}); verif('retour refuse',s==403,(s,d)); g.close()
print('BILAN',bot.OK,'ok',bot.KO,'echecs')
