import sys; sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
import bot
s,d=http_('GET','/api/etat'); verif('aucun perso : etat',s==200 and d['persos']==[],d)
s,d=http_('POST','/api/objet',{'perso':1,'id':2469,'quantite':1,'parfait':True}); verif('aucun perso : message',s==409 and 'Aucun personnage' in d['message'],d)
cat=http_('GET','/api/catalogue')[1]
print(len(cat['types']),'types',len(cat['lieux']),'lieux',len(cat['metiers']),'metiers',len(cat['sorts']),'sorts',cat['niveauMax'],cat['metierMax'])
print([t for t in cat['types'] if t['nom'].startswith('Type ')])
for l in cat['lieux']: print(l['cle'],l['nom'],l['cellule'],(l['x'],l['y']))
print(cat['sorts'])
for q in ['q=gelano','q=2469','q=BIERE%20%20bagr','q=epee&type=6&min=50&max=60','q=%3Cb%3E']: r=http_('GET','/api/objets?'+q); print(q,r[0],r[1]['total'],[o['nom'] for o in r[1]['objets'][:4]])
# securite
r,b=page(); verif('entetes',r.getheader('X-Frame-Options')=='DENY' and "frame-ancestors 'none'" in r.getheader('Content-Security-Policy') and not r.getheader('Access-Control-Allow-Origin'),r.getheaders())
C_={'perso':1,'montant':5}
for nom,arg,code in [
 ('sans jeton',dict(m='POST',path='/api/kamas',corps=C_,tete={'X-Menu-Jeton':None}),401),
 ('jeton faux',dict(m='POST',path='/api/kamas',corps=C_,tete={'X-Menu-Jeton':'abc'}),401),
 ('lecture sans jeton',dict(m='GET',path='/api/etat',tete={'X-Menu-Jeton':None}),401),
 ('mauvais Host',dict(m='POST',path='/api/kamas',corps=C_,host='mechant.example:8097'),403),
 ('mauvais Host page',dict(m='GET',path='/',host='mechant.example'),403),
 ('Host sans port',dict(m='GET',path='/',host='127.0.0.1'),403),
 ('Host localhost',dict(m='GET',path='/',host='localhost:8097'),200),
 ('Origin etranger',dict(m='POST',path='/api/kamas',corps=C_,tete={'Origin':'https://mechant.example'}),403),
 ('Origin null',dict(m='POST',path='/api/kamas',corps=C_,tete={'Origin':'null'}),403),
 ('Origin autre port',dict(m='POST',path='/api/kamas',corps=C_,tete={'Origin':'http://127.0.0.1:8099'}),403),
 ('cross-site',dict(m='POST',path='/api/kamas',corps=C_,tete={'Sec-Fetch-Site':'cross-site'}),403),
 ('GET sur action',dict(m='GET',path='/api/kamas'),405),
 ('GET sur sauver',dict(m='GET',path='/api/sauver'),405),
 ('OPTIONS',dict(m='OPTIONS',path='/api/kamas',tete={'Origin':'https://mechant.example'}),403),
 ('PUT',dict(m='PUT',path='/api/kamas'),405),
 ('formulaire simple',dict(m='POST',path='/api/kamas',brut=b'perso=1',tete={'Content-Type':'text/plain'}),415),
 ('json casse',dict(m='POST',path='/api/kamas',brut=b'{"perso":'),400),
 ('json profond',dict(m='POST',path='/api/kamas',brut=b'['*4000),400),
 ('corps vide',dict(m='POST',path='/api/kamas',brut=b''),400),
 ('corps enorme',dict(m='POST',path='/api/kamas',brut=b'{"a":"'+b'x'*9000+b'"}'),413),
 ('chemin',dict(m='GET',path='/../game.config.properties'),404),
 ('action inconnue',dict(m='POST',path='/api/xx',corps={}),404),
 ('taux hors bornes',dict(m='POST',path='/api/taux',corps=dict(xp=99999,drop=1,kamas=1,job=1,fm=1,honor=1,zaaps=False,garder=False)),400),
 ('taux nul',dict(m='POST',path='/api/taux',corps=dict(xp=0,drop=1,kamas=1,job=1,fm=1,honor=1)),400),
 ('recherche niveau faux',dict(m='GET',path='/api/objets?min=abc'),400)]:
    s,d=http_(**arg); verif(nom,s==code,(s,d if isinstance(d,dict) else '(page)'))
print(bot.OK,'ok',bot.KO,'echecs')
