#!/bin/bash
# nom.sh : changer le nom d'un PNJ (banc /home/claude/env-pnjnom, copie d'un autre banc). A lancer sous flock -o /tmp/banc.lock
I=$(cd "$(dirname "$0")" && pwd); B=/home/claude/env-pnjnom; cd $B || exit 1; trap 'pkill -9 -f env-pnjnom/web$; ./fin.sh' EXIT
for f in outils.py swflang.py nom.py nom-page.py; do sed 's#/env-pnj/#/env-pnjnom/#g' $I/$f > tp/$f; done
C=game/game.config.properties; sed -i '/mj\.comptes/d; /module\.pnj/d' $C; echo "system.server.game.mj.comptes test,zun" >>$C
./reset.sh; ./sql.sh starloco_game -e "drop table if exists module_pnj"
rm -f web/lang/vu_fr.txt web/lang/swf/*_fr_1[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9].swf; cp /home/claude/env-menu/web/lang/versions_fr.txt web/lang/
./srv.sh start | grep -c LISTEN; ./web.sh; sleep 1; mkdir -p res; : >res/jeu.out
for t in nom nom-page; do ./shell.sh timeout 300 python3 -u tp/$t.py; echo "== $t rc=$?"; done
cat game.out >>res/jeu.out; echo "exceptions : $(grep -aciE 'exception|	at org| ERROR' res/jeu.out)"; grep -aE -A4 "xception| ERROR" res/jeu.out | cut -c1-200 | head -30
