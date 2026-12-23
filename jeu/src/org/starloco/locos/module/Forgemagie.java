package org.starloco.locos.module;

import org.starloco.locos.job.maging.Rune;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.GameObject;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntToDoubleFunction;

/**
 * Regles de forgemagie du module : exo PA/PM 2 %, PO 1 %, 101 de poids au plus par ligne, 33 de prospection au plus
 * par objet, chances et pertes relevees en jeu (13 400 et 15 700 fusions). Les tables viennent du projet communautaire
 * rozyzzbra/dofus-retro-projet ; ici elles ne font que decider, JobAction garde l'enregistrement et les paquets.
 */
public final class Forgemagie {
    /** Un PA pese 100 et un Ra Pod ou une ligne de vitalite peuvent tomber juste au-dessus de 101. */
    private static final double MAX_WEIGHT = 101.4001;
    static final int MAX_PROSPECTING = 33;
    /** Effet « arme de chasse » : l'arme l'a ou ne l'a pas. */
    private static final int HUNTING = 795;

    private Forgemagie() {
    }

    /** Les dommages existent sous deux numeros (112 dans quelques modeles, 121 partout ailleurs). */
    private static int norm(int effect) {
        return effect == 112 ? Constant.STATS_ADD_DOMA : effect;
    }

    /** Poids d'un seul point de cet effet, 0 s'il n'a pas de rune. Resistances : 4 en %, 5 en fixe. */
    static double unitWeight(int effect) {
        if (effect >= 210 && effect <= 214) return 4;
        if (effect >= 240 && effect <= 244) return 5;
        double min = 0;
        for (Rune rune : Rune.runes)
            if (rune.getCharacteristic() == effect && (min == 0 || rune.getWeight() / rune.getBonus() < min))
                min = rune.getWeight() / rune.getBonus();
        return min;
    }

    private static boolean hasRune(int effect) {
        return Rune.getRuneByCharacteristic((short) effect) != null;
    }

    /** Effets du modele : {effet, minimum, maximum}, sans les lignes illisibles. */
    static List<int[]> templateLines(GameObject object) {
        List<int[]> result = new ArrayList<>();
        for (String line : object.getTemplate().getStrTemplate().split(",")) {
            String[] parts = line.split("#");
            if (parts.length < 3) continue;
            try {
                int effect = Integer.parseInt(parts[0], 16);
                int min = parts[1].isEmpty() ? 0 : Integer.parseInt(parts[1], 16);
                int max = parts[2].isEmpty() ? 0 : Integer.parseInt(parts[2], 16);
                result.add(new int[]{effect, min, Math.max(min, max)});
            } catch (NumberFormatException ignored) {
                // ligne sans nombre : rien a forgemager
            }
        }
        return result;
    }

    /** Maximums de l'objet, bonus de son tier compris (module Tiers). */
    private static Map<Integer, Integer> nativeMax(GameObject object) {
        return Tiers.maximums(object, naturalMax(object));
    }

    static Map<Integer, Integer> naturalMax(GameObject object) {
        Map<Integer, Integer> result = new HashMap<>();
        for (int[] line : templateLines(object)) if (line[2] > 0) result.merge(norm(line[0]), line[2], Integer::sum);
        return result;
    }

    private static Map<Integer, Integer> current(GameObject object) {
        Map<Integer, Integer> result = new HashMap<>();
        object.getStats().getEffects().forEach((effect, value) -> result.merge(norm(effect), value, Integer::sum));
        return result;
    }

    /** Message de refus (la rune n'est pas consommee), ou null si la rune peut etre posee. */
    public static String refusal(GameObject object, Rune rune) {
        int effect = norm(rune.getCharacteristic());
        return refusal(nativeMax(object).getOrDefault(effect, 0), current(object).getOrDefault(effect, 0),
                effect, rune.getBonus(), unitWeight(effect));
    }

