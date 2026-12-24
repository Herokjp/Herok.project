# pour chaque salle a combat : monstres fixes / au hasard, pnj, objets, declencheurs
from audit import *
import pickle
w=Monde(sys.argv[1])
donj=[m for m in w.maps if w.nom(m).startswith('dungeons')]+[m for m in [6684,6691,6693,6710,6721,6903,6723,6811,8203,8502,8303,8304,8306,8308,8310,8311,8313,8305,8314,8317,6900,6692,6901,6720] if m in w.maps]
R={}
def grd(x): return [int(z) for z in x.values()] if hasattr(x,'values') else [int(x)]
for m in donj:
    d=w.maps[m]
    al=[(int(x[1]),int(x[2])) for x in d.allowedMobGrades.values()]
    st=[[(int(y[1]),grd(y[2])) for y in x[2].values()] for x in d.staticGroups.values()]
    R[m]=dict(nom=w.nom(m),al=al,st=st,n=int(d.mobGroupsCount),mi=int(d.mobGroupsMinSize),ma=int(d.mobGroupsMaxSize),pnj=[int(x) for x in d.npcs.keys()],obj=[int(x) for x in d.onObjectUse.keys()],cap=int(d.capabilities),fe=len(list(d.onFightEnd.keys())),fs=len(list(d.onFightStart.keys()))+len(list(d.onFightInit.keys())))
pickle.dump(R,open('/home/claude/dc/out/salles.pkl','wb'))
for m,r in sorted(R.items(),key=lambda x:x[1]['nom']):
    if r['al'] or r['pnj'] or r['obj'] or r['fs']: print(r['nom'].replace('dungeons/',''),'' if 'geons' in r['nom'] else m,'hasard %dx%d-%d de %s'%(r['n'],r['mi'],r['ma'],sorted({a for a,_ in r['al']})) if r['al'] else '','PNJ%s'%r['pnj'] if r['pnj'] else '','OBJ%s'%r['obj'] if r['obj'] else '','FS' if r['fs'] else '','fixe' if r['st'] else '','FIN' if r['fe'] else '')
