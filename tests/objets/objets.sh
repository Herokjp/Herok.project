#!/bin/bash
# objets.sh <essai.py>... : banc neuf (copie de env-mj sous env-objets), chaque essai a la suite. NEUF=0 : garde la base
cd /home/claude/env-objets; C=game/game.config.properties; D=game/game.config.depart; [ -f $D ] || cp $C $D; cp $D $C; trap 'cp game/game.config.depart game/game.config.properties; ./fin.sh' EXIT
sed -i '/mj\.comptes/d; /module\.objets/d; /tiers\.chance/d' $C; echo "system.server.game.mj.comptes test,zun" >>$C; echo "system.server.game.module.tiers.chance 100" >>$C
mkdir -p res; ./reset.sh; for t in module_pnj module_objets; do ./sql.sh starloco_game -e "drop table if exists $t"; done
./srv.sh start | grep -c LISTEN
for t in "$@"; do ./shell.sh timeout ${T:-500} python3 -u /home/claude/dev/objets/tests/objets/$t; echo "== $t rc=$?"; done
cp game.out res/game.out; echo "exceptions : $(grep -aciE 'exception|	at org' game.out)"; grep -aE -A6 "xception| ERROR|Module objets" game.out | cut -c1-220 | head -60
