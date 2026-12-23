import sys; sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
import bot,re
g=jeu('Testdeux',11); print('perso',g.id)
http_('POST','/api/niveau',{'perso':g.id,'niveau':200}); http_('POST','/api/energie',{'perso':g.id})
def h(c): return CH[c//64]+CH[c%64]
DIR={15:1,14:3,-15:5,-14:7}
def tp(m,c=None):
    n=len(g.log); k={'perso':g.id,'carte':m}
    if c is not None: k['cellule']=c
    s,d=http_('POST','/api/teleport',k); g.tx('GI'); time.sleep(.4); return s,d,g.log[n:]
def pas(m,trig,attendu):
    for dl in DIR:
        s,d,_=tp(m,trig-dl)
        if s!=200: continue
        n=len(g.log); g.tx('GA001'+CH[DIR[dl]]+h(trig)); time.sleep(.5); g.tx('GKK0'); time.sleep(.8)
        r=[x for x in g.log[n:] if x.startswith('GDM|')]
        ok=(attendu is None and not r) or (attendu is not None and r and r[0].startswith('GDM|%d|'%attendu))
        verif('pied %d case %d -> %s'%(m,trig,attendu),ok,r[:1] or d); return
    verif('pied %d case %d : aucune case voisine libre'%(m,trig),False)
def h(c): return CH[c//64]+CH[c%64]
def parler(m,npc,reps,attendu,cle=(),cell=None):
    for i in cle: http_('POST','/api/objet',{'perso':g.id,'id':i,'quantite':1})
    s,d,r=tp(m,cell); a=None
    for x in r:
        mm=re.search(r'\|\+\d+;\d+;[^;]*;(-\d+);%d;'%npc,x)
        if mm: a=mm.group(1)
    if not a: verif('pnj %d sur %d'%(npc,m),False,[x[:120] for x in r if x.startswith('GM|')]); return
    n=len(g.log); g.tx('DC'+a); time.sleep(.6)
    for rp in reps:
        q=[x for x in g.log[n:] if x.startswith('DQ')]
        qq=q[-1][2:].split('|')[0].split(';')[0] if q else '0'
        g.tx('DR%s|%d'%(qq,rp)); time.sleep(.6)
    rr=[x for x in g.log[n:] if x.startswith('GDM|')]
    verif('pnj %d sur %d %s -> %s'%(npc,m,reps,attendu),rr and rr[0].startswith('GDM|%d|'%attendu),(rr[:1],[x[:60] for x in g.log[n:] if x[:2] in('DQ','DV','Im')]))
    g.tx('DV'); time.sleep(.3)
if 0: parler(11878,1034,[4531],11879,(9248,))
#parler(6738,800,[2950],10176,(8438,))
#parler(11066,942,[3670,3671,3672,3673],11067,(8971,))
#parler(10722,941,[6634],10814,(8917,))
#parler(11942,1036,[7635],11927)
#parler(8357,710,[2580],8467)
#parler(10151,1166,[6640],8349,(7373,7374,7375,7376,7377,7378,7312))
# sortie sans clef : on enleve les clefs donnees plus haut puis on parle au capitaine de la salle de sortie
parler(11517,945,[],11260)  # clef 8972 jamais donnee
#parler(9396,784,[2854,2855],9397)
print(bot.OK,'ok',bot.KO,'echecs')
