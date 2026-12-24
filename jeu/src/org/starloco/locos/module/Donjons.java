package org.starloco.locos.module;

import org.starloco.locos.client.Player;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Donjons courts : la premiere salle, quelques salles du milieu dont la plus forte, puis le boss. Les suites de salles
 * sont dans module/donjons.txt. Rien n'est copie : quand un script de donjon teleporte vers une salle en trop, le
 * personnage arrive dans la prochaine salle gardee. Un donjon absent du fichier, ou deja assez court, ne change pas.
 */
public final class Donjons {
    /** Reglage par defaut : combats, boss compris. */
    public static final int DEFAUT = 4, MIN = 2, MAX = 10;

    /** Une etape : une carte, ou plusieurs au choix du joueur. Force 0 : pas de combat obligatoire. */
    record Salle(int[] cartes, int[] cases, long force, boolean obligatoire, boolean libre) {
    }

    record Donjon(String nom, List<Salle> salles) {
        long combats() {
            return salles.stream().filter(salle -> salle.force > 0).count();
        }
    }

    /** Un donjon raccourci : les etapes gardees, et le rang de chaque carte. */
    record Plan(Donjon donjon, boolean[] gardees, Map<Integer, Integer> rangs) {
        int combats() {
            int total = 0;
            for (int i = 0; i < gardees.length; i++) if (gardees[i] && donjon.salles.get(i).force > 0) total++;
            return total;
        }

        /** Case et carte ou arriver, ou null : destination du script inchangee. */
        int[] suite(int origine, int carte) {
            Integer de = rangs.get(origine), vers = rangs.get(carte);
            if (de == null || vers == null || vers <= de || gardees[vers] || donjon.salles.get(de).libre) return null;
            for (int i = de + 1; i < gardees.length; i++)
                if (gardees[i]) return new int[]{donjon.salles.get(i).cartes[0], donjon.salles.get(i).cases[0]};
            return null;
        }
    }

    private static final class Fichier {
        static final List<Donjon> DONJONS = lire();
    }

    private static volatile Map<Integer, Plan> plans = Map.of(); // par carte ; vide : donjons d'origine
    private static volatile int salles = DEFAUT;

    private Donjons() {
    }

    /** Pris en compte tout de suite, meme pour un groupe deja dans un donjon. */
    public static void regler(boolean actif, int nombre) {
        salles = Math.max(MIN, Math.min(MAX, nombre));
        Modules.DONJONS = actif;
        plans = actif ? plans(salles) : Map.of();
    }

    public static int salles() {
        return salles;
    }

    /** Teleportation demandee par un script (victoire, porte, case, PNJ) : carte et case d'arrivee. */
    public static int[] arrivee(Player player, int carte, int cellule) {
        int[] demande = {carte, cellule};
        Plan plan = plans.get(carte);
        if (plan == null || player.getFight() != null || player.getCurMap() == null) return demande;
        int origine = player.getCurMap().getId();
        if (plan.rangs.get(carte) == 0 && !plan.rangs.containsKey(origine))
            player.sendMessage("Donjon court : " + plan.combats() + " salles sur " + plan.donjon.combats() + ".");
        int[] suite = plan.suite(origine, carte);
        return suite == null ? demande : suite;
    }

    static Map<Integer, Plan> plans(int nombre) {
        Map<Integer, Plan> index = new HashMap<>();
        for (Donjon donjon : Fichier.DONJONS) {
            Plan plan = plan(donjon, nombre);
            if (plan != null) for (int carte : plan.rangs.keySet()) index.put(carte, plan);
        }
        return Map.copyOf(index);
    }

    /** Null : rien a raccourcir. */
    static Plan plan(Donjon donjon, int nombre) {
        List<Salle> salles = donjon.salles;
        List<Integer> combats = new ArrayList<>(), milieu = new ArrayList<>();
        for (int i = 0; i < salles.size(); i++) if (salles.get(i).force > 0) combats.add(i);
        if (combats.size() <= nombre) return null;
        int premiere = combats.get(0), boss = combats.get(combats.size() - 1), imposees = 0;
        for (int i : combats) {
            if (i == premiere || i == boss || salles.get(i).libre) continue;
            if (salles.get(i).obligatoire) imposees |= 1 << milieu.size();
            milieu.add(i);
        }
        int voulues = Math.min(milieu.size(), Math.max(nombre - 2, Integer.bitCount(imposees)));

        int choix = 0;
        double[] meilleur = null;
        for (int essai = 0; essai < 1 << milieu.size(); essai++) {
            if (Integer.bitCount(essai) != voulues || (essai & imposees) != imposees) continue;
            double[] note = note(salles, milieu, essai, voulues, salles.get(premiere).force);
            if (meilleur == null || java.util.Arrays.compare(note, meilleur) < 0) {
                meilleur = note;
                choix = essai;
            }
        }

        boolean[] gardees = new boolean[salles.size()];
        for (int i = 0; i < gardees.length; i++)
            gardees[i] = i == premiere || i == boss || salles.get(i).force == 0 && salles.get(i).obligatoire;
        for (int k = 0; k < milieu.size(); k++) if ((choix >> k & 1) == 1) gardees[milieu.get(k)] = true;
        Map<Integer, Integer> rangs = new HashMap<>();
        for (int i = 0; i < salles.size(); i++) for (int carte : salles.get(i).cartes) rangs.put(carte, i);
        return new Plan(donjon, gardees, rangs);
    }

    /** Le plus petit gagne : derniere salle avant le boss la plus forte, difficulte croissante, salles bien reparties. */
    private static double[] note(List<Salle> salles, List<Integer> milieu, int essai, int voulues, long avant) {
        int derniere = 31 - Integer.numberOfLeadingZeros(Math.max(1, essai)), rang = 0;
        double baisses = 0, ecart = 0;
        long force = avant;
        for (int k = 0; k < milieu.size(); k++) {
            if ((essai >> k & 1) == 0) continue;
            long suivante = salles.get(milieu.get(k)).force;
            if (suivante < force) baisses++;
            force = suivante;
            ecart += Math.abs(k + 1 - ++rang * (derniere + 1.0) / voulues);
        }
        return new double[]{essai == 0 ? 0 : -force, baisses, ecart, -derniere};
    }

    private static List<Donjon> lire() {
        List<Donjon> donjons = new ArrayList<>();
        try (InputStream in = Donjons.class.getResourceAsStream("/module/donjons.txt")) {
            for (String ligne : new String(Objects.requireNonNull(in, "module/donjons.txt").readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (ligne.isBlank() || ligne.startsWith("#")) continue;
                String[] parties = ligne.split(" \\| ");
                List<Salle> salles = new ArrayList<>();
                for (String mot : parties[1].trim().split(" +")) {
                    String[] corps = mot.replaceAll("^[!~]", "").split("=");
                    String[] lieux = corps[0].split("/");
                    int[] cartes = new int[lieux.length], cases = new int[lieux.length];
                    for (int i = 0; i < lieux.length; i++) {
                        cartes[i] = Integer.parseInt(lieux[i].split(":")[0]);
                        cases[i] = Integer.parseInt(lieux[i].split(":")[1]);
                    }
                    salles.add(new Salle(cartes, cases, Long.parseLong(corps[1]), mot.startsWith("!"), mot.startsWith("~")));
                }
                donjons.add(new Donjon(parties[0].trim(), List.copyOf(salles)));
            }
        } catch (IOException e) {
            throw new IllegalStateException("module/donjons.txt", e);
        }
        return List.copyOf(donjons);
    }
}
