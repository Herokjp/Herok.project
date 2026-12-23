from tt import *
import random
compte2('zun'); g=entrer('Tiercoupe',9); P=g.moi
http_('POST','/api/niveau',{'perso':P,'niveau':200}); http_('POST','/api/kamas',{'perso':P,'montant':9000000})
H=int(jeu_("select id from item_template where name=\"Bottes d'Hogmeiser\""))
def pid(): return int(open(E+'/game.pid').read())
def etatbase(): sauver() if 0 else None; return base(H),int(sql(f'select kamas from world_players where id={P}'))
donne(g,H,60); sauver(); EQ=eq(base(H)[0])
print('--- arret brutal au milieu de la transaction (tout ecrit, pas encore valide)')
def dort(x): sql("drop trigger if exists tiers_essai"); x and sql(f"create trigger tiers_essai before update on world_players for each row set @a=sleep({x})")
sauver(); dort(6); (n0,_),k0=etatbase(); g.tx("BM*|.fusion bottes d'hogmeiser|"); time.sleep(2.5)
print('  requete en cours :',sql("select info from information_schema.processlist where command='Query' and info not like '%processlist%'")[:90]); os.kill(pid(),signal.SIGKILL); time.sleep(9)
(n1,db),k1=etatbase(); verif('coupe pendant : tout comme avant',n1==n0 and k1==k0 and db==0,(n0,k0,n1,k1)); dort(.25)
print('--- arrets brutaux au hasard')
for tour in range(1):
    srv('start'); g=entrer('Tiercoupe',9); time.sleep(.5); av,_=base(H); k0=kam(g); fin=threading.Event()
    def raf():
        while not fin.is_set():
            for t in ("bottes d'hogmeiser",):
                try: g.tx(f'BM*|.fusion {t}|')
                except OSError: return
            time.sleep(.02)
    t=threading.Thread(target=raf,daemon=True); t.start(); time.sleep(random.uniform(.3,2.6)); print('  ',sql("select info from information_schema.processlist where command='Query' and info not like '%processlist%'"),'suppression en cours'); os.kill(pid(),signal.SIGKILL); fin.set(); time.sleep(2)
    (n,db),k=etatbase(); f=av[1]-n[1]; verif(f'coupure {tour} : fusions entieres, kamas justes',eq(n)==EQ and db==0 and f%3==0 and k0-k==f//3*760+(n[3]-av[3])*3800,(av,n,k0-k))
dort(0)
p_=E+'/game/game.config.properties'; c0=open(p_).read(); open(p_,'w').write(c0+'\nsystem.server.game.module.tiers false\n')
srv('start'); g=entrer('Tiercoupe',9); n,db=base(H); c=cpt(g,H); verif('apres redemarrage : sac = base',{i:c.get(i,0) for i in n}==n,(c,n))
orph=sql(f"select count(*) from world_objects where template={H}"); print('lignes en base',orph,'piles du sac',sum(1 for o in bag(g).values() if o[0]==H)); av=cpt(g,H); r=dire(g,'.fusion'); s_,d=fus(g,H,1); verif('module coupe : pas de fusion, tiers gardes','Fusions' not in msg(r) and s_==409 and cpt(g,H)==av and av.get(2),(msg(r),d,av)); open(p_,'w').write(c0); g.close(); time.sleep(1); fini()
