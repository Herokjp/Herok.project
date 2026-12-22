package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.client.other.Party;
import org.starloco.locos.fight.Fighter;

import java.util.Collection;

/** Butin et kamas des suiveurs (.maitre) envoyes au maitre du groupe. */
public final class Maitre {
    private Maitre() {
    }

    /**
     * Personnage qui recoit les gains de « player » : le maitre de son groupe s'il a gagne le meme combat et s'il
     * est connecte depuis le meme PC, sinon lui-meme.
     */
    public static Player receiver(Player player, Collection<Fighter> winners) {
        if (!Modules.MAITRE || player == null) return player;
        Party party = player.getParty();
        Player master = party == null ? null : party.getMaster();
        if (master == null || master == player || !master.isOnline() || master.getParty() != party) return player;
        if (master.getAccount() == null || player.getAccount() == null || master.getAccount().getCurrentIp() == null
                || !master.getAccount().getCurrentIp().equals(player.getAccount().getCurrentIp()))
            return player;
        for (Fighter winner : winners)
            if (winner != null && winner.getPlayer() == master) return master;
        return player;
    }
}
