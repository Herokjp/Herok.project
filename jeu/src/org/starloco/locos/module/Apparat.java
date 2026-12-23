package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.login.ObjectData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.game.GameClient;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.GameObject;

import java.util.*;

/**
 * Apparence d'un equipement porte. Tout passe par le code mimibiote du serveur (GameClient), qui consomme un
 * Mimibiote, garde l'objet absorbe en base et le rend au retrait. Rien n'est refait ici.
 */
public final class Apparat {
    /** Case portee : nom tape par le joueur, nom affiche, position. */
    private static final Object[][] SLOTS = {
            {"arme", "Arme", Constant.ITEM_POS_ARME}, {"coiffe", "Coiffe", Constant.ITEM_POS_COIFFE},
            {"cape", "Cape ou sac", Constant.ITEM_POS_CAPE}, {"bouclier", "Bouclier", Constant.ITEM_POS_BOUCLIER}};

    private Apparat() {
    }

    /** Appele par GameClient apres un apparat ou un retrait : ecrit tout de suite en base. */
    public static void enregistrer(Player player, GameObject... objects) {
        ObjectData data = DatabaseManager.get(ObjectData.class);
        for (GameObject object : objects)
            if (object != null && World.world.getGameObject(object.getGuid()) == object && object.getQuantity() > 0)
                data.update(object);
        // Les piles qui ont recu l'objet rendu ou le Mimibiote rendu
        for (GameObject object : new ArrayList<>(player.getItems().values()))
            if (object.getTemplate().getId() == Constant.ID_TEMPLATE_MIMIBIOTE && object.getGuid() > 0) data.update(object);
            else for (GameObject changed : objects)
                if (changed != null && changed != object && changed.getTemplate().getId() == object.getTemplate().getId())
                    data.update(object);
        DatabaseManager.get(PlayerData.class).update(player);
    }

    /** Meme conditions que le serveur : meme type, niveau pas superieur, ni l'un ni l'autre deja transforme. */
    static boolean compatible(Player player, GameObject kept, GameObject source) {
        return source.getPosition() == Constant.ITEM_POS_NO_EQUIPED && source != kept && !source.isMimibiote()
                && !source.isAttach() && !kept.isMimibiote()
                && source.getTemplate().getType() == kept.getTemplate().getType()
                && Constant.isTypeForMimibiote(kept.getTemplate().getType())
                && kept.getTemplate().getLevel() >= source.getTemplate().getLevel();
    }

    private static int mimibiotes(Player player) {
        GameObject object = player.getItemTemplate(Constant.ID_TEMPLATE_MIMIBIOTE);
        return object == null ? 0 : object.getQuantity();
    }

    private static List<GameObject> candidates(Player player, GameObject kept) {
        List<GameObject> found = new ArrayList<>();
        for (GameObject source : new ArrayList<>(player.getItems().values()))
            if (compatible(player, kept, source)) found.add(source);
        found.sort(Comparator.comparing((GameObject o) -> o.getTemplate().getName()).thenComparingInt(GameObject::getGuid));
        return found;
    }

    private static String look(GameObject object) {
        return object.isMimibiote() ? World.world.getObjTemplate(object.getAppearanceTemplateId()).getName() : "";
    }

    /** Etat pour la page du menu. */
    public static Map<String, Object> etat(Player player) {
        List<Object> slots = new ArrayList<>();
        for (Object[] slot : SLOTS) {
            GameObject worn = player.getObjetByPos((Integer) slot[2]);
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("case", slot[0]);
            line.put("nom", slot[1]);
            line.put("objet", worn == null ? "" : worn.getTemplate().getName());
            line.put("modele", worn == null ? 0 : worn.getTemplate().getId());
            line.put("type", worn == null ? 0 : worn.getTemplate().getType());
            line.put("apparenceModele", worn != null && worn.isMimibiote() ? worn.getAppearanceTemplateId() : 0);
            line.put("guid", worn == null ? 0 : worn.getGuid());
            line.put("apparence", worn == null ? "" : look(worn));
            List<Object> choices = new ArrayList<>();
            if (worn != null)
                for (GameObject source : candidates(player, worn))
                    choices.add(Map.of("guid", source.getGuid(), "modele", source.getTemplate().getId(), "nom", source.getTemplate().getName()));
            line.put("choix", choices);
            slots.add(line);
        }
        return Map.of("cases", slots, "mimibiotes", mimibiotes(player));
    }

