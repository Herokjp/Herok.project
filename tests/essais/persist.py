exec(open('/home/claude/env-menus/tests/fen.py').read())
import subprocess,time,json
def total_tout():
    d={}
    for p in sql('select id from world_players').split('\n'):
        for m,q in sac(int(p)).values(): d[m]=d.get(m,0)+q
    for m,q in coffre()[1].values(): d[m]=d.get(m,0)+q
    return d
def kamas(): return sum(int(x) for x in sql('select kamas from world_players').split())+coffre()[0]
def vue(g):
    ask=next(m for m in g.log if m.startswith('ASK|'))
    return sorted((int(f[1],16),int(f[2],16)) for f in (e.split('~') for e in ask.split('|')[10].split(';')) if len(f)>=5)
compte2('zpaqa')
a=entrer('Persun',9,'zpaqa')
http_('POST','/api/kamas',{'perso':a.moi,'montant':50000}); don(a,303,100); don(a,2469,1); don(a,2411,1); time.sleep(.5)
a.close(); time.sleep(2); a=entrer('Persun',9,'zpaqa')
ids={}
for x in a.log:
    if x.startswith('OAKO') or x.startswith('ASK|'): pass
def gu(mod):
    ask=next(m for m in a.log if m.startswith('ASK|'))
    return next(int(f[0],16) for f in (e.split('~') for e in ask.split('|')[10].split(';')) if len(f)>=5 and int(f[1],16)==mod)
g303,g2469,g2411=gu(303),gu(2469),gu(2411)
n=len(a.log); a.tx(f'OrA1;{g2411}'); time.sleep(.6); verif('raccourci pose',any(x.startswith('OrA1;2411;') for x in a.log[n:]),a.log[n:])
dire(a,'.coffre'); a.tx(f'EMO+{g303}|40'); time.sleep(.6); a.tx(f'EMO+{g2469}|1'); time.sleep(.6); a.tx('EMG7000'); time.sleep(.6); a.tx('EV'); time.sleep(.6)
dire(a,'.anim sorts off'); dire(a,'.anim morts off')
a.close(); time.sleep(3)
a=entrer('Persun',9,'zpaqa'); V=vue(a); a.close(); time.sleep(3)
T,K,CO=total_tout(),kamas(),coffre()
print('avant',{m:T.get(m) for m in (303,2469,2411)},'kamas',K,'coffre',CO,'objets en base',sql('select count(*) from world_objects'))
subprocess.run(['/home/claude/env-menus/srv.sh','stop']); subprocess.run(['/home/claude/env-menus/srv.sh','start'],capture_output=True); bot.JET=None
a=entrer('Persun',9,'zpaqa'); time.sleep(1)
print('apres',{m:total_tout().get(m) for m in (303,2469,2411)},'kamas',kamas(),'coffre',coffre(),'objets en base',sql('select count(*) from world_objects'))
verif('coffre garde',coffre()==CO and len(CO[1])==2 and CO[0]==7000,coffre())
verif('comptage des objets identique',total_tout()==T,{k:(T.get(k),total_tout().get(k)) for k in set(T)|set(total_tout()) if T.get(k)!=total_tout().get(k)})
verif('kamas identiques',kamas()==K,(K,kamas()))
verif('sac vu par le client identique',vue(a)==V,(V,vue(a)))
verif('raccourci garde',any(x.startswith('OrA1;2411;') for x in a.log),[x for x in a.log if x.startswith('Or')])
r=' '.join(dire(a,'.anim')); verif('reglage animations garde','sorts coup' in r and 'morts coup' in r,r[-120:])
r=dire(a,'.coffre'); verif('coffre rouvre',any(x.startswith('ECK5') for x in r) and any(x.startswith('EL') and x.count('~')>3 for x in r),r); a.tx('EV')
time.sleep(.5); a.close(); print(bot.OK,'ok',bot.KO,'echecs')
