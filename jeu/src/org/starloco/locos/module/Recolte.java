package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.common.Formulas;
import org.starloco.locos.entity.monster.MonsterGroup;
import org.starloco.locos.job.JobConstant;
import org.starloco.locos.job.JobStat;

/** A partir du niveau 20 du metier : 10 % de chances d'etre attaque par le protecteur de la ressource. */
public final class Recolte {
    private Recolte() {
    }

    /** Protecteur de la ressource, ou -1. */
    static int protecteur(int itemID) {
        for (int[] couple : JobConstant.JOB_PROTECTORS)
            if (couple[1] == itemID) return couple[0];
        return -1;
    }

    public static void agression(Player player, int jobID, int itemID) {
        if (!Modules.RECOLTE) return;
        JobStat job = player.getMetierByID(jobID);
        int monstre = protecteur(itemID);
        if (job == null || job.get_lvl() < 20 || monstre == -1 || Formulas.getRandomValue(1, 100) > 10) return;
        // Deconnecte, en combat, en echange ou dans une fenetre : pas d'agression.
        if (!player.isOnline() || player.getFight() != null || player.getExchangeAction() != null) return;
        int niveau = JobConstant.getProtectorLvl(job.get_lvl());
        MonsterGroup groupe = new MonsterGroup(player.getCurMap().nextObjectId, player.getCurMap(),
                player.getCurCell().getId(), monstre + "," + niveau + "," + niveau + ";");
        player.getCurMap().startFightVersusProtectors(player, groupe);
    }
}
