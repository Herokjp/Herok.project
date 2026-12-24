#!/bin/bash
# lance.sh [essais...] : fusion au choix (banc /home/claude/env-fusion, copie d'un autre banc). A lancer sous flock -o /tmp/banc.lock
I=$(cd "$(dirname "$0")" && pwd); B=/home/claude/env-fusion; cd $B || exit 1; trap ./fin.sh EXIT
cp $I/../../jeu/build/libs/game.jar game/game.jar; mkdir -p res; ./reset.sh; ./srv.sh start | grep -c LISTEN
for t in ${@:-regles page}; do ./shell.sh timeout 400 python3 -u $I/$t.py; echo "== $t rc=$?"; done
echo "exceptions : $(grep -aciE 'exception|	at org| ERROR' game.out)"; grep -aE -A6 "xception| ERROR" game.out | cut -c1-200 | head -30
