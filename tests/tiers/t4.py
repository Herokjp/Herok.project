from tt import *
compte2('zun'); g=entrer('Tiercombat',9); P=g.moi; N={P:'x'}
http_('POST','/api/niveau',{'perso':P,'niveau':200}); http_('POST','/api/caracteristiques',{'perso':P,'points':900}); [g.tx('AB11') for _ in range(0)]
src=open(E+'/t-tiers/hh.py').read(); exec('DIR={15:1,14:3,-15:5,-14:7}\n'+src[src.index('def monstres(L)'):src.index('m,n=combat(); verif')])
for tour in range(2):
    http_('POST','/api/energie',{'perso':P}); http_('POST','/api/vie',{'perso':P}); av={i:o[1] for i,o in bag(g).items()}
    m,n=combat(); verif('combat lance',m,m)
    if not m: break
    time.sleep(1.5); r=dire(g,'.fusion bottes'); r2=[fus(g,910,1)]; verif('en combat : refus','combat' in msg(r) and r2[0][0]==409,(msg(r),r2)); g.tx('GR1'); t,f=jouer(n,200); verif('fin du combat',f=='fin',(f,len(t))); time.sleep(3)
    ge=next((x for x in g.log[n:] if x.startswith('GE')),''); print('  ',ge[:400])
    for i,o in bag(g).items():
        if i not in av or av[i]!=o[1]: print('   gagne',i,o)
    print('  ',msg(g.log[n:])[-400:])
    nv=[o for i,o in bag(g).items() if i not in av or o[1]>av[i]]; ann=msg(g.log[n:]).count(' gagne «'); t23=sum(1 for o in nv if tier(o)>1)
    mobs=sum(1 for j in ge.split('|') if j.startswith('0;-')); eqp=[o for o in nv if int(jeu_(f'select type from item_template where id={o[0]}')) in (1,2,3,4,5,6,7,8,9,10,11,16,17,19,81,82,102)]
    verif('un equipement par monstre au moins, annonces = tiers 2 et 3',sum(o[1] for o in eqp)>=mobs>0 and ann>=t23,(mobs,eqp,ann)); 
for c in ('.butin bouftou','.butin Arakne','.butin tofu royal','.butin zzz','.butin','.butin bou','.ou coiffe du bouftou','.ou gelano','.ou bottes',".ou bottes d'hogmeiser",'.ou'): r=msg(dire(g,c)); verif(c,r.startswith('cs') and r.count('\n')<=10,r)
s_,d=http_('GET','/api/ou?q=coiffe%20du%20bouftou'); verif('api ou',s_==200 and len(d['lignes'])>1,d); s_,d=http_('GET','/api/butin?q=bouftou'); verif('api butin',s_==200 and len(d['lignes'])==7,d)
L=[re.sub('<[^>]+>','',x) for x in http_('GET','/api/butin?q=Piou%20Bleu')[1]['lignes']]; print(L)
sauver(); print('niveaux',jeu_(f"select id,name,level from item_template where id in ({','.join(str(o[0]) for o in bag(g).values()) or 0})"))
b=sum(q for m,q in sac(P).values()); verif('sac = base',b==sum(o[1] for o in bag(g).values()),(b,)); g.close(); time.sleep(1); fini()