    static String refusal(int nativeMax, int actual, int effect, int bonus, double unit) {
        int value = actual + bonus;
        if (effect == HUNTING)
            return actual > 0 ? "Cette arme est déjà une arme de chasse. La rune n'est pas utilisée." : null;
        if (value <= nativeMax) return null;
        if (effect == Constant.STATS_ADD_PROS && value > Math.max(MAX_PROSPECTING, nativeMax))
            return "La prospection est limitée à " + MAX_PROSPECTING + " par objet. La rune n'est pas utilisée.";
        if (value * unit > MAX_WEIGHT)
            return "Cette ligne dépasserait 101 de poids. La rune n'est pas utilisée.";
        return null;
    }

    /** Chances {succes, succes neutre} pour cet objet, ou null pour garder le calcul habituel du serveur. */
    public static byte[] chances(GameObject object, Rune rune) {
        int effect = norm(rune.getCharacteristic());
        Map<Integer, Integer> natives = nativeMax(object), values = current(object);
        int max = natives.getOrDefault(effect, 0), jet = values.getOrDefault(effect, 0);
        if (max <= 0) {
            if (effect == Constant.STATS_ADD_PA || effect == Constant.STATS_ADD_PM) return pair(2, 0);
            if (effect == Constant.STATS_ADD_PO) return pair(1, 0);
            return null;
        }
        double total = 0, perfect = 0;
        for (Map.Entry<Integer, Integer> line : natives.entrySet()) {
            double unit = hasRune(line.getKey()) ? unitWeight(line.getKey()) : 0;
            total += unit * values.getOrDefault(line.getKey(), 0);
            perfect += unit * line.getValue();
        }
        if (perfect <= 0) return null;
        double unit = unitWeight(effect);
        if ((jet + rune.getBonus() - max) * unit > 30) return null; // jamais releve
        return rates((float) (total / perfect), (float) (jet + rune.getBonus()) / max, (float) jet / rune.getBonus(),
                (float) (unit * rune.getBonus()), (float) unit);
    }

    /**
     * state : poids actuel / poids parfait de l'objet ; position : jet vise / maximum ;
     * ratio : jet / bonus de la rune ; weight : poids de la rune ; unit : poids d'un point.
     */
    static byte[] rates(float state, float position, float ratio, float weight, float unit) {
        if (weight > 9) {
            if (position > 1 && unit >= 15) return pair(9, 7);
            if (ratio > 4.6f) return state <= 0.9f ? pair(33, 31) : pair(29, 21);
            if (state <= 0.9f) return unit <= 3 ? pair(50, 40) : pair(50, 32);
            return unit <= 17 ? pair(43, 31) : pair(30, 22);
        }
        if (state > 1) return pair(8, 7);
        if (state > 0.96f) {
            if (position > 1.015f) return ratio <= 19.9f ? pair(19, 16) : unit < 0.2f ? pair(9, 7) : pair(9, 14);
            if (unit > 3) return pair(28, 20);
            return ratio <= 18.3f || position <= 0.93f ? pair(25, 18) : pair(20, 16);
        }
        if (state > 0.9f) {
            if (position <= 0.55f) return unit > 2 ? pair(30, 21) : ratio <= 13 ? pair(44, 32) : pair(26, 19);
            return ratio <= 7.3f ? pair(29, 21) : pair(26, 19);
        }
        if (position <= 0.88f) return pair(50, 28);
        return ratio <= 4 ? pair(34, 30) : pair(26, 27);
    }

    private static byte[] pair(int success, int neutral) {
        return new byte[]{(byte) success, (byte) neutral};
    }

    // Pertes par rang de poids de rune : <= 1, <= 3, <= 5, <= 10, <= 50, puis PA / PM / PO.
    private static final int[] FAIL_LOSS = {17, 37, 49, 60, 80, 100}, NEUTRAL_LOSS = {7, 16, 28, 42, 54, 100}, NEXT_LOSS = {0, 8, 13, 24, 50};

