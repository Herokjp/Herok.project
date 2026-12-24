# assembler.py <preloader-ajout.js> <chargeur d'origine> <sortie> : comme lancer.ps1 ; affiche l'empreinte. La sortie ne va jamais dans le depot.
import sys,hashlib
a,o,s=sys.argv[1:]; t=open(o,encoding='utf-8-sig',newline='').read().replace('\r','')
b=(open(a,encoding='utf8',newline='').read()+t[t.index('\n')+1:]+'\n}\n').encode(); open(s,'wb').write(b); print(hashlib.sha1(b).hexdigest())
