package org.starloco.locos.module;

import org.starloco.locos.entity.monster.MonsterGroup;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

/** Verifications hors jeu des regles des modules (sans base ni serveur). */
public final class ModuleChecks {
    private static int failures = 0;

    private static void check(String name, boolean ok, Object detail) {
        if (!ok) failures++;
        System.out.println((ok ? "ok    " : "ECHEC ") + name + " | " + detail);
    }

    private static double unit(int effect) {
        switch (effect) {
            case 111: return 100;
            case 128: return 90;
            case 117: return 51;
            case 124: case 176: return 3;
            case 125: return 0.25;
            case 121: return 20;
            default: return 1;
        }
    }

    public static void main(String[] args) throws Exception {
        // Cles de configuration
        Properties properties = new Properties();
        check("cle absente = actif", Modules.active(properties, "drops"), "");
        for (String off : new String[]{"false", "FALSE ", "0", "non", "off"}) {
            properties.setProperty("system.server.game.module.drops", off);
            check("« " + off + " » = coupe", !Modules.active(properties, "drops"), "");
        }
        for (String on : new String[]{"true", "", "oui", "??"}) {
            properties.setProperty("system.server.game.module.drops", on);
            check("« " + on + " » = actif", Modules.active(properties, "drops"), "");
        }

        // Archimonstres
        check("delai niveau 1", Archimonstres.delay(1) == 90 * 60_000L, Archimonstres.delay(1) / 60_000 + " min");
        check("delai niveau 200", Archimonstres.delay(200) == 540 * 60_000L, Archimonstres.delay(200) / 60_000 + " min");
        check("delai niveau 100", Archimonstres.delay(100) > Archimonstres.delay(50), Archimonstres.delay(100) / 60_000 + " min");
        long now = 1_766_000_000_000L;
        Map<Integer, Long> dead = Archimonstres.parse("# titre\n2436 " + (now + 1000) + "\r\nabc def\n2436\n999999 " + (now + 5) + "\n2574 "
                + (now - 5) + "\n2332 " + (now + 90_000_000_000L) + "\n2331 " + (now + 60_000) + "\n\0\0", now);
        check("fichier abime", dead.keySet().equals(Set.of(2436, 2331)), dead);

        // Objets mal decrits en base
        for (String text : new String[]{"3d7#-1", "62#10#19#0#1d10+15,3d7#-1", "64#12#1b#0#1d10+17,,3d7#258#1#ca"})
            check("mal decrit : " + text, Butin.malformed(text), "");
        for (String text : new String[]{"", "76#1#a#0#1d10+0", "65#1#0#0#0d0+1,3d7#258#1#64,", "d5#1#0#0#0d0+1"})
            check("bien decrit : « " + text + " »", !Butin.malformed(text), "");

        // Etoiles : groupe vide dont on recule l'heure d'apparition
        java.lang.reflect.Field birth = MonsterGroup.class.getDeclaredField("birth");
        birth.setAccessible(true);
        for (int[] hours : new int[][]{{0, 0}, {59, 0}, {61, 10}, {125, 20}, {15 * 60 + 1, 150}, {40 * 60, 150}}) {
            MonsterGroup group = new MonsterGroup(1, 1, "", "", (short) 0);
            birth.setLong(group, System.currentTimeMillis() - hours[0] * 60_000L);
            group.addStarBonus();
            check("etoiles apres " + hours[0] + " min", group.getStarBonus() == hours[1], group.getStarBonus() + " %");
        }
        Modules.ETOILES = false;
        MonsterGroup old = new MonsterGroup(1, 1, "", "", (short) 0);
        old.addStarBonus();
        check("module etoiles coupe : ancien calcul", old.getStarBonus() == 5, old.getStarBonus() + " %");
        Modules.ETOILES = true;

        // Trousseau
        ZoneId zone = ZoneId.of("Asia/Tokyo");
        for (String[] day : new String[][]{{"2026-12-20T00:00", "2026-12-20"}, {"2026-12-22T23:59", "2026-12-20"}, {"2026-12-23T00:00", "2026-12-23"},
                {"2026-12-26T23:59", "2026-12-23"}, {"2026-12-27T00:01", "2026-12-27"}}) {
            long start = Trousseau.periodStart(LocalDateTime.parse(day[0]).atZone(zone).toInstant().toEpochMilli(), zone);
            String got = java.time.Instant.ofEpochMilli(start).atZone(zone).toLocalDateTime().toString();
            check("periode du " + day[0], got.equals(day[1] + "T00:00"), got);
        }
        check("date en memoire et relue", Trousseau.parseDate("123456") == 123456 && Trousseau.parseDate("#0#0#123456") == 123456
                && Trousseau.parseDate(null) == 0 && Trousseau.parseDate("#0#0#x") == 0, "");

        // Limites de forgemagie : maximum d'origine, valeur actuelle, effet, bonus, poids d'un point
        check("exo PA permis", Forgemagie.refusal(0, 0, 111, 1, 100) == null, "");
        check("2e PA refuse", Forgemagie.refusal(0, 1, 111, 1, 100) != null, "");
        check("PA rendu a un objet qui en a", Forgemagie.refusal(1, 0, 111, 1, 100) == null, "");
        check("2e PA sur objet a 1 PA refuse", Forgemagie.refusal(1, 1, 111, 1, 100) != null, "");
        check("exo PO permis, 2e refuse", Forgemagie.refusal(0, 0, 117, 1, 51) == null && Forgemagie.refusal(0, 1, 117, 1, 51) != null, "");
        check("101 en force permis, 102 refuse", Forgemagie.refusal(50, 100, 118, 1, 1) == null && Forgemagie.refusal(50, 101, 118, 1, 1) != null, "");
        check("sous le maximum d'origine toujours permis", Forgemagie.refusal(300, 290, 118, 10, 1) == null, "");
        check("prospection 33 permise, 34 refusee", Forgemagie.refusal(10, 32, 176, 1, 3) == null && Forgemagie.refusal(10, 33, 176, 1, 3) != null, "");
        check("prospection d'origine 40 gardee", Forgemagie.refusal(40, 39, 176, 1, 3) == null && Forgemagie.refusal(40, 40, 176, 1, 3) != null, "");
        check("une seule rune de chasse", Forgemagie.refusal(0, 0, 795, 1, 5) == null && Forgemagie.refusal(0, 1, 795, 1, 5) != null, "");

        // Table des chances : bornes
        for (float state = 0; state < 1.6f; state += .01f) for (float position = .01f; position < 1.6f; position += .05f)
            for (float ratio : new float[]{0, 1, 3, 5, 8, 14, 19, 25, 60}) for (float[] rune : new float[][]{{1, 1}, {3, 1}, {10, 1}, {3, 3}, {9, 3}, {30, 3}, {20, 20}, {100, 100}, {.75f, .25f}}) {
                byte[] r = Forgemagie.rates(state, position, ratio, rune[0], rune[1]);
                if (r[0] < 1 || r[1] < 0 || r[0] + r[1] > 100) check("chances hors bornes", false, state + " " + position + " " + Arrays.toString(r));
            }

        // Pertes : 200 000 tirages par cas
        int draws = 200_000;
        Map<Integer, Integer> item = new HashMap<>(Map.of(118, 40, 125, 100, 124, 20, 111, 1)), natives = new HashMap<>(Map.of(118, 50, 125, 120, 124, 25, 111, 1));
        loss("rune Fo ratee, objet normal", item, natives, 118, 1, false, 17, draws);
        loss("rune Fo neutre, objet normal", item, natives, 118, 1, true, 7, draws);
        loss("Ra Fo (10) ratee", item, natives, 118, 10, false, 60, draws);
        loss("Ga Pa ratee", item, natives, 111, 100, false, 100, draws);
        Map<Integer, Integer> exo = new HashMap<>(item);
        exo.put(128, 1);
        int gone = 0;
        for (int i = 0; i < draws; i++) if (Forgemagie.losses(exo, natives, 118, 1, false, ModuleChecks::unit).containsKey(128)) gone++;
        check("l'exo PM saute sur 91 % des rates", Math.abs(gone * 100.0 / draws - 91) < .5, gone * 100.0 / draws + " %");

        System.out.println(failures == 0 ? "TOUT EST BON" : failures + " ECHECS");
        if (failures > 0) System.exit(1);
    }

    private static void loss(String name, Map<Integer, Integer> item, Map<Integer, Integer> natives, int target, double weight,
                             boolean neutral, double expected, int draws) {
        int hit = 0, wrong = 0;
        double total = 0;
        for (int i = 0; i < draws; i++) {
            Map<Integer, Integer> losses = Forgemagie.losses(item, natives, target, weight, neutral, ModuleChecks::unit);
            if (!losses.isEmpty()) hit++;
            for (Map.Entry<Integer, Integer> loss : losses.entrySet()) {
                total += loss.getValue() * unit(loss.getKey());
                if (loss.getValue() < 1 || loss.getValue() > item.get(loss.getKey())) wrong++;
            }
        }
        double percent = hit * 100.0 / draws;
        check(name, Math.abs(percent - expected) < .6 && wrong == 0, String.format("perte %.2f %% (attendu %.0f), poids moyen perdu %.2f", percent, expected, total / draws));
    }
}
