"""Fabrique resources/module/donjons.txt : suite des salles ecrite a la main ci-dessous, cases d'arrivee et force tirees des scripts."""
from audit import *
import pickle
SUITES='''
Bouftous = 2073 2074 2075 2076 2077 2079 2080 2081 2082 2083
Larves = 6691 6693 6710 6721 6903 6723 6811 8203
Champs = 9768 9769 9770 9771 9772 9773 9774
Tofus = 9521 9523 9524 9525 !9527 9530 9533 9765 9766
Tofu Royal = 9528/9529 ~9531/9532 9534 9535
Squelettes = 2110 2111 2112 2113 2114 2115 2116 2117 2118
Forgerons = 2085 2102 2094 2086 2104 2087 2096 2105 2088 2097 2089 2098 2090 2099
Scarafeuilles = 9775 9776 9778 9779 9780 9781 9782 9784
Bworks = 9750 9751 9752 9753 9754 9756 9755 9757 9758 9759 9760
Bworker = !7530 7519 7520 7521 7531 7522 7532 7536 7523 7524 7537 7525 7526
Bulbes = !8289 8291 8295 8290 8293 8286 8294 8296
Kitsounes = 8303 8304 8310 8313 8305 8314
Pandikazes = 8282 8321 8322 8326 8327 8328 8329 8330 8331
Craqueleurs = 9578 9581 9582 9583 9584 9585 9586 9587 !9588 9580
Canidés = !9645 9650 9651 ~9652/9654 ~9653/9655 9656 9657 9658 9659 9646 9647 9648
Koulosse = 8950 8952 8953 8954 8963 8964 8965
Dragon Cochon = 8541 8542 ~8545 8543 8544 8546 ~8545 8547 8548 8549
Dragoeufs = 10098 10099 10100 10101 10102 10103 10106 10107 10109
Abraknydes = 8713 8709 ~8715 ~8716 ~8718 ~8719 10154 !8721 8722 8723 8724 8710 8711 10234
Chêne Mou = 8714 !9120 9121 9122 !9123 9125 10153
Blops = 11879 11880 11881 11882 11883 11884 11885 !11886 11887/11888/11889/11890
Fungus = 11931 11932 11933 11934 11935 ~11936/11937 ~11938/11939 11940 11941
Ensablé = 10156 10157 10158 10159 10160 10161 10162 10163 10164
Rats de Bonta = 10200 10201 10202 10203 10204 10205 10210 10211 10212
Rats de Brâkmar = 10176 10191 10192 10193 10194 10195 10196 10197 10198
Rats du château d'Amakna = 10141 10142 10143 10144 10145 10146 10147 10148 10149
Incarnam = 10360 10361 !10362 10363
Château du Wa Wabbit = 1767 1768 1769 1770 1771 1772 1773 1774
Donjon des Wabbits = 1783 1784 1785 1786 1787 1788 1790 1789
Grotte Hesque = 10814 10815 11075 11076 11077 11078 11079
Arche d'Otomaï = 11067 11068 11074 11071 11072 11073 11235
Goulet du Rasboul = 11259 11262 11263 11264 11265 11266 11267
Laboratoire du Tynril = 10807 10808 10809 10810 10811 11084 10812
Canopée du Kimbo = 11108 11111 11113 11115 11121 11127 11128 11133
Ilyzaelle = 11971 11973 11972 11974 !11970 11976
Qu'Tan = 11965 11966 11967 11968 !11969 11975
Nowel = 9981 9993 10019 10020 10021 10022 10023 10024 10025
Nowel 2 = 11943 11944 11945 11946 11947 11948 11949 11950 11951
Nowel 3 = 11953 11954 11955 11956 11957 11958 11959 11960 11961
'''
CASES={8543:403,9755:351,7530:385,1783:394} # 8543 : second depart de la carte 8545, choisi par le script du combat
X={}
for l in open('/home/claude/dc/out/monstres.tsv',encoding='utf8'):
    f=l.rstrip('\n').split('\t')
    if len(f)>4:
        x={}
        for i,g in enumerate(f[2].split('|')):
            e=f[4].split('|')
            if g and i<len(e) and e[i].strip(): x[i+1]=(int(e[i]),int(g.split('@')[0]))
        X[int(f[0])]=(f[1].strip(),x)
R=pickle.load(open('/home/claude/dc/out/salles.pkl','rb')); A,N,_=pickle.load(open('/home/claude/dc/out/graphe.pkl','rb'))
def xp(m,gs):
    v=[X[m][1][g][0] for g in gs if g in X[m][1]]; return sum(v)/len(v) if v else 0
def force(m):
    r=R[m]
    if not r['fe']: return 0
    if r['st']: return max(1,round(sum(xp(a,g) for a,g in r['st'][0])))
    v=[xp(a,[g]) for a,g in r['al']]
    return round(sum(v)/len(v)*(r['mi']+r['ma'])/2)
TETE='''# Suites des salles des donjons (module Donjons). Fabrique par tests/donjons/table.py, relu a la main.
# Nom | carte:case_d_arrivee=force ... La force est l'experience du groupe de monstres ; 0 = pas de combat a gagner.
# / : cartes au choix du joueur. ! : salle toujours gardee. ~ : sautee, mais jamais choisie, et on en sort comme dans le donjon d'origine.
# Donjons absents (inchanges) : Sanctuaire des Familiers, Skeunk, Dark Vlad, Firefoux, Maitre Corbac, Minos, Minotoror, Minotot, Kralamoure, Moon, Blop Multicolore.'''
if __name__=='__main__':
    print(TETE)
    for l in SUITES.strip().split('\n'):
        n,s=l.split(' = '); o=[]; avant=set()
        for t in s.split():
            p=t[0] if t[0] in '!~' else ''; ms=[int(x) for x in t.lstrip('!~').split('/')]; bouts=[]
            for m in ms:
                e=sorted({(dc,a) for a in A for ty,c,dm,dc in A[a] if dm==m})
                c=[x for x,a in e if a in avant] or [x for x,a in e]
                if m in CASES: c=[CASES[m]]
                elif len(set(c))>1: print('#',n,m,'arrivees',e,file=sys.stderr)
                bouts.append(f'{m}:{c[0]}')
            f=max(force(m) for m in ms); o.append(p+'/'.join(bouts)+f'={f}'); avant|=set(ms)
        print(n,'|',' '.join(o))
