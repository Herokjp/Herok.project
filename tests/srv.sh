#!/bin/bash
# srv.sh start|stop : login + jeu de cet environnement seulement
cd /home/claude/env-menus
stop(){ for n in game login; do p=$(cat $n.pid 2>/dev/null); if [ -n "$p" ] && grep -qE "$n.jar" /proc/$p/cmdline 2>/dev/null; then kill $p; while kill -0 $p 2>/dev/null; do sleep .3; done; fi; rm -f $n.pid; done; }
one(){ export LOCALAPPDATA=/home/claude/e4lad; [ $1 = login ] && M=128 || M=700; export _JAVA_OPTIONS="$_JAVA_OPTIONS -Xmx${M}m -XX:+UseSerialGC"; setsid ./shell.sh bash -c "cd /home/claude/env-menus/$1; echo \$\$ > ../$1.pid; if [ "$SIMU" = 1 ] && [ $1 = game ]; then exec java -cp game.jar:../simu/cls org.starloco.locos.fight.Simu; else exec java -jar $1.jar; fi" <>/tmp/entree.fifo >/home/claude/env-menus/$1.out 2>&1 & }
case $1 in stop) stop;; start) stop; 
 for i in $(seq 150); do ./shell.sh ss -tan | grep -qE '127.0.0.1:(450|666|5555) ' || break; sleep 1; done
 one login; sleep 7; one game
 for i in $(seq 200); do ./shell.sh ss -ltn | grep -q '127.0.0.1:5555 ' && break; sleep 1; done; sleep 4; ./shell.sh ss -ltn;; esac
