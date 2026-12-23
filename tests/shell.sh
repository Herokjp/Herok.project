#!/bin/bash
# Ouvre une commande dans un reseau isole (loopback seul) : ports 3311/450/666/5555/8097 prives a cet environnement.
# 1er appel : cree l'espace. Appels suivants : le rejoignent.
P=/home/claude/env-menus/netns.pid
if ! [ -f $P ] || ! kill -0 $(cat $P) 2>/dev/null; then
  setsid unshare -n sh -c 'ip link set lo up 2>/dev/null || ifconfig lo up; echo $$ > /home/claude/env-menus/netns.pid; exec sleep infinity' </dev/null >/dev/null 2>&1 &
  sleep 1
fi
exec nsenter -t $(cat $P) -n "$@"
