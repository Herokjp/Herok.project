package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.game.BankData;
import org.starloco.locos.database.data.login.ObjectData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.game.action.ExchangeAction;
import org.starloco.locos.game.world.World;
import org.starloco.locos.job.JobAction;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.GameObject;

import java.util.*;

/** Commandes de discussion .runes, .runes ranger, .jets et .rune &lt;stat&gt; [pa|ra]. */
public final class CommandesForgemagie {
    /** Nom tape par le joueur -> {rune simple, Pa, Ra}, 0 si elle n'existe pas. */
    private static final Map<String, int[]> RUNES = new HashMap<>();
    static final Map<Integer, String> NAMES = new HashMap<>();

    static {
        rune(1519, 1545, 1551, "fo force terre");
        rune(1521, 1546, 1552, "sa sagesse sasa");
        rune(1522, 1547, 1553, "ine intel intelligence feu");
        rune(1523, 1548, 1554, "vi vita vitalite");
        rune(1524, 1549, 1555, "age agi agilite air");
        rune(1525, 1550, 1556, "cha chance eau");
        rune(1557, 0, 0, "pa");
        rune(1558, 0, 0, "pm pme");
        rune(7438, 0, 0, "po portee");
        rune(7433, 0, 0, "cri crit critique");
        rune(7434, 0, 0, "so soin soins");
        rune(7435, 0, 0, "do dommage dommages");
        rune(7436, 10618, 10619, "doper %do puissance");
        rune(7437, 0, 0, "ren renvoi");
        rune(7442, 0, 0, "invo invocation");
        rune(7443, 7444, 7445, "pod pods");
        rune(7446, 10613, 0, "pi piege");
        rune(7447, 10615, 10616, "piper %piege");
        rune(7448, 7449, 7450, "ini initiative");
        rune(7451, 10662, 0, "prospe pp prospection");
        rune(7452, 0, 0, "refeu");
        rune(7453, 0, 0, "reair");
        rune(7454, 0, 0, "reeau");
        rune(7455, 0, 0, "reterre");
        rune(7456, 0, 0, "reneutre");
        rune(7457, 0, 0, "reperfeu %feu");
        rune(7458, 0, 0, "reperair %air");
        rune(7459, 0, 0, "reperterre %terre");
        rune(7460, 0, 0, "reperneutre %neutre");
        rune(7560, 0, 0, "repereau %eau");
        rune(10057, 0, 0, "chasse");

        String names = "125 Vitalité;118 Force;126 Intelligence;123 Chance;119 Agilité;124 Sagesse;111 PA;128 PM;117 Portée;"
                + "115 Coups critiques;178 Soins;112 Dommages;121 Dommages;138 % de dommages;174 Initiative;158 Pods;176 Prospection;"
                + "182 Invocations;225 Dommages de pièges;226 % de dommages de pièges;220 Renvoi;210 % de résistance terre;"
                + "211 % de résistance eau;212 % de résistance air;213 % de résistance feu;214 % de résistance neutre;"
                + "240 Résistance terre;241 Résistance eau;242 Résistance air;243 Résistance feu;244 Résistance neutre;"
                + "795 Arme de chasse;157 Moins de force;154 Moins d'agilité;152 Moins de chance;155 Moins d'intelligence;"
                + "156 Moins de sagesse;153 Moins de vitalité;159 Moins de pods";
        for (String name : names.split(";"))
            NAMES.put(Integer.parseInt(name.substring(0, name.indexOf(' '))), name.substring(name.indexOf(' ') + 1));
    }

    private CommandesForgemagie() {
    }

    private static void rune(int simple, int pa, int ra, String names) {
        for (String name : names.split(" ")) RUNES.put(name, new int[]{simple, pa, ra});
    }

    /** Vrai si la commande a ete traitee. Appele avec le verrou du client, comme tout paquet. */
    public static boolean handle(Player player, String message) {
        if (!Modules.FORGEMAGIE) return false;
        String[] words = message.trim().toLowerCase(Locale.FRENCH).split("\\s+");
        switch (words[0]) {
            case ".runes":
                player.sendMessage(moveRunes(player, words.length > 1 && words[1].equals("ranger")));
                return true;
            case ".jets":
                player.sendMessage(describe(player));
                return true;
            case ".rune":
                String error = useRune(player, words);
                if (error != null) player.sendMessage(error);
                return true;
            default:
                return false;
        }
    }

