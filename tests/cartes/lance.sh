#!/bin/bash
# lance.sh 1|2 : essai.py dans un banc propre. Sous flock -o /tmp/banc.lock.
B=/home/claude/env-carte; cd $B; trap "pkill -f '8098 $B/web'; ./fin.sh; cp game/config.banc game/game.config.properties" EXIT
cp game/config.banc game/game.config.properties; sed -i 's/^system.server.game.allZaap.*/system.server.game.allZaap false/' game/game.config.properties
[ $1 = 1 ] && echo 'system.server.game.module.cartes false' >> game/game.config.properties
./reset.sh; ./web.sh >/dev/null; ./srv.sh start | grep -c LISTEN
./shell.sh timeout 540 python3 -u $(dirname $(realpath ${BASH_SOURCE[0]:-$0}))/essai.py $1; echo rc=$?
find game/Logs/Error game.out -newer game/config.banc -mmin -12 -type f -size +0 -exec grep -haE "Cartes :|xception| ERROR" {} + | sort | uniq -c | cut -c1-220 | head
