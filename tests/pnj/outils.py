import sys,os,urllib.request,re
sys.path[:0]=['/home/claude/env-pnj/t-tiers','/home/claude/env-pnj/tp']
from tt import *
import swflang
W='/home/claude/env-pnj/web/lang/'
def post(g,p,**k): s,d=http_('POST','/api/'+p,{'perso':g.moi,**k}); time.sleep(.35); return s,d.get('message') if isinstance(d,dict) else d
def get(g,p,**k): return http_('GET','/api/'+p+'?perso='+str(g.moi)+''.join(f'&{a}={urllib.parse.quote(str(b))}' for a,b in k.items()))
def liste(g): return get(g,'pnj')[1]
def fiche(g,m): return get(g,'pnj-fiche',pnj=m)[1]
def ouvre_jeu(): # le client lit versions_fr.txt a son ouverture
    b=urllib.request.build_opener(urllib.request.ProxyHandler({})).open('http://127.0.0.1:8098/lang/versions_fr.txt?wtf=0.5').read().decode('latin1')
    time.sleep(.2); return {a.split(',')[0]:int(a.split(',')[2]) for a in b[3:].split('|') if a.count(',')==2}
def textes(v,g='dialog'): # ce que le client y lit, telecharge par le serveur web
    b=urllib.request.build_opener(urllib.request.ProxyHandler({})).open(f'http://127.0.0.1:8098/lang/swf/{g}_fr_{v}.swf').read(); f='/tmp/pnjx/recu.swf'; open(f,'wb').write(b); return swflang.run(f)
def gms(L): # {modele:(num,cell,sens)} dans les paquets GM
    d={}
    for m in L:
        if m.startswith('GM|'):
            for e in m[3:].split('|'):
                f=e[1:].split(';')
                if e[0]=='+' and len(f)>5 and f[5]=='-4': d[int(f[4])]=(int(f[3]),int(f[0]),int(f[1]))
    return d
def num(g,m): # numero du PNJ : on recharge la carte
    return gms([x for x in g.log if x.startswith('GM|')])[m]
def shop(g,i):
    n=len(g.log); g.tx(f'ER0|{i}'); time.sleep(.4); L=g.log[n:]; e=[x for x in L if x.startswith('EL')]
    return {int(x.split(';')[0]):(int(x.split(';')[3]),x.split(';')[2]) for x in e[0][2:].split('|') if x} if e else None
def ferme(g): g.tx('EV'); time.sleep(.3)
def ach(g,o,q): n=len(g.log); g.tx(f'EB{o}|{q}'); time.sleep(.5); return [x for x in g.log[n:] if x.startswith('EB')]
def parle(g,i): n=len(g.log); g.tx(f'DC{i}'); time.sleep(.4); return g.log[n:]
def rep(g,q,a): n=len(g.log); g.tx(f'DR{q}|{a}'); time.sleep(.6); return g.log[n:]
def dq(L):
    m=[x for x in L if x.startswith('DQ')][-1][2:]; a=m.split('|'); q=a[0].split(';',1); return int(q[0]),(q[1] if len(q)>1 else ''),[int(x) for x in a[1].split(';')] if len(a)>1 else []
def affiche(T,q,p): # comme PatternDecoder dans le client
    t=T['D']['q'][str(q)]; ps=p.split(','); return re.sub(r'#(\d)',lambda m: ps[int(m[1])-1] if int(m[1])<=len(ps) else '',t)
def occ(t): return dict(cpt_tous(t))
def qte(g,t): http_('POST','/api/sauver',{}); time.sleep(.3); return sum(q for m,q in sac(g.id).values() if m==t)
