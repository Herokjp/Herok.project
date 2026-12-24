import sys; sys.argv=['x']
from table import *
kept=set(); tous=set()
for l in open('/home/claude/dc/out/plans.tsv',encoding='utf8',errors='replace'):
    f=l.rstrip().split('\t')
    if f[:2]==['P','4']: kept|={int(x) for x in f[5].replace('!','').replace('/',',').split(',')}
    if f[:2]==['R','4']: tous|={int(f[2]),int(f[3])}
import audit
w=Monde('/home/claude/dc/scripts'); ou=defaultdict(set)
for m,d in w.maps.items():
    for x in d.allowedMobGrades.values(): ou[int(x[1])].add(m)
    for x in d.staticGroups.values():
        for y in x[2].values(): ou[int(y[1]) if not isinstance(y,int) else y].add(m)
saut=tous-kept
it={int(f[0]):(f[1],f[2]) for f in (l.rstrip('\n').split('\t') for l in open('/home/claude/dc/out/items.tsv'))}
dr=defaultdict(set); par=defaultdict(set)
for l in open('/home/claude/dc/out/drops.tsv'):
    f=l.rstrip('\n').split('\t'); dr[int(f[1])].add(int(f[3])); par[int(f[3])].add(int(f[1]))
seuls={q for q,ms in ou.items() if ms and ms<=saut}
for q in sorted(seuls,key=lambda q:sorted(ou[q])):
    print(q,X.get(q,('?',))[0],sorted(ou[q]),'| objets introuvables ailleurs:',[(o,it.get(o)) for o in dr[q] if par[o]<=seuls|{p for p in par[o] if not ou[p]}])
print('fantomes', [(q,X[q][0],[it.get(o) for o in dr[q]]) for m in (8979,8980,8981,8982,8983,8984) for q in {a for a,g in R[m]['st'][0]}][:12])
