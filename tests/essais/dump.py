import sys; sys.path.insert(0,'/home/claude/env-menus/tests')
from bot import *
tous=[]; d=0
while True:
    r=http_('GET',f'/api/objets?debut={d}')[1]; tous+=r['objets']; d+=60
    if d>=r['total']: break
json.dump(dict(objets=tous,cat=http_('GET','/api/catalogue')[1]),open('/home/claude/env-menus/cat.json','w'),ensure_ascii=False)
