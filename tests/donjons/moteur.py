"""Charge les scripts comme le serveur (Lua reel) et releve entrees, sorties, combats et dialogues."""
import os,sys,re,urllib.parse
from lupa.lua53 import LuaRuntime, LuaError
H="abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"; HI={c:i for i,c in enumerate(H)}
ICI=os.path.dirname(os.path.abspath(__file__))
def clair(key,data):
    if not key or not re.fullmatch(r'[0-9a-fA-F]+',data): return data
    k=urllib.parse.unquote(''.join(chr(int(key[i:i+2],16)) for i in range(0,len(key),2)),encoding='latin-1')
    c=(sum(ord(x)%16 for x in k)%16)*2
    return urllib.parse.unquote(''.join(chr(int(data[i:i+2],16)^ord(k[(j+c)%len(k)])) for j,i in enumerate(range(0,len(data),2))),encoding='latin-1')
class Monde:
    def __init__(s,racine):
        s.racine=racine; s.L=L=LuaRuntime(unpack_returned_tuples=True); g=L.globals(); s.erreurs=[]; s.fich={}; s.pnjf={}; s.cours=None
        g.package.path=racine+'/?.lua;./?.lua'
        def run(p):
            s.cours=p
            try: L.execute(open(p,encoding='utf-8',errors='replace').read())
            except LuaError as e: s.erreurs.append((os.path.relpath(p,racine),str(e)[:300]))
        def pack(path):
            for d,ds,fs in os.walk(os.path.join(racine,path)):
                ds.sort()
                for f in sorted(fs):
                    if f.endswith('.lua'):
                        p=os.path.join(d,f); run(p); m=re.match(r'(\d+)_',f)
                        if m and '/maps/' in p: s.fich.setdefault(int(m.group(1)),p)
                        if m and '/npcs/' in p: s.pnjf.setdefault(int(m.group(1)),[]).append(p)
        g.loadPack=pack
        L.execute(r'''
        SPRITES={}; IOW={}
        for _,n in ipairs{"RegisterNPCDef","RegisterAdminCommand","RegisterAdminGroup","RegisterExpTables","RegisterSubArea","RegisterMapDef"} do _G[n]=function() end end
        function RegisterAnimation(a) return {anim=a} end
        function RegisterObjectForSprites(t) for k,v in pairs(t) do SPRITES[k]=v end end
        function RegisterObjectDef(id,sk,w) IOW[id]=w and true or false end
        function JLogF(...) end
        Handlers={players={}}
        ''')
        run(racine+'/Common.lua')
        L.execute('function requireReload(p) package.loaded[p]=nil; require(p) end')
        meth=','.join('["%s"]=1'%m.strip() for m in open(ICI+'/methodes.txt'))
        L.execute('METH={'+meth+'}')
        L.execute(open(ICI+'/faux.lua',encoding='utf-8').read())
        run(racine+'/Data.lua')
        s.g=g; s.maps={int(k):v for k,v in g.MAPS.items()}; s._c={}
        s.spr={int(k):int(v) for k,v in g.SPRITES.items()}; s.iow={int(k):v for k,v in g.IOW.items()}
    def cells(s,m):
        if m not in s._c:
            d=s.maps[m]; t=clair(d.key,d.cellsData); s._c[m]=[[HI.get(c,0) for c in t[i:i+10]] for i in range(0,len(t)-9,10)]
        return s._c[m]
    def libre(s,m,c):
        """meme regle que GameCase.isWalkable : active, mouvement, objet non bloquant"""
        cs=s.cells(m)
        if not 0<=c<len(cs): return False
        h=cs[c]
        if not h[0]&32 or not (h[2]&0x38): return False
        o=((h[0]&2)<<12)|((h[7]&1)<<12)|(h[8]<<6)|h[9]
        return s.iow.get(s.spr.get(o,-1),True) if h[7]&2 or True else True
    def zone(s,m,dep):
        """cases atteignables a pied depuis dep"""
        w=int(s.maps[m].width); st=2*w-1; vu={dep}; f=[dep]
        for c in f:
            col=c%st
            n=[]
            if col!=w-1: n+=[c+w,c-w+1]
            if col!=0: n+=[c+w-1,c-w]
            # diagonales droites (deplacement hors combat a 8 directions)
            n+=[c+st,c-st]+([c+1] if col not in(w-1,st-1) else [])+([c-1] if col not in(0,w) else [])
            for x in n:
                if x not in vu and s.libre(m,x): vu.add(x); f.append(x)
        return vu
    def nom(s,m): return os.path.relpath(s.fich.get(m,'?'),s.racine+'/data/maps') if m in s.fich else '?'
