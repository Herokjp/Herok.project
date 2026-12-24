package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.game.world.World;

/**
 * Duty Free (cartes 10114 a 10122) : vendeurs de tout et un million de kamas par passage. Ferme par defaut.
 * Ferme : aucune teleportation n'y mene (cases d'Amakna et d'Astrub, Pandale Douce, zaap, menu, console), et un
 * personnage qui s'y trouve est ramene a Astrub.
 */
public final class DutyFree {
    public static final int ASTRUB = 7411, CASE_ASTRUB = 311; // comme un personnage dont la carte n'existe plus
    public static final String MESSAGE = "Le Duty Free est fermé.";
    private static volatile boolean ouvert;

    private DutyFree() {
    }

    public static boolean ouvert() {
        return ouvert;
    }

    static boolean dedans(int carte) {
        return carte >= 10114 && carte <= 10122;
    }

    public static boolean interdit(int carte) {
        return !ouvert && dedans(carte);
    }

    /** Vrai si l'acces est refuse ; le joueur est prevenu. */
    public static boolean refuse(Player player, int carte) {
        if (!interdit(carte)) return false;
        if (player.isOnline()) player.sendMessage(MESSAGE);
        return true;
    }

    /** Au demarrage : aucun personnage n'est encore charge. */
    static void charger(boolean ouverture) {
        ouvert = ouverture;
    }

    /** Pendant le jeu : tout de suite. En combat, le personnage est ramene a la fermeture suivante ou au redemarrage. */
    public static void regler(boolean ouverture) {
        ouvert = ouverture;
        if (ouverture) return;
        for (Player player : World.world.getPlayers())
            if (player.getFight() == null && player.getCurMap() != null && dedans(player.getCurMap().getId())) {
                if (player.isOnline()) player.teleport(ASTRUB, CASE_ASTRUB);
                else player.teleportD(ASTRUB, CASE_ASTRUB);
            }
    }
}
