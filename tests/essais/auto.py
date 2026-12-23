import sys,time,threading,re
sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
import bot

MARCHE=[0.05]; ACK=[True]
class Client:
    """Imite le client : GI apres un changement de carte, GKK apres un deplacement recu."""
    def __init__(s,g):
        s.g=g; s.vu=len(g.log); s.cartes=[]; s.msgs=[]; s.marches=[]; s.tgkk=None; s.ecarts=[]; s.combat=False; s.fin=False
        threading.Thread(target=s.run,daemon=True).start()
    def run(s):
        while not s.fin:
            while s.vu<len(s.g.log):
                m=s.g.log[s.vu]; s.vu+=1
                if m.startswith('GDM|'): s.cartes.append(int(m.split('|')[1])); s.g.tx('GI')
                elif m.startswith('GA') and m.split(';')[1:2]==['1'] and m.split(';')[2]==str(s.g.id):
                    i=m.split(';')[0][2:]
                    if s.tgkk: s.ecarts.append(time.time()-s.tgkk); s.tgkk=None
                    s.marches.append(m.split(';')[3])
                    if ACK[0]: threading.Timer(MARCHE[0],s.ack,(i,)).start()
                elif m.startswith('cs') or m.startswith('Im') or m.startswith('M'): s.msgs.append(m)
                elif m.startswith('GJK') or m.startswith('GP'): s.combat=True
            time.sleep(.005)
    def ack(s,i): s.tgkk=time.time(); s.g.tx('GKK'+i)
def dire(g,t): g.tx('BM*|'+t+'|')
def autos(c,depuis=0): return [re.sub('<[^>]*>','',m) for m in c.msgs[depuis:] if 'utopilot' in m or 'Autopilot' in m]
def etat_(g): return etat(g)
def attendre(c,motif,t=90,depuis=0):
    f=time.time()+t
    while time.time()<f:
        for m in autos(c,depuis):
            if re.search(motif,m): return m
        time.sleep(.05)
def tp(g,carte,cell=None):
    corps={'perso':g.id,'carte':carte}
    if cell is not None: corps['cellule']=cell
    s,d=http_('POST','/api/teleport',corps); time.sleep(.8); return s,d
def trajet(g,c,cmd,motif='arrivé|arrêté|impossible|aucun|inconnu',t=120):
    n=len(c.msgs); m=len(c.marches); k=len(c.cartes); t0=time.time()
    dire(g,cmd); debut=attendre(c,'.',8,n)
    r=attendre(c,'arrivé|arrêté',t,n) if debut and 'Autopilote vers' in debut else debut
    e=etat_(g)
    return debut,r,len(c.cartes)-k,len(c.marches)-m,time.time()-t0,e
