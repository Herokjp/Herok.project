import sys; sys.path[:0]=['/home/claude/env-creation/t-tiers']
from tt import *
import concurrent.futures as cf
def creer(g,nom,classe=8,sexe=0,appeler=True,c=(-1,-1,-1),**k):
    s,d=http_('POST','/api/heros-creer',{'perso':g.moi,'nom':nom,'classe':classe,'sexe':sexe,'couleur1':c[0],'couleur2':c[1],'couleur3':c[2],'appeler':appeler,**k}); time.sleep(.4); return s,d.get('message')
COL="name,sexe,class,color1,color2,color3,kamas,spellboost,capital,energy,level,xp,size,gfx,cell,map,spells,vitalite,`force`,sagesse,intelligence,chance,agilite,savepos,zaaps,emotes,pdvper,alignement,parcho,groupe,seeAlign,noall,jobs,morphMode,objets"
def fiche(nom): return sql(f"select {COL} from world_players where name='{nom}'").split('\t')
def n(q="1=1"): return int(sql(f"select count(*) from world_players where {q}"))
compte2('zun'); compte2('zdeux')
sql("delete p from world_players p join world_accounts a on a.guid=p.account where a.account in ('zun','zdeux')")
# temoin : creation normale du client (sans jamais jouer avec), puis la meme depuis le menu
g=entrer('Zmeneur',9); http_('POST','/api/niveau',{'perso':g.moi,'niveau':150}); print('ALK',[x for x in g.log if x.startswith('ALK')][-1][:120])
b=entrer('Ztemoin',8,'zdeux'); b.close(); time.sleep(1.5); sql("delete from world_players where name='Zref'")
c=C(450); c.close()
s,m=creer(g,'zcopie',8,0,False); verif('cree sans appel, majuscule comme le client',s==200 and m=='Zcopie est créé.',(s,m)); f=fiche('Zcopie'); print(f)
# meme creation par le paquet du client
def paquet(compte,nom,classe,sexe):
    c=C(450); key=c.att('HC')[2:]; c.tx('1.41.9e'); time.sleep(.3); c.tx(compte+'\n'+enc('test',key)); c.tx('Af'); time.sleep(1.2); c.tx('Ax'); time.sleep(.5); c.tx('AX601'); t=c.att(('AYK','AXK')); tok=t.split(';')[-1] if ';' in t else t[14:]
    k=C(5555); k.att('HG'); k.tx('AT'+tok); time.sleep(.5); k.tx('AV'); k.tx('AL'); k.att('ALK'); i=len(k.log); k.tx(f'AA{nom}|{classe}|{sexe}|-1|-1|-1'); time.sleep(1.2); r=k.log[i:]; c.close(); return k,r
k,r=paquet('zdeux','Zpaquet',8,0); p=fiche('Zpaquet'); verif('meme fiche que la creation du client',p[1:]==f[1:],[(x,y) for x,y in zip(p,f) if x!=y]); verif('paquets du client',r[:2]==['TB','AAK'] and any(x.startswith('ALK') for x in r),[x[:40] for x in r])
def aa(nom,cl='8'): i=len(k.log); k.tx(f'AA{nom}|{cl}|0|-1|-1|-1'); time.sleep(.6); return k.log[i:]
verif('client : nom pris / invalide / classe',([aa('zPAQUET')[0]],aa("a'b")[:1],aa("x' or '1'='1")[:1],aa('Zok','13')[:1])==(['AAEa'],['AAEa'],['AAEa'],['AAEF']))
k.close(); time.sleep(1)
# refus
N0=n()
for nom,mot in (('Zmeneur','déjà pris'),('ZMENEUR','déjà pris'),('zpaquet','déjà pris'),('ab','pas accepté'),('Abcdefghijklmnopqrstu','pas accepté'),('Zaaaron','pas accepté'),('Zé','pas accepté'),('Zélie','pas accepté'),('Jean Paul','pas accepté'),('-Zed','pas accepté'),('Zed-','pas accepté'),('---','pas accepté'),('Zadmin','pas accepté'),('Zmodo','pas accepté'),("Z' or 1=1",'pas accepté'),('Zed%','pas accepté'),('Zed_a','pas accepté'),('\u212Aarl','pas accepté'),('Zed\u0000a','pas accepté'),('<b>Zed</b>','pas accepté'),('   ','Donne un nom')):
    s,m=creer(g,nom); verif('refus '+repr(nom),s in(400,409) and mot in m,(s,m))
