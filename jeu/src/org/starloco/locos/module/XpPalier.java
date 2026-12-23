package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.database.data.game.ExperienceTables;
import org.starloco.locos.game.world.World;

/** XP de combat : x4 (niveaux 1-59), x3 (60-119), x2 (120-189), x1 (190-200), en plus du taux rateXp. */
public final class XpPalier {
    private XpPalier() {
    }

    public static long gain(Player player, long xp) {
        // Sous incarnation l'XP va a l'arme, pas au personnage : pas de palier.
        if (!Modules.XPPALIER || xp <= 0 || player.getMorphMode()) return xp;
        ExperienceTables.ExperienceTable table = World.world.getExperiences().players;
        return appliquer(player.getExp(), xp,
                new long[]{table.minXpAt(60), table.minXpAt(120), table.minXpAt(190)});
    }

    /**
     * Applique les paliers tranche par tranche : un gain qui fait franchir le niveau 60 n'est multiplie
     * par 4 que jusqu'au niveau 60, puis par 3, etc. seuils = XP minimale des niveaux 60, 120 et 190.
     */
    static long appliquer(long exp, long gain, long[] seuils) {
        long total = 0, position = exp;
        double reste = gain;
        for (int i = 0; i < seuils.length; i++) {
            if (position >= seuils[i]) continue;
            int facteur = 4 - i;
            long place = seuils[i] - position;
            if (reste * facteur <= place) return total + Math.round(reste * facteur);
            total += place;
            position = seuils[i];
            reste -= place / (double) facteur;
        }
        return total + Math.round(reste);
    }
}
