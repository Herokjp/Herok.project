#!/bin/bash
# mj.sh <cle|absente|vide|page|regression> : banc neuf, configuration remise dans tous les cas
cd /home/claude/env-mj; [ -n "$JAR" ] && cp $JAR game/game.jar; C=game/game.config.properties; D=game/game.config.depart; [ -f $D ] || cp $C $D; cp $D $C; trap 'cp game/game.config.depart game/game.config.properties; ./fin.sh; pkill -f "8098 /home/claude/env-mj/web"' EXIT
./reset.sh; ./sql.sh starloco_game -e "drop table if exists module_pnj"; sed -i '/mj\.comptes/d' $C
case $1 in absente) ;; vide) echo "system.server.game.mj.comptes" >>$C;; regression) echo "system.server.game.mj.comptes test,zun,zdeux" >>$C;; *) echo "system.server.game.mj.comptes  autre , TEST" >>$C;; esac
rm -f web/lang/vu_fr.txt web/lang/swf/*_fr_1[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9].swf; cp /home/claude/env-menu/web/lang/versions_fr.txt web/lang/;
./srv.sh start | grep -c LISTEN
M=$1; shift; if [ $M = regression ]; then ./web.sh >/dev/null; sleep 1; for t in "$@"; do (cd $(dirname $t); /home/claude/env-mj/shell.sh timeout 420 python3 -u $(basename $t)) >res/r-$(basename $t).out 2>&1; echo "$t rc=$? ok=$(grep -c '^ok ' res/r-$(basename $t).out) echecs=$(grep -c ^ECHEC res/r-$(basename $t).out)"; grep -E '^ECHEC|Error' res/r-$(basename $t).out | cut -c1-250 | head -6; done
else P=routes; [ $M = page ] && P=page; [ $M = electron ] && P="electron" M=/home/claude/dev/livrable-mj/preloader.js; ./shell.sh timeout 560 python3 -u /home/claude/dev/mj/tests/mj/$P.py $M; echo "rc=$?"; fi
cp game.out res/game.out; echo "exceptions : $(grep -aciE 'exception|	at org' game.out)"; grep -aE -A3 "xception| ERROR" game.out | cut -c1-200 | head -20
