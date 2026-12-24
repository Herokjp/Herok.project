#!/bin/bash
# essais existants, avec (MJ=1) ou sans mode MJ
cd /home/claude/env-pnj; sleep 6; trap ./fin.sh EXIT; ./reset.sh; ./srv.sh start | grep -c LISTEN; export MJ=$1
for t in $2; do n=$(basename $t); ./shell.sh timeout 200 python3 -u $t.py > res/mj$1-$n.out 2>&1; echo "MJ=$1 $n rc=$? ok=$(grep -c '^ok ' res/mj$1-$n.out) echecs=$(grep -c ^ECHEC res/mj$1-$n.out)"; grep -E "^ECHEC|Error" res/mj$1-$n.out | cut -c1-260 | head -6; done
echo "exceptions : $(grep -aciE 'exception|	at org' game.out)"; grep -aE -A3 "xception" game.out | head -12 | cut -c1-160
