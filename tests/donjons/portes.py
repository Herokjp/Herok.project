# portes.py <seul|heros> : Bulbes (porte entre les deux premieres salles, couloir saute) puis Canides (choix gauche ou droite saute)
from vrai import *
def par(carte,npc,clef,rep):
    def f(g): tp(g,carte); donne(g,clef,1); r=parler(g,npc,rep); verif('clef prise',cpt(g,clef).get(1,0)==0,(cpt(g,clef),r)); return r[0]
    return f
def fin(g,npc,rep,ou): verif('sortie : gardien',parler(g,npc,rep)[0]==ou,ici(g)); g.close(); time.sleep(3)
g,e=partie('Bulbes',sys.argv[1]=='heros',par(8244,1165,7310,6638)); fin(g,701,2528,8244)
g,e=partie('Canidés',sys.argv[1]=='heros',par(9787,779,8156,6616)); verif('sortie a pied',marcher(g,9787)==9787,ici(g)); g.close(); fini()
