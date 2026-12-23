package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.login.ObjectData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.GameObject;
import org.starloco.locos.object.ObjectTemplate;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Classeur de cartes Tragic The Gardening. Le client 1.41.9 a deja les fenetres (classeur, recycleur,
 * fusion) et les paquets « t... » ; il manquait la partie serveur. Une collection par compte, table module_cartes.
 */
public final class Classeur {
    private static final int BINDER = 12805, CARD_ITEMS = 15000, PACK_TYPE = 123;
    /** Types d'objet des cartes : commune, rare, epique, unique. */
    private static final int COMMON = 119, UNIQUE = 122;
    private static final int PACKS = 14000, PACK_COMMON = 14050, PACK_ULTIMATE = 14053;
    /** Chances d'une rarete dans un paquet, et chance (%) qu'une carte recyclee rende un paquet de sa famille. */
    private static final int[] RARITY_CHANCES = {70, 22, 7, 1}, RECYCLE_CHANCES = {35, 70, 100};
    /** Collection vide pour « ts » (6 cartes par caractere, 'a' = aucune) ; « td » donne ensuite les cartes. */
    private static final String EMPTY = "a".repeat(160);

    /** carte -> famille et carte -> version brillante, d'apres la langue ttg du client. */
    private static final Map<Integer, Integer> FAMILIES = new HashMap<>(), FOILS = new HashMap<>();
    private static Boolean ready;

