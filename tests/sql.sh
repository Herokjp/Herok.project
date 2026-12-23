#!/bin/bash
# sql.sh <base> <args mariadb...>
C=/home/claude/env-menus/game/game.config.properties; export MYSQL_PWD=$(awk '/database.game.pass/{print $2}' $C)
B=${OUTIL:-mariadb}; exec /home/claude/env-menus/shell.sh /home/claude/mdb/srv/bin/$B --no-defaults --skip-ssl -h127.0.0.1 -P3311 -u$(awk '/database.game.user/{print $2}' $C) --default-character-set=utf8mb4 "$@"
