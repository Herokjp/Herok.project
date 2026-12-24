#!/bin/bash
cd /home/claude/env-donjons; trap ./fin.sh EXIT; ./reset.sh; ./srv.sh start | grep -c LISTEN
for t in "$@"; do echo "##### $t"; ./shell.sh timeout 1100 python3 -u dj/$t; echo "rc=$?"; done
cp game.out res/game.out; echo "exceptions : $(grep -aciE 'exception|	at org' game.out)"; grep -aE -A3 "xception| ERROR" game.out | cut -c1-200 | head -30
