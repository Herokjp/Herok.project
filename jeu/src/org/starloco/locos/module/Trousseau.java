package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.common.Formulas;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.login.ObjectData;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.GameObject;
import org.starloco.locos.object.ObjectTemplate;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

/**
 * Trousseau de clefs (objet 10207) : chaque personnage en a un, il ouvre une fois chaque donjon a clef et se
 * recharge le dimanche et le mercredi a minuit (heure du PC). Les clefs disponibles sont dans l'effet texte 814,
 * la date de la derniere recharge dans l'effet 805 (« Recu le » dans le client) : aucun format nouveau.
 */
public final class Trousseau {
    public static final int TEMPLATE = 10207;
    /** Clefs entieres acceptees par un gardien de donjon ; ni morceaux de clef, ni clef de quete. */
    static final int[] KEYS = {1568, 1569, 1570, 6884, 7309, 7310, 7311, 7312, 7511, 7557, 7908, 7918, 7924, 7926,
            7927, 8073, 8135, 8139, 8142, 8143, 8156, 8307, 8320, 8342, 8343, 8436, 8437, 8438, 8439, 8545, 8917,
            8971, 8972, 8975, 8977, 9247, 9248, 9254, 11474, 11475};

    private Trousseau() {
    }

    /** Donne le trousseau s'il manque et le recharge si un dimanche ou un mercredi a commence depuis. */
    public static void check(Player player) {
        if (!Modules.TROUSSEAU || player == null) return;
        GameObject item = player.getItemTemplate(TEMPLATE);
        if (item == null) {
            ObjectTemplate template = World.world.getObjTemplate(TEMPLATE);
            item = template == null ? null : template.createNewItem(1, false);
            if (item == null) return;
            fill(item);
            if (player.addItem(item, false, false)) World.world.addGameObject(item);
            player.sendMessage("Tu as reçu un trousseau de clefs : il ouvre une fois chaque donjon à clef et se recharge le dimanche et le mercredi.");
        } else if (lastRefill(item) < periodStart(System.currentTimeMillis(), ZoneId.systemDefault())) {
            fill(item);
            if (player.isOnline()) SocketManager.GAME_SEND_UPDATE_ITEM(player, item);
            player.sendMessage("Ton trousseau de clefs est rechargé.");
        }
    }

    private static void fill(GameObject item) {
        StringBuilder keys = new StringBuilder();
        for (int key : KEYS)
            if (World.world.getObjTemplate(key) != null)
                keys.append(keys.length() == 0 ? "" : ",").append(Integer.toHexString(key));
        item.getTxtStat().put(Constant.STATS_NAME_DJ, keys.toString());
        item.getTxtStat().put(Constant.STATS_DATE, String.valueOf(System.currentTimeMillis()));
        ObjectData data = DatabaseManager.get(ObjectData.class);
        if (data != null && item.getGuid() > 0) data.update(item);
    }

    /** « 1766400000000 » en memoire, « #0#0#1766400000000 » apres relecture de la base. 0 si absent ou illisible. */
    static long lastRefill(GameObject item) {
        return parseDate(item.getTxtStat().get(Constant.STATS_DATE));
    }

    static long parseDate(String value) {
        if (value == null) return 0;
        try {
            return Long.parseLong(value.substring(value.lastIndexOf('#') + 1).trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Dernier dimanche ou mercredi a minuit, en ms. */
    static long periodStart(long now, ZoneId zone) {
        LocalDate day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        LocalDate sunday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
        LocalDate wednesday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.WEDNESDAY));
        return (sunday.isAfter(wednesday) ? sunday : wednesday).atStartOfDay(zone).toInstant().toEpochMilli();
    }

    /** Description envoyee au client : la date de recharge, puis une ligne par clef encore disponible. */
    public static String encode(GameObject item) {
        StringBuilder stats = new StringBuilder();
        long date = lastRefill(item);
        if (date > 0) stats.append(Integer.toHexString(Constant.STATS_DATE)).append(Formulas.convertToDate(date));
        String keys = item.getTxtStat().get(Constant.STATS_NAME_DJ);
        if (keys != null)
            for (String key : keys.split(","))
                if (!key.trim().isEmpty())
                    stats.append(stats.length() == 0 ? "" : ",").append(Integer.toHexString(Constant.STATS_NAME_DJ))
                            .append("###").append(key.trim());
        return stats.toString();
    }
}
