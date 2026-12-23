package org.starloco.locos.module;

/**
 * Echange chez Salamon Rudy (fenetre « Echanger ») : 2 parchemins +1 d'une caracteristique
 * (petit, normal ou grand, d'une seule sorte par echange) contre 1 puissant parchemin +2.
 */
public final class Parchemins {
    public static final int PNJ = 102;
    public static final int TAUX = 2;
    /** {puissant (+2), petit, normal, grand} */
    private static final int[][] TABLE = {
            {797, 683, 795, 796},    // force
            {801, 798, 799, 800},    // agilite
            {805, 802, 803, 804},    // sagesse
            {810, 806, 807, 808},    // vitalite
            {814, 809, 811, 812},    // chance
            {817, 686, 815, 816}     // intelligence
    };

    private Parchemins() {
    }

    /** Parchemin +2 obtenu pour ce modele, ou -1. */
    public static int resultat(int modele) {
        for (int[] ligne : TABLE)
            for (int i = 1; i < ligne.length; i++)
                if (ligne[i] == modele) return ligne[0];
        return -1;
    }

    /** {modele, quantite} recu pour l'offre {modele, quantite}, ou null si ce n'est pas un echange de ce module. */
    public static int[] echange(int pnj, int modele, int quantite) {
        if (!Modules.PARCHEMINS || pnj != PNJ || quantite < TAUX || quantite % TAUX != 0) return null;
        int puissant = resultat(modele);
        return puissant == -1 ? null : new int[]{puissant, quantite / TAUX};
    }
}