    private static int rank(double weight) {
        return weight <= 1 ? 0 : weight <= 3 ? 1 : weight <= 5 ? 2 : weight <= 10 ? 3 : weight <= 50 ? 4 : 5;
    }

    /** Retire a l'objet les pertes d'un echec ou d'un succes neutre et renvoie son nouveau reliquat. */
    public static int applyLosses(GameObject object, Rune rune, boolean neutral, int well) {
        int target = norm(rune.getCharacteristic());
        double weight = Math.ceil(unitWeight(target) * rune.getBonus() - 0.0001), lost = 0;
        Map<Integer, Integer> values = new HashMap<>(object.getStats().getEffects());
        values.remove(HUNTING); // definitif une fois pose
        for (Map.Entry<Integer, Integer> loss : losses(values, nativeMax(object), target, weight, neutral, Forgemagie::unitWeight).entrySet()) {
            object.getStats().addOneStat(loss.getKey(), -loss.getValue());
            lost += loss.getValue() * unitWeight(norm(loss.getKey()));
        }
        return (int) Math.max(0, Math.min(101, Math.max(0, well) + lost - weight));
    }

    /**
     * Un exo ou une ligne au-dessus du maximum paie d'abord (91 % des rates et succes neutres). Sinon la rune ne coute
     * souvent rien ; quand elle coute, une ligne au hasard perd de 1 point au poids de la rune. Un PA / PM / PO rate
     * coute toujours, environ 90 % de son poids. Les lignes bien plus lourdes que la rune sautent rarement.
     */
    static Map<Integer, Integer> losses(Map<Integer, Integer> values, Map<Integer, Integer> natives, int target, double weight,
                                        boolean neutral, IntToDoubleFunction units) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Map<Integer, Integer> actual = new HashMap<>(values), losses = new HashMap<>();
        int rank = rank(weight);
        double left = weight;
        for (int turn = 0; turn < (rank == 5 ? 6 : 4) && left > 0; turn++) {
            List<Integer> ids = new ArrayList<>(), overs = new ArrayList<>();
            List<Double> shares = new ArrayList<>();
            double total = 0;
            for (Map.Entry<Integer, Integer> entry : actual.entrySet()) {
                int id = entry.getKey(), max = natives.getOrDefault(norm(id), 0);
                double unit = units.applyAsDouble(norm(id));
                if (unit <= 0 || entry.getValue() <= 0 || losses.containsKey(id)) continue;
                if (neutral && norm(id) == target && entry.getValue() <= max) continue;
                if (entry.getValue() > max) overs.add(id);
                double ratio = unit / left;
                double share = unit > 50 ? (weight < 4 ? 0 : weight < 20 ? 0.01 : rank < 5 ? 0.05 : unit > left ? 0 : 1)
                        : ratio < 0.95 ? 1 : ratio <= 1.05 ? 0.5 : ratio <= 4.1 ? 0.15 : 0.02;
                ids.add(id);
                shares.add(share);
                total += share;
            }
            int chance = turn > 0 ? (rank < 5 ? NEXT_LOSS[rank] : left > 35 ? 100 : left > 10 ? 50 : 0)
                    : !overs.isEmpty() && rank < 5 ? 91 : (neutral ? NEUTRAL_LOSS : FAIL_LOSS)[rank];
            if (random.nextInt(100) >= chance) return losses;
            int choice = -1;
            if (!overs.isEmpty()) choice = overs.get(random.nextInt(overs.size()));
            else {
                double pick = random.nextDouble() * total;
                for (int i = 0; i < ids.size(); i++)
                    if ((pick -= shares.get(i)) < 0) {
                        choice = ids.get(i);
                        break;
                    }
            }
            if (choice < 0) return losses;
            double unit = units.applyAsDouble(norm(choice));
            int points = Math.min(actual.get(choice), 1 + random.nextInt(Math.max(1, (int) (left / unit + 0.0001))));
            losses.put(choice, points);
            actual.merge(choice, -points, Integer::sum);
            left -= points * unit;
        }
        return losses;
    }
}
