package org.starloco.locos.module;

import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Config;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.ObjectTemplate;

import java.util.Set;

/**
 * Butin du module « drops » : table module_drops (migration SQL) a la place de la table drops, sans palier de
 * prospection. La table drops d'origine n'est jamais modifiee : module coupe ou migration absente, elle resert.
 */
public final class Butin {
    public static final String TABLE = "module_drops";
    /** Vrai quand module_drops a bien ete chargee. */
    private static volatile boolean loaded = false;

    /**
     * Meme regle que MenuCatalog : ces objets n'existent que par un mecanisme du jeu et cassent l'inventaire.
     * Exception : un personnage suiveur (type 32) n'entre jamais dans l'inventaire, Fight le fait suivre le joueur.
     */
    private static final Set<Integer> BLOCKED_TYPES = Set.of(
            Constant.ITEM_TYPE_BENEDICTION, Constant.ITEM_TYPE_MALEDICTION, Constant.ITEM_TYPE_RP_BUFF,
            Constant.ITEM_TYPE_CERTIFICAT_CHANIL,
            Constant.ITEM_TYPE_PIERRE_AME_PLEINE, Constant.ITEM_TYPE_FANTOME_FAMILIER, 124, 125);
    private static final int FRAGMENT = 8378;

    private Butin() {
    }

    public static void setLoaded(boolean value) {
        loaded = value;
    }

    /** Prospection demandee pour un butin : aucune avec le module. */
    public static double threshold() {
        return loaded ? 0 : Config.rateProspectThreshold;
    }

    /**
     * Effets mal ecrits en base (effet vide au milieu, ou moins de quatre champs, comme « 3d7#-1 ») : un tel objet
     * dans l'inventaire peut empecher le personnage de se reconnecter. Couvre les 82 objets que le menu refuse.
     */
    static boolean malformed(String effects) {
        if (effects == null || effects.isEmpty()) return false;
        for (String effect : effects.split(","))
            if (effect.split("#", -1).length < 4) return true;
        return false;
    }

    /** Coiffe, cape ou bouclier sans aucune stat : effets 983 (non echangeable) et 724 (titre) seulement, ou rien. */
    static boolean decorative(ObjectTemplate template, int type) {
        if (type != Constant.ITEM_TYPE_COIFFE && type != Constant.ITEM_TYPE_CAPE && type != Constant.ITEM_TYPE_BOUCLIER) return false;
        for (String effect : template.getStrTemplate().split(","))
            if (!effect.isEmpty() && !effect.startsWith("3d7#") && !effect.startsWith("2d4#")) return false;
        return true;
    }

    /** Faux pour un objet que ce module ne doit jamais donner. */
    public static boolean allowed(ObjectTemplate template) {
        if (template == null) return false;
        if (malformed(template.getStrTemplate())) return false;
        int type = template.getType();
        if (decorative(template, type)) return false;
        if (BLOCKED_TYPES.contains(type) || template.getId() == FRAGMENT) return false;
        if (type == Constant.ITEM_TYPE_FAMILIER) return World.world.getPets(template.getId()) != null;
        if (type == Constant.ITEM_TYPE_OBJET_ELEVAGE) return !template.getStrTemplate().isEmpty();
        if (type == Constant.ITEM_TYPE_CERTIF_MONTURE)
            return template.getId() == 7806 || Constant.getMountColorByParchoTemplate(template.getId()) >= 1;
        return true;
    }
}
