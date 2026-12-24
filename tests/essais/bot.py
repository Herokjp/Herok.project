import socket,time,threading,json,http.client,re,sys
CH="abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"
class C:
    def __init__(s,p):
        s.k=socket.create_connection(('127.0.0.1',p)); s.log=[]; s.fin=False
        threading.Thread(target=s._r,daemon=True).start()
    def _r(s):
        b=b''
        while True:
            try: x=s.k.recv(65536)
            except OSError: x=b''
            if not x: s.fin=True; return
            b+=x
            while b'\0' in b: m,b=b.split(b'\0',1); s.log.append(m.decode('utf8','replace').strip())
    def tx(s,m): s.k.sendall(m.encode()+b'\n\0')
    def att(s,pref,t=6,depuis=0):
        f=time.time()+t
        while time.time()<f:
            for m in s.log[depuis:]:
                if m.startswith(pref): return m
            time.sleep(.05)
    def close(s):
        try: s.k.shutdown(2)
        except OSError: pass
        s.k.close()
def enc(p,k):
    r='#1'
    for i,c in enumerate(p):
        a=ord(c); q=ord(k[i%len(k)]); r+=CH[(a//16+q)%64]+CH[(a%16+q)%64]
    return r
def jeu(nom='Testmenu',classe=8):
    c=C(450); key=c.att('HC')[2:]
    c.tx('1.41.9e'); time.sleep(.3); c.tx('test\n'+enc('test',key)); c.tx('Af'); time.sleep(1.2); c.tx('Ax'); time.sleep(.5); c.tx('AX601')
    t=c.att(('AYK','AXK')); assert t,c.log
    tok=t.split(';')[-1] if ';' in t else t[14:]
    g=C(5555); g.att('HG'); g.tx('AT'+tok); time.sleep(.5); g.tx('Ak0'); g.tx('AV'); g.tx('AL'); al=g.att('ALK'); assert al,g.log
    def trouve(al): 
        for p in al.split('|')[2:]:
            f=p.split(';')
            if len(f)>1 and f[1]==nom: return f[0]
    i=trouve(al)
    if not i:
        n=len(g.log); g.tx(f'AA{nom}|{classe}|0|-1|-1|-1'); time.sleep(1.5)
        al=[m for m in g.log if m.startswith('ALK')][-1]; i=trouve(al); assert i,g.log[n:]
    n=len(g.log); g.tx('AS'+i); g.ask=g.att('ASK',depuis=n); assert g.ask,g.log[n:]
    g.tx('GC1'); g.att('GDM',depuis=n); g.tx('GI'); time.sleep(1); g.id=int(i); g.debut=g.log[n:]; c.close()
    return g
def page():
    h=http.client.HTTPConnection('127.0.0.1',8097,timeout=40); h.request('GET','/'); r=h.getresponse(); b=r.read().decode()
    return r,b
JET=None
def _mj(): # numero d'un personnage de compte MJ en jeu
    return next((p['id'] for p in http_('GET','/api/etat')[1].get('persos',[]) if p.get('mj')),0)
def http_(m,path,corps=None,tete=None,brut=None,host=None):
    global JET
    if corps is not None and path in ('/api/sauver','/api/taux') and 'perso' not in corps: corps={'perso':_mj(),**corps}
    if path.startswith(('/api/objets','/api/cartes')) and 'perso=' not in path: path+=('&' if '?' in path else '?')+'perso='+str(_mj())
    if JET is None: JET=re.search(r'name="jeton" content="([^"]+)"',page()[1]).group(1)
    t={'X-Menu-Jeton':JET}
    if m=='POST': t['Content-Type']='application/json'
    if tete: t.update(tete)
    t={k:v for k,v in t.items() if v is not None}
    h=http.client.HTTPConnection('127.0.0.1',8097,timeout=90)
    h.putrequest(m,path,skip_host=True); h.putheader('Host',host or '127.0.0.1:8097')
    b=brut if brut is not None else (json.dumps(corps).encode() if corps is not None else b'')
    for k,v in t.items(): h.putheader(k,v)
    if m=='POST': h.putheader('Content-Length',str(len(b)))
    h.endheaders(b); r=h.getresponse(); d=r.read()
    try: d=json.loads(d)
    except ValueError: d=d.decode()
    return r.status,d
OK=KO=0
def verif(nom,cond,detail=''):
    global OK,KO
    if cond: OK+=1
    else: KO+=1
    print(('ok   ' if cond else 'ECHEC'),nom,'|',str(detail)[:230])
def act(g,path,corps,prefs=(),code=200):
    n=len(g.log); s,d=http_('POST',path,{'perso':g.id,**corps}); time.sleep(.35)
    recu=g.log[n:]; noms=[p for p in prefs if any(m.startswith(p) for m in recu)]
    verif(f'{path} {corps}',s==code and len(noms)==len(prefs),f'{s} {d.get("message")} paquets={noms}/{list(prefs)} {[] if len(noms)==len(prefs) else [m[:40] for m in recu]}')
    return s,d,recu
def etat(g=None):
    d=http_('GET','/api/etat')[1]
    return next((p for p in d['persos'] if p['id']==g.id),None) if g else d
