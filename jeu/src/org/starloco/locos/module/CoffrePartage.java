package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.login.ObjectData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.entity.map.Trunk;
import org.starloco.locos.game.action.ExchangeAction;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.GameObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Coffre commun a tous les personnages du serveur (le jeu n'ecoute que 127.0.0.1 : ce sont tous ceux du joueur).
 * Pour le client c'est un coffre de maison. Il n'est pas dans la liste des coffres du monde : il s'enregistre
 * lui-meme, a chaque mouvement, dans la meme transaction que le sac.
 */
public final class CoffrePartage extends Trunk {
    private static final int ID = 1, MAX_LINES = 5_000;
    private static CoffrePartage instance;

    /** Objets notes en base mais illisibles au chargement : gardes tels quels, jamais oublies. */
    private final StringBuilder unreadable = new StringBuilder();

    CoffrePartage(int id, long kamas, String objects) {
        super(-id, -1, -1, -1); // numero negatif : ne peut designer aucune ligne de la table « coffres »
        setKey("-");
        setKamas(kamas);
        for (String guid : objects.split("\\|")) {
            if (guid.isEmpty()) continue;
            GameObject object = World.world.getGameObject(Integer.parseInt(guid));
            if (object == null) unreadable.append(guid).append('|');
            else getObject().put(object.getGuid(), object);
        }
    }

    /** Commande .coffre : renvoie ce qui empeche l'ouverture, ou null. */
    public static String open(Player player) {
        if (player.getFight() != null) return "Impossible d'ouvrir le coffre partagé en combat.";
        if (player.isInPrison() || player.isGhost() || player.isDead() != 0) return "Impossible d'ouvrir le coffre partagé maintenant.";
        if (player.getExchangeAction() != null || player.isAway() || player.getDoAction()) return "Attends que ton personnage s'arrête ou ferme la fenêtre ouverte, puis recommence.";
        CoffrePartage chest = get();
        if (chest == null) return "Le coffre partagé n'est pas installé : lance le script SQL 01_module_coffre.sql.";
        player.setExchangeAction(new ExchangeAction<>(ExchangeAction.IN_TRUNK, chest));
        open(player, "-", true);
        return null;
    }

    static synchronized CoffrePartage get() {
        if (instance == null) instance = DatabaseManager.get(CoffreData.class).load(ID);
        return instance;
    }

    private boolean isOpenBy(Player player) {
        ExchangeAction<?> action = player == null ? null : player.getExchangeAction();
        return action != null && action.getType() == ExchangeAction.IN_TRUNK && action.getValue() == this && player.getFight() == null;
    }

    @Override
    public void addInTrunk(int guid, int quantity, Player player) {
        move(guid, quantity, player, true);
    }

    @Override
    public void removeFromTrunk(int guid, int quantity, Player player) {
        move(guid, quantity, player, false);
    }

    private synchronized void move(int guid, int wanted, Player player, boolean deposit) {
        if (wanted <= 0 || !isOpenBy(player)) return;
        GameObject asked = World.world.getGameObject(guid);
        if (deposit && asked != null && asked.getTemplate().getId() == Trousseau.TEMPLATE) {
            player.sendMessage("Le trousseau de clefs est personnel : il ne va pas dans le coffre partagé.");
            return;
        }
        PlayerData playerData = DatabaseManager.get(PlayerData.class);
        ObjectData objectData = DatabaseManager.get(ObjectData.class);
        Map<Integer, GameObject> bag = player.getItems(), chest = getObject();
        Map<Integer, GameObject> from = deposit ? bag : chest, to = deposit ? chest : bag;
        GameObject source, target;
        int quantity;
        // Memes verrous, dans le meme ordre, que le concasseur : aucune sauvegarde ne peut voir un etat a moitie fait.
        synchronized (bag) {
            source = from.get(guid);
            if (source == null || source.getQuantity() <= 0 || source.isAttach()
                    || source.getPosition() != Constant.ITEM_POS_NO_EQUIPED) return;
            quantity = Math.min(wanted, source.getQuantity());
            int left = source.getQuantity() - quantity;
            target = similar(to, source, quantity);
            if (target == null && deposit && chest.size() >= MAX_LINES) {
                player.sendMessage("Le coffre partagé est plein.");
                return;
            }
            boolean merge = target != null, split = !merge && left > 0;
            if (split && (target = source.getClone(quantity, true)) == null) return;

            Map<GameObject, Integer> quantities = new HashMap<>();
            if (left > 0) quantities.put(source, left);
            if (merge) quantities.put(target, target.getQuantity() + quantity);
            Set<Integer> fromIds = new HashSet<>(from.keySet()), toIds = new HashSet<>(to.keySet());
            if (left == 0) fromIds.remove(guid);
            toIds.add(merge || split ? target.getGuid() : guid);

            synchronized (playerData) {
                synchronized (objectData) {
                    if (!DatabaseManager.get(CoffreData.class).commit(ID, getKamas(), encode(deposit ? toIds : fromIds) + unreadable,
                            player, player.getKamas(), encode(deposit ? fromIds : toIds), quantities, merge && left == 0 ? source : null)) {
                        if (split) objectData.delete(target);
                        player.sendMessage("Le coffre partagé n'a pas pu être enregistré : rien n'a été déplacé.");
                        return;
                    }
                    quantities.forEach(GameObject::setQuantity);
                    if (left == 0) {
                        from.remove(guid);
                        if (merge) World.world.forgetGameObject(guid);
                    }
                    if (!merge && !split) target = source;
                    if (!merge) {
                        to.put(target.getGuid(), target);
                        World.world.addGameObject(target);
                    }
                }
            }
        }

        if (deposit) {
            if (bag.containsKey(guid)) SocketManager.GAME_SEND_OBJECT_QUANTITY_PACKET(player, source);
            else SocketManager.GAME_SEND_REMOVE_ITEM_PACKET(player, guid);
        } else if (target.getQuantity() > quantity) SocketManager.GAME_SEND_OBJECT_QUANTITY_PACKET(player, target);
        else SocketManager.GAME_SEND_OAKO_PACKET(player, target);
        GameObject stored = deposit ? target : source;
        tell(chest.containsKey(stored.getGuid())
                ? "O+" + stored.getGuid() + "|" + stored.getQuantity() + "|" + stored.getTemplate().getId() + "|" + stored.encodeStats()
                : "O-" + stored.getGuid());
        SocketManager.GAME_SEND_Ow_PACKET(player);
    }

    /** Positif : du sac vers le coffre. Negatif : l'inverse. L'appelant (GameClient) annonce le nouveau total. */
    @Override
    public synchronized long transferKamas(Player player, long requested) {
        if (requested == 0 || !isOpenBy(player)) return 0;
        PlayerData playerData = DatabaseManager.get(PlayerData.class);
        synchronized (playerData) {
            synchronized (player) {
                long bag = player.getKamas(), chest = getKamas();
                long moved = requested > 0 ? Math.min(requested, Math.min(bag, Integer.MAX_VALUE - chest))
                        : -Math.min(-requested, Math.min(chest, Integer.MAX_VALUE - bag));
                if (moved == 0 || (moved > 0) != (requested > 0)) return 0;
                if (!DatabaseManager.get(CoffreData.class).commit(ID, chest + moved, encode(getObject().keySet()) + unreadable,
                        player, bag - moved, player.parseObjetsToDB(), Map.of(), null)) return 0;
                player.setKamas(bag - moved);
                setKamas(chest + moved);
                return Math.abs(moved);
            }
        }
    }

    private static GameObject similar(Map<Integer, GameObject> items, GameObject wanted, int quantity) {
        for (GameObject item : items.values())
            if (item != wanted && World.world.getConditionManager().stackIfSimilar(item, wanted, true)
                    && item.getQuantity() <= Integer.MAX_VALUE - quantity) return item;
        return null;
    }

    private static String encode(Set<Integer> guids) {
        StringBuilder text = new StringBuilder();
        for (int guid : guids) text.append(guid).append('|');
        return text.toString();
    }

    /** Deux fenetres du jeu peuvent avoir le coffre ouvert : chacune voit les mouvements de l'autre. */
    private void tell(String change) {
        for (Player player : World.world.getOnlinePlayers())
            if (isOpenBy(player)) SocketManager.GAME_SEND_EsK_PACKET(player, change);
    }
}
