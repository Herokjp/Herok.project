#!/bin/bash
# lance.sh <scripts...> : base neuve, serveurs, web, essais
cd /home/claude/env-pnj; sleep 6; trap ./fin.sh EXIT; ./reset.sh; ./sql.sh starloco_game -e "drop table if exists module_pnj"
rm -f web/lang/vu_fr.txt web/lang/swf/*_fr_1[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9].swf; cp /home/claude/env-menu/web/lang/versions_fr.txt web/lang/
./srv.sh start | grep -c LISTEN; ./web.sh; sleep 1
for t in "$@"; do ./shell.sh timeout 500 python3 -u tp/$t.py; echo "== $t rc=$?"; done
cp game.out res/game.out; echo "exceptions : $(grep -aciE 'exception|	at org' game.out)"; grep -aE -A4 "xception| ERROR" game.out | cut -c1-200 | head -40; ls -t game/Logs/Error 2>/dev/null | head -1 | xargs -I{} head -c 1500 game/Logs/Error/{}
pkill -f env-pnj/web/web.jar; pkill -f "web/web.jar 8098 /home/claude/env-pnj"
