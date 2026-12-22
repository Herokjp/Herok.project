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
            FORGEMAGIE = true, TROUSSEAU = true, FMFENETRE = true, APPARAT = true, RACCOURCIS = true, CLASSEUR = true;

    private Modules() {
    }

    public static void load(Properties properties) {
        ARCHIMONSTRES = active(properties, "archimonstres");
        DROPS = active(properties, "drops");
        ETOILES = active(properties, "etoiles");
        MAITRE = active(properties, "maitre");
        FORGEMAGIE = active(properties, "forgemagie");
        TROUSSEAU = active(properties, "trousseau");
        FMFENETRE = active(properties, "fmfenetre");
        APPARAT = active(properties, "apparat");
        RACCOURCIS = active(properties, "raccourcis");
        CLASSEUR = active(properties, "classeur");
    }

    static boolean active(Properties properties, String name) {
        String value = properties.getProperty(PREFIX + name);
        if (value == null) return true;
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
