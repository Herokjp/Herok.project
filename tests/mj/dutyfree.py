# dutyfree.py : Duty Free ferme par defaut, par tous les chemins ; ouvert puis referme depuis le menu
from outils import *
H='abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_'
h=lambda c:H[c//64]+H[c%64]
def carte(g): return int([m for m in g.log if m.startswith('GDM|')][-1].split('|')[1])
def marcher(g,m,but): # vers la case qui mene au Duty Free, depuis chaque voisine libre
    for d,ch in ((15,'f'),(14,'h'),(-14,'d'),(-15,'b')):
        s,x=post(g,'teleport',carte=m,cellule=but+d); time.sleep(.6)
        if s!=200: continue
        g.tx('GA001'+ch+h(but)); time.sleep(1.2); g.tx('GKK0'); time.sleep(1)
        if carte(g)!=m: break
    return carte(g)
compte2('zun'); g=entrer('Dutyun',9,'zun'); E=lambda: get(g,'etat')[1]['dutyfree']
verif('ferme par defaut',E() is False)
s,m=post(g,'teleport',carte=10114,cellule=282); verif('menu refuse',s==409,m)
verif('case d Astrub refusee',marcher(g,12095,110)==12095,carte(g)); verif('case d Amakna refusee',marcher(g,534,292)==534,carte(g))
s,m=post(g,'dutyfree',ouvert=True); verif('ouvrir',s==200 and E() is True,m)
verif('ouvert : la case d Astrub y mene',marcher(g,12095,110)==10114,carte(g))
s,m=post(g,'dutyfree',ouvert=False); time.sleep(.8); verif('fermer : ramene a Astrub',s==200 and carte(g)==7411,(m,carte(g)))
compte2('zdeux'); z=entrer('Normal',8,'zdeux'); s,m=post(z,'dutyfree',ouvert=True); verif('compte normal refuse',s==403 and E() is False,m)
z.close(); i=g.moi; http_('POST','/api/sauver',{'perso':i}); g.close(); time.sleep(2)
os.system('cd /home/claude/env-pnjnom; ./srv.sh stop'); sql(f"update world_players set map=10116,cell=200,savepos='10114,282' where id={i}"); verif('pose en base dans le Duty Free',sql(f'select map,savepos from world_players where id={i}').split()==['10116','10114,282']); os.system('cd /home/claude/env-pnjnom; ./srv.sh start >/dev/null')
g=entrer('Dutyun',9,'zun'); verif('personnage reste dedans : arrive a Astrub',carte(g)==7411,carte(g)) # donc toujours ferme apres redemarrage
g.close(); fini()
