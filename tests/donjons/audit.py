from moteur import *
from collections import defaultdict,deque
import json
import functools
@functools.lru_cache(None)
def poses(w,n):
    r=[(None,None)]
    for f in w.pnjf.get(n,[]):
        r+=[(int(c),int(o)) for c,o in re.findall(r'cell == (\d+) and orientation == (\d+)',open(f,encoding='utf-8',errors='replace').read())]
    return r
def dialogues(w,m,n,mode):
    R=[];E=[];M=[]
    for c,o in poses(w,n):
        r,e,mu=dialogues1(w,m,n,mode+('' if c is None else ',cell=%d,ori=%d'%(c,o))); R+=r;E+=e;M+=mu
    return R,E,M
def dialogues1(w,m,n,mode):
    """tous les chemins de dialogue ; rend [(chemin, tp, pris, combat)] et erreurs"""
    w.L.execute('MODE={tout=%s}'%mode); res=[]; err=[]; muets=[]; vus=set(); f=deque([()]); nb=0
    while f and nb<400:
        ch=f.popleft(); nb+=1
        try: l=w.g.PARLER(n,m,w.L.table(0,*ch))
        except LuaError as e: err.append((ch,str(e)[:160])); continue
        tp=[(int(t[1]),int(t[2])) for t in l.tp.values()]
        if tp: res.append((ch,tp,[str(x) for x in l.pris.values()],0))
        if len(l.combat): res.append((ch,[],[str(x) for x in l.pris.values()],int(l.combat[1][1] or -1)))
        q=l.ask
        if l.rep and not hasattr(l.rep,'values'): err.append((ch,'ask() recoit %r au lieu d une liste'%(l.rep,))); continue
        reps=[int(x) for x in l.rep.values()] if l.rep else []
        if ch and not tp and q is None and not l.fin and not len(l.pris) and not len(l.donne): muets.append(ch)
        if q is not None:
            k=(int(q),tuple(reps))
            if k in vus: continue
            vus.add(k)
            if len(ch)<8:
                for r in reps: f.append(ch+(r,))
    return res,err,muets
def graphe(w):
    A=defaultdict(list); E=[]
    PVM=int(w.g.PVMFightType)
    for m,d in w.maps.items():
        for c in list(d.onMovementEnd.keys()):
            try: l=w.g.MARCHER(m,c)
            except LuaError as e: E.append((m,'pied %s'%c,str(e)[:150])); continue
            for t in l.tp.values(): A[m].append(('pied',int(c),int(t[1]),int(t[2])))
            if l.anim:
                A[m].append(('anim',int(c),m,-1))
        for t in list(d.onFightEnd.keys()):
            try: l=w.g.GAGNER(m,t)
            except LuaError as e: E.append((m,'combat %s'%t,str(e)[:150])); continue
            for x in l.tp.values(): A[m].append(('combat',int(t),int(x[1]),int(x[2])))
        for c in list(d.onObjectUse.keys()):
            for sk in (0,84,81,98,114,184,44):
                try: l=w.g.UTILISER(m,c,sk)
                except LuaError as e: continue
                for t in l.tp.values(): A[m].append(('objet',int(c),int(t[1]),int(t[2])))
        for n in list(d.npcs.keys()):
            if not w.g.NPCS[n]: E.append((m,'pnj %s'%n,'PNJ INEXISTANT')); continue
            vus=set()
            for mode in ('true','false'):
                r,e,mu=dialogues(w,m,n,mode)
                for ch,tp,pris,cb in r:
                    for t in tp:
                        if (ch,t) in vus: continue
                        vus.add((ch,t)); A[m].append(('pnj%d'%n+('' if mode=='true' else ' (sans clef)')+(' prend '+','.join(pris) if pris else ''),ch[-1] if ch else 0,t[0],t[1]))
                    if cb and ('c',ch) not in vus: vus.add(('c',ch)); A[m].append(('pnj%d combat'%n,ch[-1] if ch else 0,m,cb))
                for ch,x in e: E.append((m,'pnj %s %s'%(n,mode),str(ch)+' '+x))
    return A,E
if __name__=='__main__':
    w=Monde(sys.argv[1]); A,E=graphe(w)
    print('erreurs de chargement',w.erreurs)
    donj={m for m in w.maps if w.nom(m).startswith('dungeons')}
    pb=[]
    for m in sorted(w.maps):
        for t,c,dm,dc in A[m]:
            if t in('anim',) or 'combat' in t and t!='combat': continue
            if not (m in donj or dm in donj): continue
            if dm not in w.maps: pb.append((m,t,c,dm,dc,'carte absente'))
            elif not w.libre(dm,dc): pb.append((m,t,c,dm,dc,'arrivee non marchable'))
            if t=='pied' and not w.libre(m,c): pb.append((m,t,c,dm,dc,'declencheur non marchable'))
        if m in donj:
            for g in w.maps[m].staticGroups.values():
                pass
    for p in pb: print(w.nom(p[0]),p)
    print('== groupes')
    for m in sorted(w.maps):
        for k,g in w.maps[m].staticGroups.items():
            c=g[1]
            if c is not None and not (isinstance(c,int) and w.libre(m,c)): print(w.nom(m),m,'groupe case',c,'non marchable')
    print('== erreurs dans les donjons')
    for m,o,x in E:
        if m in donj: print(w.nom(m),m,o,x)
    monde={m for m in w.maps if m not in donj}
    # isolement : salles du donjon atteignables depuis le monde / sans retour
    vu=set(monde); f=deque(monde)
    while f:
        a=f.popleft()
        for t,c,dm,dc in A[a]:
            if dm in w.maps and dm not in vu: vu.add(dm); f.append(dm)
    inv=defaultdict(set)
    for a in A:
        for t,c,dm,dc in A[a]: inv[dm].add(a)
    ret=set(monde); f=deque(monde)
    while f:
        a=f.popleft()
        for b in inv[a]:
            if b not in ret: ret.add(b); f.append(b)
    par=defaultdict(lambda:[[],[]])
    for m in sorted(donj):
        k=os.path.dirname(w.nom(m))
        if m not in vu: par[k][0].append(m)
        elif m not in ret: par[k][1].append(m)
    print('== inaccessibles / sans issue')
    for k,(a,b) in par.items(): print(k,'inaccessibles',a,'SANS ISSUE',b)
    json.dump({str(k):v for k,v in A.items()},open('/tmp/graphe.json','w'))