for k_,v in (('classe',0),('classe',13),('classe','8'),('classe',8.5),('sexe',2),('sexe',-1),('sexe',None),('couleur1',-2),('couleur2',16777216),('couleur3','rouge'),('appeler','oui'),('nom',12),('nom',None),('perso',999999)):
    s,d=http_('POST','/api/heros-creer',{'perso':g.moi,'nom':'Zrefus','classe':8,'sexe':0,'couleur1':-1,'couleur2':-1,'couleur3':-1,'appeler':True,**{k_:v}}); verif(f'refus {k_}={v!r}',s in(400,409),(s,d.get('message')))
B={'perso':g.moi,'nom':'Zrefus','classe':8,'sexe':0,'couleur1':-1,'couleur2':-1,'couleur3':-1,'appeler':True}
verif('sans jeton',http_('POST','/api/heros-creer',B,{'X-Menu-Jeton':None})[0]==401); verif('origine',http_('POST','/api/heros-creer',B,{'Origin':'http://evil.example'})[0]==403); verif('site',http_('POST','/api/heros-creer',B,{'Sec-Fetch-Site':'cross-site'})[0]==403); verif('hote',http_('POST','/api/heros-creer',B,host='evil:8097')[0]==403); verif('GET',http_('GET','/api/heros-creer')[0]==405); verif('type',http_('POST','/api/heros-creer',B,{'Content-Type':'text/plain'})[0]==415)
verif('rien cree par les refus',n()==N0,(N0,n()))
L=[http_('GET','/api/heros-nom')[1].get('nom') for i in range(60)]; verif('noms au hasard valides',all(x and re.fullmatch('[A-Z][A-Za-z-]{2,11}',x) for x in L) and len(set(L))>40,L[:12])
# double clic et courses
i=len(g.log); s,m=creer(g,'Zinterdit',4,0); verif('carte interdite : cree, pas appele',s==200 and 'pas appelé' in m,m); verif('pas de TB dans la fenetre',not any(x=='TB' for x in g.log[i:]))
sql("select 1"); tp(g,7411)
with cf.ThreadPoolExecutor(12) as e: r=list(e.map(lambda i:creer(g,'Zdouble',1,1),range(12)))
verif('12 demandes, un seul personnage',n("name='Zdouble'")==1 and sum(s==200 for s,m in r)==1,[x for x in r if x[0]==200]); h_=lambda: http_('GET',f'/api/heros?perso={g.moi}')[1]
verif('appele tout de suite',[x['nom'] for x in h_()['equipe']]==['Zmeneur','Zdouble'],h_())
i=len(g.log); s,m=creer(g,'Zfemme',10,1,True,(0xff0000,0x00ff00,0x0000ff)); verif('femme, couleurs, appelee',s==200 and 'te suit' in m and fiche('Zfemme')[1:6]==['1','10','16711680','65280','255'],(m,fiche('Zfemme')[:14]))
time.sleep(1); verif('visible sur la carte avec ses couleurs',any('Zfemme' in x and 'ff0000;ff00;ff' in x for x in g.log[i:] if x.startswith('GM|')),[x[:200] for x in g.log[i:] if x.startswith('GM|')][:2])
# compte plein : 5 -> 8
for j,cl in enumerate((12,7)): s,m=creer(g,'Zplein'+'abc'[j],cl,j%2,False); verif(f'classe {cl}',s==200,m)
print('compte',h_()['comptePris'],h_()['compteMax'])
s,m=creer(g,'Zhuit',3,1,False); print('8e',s,m)
while h_()['comptePris']<h_()['compteMax']: s,m=creer(g,'Zbis'+'abcdefgh'[h_()['comptePris']],2,0,False); print(s,m)
NP=n(); s,m=creer(g,'Ztrop'); verif('compte plein refuse',s==409 and 'maximum' in m and n()==NP,m)
# combat gagne avec les nouveaux
E_=lambda t:(print(t),None)
N={int(sql(f"select id from world_players where name='{x}'")):x for x in ('Zmeneur','Zdouble','Zfemme')}; H1=g.moi
src=open('/home/claude/env-creation/tests/hh.py').read(); DIR={15:1,14:3,-15:5,-14:7}; exec(src[src.index('def monstres'):src.index('m,n=combat()')].replace('n=len(g.log)','n=len(g.log)')) if False else None
ns=dict(globals()); exec(src[src.index('def monstres'):src.index('m,n=combat()')],ns)
xp={x:int(sql(f"select xp from world_players where name='{x}'")) for x in N.values()}
m_,deb=ns['combat'](); verif('combat lance',m_,m_)
s,m=creer(g,'Zcombat'); verif('refus en combat',s==409 and 'combat' in m,m)
time.sleep(1); g.tx('GR1'); t,fin=ns['jouer'](deb,300); verif('combat fini, tours joues par chacun',fin=='fin' and {a for a,_ in t}>={i for i,x in N.items()},(fin,len(t)))
time.sleep(3); ge=[x for x in g.log[deb:] if x.startswith('GE')]; print(ge[:1][0][:300] if ge else None)
http_('POST','/api/sauver',{}); x2={x:int(sql(f"select xp from world_players where name='{x}'")) for x in N.values()}; verif('XP gagnee par les nouveaux',all(x2[x]>xp[x] for x in ('Zdouble','Zfemme')),(xp,x2))
r=dire(g,'.jouer Zfemme'); time.sleep(1.5); verif('jouer le nouveau',g.moi==[i for i,x in N.items() if x=='Zfemme'][0],r); dire(g,'.jouer Zmeneur'); time.sleep(1.5)
s,m=menu(g,'deconnecter','Zfemme'); verif('retirer',s==200,m)
s,m=menu(g,'connecter','Zpleina'); verif('appeler apres coup',s==200,m)
g.close(); time.sleep(2)
g=entrer('Zfemme',10); verif('connexion normale avec le nouveau',g.moi in N and N[g.moi]=='Zfemme'); al=[x for x in g.log if x.startswith('ALK')][-1]; verif('8 personnages dans la liste',al.split('|')[1]=='8' and len(al.split('|'))==10,al[:200])
av={x:fiche(x) for x in ('Zdouble','Zfemme','Zpleinb')}; g.close(); time.sleep(2); av={x:fiche(x) for x in av}
srv('stop'); srv('start'); g=entrer('Zdouble',1); verif('apres redemarrage',{x:fiche(x) for x in av}==av and len([x for x in g.log if x.startswith('ALK')][-1].split('|'))==10,[(a,b) for x in av for a,b in zip(av[x],fiche(x)) if a!=b])
s,m=menu(g,'connecter','Zpleinb'); verif('appeler apres redemarrage',s==200,m)
# coupure brutale juste apres une creation : personnage complet
sql("delete from world_players where name='Zcopie'"); g.close(); time.sleep(1); srv('stop'); srv('start'); g=entrer('Zdouble',1)
s,m=creer(g,'Zcoupure',5,1,False); os.kill(int(open('/home/claude/env-creation/game.pid').read()),signal.SIGKILL); time.sleep(1); f=fiche('Zcoupure'); print(f); srv('start'); g=entrer('Zcoupure',5); verif('coupure : rejouable',g.moi and n("name='Zcoupure'")==1); s_=[x for x in g.log if x.startswith('As')][-1]; print(s_[:300]); g.close(); time.sleep(1.5)
verif('caracteristiques a zero',fiche('Zcoupure')[17:23]==['0']*6,fiche('Zcoupure')[17:23])
print(bot.OK,'ok',bot.KO,'echecs')
