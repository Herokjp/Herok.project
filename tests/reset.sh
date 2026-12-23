#!/bin/bash
# base neuve : depart + table du coffre, sans les anciens personnages de test
cd /home/claude/env-menus; ./base.sh >/dev/null
./sql.sh starloco_login -e "drop table if exists module_coffre"
./sql.sh starloco_login < login-depart.sql
./sql.sh starloco_login -e "delete from world_players where id in (2,6)"
./sql.sh starloco_login < /home/claude/dev/livrable-final/paquet/Dofus-1.41-local/sql/modules/02_module_coffre.sql
for t in module_raccourcis module_cartes; do ./sql.sh starloco_game -e "drop table if exists $t"; done
rm -f game/animations.properties
