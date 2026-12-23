package org.starloco.locos.module;

/** Verification hors serveur des modules xppalier, xpmetiers, recolte et parchemins. */
public final class ModulesXpVerif {
    private static int erreurs;

    private static void egal(String quoi, long attendu, long obtenu) {
        if (attendu != obtenu) {
            erreurs++;
            System.out.println("ECHEC " + quoi + " : attendu " + attendu + ", obtenu " + obtenu);
        }
    }

    public static void main(String[] args) {
        long[] s = {1000, 5000, 20000};
        egal("x4", 400, XpPalier.appliquer(0, 100, s));
        egal("juste au palier 60", 1000, XpPalier.appliquer(0, 250, s));
        egal("franchit 60", 1000 + 150, XpPalier.appliquer(0, 300, s));
        egal("x3", 300, XpPalier.appliquer(1000, 100, s));
        egal("x2", 200, XpPalier.appliquer(5000, 100, s));
        egal("x1", 100, XpPalier.appliquer(20000, 100, s));
        egal("franchit les trois paliers", 20008, XpPalier.appliquer(0, 9091, s));
        long precedent = 0;
        for (long g = 0; g < 20000; g++) {
            long v = XpPalier.appliquer(0, g, s);
            if (v < precedent || v < g) egal("croissant, jamais moins que sans palier " + g, precedent, v);
            precedent = v;
        }
        egal("protecteur du ble", 684, Recolte.protecteur(289));
        egal("pas de protecteur", -1, Recolte.protecteur(1));
        egal("metiers x3", 30, XpMetiers.gain(10));
        egal("metiers sans debordement", Integer.MAX_VALUE, XpMetiers.gain(Integer.MAX_VALUE));
        egal("parchemins 4 -> 2", 2, Parchemins.echange(Parchemins.PNJ, 683, 4)[1]);
        egal("force -> puissant force", 797, Parchemins.resultat(796));
        egal("intelligence", 817, Parchemins.resultat(686));
        egal("impair refuse", 1, Parchemins.echange(Parchemins.PNJ, 683, 3) == null ? 1 : 0);
        egal("autre PNJ", 1, Parchemins.echange(1, 683, 2) == null ? 1 : 0);
        egal("un +2 ne s'echange pas", 1, Parchemins.echange(Parchemins.PNJ, 797, 2) == null ? 1 : 0);
        System.out.println(erreurs == 0 ? "OK" : erreurs + " echec(s)");
        if (erreurs != 0) System.exit(1);
    }
}
