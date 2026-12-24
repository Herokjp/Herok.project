# tous.py <debut> <fin> : chaque donjon du module, dans le vrai serveur : combat declenche, fini par la console, salle suivante
from outils import *
P={}; O={}
for l in open(SCR+'plans.tsv',encoding='utf8'):
    f=l.rstrip('\n').split('\t')
    if f[:2]==['P','4']: P[f[2]]=f[5].split(',')
for l in open('/home/claude/dev/donjons-courts/jeu/src/resources/module/donjons.txt',encoding='utf8'):
    if l[0]!='#': O[l.split(' | ')[0]]=[t.lstrip('!~') for t in l.split(' | ')[1].split()]
fort('Zporte'); g=entrer('Zporte'); 
noms=(sorted(P))[int(sys.argv[1]):int(sys.argv[2])]
for nom in noms:
    suite=[[int(y) for y in x.lstrip('!').split('/')] for x in P[nom]]; hall=[x[0]=='!' for x in P[nom]]
    case=dict(tuple(map(int,z.split('=')[0].split(':'))) for t in O[nom] for z in t.split('=')[0].split('/'))
    tp(g,952,250); s,d,_=tp(g,suite[0][0],case[suite[0][0]]); vues=[suite[0][0]]; pb=''
    for i,(ms,ha) in enumerate(zip(suite,hall)):
        m=vues[-1]
        if m not in ms: pb=f'attendu {ms}'; break
        if ha:
            c=[(t,a,dm) for t,a,dm,dc in A[m] if dm in case]
            pied=[dm for t,a,dm in c if t=='pied']; pn=[(int(re.match(r'pnj(\d+)',t).group(1)),a) for t,a,dm in c if t.startswith('pnj') and 'prend' not in t]
            v=marcher(g,pied[0]) if pied else parler(g,*pn[0])[0]
        else: v=vaincre(g)
        vues.append(v)
        if not isinstance(v,int): pb='combat'; break
    dehors=not pb and vues[-1] not in [x for y in suite for x in y]
    verif(nom,dehors and not pb,(vues,pb))
    if pb and g.fin: g=entrer('Zporte')
    elif pb: console(g,'ENDFIGHT 1'); time.sleep(2)
g.close(); fini()
