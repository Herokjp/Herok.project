# o3.py : defi entre deux personnages, degats et cout en PA de l'arme avant et apres
from outils import *
compte2('zun'); g=entrer('Objetduel',9); z=entrer('Objetcible',9,'test'); A=lambda x,p,**k: http_('POST','/api/'+p,{'perso':x.moi,**k}); W=8092
W=int(jeu_("select id from item_template where type=6 and level<=60 and conditions='' and statsTemplate regexp '^64#' and statsTemplate not regexp ',(5b|5c|5d|5e|5f|60|61|62|63|64|65)#' order by level desc limit 1"))
for x in (g,z): A(x,'niveau',niveau=200); A(x,'vie'); A(x,'animations',sorts=True,morts=True)
donne(g,W,1); equiper(g,obj(g,W),1); print(fiche(g,W)['nom'],fiche(g,W)['effets'],fiche(g,W)['arme'])
def duel(coups=12):
    tp(g,7411,250); tp(z,7411,265); n=len(g.log); g.tx(f'GA900{z.moi}'); time.sleep(1); z.tx(f'GA901{g.moi}'); time.sleep(2); g.tx('GR1'); time.sleep(.3); z.tx('GR1'); pos={}; vu=n; fait=0; t0=time.time(); R=None
    while time.time()-t0<100 and fait<coups:
        while vu<len(g.log):
            x=g.log[vu]; vu+=1
            if x.startswith('GTM|'):
                for s in x[4:].split('|'):
                    f=s.split(';')
                    if len(f)>5 and f[5]: pos[int(f[0])]=int(f[5])
            if x.startswith('GIC|'):
                for s in x[4:].split('|'):
                    f=s.split(';')
                    if len(f)>1: pos[int(f[0])]=int(f[1])
            if x.startswith('GTS'):
                q=int(x[3:].split('|')[0]); time.sleep(.5)
                if q==g.moi and z.moi in pos:
                    if R is None: R=msg(tx(g,'GA303%d'%pos[z.moi],.8)) # une premiere fois, avec la portee
                    for _ in range(4): tx(g,'GA303%d'%pos[z.moi],.8); fait+=1
                    g.tx('Gt')
                elif q==z.moi: z.tx('Gt')
        time.sleep(.05)
    L=g.log[n:]; g.tx('GQ'); time.sleep(3); z.tx('GC1'); g.tx('GC1'); time.sleep(1)
    return pos,R,[x for x in L if x.startswith(('GA;100;','GA;102;','GA;301;','GA;305'))]
pos,R,L=duel(4); print(pos,R,L[:4])
if not [x for x in L if x.startswith('GA;100')]: print('hors de portee avec l arme d origine :',R)
s,m=modele(g,W,effets=[[100,60,60],[94,40,40]],arme=[1,1,63,0,0,0],exemplaires=True,confirme=True); verif('change',s==200,m); pos,R,L=duel(); d=[int(re.search(r';%d,(-?\d+)'%z.moi,x).group(1)) for x in L if x.startswith('GA;100;%d;%d,'%(g.moi,z.moi))]; print(L[:8]); verif('60 neutre et 40 feu a chaque coup (x0,9 : un Cra a l epee)',len(d)>=8 and set(d[:-1])=={-54,-36},d); verif('1 PA par coup',[x for x in L if ';102;' in x] and all(x.endswith(',-1') for x in L if ';102;' in x)); verif('jamais de critique ni d echec',not any(x.startswith(('GA;301','GA;305')) for x in L)); so=[x for x in L if x.startswith('GA;100;%d;%d,'%(g.moi,g.moi))]; print('vol de vie',so[:3])
s,m=modele(g,W,effets=[[96,100,100]],arme=[2,1,63,2,0,33],exemplaires=True,confirme=True); pos,R,L=duel(16); d=[int(re.search(r';%d,(-?\d+)'%z.moi,x).group(1)) for x in L if x.startswith('GA;100;%d;%d,'%(g.moi,z.moi))]; verif('eau 100, critique 1/2 +33, 2 PA',set(d[:-1])<={-90,-120,-119} and len(set(d))>1 and all(x.endswith(',-2') for x in L if ';102;' in x),d); 

print('--- personnage deconnecte, objet en vente, heros'); donne(z,2411,2); donne(g,2411,1); sauver(); zi=obj(z,2411); zp=z.moi; gi=obj(g,2411); g.close(); z.close(); time.sleep(3); srv('stop'); srv('start'); g=entrer('Objetduel',9); cols=jeu_("select group_concat(column_name) from information_schema.columns where table_schema='starloco_game' and table_name='hdvs_items'"); print(cols)
jeu_(f"insert into hdvs_items (map,ownerGuid,price,count,itemID) values (4271,1,100,1,{gi})"); s,m=modele(g,2411,effets=[[125,321,321]],exemplaires=True,confirme=True); verif('jamais connecte depuis le demarrage : refait en base',s==200 and stats(ligne_(zi)[2]).get(125)==321 and ligne_(zi)[0]=='2',(m,ligne_(zi))); verif('en vente : pas touche',125 not in stats(ligne_(gi)[2]) and 125 not in bag(g)[gi][3],ligne_(gi)); jeu_(f'delete from hdvs_items where itemID={gi}')
z=entrer('Objetcible',9,'test'); verif('il le voit en se connectant',bag(z)[zi][3].get(125)==321 and bag(z)[zi][1]==2,bag(z).get(zi)); equiper(z,zi,6); a=As(z); z.close(); time.sleep(3)
r=menu(g,'connecter','Objetcible'); verif('heros appele',r[0]==200,r); s,m=modele(g,2411,effets=[[125,400,400]],exemplaires=True,confirme=True); menu(g,'jouer','Objetcible'); time.sleep(1.5); b_=As(g); verif('heros derriere la fenetre : recalcule',s==200 and g.moi==zp and b_['vie']-a['vie']==79,(m,a,b_)); dire(g,'.coffre'); s,m=modele(g,2411,effets=[[125,1,1]]); verif('un heros devant le coffre : refuse',s==409,m); tx(g,'EV'); post(g,'annuler',tout=True,exemplaires=True,confirme=True); g.close(); fini()
