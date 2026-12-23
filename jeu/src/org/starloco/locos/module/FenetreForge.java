package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.job.JobAction;
import org.starloco.locos.job.maging.Rune;
import org.starloco.locos.object.GameObject;

import java.util.*;

/**
 * Page « Forgemagie » du menu : montre l'objet pose dans l'atelier ouvert en jeu, et fusionne par le meme chemin
 * que la commande .rune. Aucune chance ni perte n'est calculee ici.
 */
public final class FenetreForge {
    private static final int HISTORY = 40;
    /** personnage -> derniers essais, les plus recents d'abord. En memoire seulement. */
    private static final Map<Integer, Deque<Map<String, Object>>> ATTEMPTS = new HashMap<>();

    private FenetreForge() {
    }

    private static String stat(int effect) {
        return CommandesForgemagie.NAMES.getOrDefault(effect, "Effet " + effect);
    }

    /** Appele par JobAction apres chaque fusion d'une rune enregistree (jeu, .rune ou page). */
    public static synchronized void noter(Player player, GameObject before, GameObject after, GameObject rune,
                                          int result, int success, int neutral) {
        if (!Modules.FMFENETRE || player == null) return;
        StringJoiner changes = new StringJoiner(", ");
        Map<Integer, Integer> old = before.getStats().getEffects(), now = after.getStats().getEffects();
        Set<Integer> effects = new TreeSet<>(old.keySet());
        effects.addAll(now.keySet());
        for (int effect : effects) {
            int delta = now.getOrDefault(effect, 0) - old.getOrDefault(effect, 0);
            if (delta != 0) changes.add((delta > 0 ? "+" : "") + delta + " " + stat(effect));
        }
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("quand", System.currentTimeMillis());
        line.put("objet", after.getTemplate().getName());
        line.put("modele", after.getTemplate().getId());
        line.put("type", after.getTemplate().getType());
        line.put("rune", rune.getTemplate().getName());
        line.put("resultat", result == 0 ? "Succès" : result == 1 ? "Succès neutre" : "Échec");
        line.put("effets", changes.toString());
        line.put("reliquat", after.getPuit());
        line.put("chance", List.of(success, neutral));
        Deque<Map<String, Object>> list = ATTEMPTS.computeIfAbsent(player.getId(), id -> new ArrayDeque<>());
        list.addFirst(line);
        while (list.size() > HISTORY) list.removeLast();
    }

    private static synchronized List<Object> history(int player) {
        Deque<Map<String, Object>> list = ATTEMPTS.get(player);
        return list == null ? List.of() : new ArrayList<>(list);
    }

    /** Appele avec le verrou du client. */
    public static Map<String, Object> etat(Player player) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("historique", history(player.getId()));
        JobAction job = Modules.FORGEMAGIE && Modules.FMFENETRE ? CommandesForgemagie.workshop(player) : null;
        state.put("atelier", job != null);
        if (job == null) return state;
        synchronized (job) { // la fusion en cours modifie le sac avec ce verrou
            state.put("enCours", job.getJobCraft() != null);
            GameObject object = CommandesForgemagie.placed(player, job);
            if (object != null) state.put("objet", object(object));
            state.put("runes", runes(player, object));
        }
        return state;
    }

    private static Map<String, Object> object(GameObject object) {
        Map<String, Object> info = new LinkedHashMap<>();
        List<Object> lines = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        double weight = 0, perfect = 0;
        for (int[] line : Forgemagie.templateLines(object)) {
            if (!CommandesForgemagie.NAMES.containsKey(line[0])) continue;
            int effect = line[0] == 112 ? 121 : line[0], actual = object.getStats().get(effect);
            seen.add(effect);
            lines.add(line(effect, line[1], line[2], actual, false));
            weight += Forgemagie.unitWeight(effect) * actual;
            perfect += Forgemagie.unitWeight(effect) * line[2];
        }
        for (Map.Entry<Integer, Integer> extra : object.getStats().getEffects().entrySet())
            if (!seen.contains(extra.getKey()) && extra.getValue() != 0) {
                lines.add(line(extra.getKey(), 0, 0, extra.getValue(), true));
                weight += Forgemagie.unitWeight(extra.getKey()) * extra.getValue();
            }
        info.put("nom", object.getTemplate().getName());
        info.put("modele", object.getTemplate().getId());
        info.put("type", object.getTemplate().getType());
        info.put("niveau", object.getTemplate().getLevel());
        info.put("reliquat", object.getPuit());
        info.put("poids", Math.round(weight * 10) / 10.0);
        info.put("poidsMax", Math.round(perfect * 10) / 10.0);
        info.put("lignes", lines);
        return info;
    }

    private static Map<String, Object> line(int effect, int min, int max, int actual, boolean exo) {
        return Map.of("nom", stat(effect), "min", min, "max", max, "actuel", actual, "exo", exo,
                "poids", Math.round(Forgemagie.unitWeight(effect) * actual * 10) / 10.0);
    }

    /** Runes du sac et de la banque, avec pour l'objet pose le refus ou les chances du module. */
    private static List<Object> runes(Player player, GameObject object) {
        Map<Integer, int[]> owned = new TreeMap<>(); // modele -> {sac, banque}
        Map<Integer, String> names = new HashMap<>();
        for (int place = 0; place < 2; place++)
            for (GameObject item : new ArrayList<>(place == 0 ? player.getItems().values() : player.getAccount().getBank()))
                if (item != null && CommandesForgemagie.isRune(item) && Rune.getRuneById(item.getTemplate().getId()) != null) {
                    owned.computeIfAbsent(item.getTemplate().getId(), id -> new int[2])[place] += item.getQuantity();
                    names.put(item.getTemplate().getId(), item.getTemplate().getName());
                }
        List<Object> list = new ArrayList<>();
        owned.forEach((id, count) -> {
            Rune rune = Rune.getRuneById(id);
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("id", id);
            line.put("nom", names.get(id));
            line.put("effet", "+" + rune.getBonus() + " " + stat(rune.getCharacteristic()));
            line.put("sac", count[0]);
            line.put("banque", count[1]);
            if (object != null) {
                String refusal = Forgemagie.refusal(object, rune);
                byte[] chances = refusal == null ? Forgemagie.chances(object, rune) : null;
                if (refusal != null) line.put("refus", refusal);
                // null : c'est le calcul d'origine du serveur, connu seulement au moment de la fusion
                if (chances != null) line.put("chance", List.of((int) chances[0], (int) chances[1]));
            }
            list.add(line);
        });
        return list;
    }

    /** Bouton « Fusionner » : la rune posee et la fusion passent par la commande .rune. */
    public static String fusionner(Player player, int rune) {
        if (!Modules.FORGEMAGIE || !Modules.FMFENETRE) return "La page forgemagie est coupée.";
        if (player.getFight() != null) return "Impossible pendant un combat.";
        if (Rune.getRuneById(rune) == null) return "Cette rune n'existe pas.";
        String error = CommandesForgemagie.fuse(player, rune);
        return error != null ? error : "Fusion lancée.";
    }
}
