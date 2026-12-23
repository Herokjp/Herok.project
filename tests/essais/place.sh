#!/bin/bash
# place.sh <nb> : cree les personnages, leur donne beaucoup de force, puis joue le placement
cd /home/claude/env-placement; trap ./fin.sh EXIT; while pgrep -f env-placement/data >/dev/null; do sleep 1; done; ./reset.sh; ./srv.sh start | grep -c LISTEN
./shell.sh timeout 200 python3 -u tests/place.py $1 prep; ./srv.sh stop
./sql.sh starloco_login -e "update world_players set \`force\`=8000,intelligence=8000,agilite=8000,chance=8000,vitalite=8000 where name like 'Zp%'"
./srv.sh start | grep -c LISTEN; ./shell.sh timeout 900 python3 -u tests/place.py $1; echo "rc=$?"; cp game.out res/place$1-game.out
echo "exceptions : $(grep -aciE 'exception|	at org' game.out)"; grep -aE -A3 "xception| ERROR" game.out | cut -c1-200 | head -30
