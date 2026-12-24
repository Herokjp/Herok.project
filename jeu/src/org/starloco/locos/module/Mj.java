package org.starloco.locos.module;

import org.starloco.locos.client.Account;
import org.starloco.locos.client.Player;
import org.starloco.locos.command.administration.Group;

import java.util.Arrays;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Qui a droit au menu Admin : les comptes de « system.server.game.mj.comptes » (noms separes par des virgules, lus au
 * demarrage), et les personnages qui ont deja un groupe d'administrateur. Etre un compte MJ ne donne aucun groupe :
 * ni console, ni effet de bord en jeu.
 */
public final class Mj {
    private static volatile Set<String> comptes = Set.of();

    private Mj() {
    }

    static void load(Properties properties) {
        comptes = Arrays.stream(properties.getProperty("system.server.game.mj.comptes", "").split(","))
                .map(Mj::normal).filter(nom -> !nom.isEmpty()).collect(Collectors.toUnmodifiableSet());
    }

    private static String normal(String nom) {
        return nom.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean compte(Account account) {
        return account != null && comptes.contains(normal(account.getName()));
    }

    /** Groupe d'administrateur du personnage : console, teleportation par la carte du monde. */
    public static boolean groupe(Player player) {
        Group group = player.getGroup();
        return group != null && !group.isPlayer();
    }

    /**
     * Droit d'administrer depuis la fenetre qui joue ce personnage. Avec des heros, c'est le personnage choisi a la
     * connexion qui compte : un heros n'apporte pas ses droits a la fenetre d'un autre compte, et ne les lui retire pas.
     */
    public static boolean est(Player player) {
        Heros.Equipe equipe = player.equipe;
        Player maitre = equipe == null ? player : equipe.principal;
        return compte(maitre.getAccount()) || groupe(maitre);
    }
}