    /** Donne a l'objet porte l'apparence d'un objet du sac. Renvoie le message pour le joueur. */
    public static String poser(Player player, String slot, int sourceGuid) {
        GameObject worn = worn(player, slot);
        String refusal = refusal(player, worn);
        if (refusal != null) return refusal;
        if (worn.isMimibiote()) return "Cet objet a déjà une apparence. Retire-la d'abord.";
        GameObject source = player.getItems().get(sourceGuid);
        if (source == null || !compatible(player, worn, source))
            return "Il faut un objet du sac, du même type et d'un niveau pas plus haut que l'objet porté.";
        if (mimibiotes(player) == 0) return "Il te faut un Mimibiote (objet n° 4).";
        String name = source.getTemplate().getName();
        client(player).mimibiote("AEi1|" + worn.getGuid() + "|" + sourceGuid);
        return worn.isMimibiote() ? worn.getTemplate().getName() + " a maintenant l'apparence de " + name + "."
                : "L'apparence n'a pas pu être posée. Rien n'a été consommé.";
    }

    public static String retirer(Player player, String slot) {
        GameObject worn = worn(player, slot);
        String refusal = refusal(player, worn);
        if (refusal != null) return refusal;
        if (!worn.isMimibiote()) return "Cet objet n'a pas d'apparence à retirer.";
        String name = look(worn);
        client(player).mimibiote("AEi0|" + worn.getGuid());
        return worn.isMimibiote() ? "L'apparence n'a pas pu être retirée. Rien n'a changé."
                : name + " et le Mimibiote sont revenus dans ton sac.";
    }

    private static GameClient client(Player player) {
        return player.getGameClient();
    }

    private static String refusal(Player player, GameObject worn) {
        if (!Modules.APPARAT) return "Le module apparat est coupé.";
        if (player.getFight() != null) return "Impossible pendant un combat.";
        if (player.getExchangeAction() != null) return "Ferme d'abord la fenêtre ouverte, puis recommence.";
        return worn == null || client(player) == null ? "Tu ne portes rien à cet endroit." : null;
    }

    private static GameObject worn(Player player, String slot) {
        for (Object[] known : SLOTS)
            if (known[0].equals(slot)) return player.getObjetByPos((Integer) known[2]);
        return null;
    }

    /** .apparat, .apparat coiffe nom, .apparat retirer coiffe */
    public static boolean commande(Player player, String message) {
        if (!Modules.APPARAT) return false;
        String[] words = message.trim().split("\\s+", 3);
        if (!words[0].equalsIgnoreCase(".apparat")) return false;
        String answer;
        if (words.length == 3 && words[1].equalsIgnoreCase("retirer")) {
            answer = retirer(player, words[2].toLowerCase(Locale.FRENCH));
        } else if (words.length == 3 && worn(player, words[1].toLowerCase(Locale.FRENCH)) != null) {
            String slot = words[1].toLowerCase(Locale.FRENCH), wanted = normal(words[2]);
            GameObject worn = worn(player, slot), match = null;
            Set<Integer> templates = new HashSet<>();
            for (GameObject source : candidates(player, worn)) {
                if (!normal(source.getTemplate().getName()).contains(wanted)) continue;
                templates.add(source.getTemplate().getId());
                if (match == null) match = source;
            }
            answer = templates.size() > 1 ? "Plusieurs objets correspondent, écris un nom plus précis."
                    : poser(player, slot, match == null ? 0 : match.getGuid());
        } else {
            StringBuilder text = new StringBuilder("<b>Apparats</b> (Mimibiotes : " + mimibiotes(player) + ")");
            for (Object[] slot : SLOTS) {
                GameObject worn = player.getObjetByPos((Integer) slot[2]);
                if (worn == null) continue;
                text.append("\n").append(slot[0]).append(" : ").append(worn.getTemplate().getName());
                if (worn.isMimibiote()) text.append(" (apparence : ").append(look(worn)).append(")");
            }
            answer = text.append("\n.apparat coiffe nom de l'objet\n.apparat retirer coiffe").toString();
        }
        player.sendMessage(answer);
        return true;
    }

    private static String normal(String text) {
        return java.text.Normalizer.normalize(text.toLowerCase(Locale.FRENCH), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]+", " ").trim();
    }
}
