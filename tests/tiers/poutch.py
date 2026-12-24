# poutch.py : le Poutch (monstre 494) ne lache rien, et le combat se termine normalement
from outils import *
H='abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_'
h=lambda c:H[c//64]+H[c%64]
compte2('zun'); g=entrer('Poutchun',9,'zun'); post(g,'niveau',niveau=200); post(g,'mj',actif=True)
s,d=http_('GET',f'/api/encyclo-monstre?id=494&perso={g.moi}'); verif('fiche du Poutch sans butin',s==200 and not d.get('butin') and not d.get('tirage'),str(d)[:200])
s,d=http_('GET',f'/api/encyclo-monstre?id=101&perso={g.moi}'); verif('fiche du Bouftou : butin toujours la',s==200 and len(d.get('butin') or [])>5,len(d.get('butin') or []))
r=dire(g,'.butin poutch'); verif('.butin poutch',any('Aucun monstre' in x for x in r),r[-1:])
def attaquer():
    for m in (2021,534):
        tp(g,7411); _,_,L=tp(g,m)
        for x in L:
            if not x.startswith('GM|'): continue
            for e in x[3:].split('|'):
                f=e[1:].split(';')
                if e[:1]!='+' or len(f)<6 or not f[5].startswith('-3') and f[4]!='494': continue
                c=int(f[0])
                for dl,ch in ((15,'b'),(14,'d'),(-15,'f'),(-14,'h')):
                    s,d,_=tp(g,m,c-dl)
                    if s!=200: continue
                    n=len(g.log); g.tx('GA001'+ch+h(c)); time.sleep(1.8)
                    if any(y.startswith('GJK') for y in g.log[n:]): return n
    return None
def objets_sac(): http_('POST','/api/sauver',{'perso':g.moi}); time.sleep(.5); return sorted(sac(g.moi).values())
avant=objets_sac(); faits=0
for k in range(4):
    n=attaquer()
    if n is None: break
    g.tx('GR1'); time.sleep(1.5); g.tx('BAENDFIGHT 1'); fin=g.att('GE',depuis=n,t=12); time.sleep(1)
    if fin: faits+=1; print('   ',fin[:160])
verif('4 combats finis',faits==4,faits); verif('rien dans le sac',objets_sac()==avant,(avant,objets_sac()))
g.close(); fini()