    static {
        try (InputStream in = Classeur.class.getResourceAsStream("/module/cartes.txt");
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null; ) {
                if (line.startsWith("#")) continue;
                String[] parts = line.split(":");
                for (String pair : parts[1].split(",")) {
                    String[] ids = pair.split("/");
                    FAMILIES.put(Integer.parseInt(ids[0]), Integer.parseInt(parts[0]));
                    FOILS.put(Integer.parseInt(ids[0]), Integer.parseInt(ids[1]));
                }
            }
        } catch (Exception e) {
            org.starloco.locos.kernel.Main.logger.error("Module classeur : liste des cartes illisible", e);
        }
    }

    private Classeur() {
    }

    private static synchronized boolean ready() {
        if (ready == null)
            ready = Base.create("CREATE TABLE IF NOT EXISTS `module_cartes` (`compte` INT NOT NULL, `carte` INT NOT NULL,"
                    + " `date` BIGINT NOT NULL, PRIMARY KEY (`compte`, `carte`)) DEFAULT CHARSET=utf8mb4");
        return ready && Modules.CLASSEUR;
    }

    /** carte -> date de collage, ou null si la base ne repond pas. */
    private static Map<Integer, Long> collection(int account) {
        List<String[]> rows = Base.read("SELECT `carte`, `date` FROM `module_cartes` WHERE `compte` = ? ORDER BY `carte`", account);
        if (rows == null) return null;
        Map<Integer, Long> cards = new LinkedHashMap<>();
        for (String[] row : rows) cards.put(Integer.parseInt(row[0]), Long.parseLong(row[1]));
        return cards;
    }

    private static boolean add(int account, int card) {
        return Base.write("INSERT INTO `module_cartes` VALUES (?, ?, ?)", account, card, System.currentTimeMillis());
    }

    /** Envoie la collection de « owner » au client de « to ». */
    private static void send(Player to, Player owner) {
        Map<Integer, Long> cards = collection(owner.getAccID());
        if (cards == null) return;
        to.send("ts" + owner.getId() + "|" + owner.getName() + "|" + EMPTY);
        sendDates(to, owner, cards);
    }

    private static void sendDates(Player to, Player owner, Map<Integer, Long> cards) {
        StringJoiner list = new StringJoiner(";");
        cards.forEach((card, date) -> list.add(card + "," + date));
        to.send("td" + owner.getId() + "|" + list);
    }

    /** A l'entree en jeu : le client doit connaitre sa collection avant qu'on y colle une carte. */
    public static void connexion(Player player) {
        if (ready()) send(player, player);
    }

    private static void open(Player player) {
        send(player, player);
        player.send("ti");
    }

    private static String busy(Player player) {
        if (player.getFight() != null) return "Impossible pendant un combat.";
        if (player.getExchangeAction() != null) return "Ferme d'abord la fenêtre ouverte (échange, banque, atelier...).";
        return null;
    }

    private static boolean isCard(ObjectTemplate template) {
        return template != null && template.getType() >= COMMON && template.getType() <= UNIQUE
                && FAMILIES.containsKey(template.getId() - CARD_ITEMS);
    }

    /** Quantite de ce modele non equipee dans le sac. */
    private static int count(Player player, int template) {
        int total = 0;
        for (GameObject object : new ArrayList<>(player.getItems().values()))
            if (object.getTemplate().getId() == template && object.getPosition() == Constant.ITEM_POS_NO_EQUIPED && !object.isAttach())
                total += object.getQuantity();
        return total;
    }

    /**
     * Retire des objets (par modele) et en donne d'autres, tout ou rien : les objets donnes sont crees en base
     * avant le premier retrait. Appele avec le verrou du client.
     */
    static boolean exchange(Player player, Map<Integer, Integer> remove, Map<Integer, Integer> give) {
        for (Map.Entry<Integer, Integer> line : remove.entrySet())
            if (line.getValue() <= 0 || count(player, line.getKey()) < line.getValue()) return false;
        ObjectData data = DatabaseManager.get(ObjectData.class);
        List<GameObject> created = new ArrayList<>();
        for (Map.Entry<Integer, Integer> line : give.entrySet()) {
            ObjectTemplate template = World.world.getObjTemplate(line.getKey());
            GameObject object = template == null ? null : template.createNewItem(line.getValue(), true);
            if (object == null) {
                created.forEach(data::delete);
                return false;
            }
            created.add(object);
        }
        synchronized (player.getItems()) {
            for (Map.Entry<Integer, Integer> line : remove.entrySet()) {
                int left = line.getValue();
                for (GameObject object : new ArrayList<>(player.getItems().values())) {
                    if (left == 0) break;
                    if (object.getTemplate().getId() != line.getKey() || object.getPosition() != Constant.ITEM_POS_NO_EQUIPED
                            || object.isAttach()) continue;
                    int taken = Math.min(left, object.getQuantity());
                    left -= taken;
                    boolean kept = taken < object.getQuantity();
                    player.removeItem(object.getGuid(), taken, true, true);
                    if (kept) data.update(object);
                }
                SocketManager.GAME_SEND_Im_PACKET(player, "022;" + line.getValue() + "~" + line.getKey());
            }
            for (GameObject object : created) {
                SocketManager.GAME_SEND_Im_PACKET(player, "021;" + object.getQuantity() + "~" + object.getTemplate().getId());
                if (player.addItem(object, true, false)) {
                    World.world.addGameObject(object);
                } else { // empile : la ligne neuve ne sert plus, la pile est enregistree
                    data.delete(object);
                    for (GameObject stack : new ArrayList<>(player.getItems().values()))
                        if (stack.getTemplate().getId() == object.getTemplate().getId()) data.update(stack);
                }
            }
        }
        SocketManager.GAME_SEND_Ow_PACKET(player);
        DatabaseManager.get(PlayerData.class).update(player);
        return true;
    }

    /** Double clic sur une carte, un paquet ou le classeur. Vrai si l'objet nous concerne. */
    public static boolean utiliser(Player player, GameObject object, int quantity) {
        ObjectTemplate template = object.getTemplate();
        boolean pack = template.getType() == PACK_TYPE, binder = template.getId() == BINDER, card = isCard(template);
        if (!pack && !binder && !card || !ready()) return false;
        String refusal = busy(player);
        if (refusal != null) player.sendMessage(refusal);
        else if (binder) open(player);
        else if (card) paste(player, template.getId());
        else openPack(player, object, Math.max(1, Math.min(quantity, Math.min(100, object.getQuantity()))));
        return true;
    }

    private static void paste(Player player, int item) {
        int card = item - CARD_ITEMS;
        Map<Integer, Long> cards = collection(player.getAccID());
        if (cards == null) return;
        if (cards.containsKey(card)) {
            SocketManager.GAME_SEND_MESSAGE(player, "Cette carte est déjà dans ton classeur.");
            return;
        }
        if (count(player, item) < 1 || !add(player.getAccID(), card)) return;
        if (!exchange(player, Map.of(item, 1), Map.of())) return;
        player.send("ta" + card);
        giveBinder(player);
    }

    /** Le classeur est offert avec la premiere carte. */
    private static void giveBinder(Player player) {
        if (player.getItemTemplate(BINDER) == null) exchange(player, Map.of(), Map.of(BINDER, 1));
    }

    private static void openPack(Player player, GameObject pack, int quantity) {
        int template = pack.getTemplate().getId();
        Map<Integer, Integer> cards = new TreeMap<>();
        for (int i = 0; i < quantity; i++) {
            int item = draw(template);
            if (item < 0) {
                player.sendMessage("Aucune carte de ce paquet n'existe sur ton serveur. Le paquet est gardé.");
                return;
            }
            cards.merge(item, 1, Integer::sum);
        }
        if (exchange(player, Map.of(template, quantity), cards)) giveBinder(player);
    }

    /** Carte tiree pour ce paquet parmi celles que la base du serveur connait, -1 s'il n'y en a aucune. */
    static int draw(int pack) {
        List<List<Integer>> choices = new ArrayList<>();
        for (int i = 0; i < 4; i++) choices.add(new ArrayList<>());
        boolean byRarity = pack >= PACK_COMMON && pack <= PACK_ULTIMATE;
        FAMILIES.forEach((card, family) -> {
            ObjectTemplate template = World.world.getObjTemplate(CARD_ITEMS + card);
            if (!isCard(template) || !byRarity && family != pack - PACKS) return;
            int rarity = template.getType() - COMMON;
            if (!byRarity || rarity == pack - PACK_COMMON) choices.get(rarity).add(template.getId());
        });
        int total = 0;
        for (int i = 0; i < 4; i++) if (!choices.get(i).isEmpty()) total += RARITY_CHANCES[i];
        if (total == 0) return -1;
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (int i = 0; i < 4; i++) {
            if (choices.get(i).isEmpty()) continue;
            roll -= RARITY_CHANCES[i];
            if (roll < 0) return choices.get(i).get(ThreadLocalRandom.current().nextInt(choices.get(i).size()));
        }
        return -1;
    }

    /** « tr objet;quantite|... » : des cartes contre une chance de paquet de leur famille. */
    private static void recycle(Player player, String argument) {
        Map<Integer, Integer> wanted = new LinkedHashMap<>();
        for (String part : argument.split("\\|")) {
            String[] line = part.split(";");
            if (line.length < 2) continue;
            int item, quantity;
            try {
                item = Integer.parseInt(line[0].trim());
                quantity = Integer.parseInt(line[1].trim());
            } catch (NumberFormatException e) {
                continue;
            }
            ObjectTemplate template = World.world.getObjTemplate(item);
            if (quantity <= 0 || !isCard(template)) continue;
            if (template.getType() == UNIQUE) {
                player.sendMessage("Les cartes uniques ne peuvent pas être recyclées.");
                continue;
            }
            wanted.merge(item, Math.min(quantity, 1000), Integer::sum);
        }
        wanted.replaceAll((item, quantity) -> Math.min(quantity, count(player, item)));
        wanted.values().removeIf(quantity -> quantity <= 0);
        Map<Integer, Integer> packs = new TreeMap<>();
        wanted.forEach((item, quantity) -> {
            int pack = PACKS + FAMILIES.get(item - CARD_ITEMS);
            int chance = RECYCLE_CHANCES[World.world.getObjTemplate(item).getType() - COMMON];
            for (int i = 0; i < quantity; i++)
                if (World.world.getObjTemplate(pack) != null && ThreadLocalRandom.current().nextInt(100) < chance)
                    packs.merge(pack, 1, Integer::sum);
        });
        // Une famille sans paquet sur ce serveur : ses cartes ne sont pas prises.
        if (wanted.keySet().stream().anyMatch(item -> World.world.getObjTemplate(PACKS + FAMILIES.get(item - CARD_ITEMS)) == null))
            player.sendMessage("Certaines familles n'ont pas de paquet sur ton serveur : ces cartes sont gardées.");
        wanted.keySet().removeIf(item -> World.world.getObjTemplate(PACKS + FAMILIES.get(item - CARD_ITEMS)) == null);
        StringJoiner loot = new StringJoiner("|");
        if (!wanted.isEmpty() && exchange(player, wanted, packs)) packs.forEach((pack, quantity) -> loot.add(pack + ";" + quantity));
        player.send("tr" + loot);
    }

    /** « tu objet » : 3 exemplaires (2 si la carte est deja au classeur) contre la version brillante, collee. */
    private static void fuse(Player player, String argument) {
        int item;
        try {
            item = Integer.parseInt(argument.trim());
        } catch (NumberFormatException e) {
            return;
        }
        if (!isCard(World.world.getObjTemplate(item))) return;
        int card = item - CARD_ITEMS, foil = FOILS.get(card);
        Map<Integer, Long> cards = collection(player.getAccID());
        if (cards == null) return;
        if (cards.containsKey(foil)) {
            player.sendMessage("Tu as déjà la version brillante de cette carte dans ton classeur.");
            return;
        }
        int needed = cards.containsKey(card) ? 2 : 3;
        if (count(player, item) < needed) {
            player.sendMessage("Il te faut " + needed + " exemplaires de cette carte (tu en as " + count(player, item) + ").");
            return;
        }
        if (!add(player.getAccID(), foil)) return;
        if (exchange(player, Map.of(item, needed), Map.of())) player.send("ta" + foil);
    }

    /** Paquets « t... » du client. Appele avec le verrou du client. */
    public static void paquet(Player player, String packet) {
        if (player == null || packet.length() < 2 || !ready()) return;
        String argument = packet.substring(2);
        switch (packet.charAt(1)) {
            case 's': { // voir la collection d'un joueur
                Player other = World.world.getPlayerByName(argument);
                if (other == player || argument.isEmpty()) open(player);
                else if (other != null) send(player, other);
                break;
            }
            case 'd': // la fenetre demande les dates
                try {
                    Player other = World.world.getPlayer(Integer.parseInt(argument.trim()));
                    Map<Integer, Long> cards = other == null ? null : collection(other.getAccID());
                    if (cards != null) sendDates(player, other, cards);
                } catch (NumberFormatException ignored) {
                    // demande illisible
                }
                break;
            case 'c': // fermeture du recycleur ou de la fusion
                player.send("tc");
                break;
            case 'r':
                if (busy(player) == null) recycle(player, argument);
                else player.send("tr");
                break;
            case 'u':
                if (busy(player) == null) fuse(player, argument);
                break;
            default:
                break;
        }
    }

    /** .classeur, .recycleur, .brillante : ouvrent les fenetres du client (pas besoin de PNJ). */
    public static boolean commande(Player player, String message) {
        if (!Modules.CLASSEUR) return false;
        String word = message.trim().toLowerCase(Locale.FRENCH);
        if (!word.equals(".classeur") && !word.equals(".recycleur") && !word.equals(".brillante")) return false;
        String refusal = ready() ? busy(player) : "Le classeur n'est pas disponible.";
        if (refusal != null) player.sendMessage(refusal);
        else if (word.equals(".classeur")) open(player);
        else player.send(word.equals(".recycleur") ? "to854" : "to855");
        return true;
    }
}
