package org.starloco.locos.module;

import org.starloco.locos.object.ItemHash;

import java.util.List;
import java.util.Map;

/**
 * Le serveur d'origine oublie les raccourcis d'objets a chaque redemarrage : ils sont gardes ici.
 * Une ligne par case ; la liste d'un personnage est recopiee a chaque changement.
 */
public final class Raccourcis {
    private static Boolean ready;

    private Raccourcis() {
    }

    private static synchronized boolean ready() {
        if (ready == null)
            ready = Base.create("CREATE TABLE IF NOT EXISTS `module_raccourcis` (`perso` INT NOT NULL, `position` INT NOT NULL,"
                    + " `modele` INT NOT NULL, `empreinte` CHAR(64) NOT NULL, `effets` TEXT NOT NULL, PRIMARY KEY (`perso`, `position`))"
                    + " DEFAULT CHARSET=utf8mb4");
        return ready;
    }

    /** A l'entree en jeu, avant l'envoi des raccourcis au client. La memoire du serveur passe avant la base. */
    public static void load(int player, Map<Integer, ItemHash> shortcuts) {
        if (!Modules.RACCOURCIS || !shortcuts.isEmpty() || !ready()) return;
        List<String[]> rows = Base.read("SELECT `position`, `modele`, `empreinte`, `effets` FROM `module_raccourcis` WHERE `perso` = ?", player);
        if (rows != null)
            for (String[] row : rows)
                shortcuts.put(Integer.parseInt(row[0]), new ItemHash(Integer.parseInt(row[1]), row[3], row[2]));
    }

    /** Apres une pose, un deplacement ou un retrait. */
    public static void save(int player, Map<Integer, ItemHash> shortcuts, int... removed) {
        if (!Modules.RACCOURCIS || !ready()) return;
        for (int position : removed)
            Base.write("DELETE FROM `module_raccourcis` WHERE `perso` = ? AND `position` = ?", player, position);
        shortcuts.forEach((position, item) -> Base.write("REPLACE INTO `module_raccourcis` VALUES (?, ?, ?, ?, ?)",
                player, position, item.templateId, item.hash, item.strStats));
    }
}
