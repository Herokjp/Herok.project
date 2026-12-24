# bouf.py : Bouftous par le gardien, avec la clef, puis avec le trousseau ; seul puis avec un heros ; recompense de sortie
from vrai import *
def cle(rep,clef):
    def f(g):
        tp(g,1856); 
        if clef: donne(g,1568,1)
        a=cpt(g,1568).get(1,0); r=parler(g,gfx(g),rep); time.sleep(.4); verif('clef prise une fois' if clef else 'trousseau : clef non touchee',cpt(g,1568).get(1,0)==a-(1 if clef else 0),(a,cpt(g,1568),r)); return r[0]
    return f
def gfx(g): return 174
import sys
if __name__=='__main__':
    g,e=partie('Bouftous',sys.argv[1]=='heros',cle(*((564,True) if sys.argv[1]=='seul' else (6602,False))))
    verif('sortie : gardien',parler(g,177,605)[0]==1856,ici(g)); g.close(); fini()
