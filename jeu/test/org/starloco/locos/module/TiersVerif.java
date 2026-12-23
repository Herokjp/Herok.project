package org.starloco.locos.module;

import java.util.Map;
import java.util.Random;

/** Verification hors serveur du module Tiers : tirages et calcul des stats. */
public final class TiersVerif {
    private static int erreurs;

    private static void vrai(String quoi, boolean ok) {
        if (ok) return;
        erreurs++;
        System.out.println("ECHEC " + quoi);
    }

    public static void main(String[] args) {
        Random random = new Random(1);
        int[] tiers = new int[4];
        for (int i = 0; i < 1_000_000; i++) tiers[Tiers.roll(random.nextDouble() * 100)]++;
        System.out.printf("tirages : T1 %.2f %%, T2 %.2f %%, T3 %.2f %%%n", tiers[1] / 1e4, tiers[2] / 1e4, tiers[3] / 1e4);
        vrai("part des tiers", Math.abs(tiers[2] - 170_000) < 2_000 && Math.abs(tiers[3] - 30_000) < 1_000);

        for (int effect : new int[]{125, 118, 121, 138, 178, 158})
            for (int tier = 2; tier <= 3; tier++)
                for (int jet = 1; jet <= 1000; jet++) {
                    int value = Tiers.bonus(effect, jet, tier);
                    vrai("croissant " + effect + " " + jet, value > Tiers.bonus(effect, jet - 1, tier));
                    vrai("inverse exact " + effect + " " + jet, Tiers.natural(effect, value, tier) == jet);
                    vrai("jamais moins " + effect + " " + jet, value >= jet && value >= Tiers.bonus(effect, jet, tier - 1));
                    vrai("proche du pourcentage " + jet, Math.abs(value - jet * (tier == 2 ? 1.15 : 1.30)) < 2);
                }
        for (int rare : new int[]{111, 128, 117, 182, 115, 210, 214, 220, 157})
            vrai("stat rare " + rare, Tiers.bonus(rare, 7, 3) == 7);

        Map<Integer, Integer> max = Map.of(125, 300, 118, 40, 121, 10, 111, 1);
        Map<Integer, Integer> jets = Map.of(125, 300, 118, 40, 121, 10, 111, 1);
        Map<Integer, Integer> t2 = Tiers.raise(jets, max, 1, 2), t3 = Tiers.raise(t2, max, 2, 3);
        vrai("tier 2 " + t2, t2.equals(Map.of(125, 345, 118, 46, 121, 12, 111, 1)));
        vrai("tier 3 " + t3, t3.equals(Map.of(125, 390, 118, 52, 121, 13, 111, 1)));
        vrai("tier 3 par le tier 2 = tier 3 direct", t3.equals(Tiers.raise(jets, max, 1, 3)));
        // 20 de force au-dessus du maximum, exo PM et 5 de sagesse en exo : repris tels quels.
        Map<Integer, Integer> runes = Map.of(118, 60, 128, 1, 124, 5);
        vrai("runes gardees", Tiers.raise(Tiers.raise(runes, max, 1, 2), max, 2, 3).equals(Map.of(118, 72, 128, 1, 124, 5)));
        // Au hasard : aucune ligne ne baisse, et le gain ne depasse jamais celui du jet maximum.
        for (int i = 0; i < 200_000; i++) {
            int natural = random.nextInt(400), value = random.nextInt(500), from = 1 + random.nextInt(2);
            int after = Tiers.raise(Map.of(125, value), Map.of(125, natural), from, from + 1).get(125);
            vrai("borne " + value + "/" + natural, after >= value
                    && after - value <= Tiers.bonus(125, natural, from + 1) - Tiers.bonus(125, natural, from) + 1);
        }
        vrai("niveaux 1", Tiers.levels(1)[0] == 1 && Tiers.levels(1)[1] == 3);
        vrai("niveaux 1000", Tiers.levels(1000)[0] == 166 && Tiers.levels(1000)[1] == 202);
        System.out.println(erreurs == 0 ? "OK" : erreurs + " echec(s)");
        if (erreurs != 0) System.exit(1);
    }
}
