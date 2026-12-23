package org.starloco.locos.module;

import org.starloco.locos.kernel.Config;

/** XP des metiers x3 sur ce qu'on gagne en travaillant (recolte, craft, forgemagie, concassage). */
public final class XpMetiers {
    private XpMetiers() {
    }

    /** Pour les gains qui comptent deja rateJob (ateliers). */
    public static int gain(int xp) {
        return Modules.XPMETIERS ? (int) Math.min(Integer.MAX_VALUE, xp * 3L) : xp;
    }

    /** Recolte : les scripts Lua n'appliquaient pas rateJob. */
    public static int recolte(int xp) {
        return Modules.XPMETIERS ? gain((int) Math.min(Integer.MAX_VALUE, (long) xp * Config.rateJob)) : xp;
    }
}
