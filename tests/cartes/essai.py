# essai.py 1|2 : la carte Brindeval de bout en bout, dans un banc (voir lance.sh a cote). 1 : zaap, marche, PNJ, redemarrage. 2 : rappel, carte retiree.
import sys,os; sys.path[:0]=['/home/claude/env-carte/t-tiers']
from tt import *
import urllib.request
C1,PIERRE,ARRIVEE=20001,210,225; CFG=E+'/game/game.config.properties'
MOD='system.server.game.module.cartes'
def regle(cle,v):
    l=[x for x in open(CFG).read().split('\n') if not x.startswith(cle+' ')]; open(CFG,'w').write('\n'.join(l+[f'{cle} {v}',''] if v else l+['']))
def zaap(g,cell,act=114):
    n=len(g.log); g.tx(f'GA500{cell};{act}'); time.sleep(.8); return next((m for m in g.log[n:] if m.startswith('WC')),'')
def gdm(l): return next((m for m in l if m.startswith('GDM')),'')
def va(g,c):
    n=len(g.log); g.tx(f'WU{c}'); time.sleep(1.5); return gdm(g.log[n:])
def ici(g): return next(p for p in http_('GET','/api/etat')[1]['persos'] if p['id']==g.moi)
def pos(i): return sql(f"select map,cell,savepos,zaaps from world_players where id={i}").split('\t')
def web(p): return urllib.request.urlopen('http://127.0.0.1:8098'+p).read()
def relance(): srv('stop'); srv('start')
compte2('zun'); compte2('zdeux')
if sys.argv[1]=='1':
  # lance.sh a coupe le module : cet ancien personnage est cree sans la carte
  a=entrer('Ancien',9,'zdeux'); tp(a,7411,311); w=zaap(a,297); verif('module coupe : absent du zaap',w and '20001' not in w,w); v=web('/lang/versions_fr.txt').decode(); verif('module coupe : textes d origine','maps,fr,1159|' in v)
  a.close(); regle(MOD,None); relance()
  v=web('/lang/versions_fr.txt').decode(); verif('textes completes',re.search(r'maps,fr,1159000\d\d\|',v),re.search(r'maps,fr,\d+',v)[0])
  a=entrer('Ancien',9,'zdeux'); g=entrer('Nouveau',8); A_,G_=a.moi,g.moi
  for n,x in(('ancien',a),('nouveau',g)):
      print(tp(x,7411,311)[0]); w=zaap(x,297); verif(n+' : zaap d Astrub propose Brindeval, gratuit','|20001;0' in w,w[:90]); verif(n+' : seul zaap offert',w.count(';')<=2,w)
      m=va(x,C1); verif(n+' : arrive',m.startswith('GDM|20001|'),m)
  f=m.split('|'); b=web(f'/maps/{f[1]}_{f[2]}.swf'); verif('carte servie',b[:3]==b'CWS',len(b)); verif('sans cle',f[3]=='')
  # marcher : 225 -> 240 -> 255 -> 270
  n=len(g.log); g.tx('GA001b'+h(270)); time.sleep(3); r=g.log[n:]; verif('marche',any(m.startswith('GA0;1;') or ';1;%d;'%g.moi in m for m in r),[m for m in r if m.startswith('GA')])
  sauver(); verif('case atteinte',pos(G_)[:2]==['20001','270'],pos(G_))
  n=len(g.log); g.tx('GA001b'+h(330)); time.sleep(2.5); sauver(); verif('rocher infranchissable',pos(G_)[1]!='330',pos(G_)[1])
  # sauvegarder ici puis repartir
  tp(g,C1,ARRIVEE); zaap(g,PIERRE,44); sauver(); verif('point de sauvegarde',pos(G_)[2]==f'20001,{ARRIVEE}',pos(G_)); verif('nos zaaps ne sont pas enregistres','20001' not in pos(G_)[3],pos(G_)[3])
  w=zaap(g,PIERRE); verif('depart propose Astrub, gratuit','|7411;0' in w,w); m=va(g,7411); verif('retour a Astrub',m.startswith('GDM|7411|'),m[:30])
  # menu : lieu, autopilote, incarnam
  s,d=http_('GET','/api/catalogue'); L=json.dumps(d,ensure_ascii=False); i=L.find('rindeval'); verif('menu : lieu liste',i>0,L[max(0,i-60):i+90])
  r=dire(g,'.auto brindeval'); verif('autopilote : refus propre',any('Autopilote' in x for x in r),msg(r)); r=dire(g,'.auto 18 -16'); print(msg(r))
  s,d=http_('POST','/api/teleport',{'perso':g.moi,'carte':10304,'cellule':138}); time.sleep(1); w=zaap(g,124); verif('depuis Incarnam aussi','|20001;0' in w,w); g.tx('WV'); time.sleep(.5)
  # PNJ
  tp(g,C1,254); s,d=http_('POST','/api/pnj-poser',{'perso':g.moi,'pnj':100}); print(s,d); time.sleep(.6)
  s,d=http_('GET',f'/api/pnj?perso={g.moi}'); verif('PNJ pose',s==200 and d['presents'],str(d)[:200])
  # redemarrage avec les deux personnages dessus
  tp(g,C1,ARRIVEE); sauver(); g.close(); a.close(); time.sleep(1); relance()
  g=entrer('Nouveau',8); a=entrer('Ancien',9,'zdeux')
  for x in(g,a): verif('redemarrage dessus',gdm(x.log).startswith('GDM|20001|'),gdm(x.log)[:40])
  verif('PNJ toujours la',any(';100;' in m for m in g.log if m.startswith('GM')),[m[:80] for m in g.log if ';100;' in m])
  g.close(); a.close()
else:
  g=entrer('Nouveau',8); a=entrer('Ancien',9,'zdeux'); G_=g.moi
  tp(a,C1,ARRIVEE); tp(g,C1,ARRIVEE); zaap(g,PIERRE,44); tp(g,7411,311); donne(g,548,1); o=obj(g,548); n=len(g.log); g.tx(f'OU{o}|'); time.sleep(1.5); verif('potion de rappel : retour a Brindeval',gdm(g.log[n:]).startswith('GDM|20001|'),g.log[n:][:3])
  sauver(); g.close(); a.close(); time.sleep(1)
  regle(MOD,'false'); relance(); g=entrer('Nouveau',8); a=entrer('Ancien',9,'zdeux')
  for x in(g,a): verif('carte retiree : Astrub',gdm(x.log).startswith('GDM|7411|'),gdm(x.log)[:40])
  sauver(); verif('carte retiree : sauvegarde a Astrub',pos(G_)[2]=='7411,311',pos(G_)); w=zaap(g,297); verif('carte retiree : zaap marche',w and '20001' not in w,w)
  g.close(); a.close()
print(bot.OK,'ok',bot.KO,'echecs')
