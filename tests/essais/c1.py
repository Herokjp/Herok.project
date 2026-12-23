import sys; sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
g=jeu('Testxml',8)
def con(c,t=10):
    n=len(g.log); g.tx('BA'+c); m=g.att('cs',t,n); return m
def chat(c,t=10):
    time.sleep(.55); n=len(g.log); g.tx('BM*|'+c+'|'); m=g.att('cs',t,n); return m
if __name__=='__main__':
    print(con('menu')); print(chat('.menu')); print(con('menu fichiers'))
    for c in sys.argv[1:]: print(c,'=>',chat(c))
