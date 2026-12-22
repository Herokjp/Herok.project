package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.client.other.Party;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.login.PlayerData;

import java.util.List;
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