    static JobAction workshop(Player player) {
        ExchangeAction<?> action = player.getExchangeAction();
        if (action == null || action.getType() != ExchangeAction.CRAFTING || !(action.getValue() instanceof JobAction)) return null;
        JobAction job = (JobAction) action.getValue();
        return job.isMaging() ? job : null;
    }

    static boolean isRune(GameObject object) {
        return object.getTemplate().getType() == Constant.ITEM_TYPE_RUNE_FORGEMAGIE;
    }

    /** Objet a forgemager pose dans l'atelier, ou null. */
    static GameObject placed(Player player, JobAction job) {
        for (int guid : new ArrayList<>(job.ingredients.keySet())) {
            GameObject object = player.getItems().get(guid);
            if (object != null && !isRune(object) && object.getTemplate().getType() != Constant.ITEM_TYPE_FM_POTION
                    && object.getTemplate().getId() != 7508)
                return object;
        }
        return null;
    }

    // ---------- .runes ----------

    private static String moveRunes(Player player, boolean store) {
        if (player.getFight() != null) return "Impossible pendant un combat.";
        JobAction job = workshop(player);
        if (player.getExchangeAction() != null && job == null) return "Ferme d'abord la fenêtre ouverte, puis recommence.";
        if (job != null && job.getJobCraft() != null) return "Attends la fin de la fusion en cours.";
        int count = 0;
        List<GameObject> source = new ArrayList<>(store ? player.getItems().values() : player.getAccount().getBank());
        for (GameObject rune : source) {
            if (rune == null || !isRune(rune) || rune.getPosition() != Constant.ITEM_POS_NO_EQUIPED) continue;
            if (store && job != null && job.ingredients.containsKey(rune.getGuid())) continue;
            if (store) toBank(player, rune);
            else toBag(player, rune, rune.getQuantity());
            count++;
        }
        if (count > 0) saved(player);
        if (store) return count == 0 ? "Tu n'as aucune rune à ranger." : count + (count > 1 ? " sortes de runes rangées" : " sorte de rune rangée") + " en banque.";
        return count == 0 ? "Il n'y a aucune rune dans ta banque." : count + (count > 1 ? " sortes de runes sorties" : " sorte de rune sortie") + " de la banque.";
    }

    private static void saved(Player player) {
        SocketManager.GAME_SEND_Ow_PACKET(player);
        DatabaseManager.get(PlayerData.class).update(player);
        DatabaseManager.get(BankData.class).update(player.getAccount());
    }

    /** Comme Player.removeFromBank, sans les paquets de la fenetre de banque : elle n'est pas ouverte ici. */
    private static void toBag(Player player, GameObject rune, int quantity) {
        List<GameObject> bank = player.getAccount().getBank();
        GameObject similar = player.getSimilarItem(rune);
        boolean all = quantity >= rune.getQuantity();
        if (similar == null) {
            GameObject moved = rune;
            if (!all) {
                moved = rune.getClone(quantity, true);
                if (moved == null) return;
                World.world.addGameObject(moved);
                rune.setQuantity(rune.getQuantity() - quantity);
                store(rune);
            } else if (!bank.remove(rune)) return;
            player.getItems().put(moved.getGuid(), moved);
            SocketManager.GAME_SEND_OAKO_PACKET(player, moved);
            return;
        }
        if (all) {
            if (!bank.remove(rune)) return;
            quantity = rune.getQuantity();
        }
        similar.setQuantity(similar.getQuantity() + quantity);
        store(similar);
        if (all) World.world.removeGameObject(rune.getGuid());
        else {
            rune.setQuantity(rune.getQuantity() - quantity);
            store(rune);
        }
        SocketManager.GAME_SEND_OBJECT_QUANTITY_PACKET(player, similar);
    }

    private static void toBank(Player player, GameObject rune) {
        List<GameObject> bank = player.getAccount().getBank();
        GameObject similar = null;
        for (GameObject object : bank)
            if (object != null && World.world.getConditionManager().stackIfSimilar(object, rune, true)) {
                similar = object;
                break;
            }
        player.removeItem(rune.getGuid());
        if (similar == null) bank.add(rune);
        else {
            similar.setQuantity(similar.getQuantity() + rune.getQuantity());
            store(similar);
            World.world.removeGameObject(rune.getGuid());
        }
        SocketManager.GAME_SEND_REMOVE_ITEM_PACKET(player, rune.getGuid());
    }

    private static void store(GameObject object) {
        ObjectData data = DatabaseManager.get(ObjectData.class);
        if (data != null && object.getGuid() > 0) data.update(object);
    }

