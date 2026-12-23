package org.starloco.locos.module;

import org.starloco.locos.client.Account;
import org.starloco.locos.client.Player;
import org.starloco.locos.client.other.Party;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.login.PlayerData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Commandes .coffre, .heros, .connecter Nom, .deconnecter Nom|tous, .jouer [Nom] et .passer Nom. */
public final class CommandesHeros {
    private CommandesHeros() {
    }

    public static boolean handle(Player player, String message) {
        String[] words = message.substring(1).trim().split("\\s+", 2);
        String name = words.length > 1 ? words[1].trim() : "", answer;
        String command = words[0].toLowerCase();
        if (command.equals("coffre")) {
            if (!Modules.COFFRE) return false;
            answer = CoffrePartage.open(player);
        } else if (!Modules.HEROS) return false;
        else switch (command) {
            case "heros":
                answer = list(player);
                break;
            case "connecter":
                answer = Heros.connect(player, name);
                break;
            case "deconnecter":
                answer = Heros.disconnect(player, name.isEmpty() ? "tous" : name);
                break;
            case "jouer":
                answer = Heros.play(player, name);
                break;
            case "passer":
                answer = pass(player, name);
                break;
            case "maitre":
            case "maître":
            case "master":
            case "maestro":
                // Avec des heros, le mode maitre est deja actif : le couper les laisserait sur place.
                if (player.equipe == null) return false;
                Heros.regroup(player.equipe);
                answer = "Tes héros te suivent déjà et te donnent leur butin.";
                break;
            default:
                return false;
        }
        if (answer != null) player.sendMessage(answer);
        return true;
    }

    private static String list(Player player) {
        List<Player> team = Heros.members(player);
        String others = DatabaseManager.get(PlayerData.class).knownCharacters(player.getAccount()).stream()
                .filter(known -> team.stream().noneMatch(member -> member.getId() == known.id))
                .map(known -> known.name + " (" + known.level + ")").collect(Collectors.joining(", "));
        return "<b>Dans cette fenêtre</b> : " + team.stream().map(member -> member.getName() + (member == player ? " (joué)" : "")
                        + (passes(member) ? " (passe ses tours)" : "")).collect(Collectors.joining(", "))
                + "\n<b>Peuvent venir</b> : " + (others.isEmpty() ? "personne" : others)
                + "\n.connecter Nom, .deconnecter Nom (ou tous), .jouer Nom, .passer Nom, .coffre";
    }

    /** Rubrique « Heros » du menu web. */
    public static Map<String, Object> menu(Player player) {
        List<Object> team = new ArrayList<>(), others = new ArrayList<>();
        if (player != null && Modules.HEROS) {
            List<Player> members = Heros.members(player);
            for (Player member : members)
                team.add(Map.of("nom", member.getName(), "niveau", member.getLevel(), "joue", member == player, "passe", passes(member)));
            for (PlayerData.Known known : DatabaseManager.get(PlayerData.class).knownCharacters(player.getAccount()))
                if (members.stream().noneMatch(member -> member.getId() == known.id))
                    others.add(Map.of("nom", known.name, "niveau", known.level));
        }
        return Map.of("heros", Modules.HEROS, "equipe", team, "autres", others, "coffre", Modules.COFFRE,
                "comptePris", player == null ? 0 : player.getAccount().getPlayers().size(), "compteMax", Account.MAX_PLAYERS,
                "placement", player != null && Heros.isPlacing(player));
    }

    /** Creation depuis le menu, sur le compte du personnage joue. {refus, reponse} : l'un des deux est null. */
    public static String[] create(Player player, String name, int breed, int sex, int[] colors, boolean call) {
        if (!Modules.HEROS) return new String[]{"Le mode héros est désactivé.", null};
        Account.CreationRefusal refusal = player.getAccount().createPlayer(name, sex, breed, colors[0], colors[1], colors[2]);
        if (refusal != null) switch (refusal) {
            case NAME_INVALID:
                return new String[]{"Ce nom n'est pas accepté : 3 à 20 lettres sans accent, tirets possibles au milieu, pas trois fois la même lettre de suite.", null};
            case NAME_TAKEN:
                return new String[]{"Le nom " + name + " est déjà pris. Choisis-en un autre.", null};
            case FULL:
                return new String[]{"Ce compte a déjà " + Account.MAX_PLAYERS + " personnages, le maximum. Supprimes-en un depuis l'écran de choix, ou utilise un autre compte.", null};
            default:
                return new String[]{"Le personnage n'a pas pu être créé. Rien n'a été enregistré.", null};
        }
        if (!call) return new String[]{null, name + " est créé."};
        int before = Heros.members(player).size();
        String answer = Heros.connect(player, name);
        return new String[]{null, Heros.members(player).size() > before ? name + " est créé et te suit." : name + " est créé, mais pas appelé. " + answer};
    }

    /** {refus, reponse} : l'un des deux est null. */
    public static String[] menuAction(Player player, String action, String name) {
        String answer;
        if (action.equals("coffre") && Modules.COFFRE) {
            answer = CoffrePartage.open(player);
            return new String[]{answer, "Coffre ouvert dans le jeu."};
        }
        if (!Modules.HEROS) return new String[]{"Le mode héros est désactivé.", null};
        int before = Heros.members(player).size();
        switch (action) {
            case "connecter":
                answer = Heros.connect(player, name);
                return Heros.members(player).size() > before ? new String[]{null, answer} : new String[]{answer, null};
            case "deconnecter":
                answer = Heros.disconnect(player, name);
                return Heros.members(player).size() < before ? new String[]{null, answer} : new String[]{answer, null};
            case "jouer":
                return new String[]{Heros.play(player, name), "Tu joues maintenant " + name + "."};
            case "placer":
                if (!Heros.isPlacing(player)) return new String[]{"Le placement est terminé.", null};
                return new String[]{Heros.play(player, name), "Clique sur la case de départ de " + name + "."};
            case "passer":
                return new String[]{null, pass(player, name)};
            default:
                return new String[]{"Action inconnue.", null};
        }
    }

    private static Party.MasterOption option(Player member) {
        Party party = member.getParty();
        return party == null || party.getMaster() == null ? null : party.getOptionByPlayer(member);
    }

    private static boolean passes(Player member) {
        Party.MasterOption option = option(member);
        return option != null && option.passAuto();
    }

    private static String pass(Player player, String name) {
        Player hero = player.equipe == null ? null : Heros.find(player.equipe, name);
        Party.MasterOption option = hero == null ? null : option(hero);
        if (option == null) return "Aucun héros connecté ne s'appelle « " + name + " ».";
        option.togglePass();
        return hero.getName() + (option.passAuto() ? " passera ses tours tout seul." : " jouera de nouveau ses tours.");
    }
}
