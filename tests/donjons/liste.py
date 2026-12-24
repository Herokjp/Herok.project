from audit import *
import pickle
w=Monde(sys.argv[1]); print(w.erreurs)
A,E=graphe(w)
noms={m:w.nom(m) for m in w.maps}
G={}
for m,d in w.maps.items():
    G[m]=[(x[1],[(int(y[1]),[int(z) for z in y[2].values()]) if not isinstance(y,int) else y for y in x[2].values()]) for x in d.staticGroups.values()]
pickle.dump((dict(A),noms,G),open('/home/claude/dc/out/graphe.pkl','wb'))
donj=sorted((n,m) for m,n in noms.items() if n.startswith('dungeons'))
vu=set()
ent=defaultdict(set)
for a in A:
    for t,c,dm,dc in A[a]: ent[dm].add(a)
for n,m in donj+[('hors',m) for m in w.maps if G[m] and not noms[m].startswith('dungeons')]:
    print('##',n,m,'<=',sorted(ent[m])[:9],'GR' if G[m] else '', '+'.join(str(len(x[1])) for x in G[m]))
    for t,c,dm,dc in sorted(set(A[m])): print('    ',t,c,'->',dm,dc,'' if noms.get(dm,'').startswith('dungeons/') else 'DEHORS')