    // ---------- .jets ----------

    private static String describe(Player player) {
        JobAction job = workshop(player);
        GameObject object = job == null ? null : placed(player, job);
        if (object == null) return "Ouvre un atelier de forgemagie, pose l'objet, puis tape .jets";
        StringBuilder text = new StringBuilder("<b>").append(object.getTemplate().getName()).append("</b> (minimum à maximum : valeur actuelle)");
        Set<Integer> seen = new HashSet<>();
        for (int[] line : Forgemagie.templateLines(object)) {
            for (int i = 1; i <= 2; i++) line[i] = Tiers.bonus(line[0] == 112 ? Constant.STATS_ADD_DOMA : line[0], line[i], Tiers.of(object));
            if (!NAMES.containsKey(line[0])) continue;
            int actual = object.getStats().get(line[0] == 112 ? Constant.STATS_ADD_DOMA : line[0]);
            seen.add(line[0] == 112 ? Constant.STATS_ADD_DOMA : line[0]);
            text.append("\n").append(NAMES.get(line[0])).append(" : ").append(line[1]).append(" à ").append(line[2])
                    .append(" : <b>").append(actual).append("</b>").append(actual > line[2] ? " (au-dessus du maximum)" : "");
        }
        for (Map.Entry<Integer, Integer> stat : object.getStats().getEffects().entrySet())
            if (!seen.contains(stat.getKey()) && stat.getValue() != 0)
                text.append("\n").append(NAMES.getOrDefault(stat.getKey(), "Effet " + stat.getKey())).append(" : exo <b>").append(stat.getValue()).append("</b>");
        return text.append("\nReliquat : ").append(object.getPuit()).toString();
    }

    // ---------- .rune ----------

    /** Pose la rune (sac, sinon banque) et lance une fusion ordinaire. Renvoie null si c'est parti, sinon le message. */
    private static String useRune(Player player, String[] words) {
        if (words.length < 2) return "Écris la stat après .rune, puis pa ou ra pour une rune plus grosse. Exemples : .rune vita ra, .rune pa, .rune prospe pa";
        int[] ids = RUNES.get(words[1].replace('é', 'e').replace('è', 'e'));
        if (ids == null) return "Rune inconnue : " + clean(words[1]) + ". Exemples : fo, sa, ine, vi, age, cha, pa, pm, po, cri, so, do, doper, ini, pod, prospe, invo, refeu, reperair.";
        int size = 0;
        if (words.length > 2) {
            size = words[2].equals("pa") ? 1 : words[2].equals("ra") ? 2 : -1;
            if (size < 0) return "Taille de rune inconnue : écris pa ou ra, ou rien pour la rune simple.";
            if (ids[size] == 0) return "Cette rune n'existe pas en " + (size == 1 ? "Pa." : "Ra.");
        }
        JobAction job = workshop(player);
        return fuse(player, ids[size]);
    }

    /** Aussi appele par la page du menu : meme fusion que .rune et que la fenetre du jeu. */
    static String fuse(Player player, int runeId) {
        JobAction job = workshop(player);
        if (job == null || placed(player, job) == null) return "Ouvre un atelier de forgemagie et pose l'objet d'abord.";
        if (job.getJobCraft() != null) return "Attends la fin de la fusion en cours.";

        GameObject rune = player.getItemTemplate(runeId, 1);
        if (rune == null) {
            for (GameObject object : new ArrayList<>(player.getAccount().getBank()))
                if (object != null && object.getTemplate().getId() == runeId) {
                    toBag(player, object, 1);
                    saved(player);
                    break;
                }
            rune = player.getItemTemplate(runeId, 1);
        }
        if (rune == null) return "Tu n'as pas cette rune, ni sur toi ni en banque.";

        // Une seule rune ou potion a la fois : ce qui etait pose est rendu, puis une seule rune est posee.
        for (Map.Entry<Integer, Integer> ingredient : new ArrayList<>(job.ingredients.entrySet())) {
            GameObject object = player.getItems().get(ingredient.getKey());
            if (object != null && (isRune(object) || object.getTemplate().getType() == Constant.ITEM_TYPE_FM_POTION))
                job.addIngredient(player, ingredient.getKey(), -ingredient.getValue());
        }
        if (!job.addIngredient(player, rune.getGuid(), 1) || !job.startCraft(player)) return "La fusion n'a pas pu commencer.";
        return null;
    }

    private static String clean(String word) {
        return word.replaceAll("[^\\p{L}0-9%]", "");
    }
}
