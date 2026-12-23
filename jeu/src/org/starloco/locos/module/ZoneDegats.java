package org.starloco.locos.module;

import org.starloco.locos.area.map.GameCase;
import org.starloco.locos.area.map.GameMap;
import org.starloco.locos.common.PathFinding;

/**
 * Degats directs des sorts de zone (effets 96 a 100) : -10 % par case entre le centre de la zone et la cible.
 * Ne concerne ni les armes, ni les poisons, ni les vols de vie, ni les degats en % de vie.
 */
public final class ZoneDegats {
    private ZoneDegats() {
    }

    /**
     * Centre a retenir pour un effet de sort, ou null si l'effet ne doit pas etre reduit : module coupe,
     * zone d'une seule case (forme « P » ou taille 0), ou effet reserve au lanceur (drapeau 32).
     */
    public static GameCase centre(String zones, int position, int cibles, GameCase centre) {
        if (!Modules.ZONEDEGATS || ((cibles >> 5) & 1) == 1) return null;
        if (zones == null || zones.length() < position + 2) return null;
        char forme = zones.charAt(position), taille = zones.charAt(position + 1);
        return forme == 'P' || taille == 'a' ? null : centre;
    }

    public static int reduire(int degats, int distance) {
        if (degats <= 0 || distance <= 0) return degats;
        return (int) Math.round(degats * Math.max(0.0, 1.0 - 0.10 * distance));
    }

    /** « visee » = case de la cible d'origine, avant un sacrifice ou un renvoi de sort. */
    public static int reduire(GameMap map, GameCase centre, GameCase visee, int degats) {
        if (centre == null || visee == null || centre.getId() == visee.getId()) return degats;
        return reduire(degats, PathFinding.getDistanceBetween(map, centre.getId(), visee.getId()));
    }
}
