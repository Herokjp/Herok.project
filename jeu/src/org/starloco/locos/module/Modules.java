package org.starloco.locos.module;

import java.util.Locale;
import java.util.Properties;

/**
 * Modules activables du serveur : une cle « system.server.game.module.&lt;nom&gt; » par module dans
 * game.config.properties. Cle absente ou illisible = module actif. Lu une seule fois, au demarrage.
 */
public final class Modules {
    private static final String PREFIX = "system.server.game.module.";

    public static boolean ARCHIMONSTRES = true, DROPS = true, ETOILES = true, MAITRE = true,
            FORGEMAGIE = true, TROUSSEAU = true, AUTOPILOTE = true, COFFRE = true, HEROS = true, XPPALIER = true, XPMETIERS = true, RECOLTE = true, PARCHEMINS = true, ZONEDEGATS = true, SORTSABRAK = true, ANIMATIONS = true, FMFENETRE = true, APPARAT = true, RACCOURCIS = true, CLASSEUR = true, TIERS = true, AURA = true, FAMILLES = true, AURA_TIER1 = false, PNJ = true, OBJETS = true, DONJONS = true, CARTES = true;

    private Modules() {
    }

    public static void load(Properties properties) {
        ARCHIMONSTRES = active(properties, "archimonstres");
        DROPS = active(properties, "drops");
        ETOILES = active(properties, "etoiles");
        MAITRE = active(properties, "maitre");
        FORGEMAGIE = active(properties, "forgemagie");
        TROUSSEAU = active(properties, "trousseau");
        AUTOPILOTE = active(properties, "autopilote");
        HEROS = active(properties, "heros");
        COFFRE = active(properties, "coffre");
        PARCHEMINS = active(properties, "parchemins");
        RECOLTE = active(properties, "recolte");
        XPMETIERS = active(properties, "xpmetiers");
        XPPALIER = active(properties, "xppalier");
        ZONEDEGATS = active(properties, "zonedegats");
        SORTSABRAK = active(properties, "sortsabrak");
        ANIMATIONS = active(properties, "animations");
        FMFENETRE = active(properties, "fmfenetre");
        APPARAT = active(properties, "apparat");
        RACCOURCIS = active(properties, "raccourcis");
        CLASSEUR = active(properties, "classeur");
        TIERS = active(properties, "tiers");
        FAMILLES = active(properties, "familles");
        PNJ = active(properties, "pnj");
        OBJETS = active(properties, "objets");
        CARTES = active(properties, "cartes");
        AURA = active(properties, "aura");
        AURA_TIER1 = active(properties, "aura.tier1", false);
        DutyFree.charger(active(properties, "dutyfree", false));
        Mj.load(properties);
        int salles = Donjons.DEFAUT;
        try {
            salles = Integer.parseInt(properties.getProperty(PREFIX + "donjons.salles", "" + salles).trim());
        } catch (NumberFormatException ignored) {
            // valeur illisible : reglage par defaut
        }
        Donjons.regler(active(properties, "donjons"), salles);
        try {
            double chance = Double.parseDouble(properties.getProperty(PREFIX + "tiers.chance", "10").trim().replace(',', '.'));
            if (chance >= 0) Tiers.CHANCE = Math.min(100, chance);
        } catch (NumberFormatException ignored) {
            // valeur illisible : 10 %
        }
    }

    static boolean active(Properties properties, String name) {
        return active(properties, name, true);
    }

    static boolean active(Properties properties, String name, boolean absent) {
        String value = properties.getProperty(PREFIX + name);
        if (value == null) return absent;
        switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "false":
            case "0":
            case "non":
            case "no":
            case "off":
                return false;
            default:
                return true;
        }
    }
}
