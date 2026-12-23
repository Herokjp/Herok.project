# Fenetre de jeu simulee : repond comme le client 1.41.9 (ASK -> GC1, GDM -> GI, GA;1 a soi -> GKK, GE/GV -> GC1)
import sys; sys.path.insert(0,'/home/claude/env-menus/t-tiers')
from bot import *
import bot,subprocess,threading,random
def sql(q,base='starloco_login'):
    return subprocess.run(['/home/claude/env-menus/sql.sh',base,'-N','-B','-e',q],capture_output=True,text=True).stdout.strip()
def compte2(nom):
    cols=[c for c in sql("select column_name from information_schema.columns where table_schema='starloco_login' and table_name='world_accounts' order by ordinal_position").split('\n')]
    v={'guid':'NULL','account':f"'{nom}'",'email':f"'{nom}@x'",'pseudo':f"'P{nom}'",'lastIP':"''",'zaap_token':'NULL','logged':'0'}
    sql(f"insert ignore into world_accounts ({','.join('`'+c+'`' for c in cols)}) select {','.join(v.get(c,'`'+c+'`') for c in cols)} from world_accounts where account='test'")
class Fen(C):
    def __init__(s,port):
        s.moi=None; s.pos=0; s.asks=[]; super().__init__(port); threading.Thread(target=s._auto,daemon=True).start()
    def _auto(s):
        while not s.fin:
            while s.pos<len(s.log):
                m=s.log[s.pos]; s.pos+=1
                try:
                    if m.startswith('ASK|'): s.moi=int(m.split('|')[1]); s.asks.append((s.pos,s.moi)); s.tx('GC1')
                    elif m.startswith('GDM|'): s.tx('GI')
                    elif m.startswith('GE') or m=='GV': s.tx('GC1')
                    elif m.startswith('GA') and ';1;' in m:
                        f=m[2:].split(';')
                        if f[1]=='1' and f[2]==str(s.moi): time.sleep(.3); s.tx('GKK'+f[0])
                except OSError: return
            time.sleep(.02)
def entrer(nom,classe=9,compte='zun'):
    for i in range(4):
        try: return entrer_(nom,classe,compte)
        except (OSError,AssertionError) as e: err=e; time.sleep(3)
    raise err
def entrer_(nom,classe,compte):
    c=C(450); key=c.att('HC')[2:]
    c.tx('1.41.9e'); time.sleep(.3); c.tx(compte+'\n'+enc('test',key)); c.tx('Af'); time.sleep(1.2); c.tx('Ax'); time.sleep(.5); c.tx('AX601')
    t=c.att(('AYK','AXK'))
    assert t,c.log
    tok=t.split(';')[-1] if ';' in t else t[14:]
    g=Fen(5555); g.att('HG'); g.tx('AT'+tok); time.sleep(.5); g.tx('Ak0'); g.tx('AV'); g.tx('AL')
    al=g.att(('ALK','ASK')); assert al,g.log
    c.close()
    if al.startswith('ASK'): time.sleep(2); return g   # retour direct dans un combat
    def trouve(al):
        for p in al.split('|')[2:]:
            f=p.split(';')
            if len(f)>1 and f[1]==nom: return f[0]
    i=trouve(al)
    if not i:
        n=len(g.log); g.tx(f'AA{nom}|{classe}|0|-1|-1|-1'); time.sleep(1.5)
        al=[m for m in g.log if m.startswith('ALK')][-1]; i=trouve(al); assert i,g.log[n:]
    n=len(g.log); g.tx('AS'+i); assert g.att('ASK',depuis=n),g.log[n:]
    g.att('GDK',depuis=n,t=8); time.sleep(.6); g.id=int(i); return g
def dire(g,t):
    n=len(g.log); g.tx(f'BM*|{t}|'); time.sleep(.8); return g.log[n:]
def menu(g,action,nom=''):
    s,d=http_('POST','/api/heros-action',{'perso':g.moi,'action':action,'nom':nom}); time.sleep(.8); return s,d.get('message')
def don(g,id,q): return http_('POST','/api/objet',{'perso':g.moi,'id':id,'quantite':q,'parfait':True})
def objets(o):
    o=(o or '').strip('|')
    if not o or o=='NULL': return {}
    return {int(l.split('\t')[0]):(int(l.split('\t')[1]),int(l.split('\t')[2])) for l in sql(f"select id,template,quantity from world_objects where id in ({o.replace('|',',')})").split('\n') if l}
def sac(pid): return objets(sql(f'select objets from world_players where id={pid}'))
def coffre():
    k,o=(sql('select kamas,objets from module_coffre where id=1')+'\t').split('\t')[:2]; return int(k),objets(o)
def total(modele):
    t=0
    for p in sql('select id from world_players').split('\n'): t+=sum(q for m,q in sac(p).values() if m==modele)
    return t+sum(q for m,q in coffre()[1].values() if m==modele)
def h(c): return CH[c//64]+CH[c%64]
def tp(g,m,c=None):
    k={'perso':g.moi,'carte':m}
    if c is not None: k['cellule']=c
    n=len(g.log); s,d=http_('POST','/api/teleport',k); time.sleep(1.2); return s,d,g.log[n:]
def carte(pid): return sql(f'select map from world_players where id={pid}')
