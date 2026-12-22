package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.fight.Fight;
import org.starloco.locos.fight.Fighter;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.util.TimerWaiter;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Combats sans animation de sort et / ou de mort, reglage par personnage. Seul ce qui est envoye a CE
 * personnage change (client 1.41.9 non modifie) :
 * <ul>
 * <li>sort (GA 300) : numero d'animation « -1 », que le client traite comme « rien a dessiner » ;</li>
 * <li>coup d'arme (GA 303) : pas de champ pour l'animation, le paquet n'est pas envoye ;</li>
 * <li>mort (GA 103) : le client attend toujours 1,5 s. Le paquet est remplace par un GTM (la liste des
 * combattants envoyee a chaque tour), place dans la file des animations par un GA 999 : le mort y est retire
 * tout de suite de la carte.</li>
 * </ul>
 * Les pauses du serveur ne sont raccourcies que si tous les personnages qui recoivent le combat ont coupe
 * les animations de sort.
 */
public final class Animations {
    private static final int FAST_PAUSE = 250;
    /** Filet pour les morts que rien ne suit (piege, glyphe) : en temps normal le GA 102 arrive aussitot. */
    private static final int FLUSH_DELAY = 150;
    private static Path file = Paths.get("animations.properties");
    private static Properties settings;

    private static final class State {
        /** Personnages a qui il reste a envoyer le GTM qui retire un mort. */
        final Set<Integer> pending = new HashSet<>();
        /** Morts qui portaient quelqu'un : le client doit les traiter lui-meme (GA 103). */
        final Set<Integer> carriers = new HashSet<>();
        /** Quelque chose se deplace a l'ecran : la prochaine pause des monstres garde sa duree. */
        boolean moved;
    }

    private static final Map<Fight, State> STATES = new WeakHashMap<>();

    private Animations() {
    }

    // ---------- reglages ----------

    private static synchronized Properties settings() {
        if (settings == null) {
            settings = new Properties();
            if (Files.exists(file)) {
                try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    settings.load(reader);
                } catch (IOException | IllegalArgumentException e) {
                    System.out.println("Module animations : " + file + " illisible (" + e.getMessage() + ")");
                }
            }
        }
        return settings;
    }

    /** Vrai si les animations de sort (ou de mort) sont coupees pour ce personnage. */
    public static synchronized boolean off(int playerId, boolean death) {
        return Modules.ANIMATIONS && settings().getProperty(playerId + (death ? ".morts" : ".sorts")) != null;
    }

    /** Enregistre le reglage ; faux si le fichier n'a pas pu etre ecrit (il vaut alors jusqu'au redemarrage). */
    public static synchronized boolean set(int playerId, boolean death, boolean animated) {
        String key = playerId + (death ? ".morts" : ".sorts");
        if (animated) settings().remove(key);
        else settings().setProperty(key, "off");
        try {
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                settings().store(writer, "Personnages dont les animations de combat sont coupees");
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (IOException e) {
            System.out.println("Module animations : " + file + " non enregistre (" + e.getMessage() + ")");
            return false;
        }
    }

    static synchronized void useFile(Path other) {
        file = other;
        settings = null;
    }

    public static boolean handle(Player player, String message) {
        if (!Modules.ANIMATIONS) return false;
        String[] words = message.trim().toLowerCase(Locale.FRENCH).split("\\s+");
        if (!words[0].equals(".anim") && !words[0].equals(".anims")) return false;
        if (words.length == 1) {
            player.sendMessage(describe(player.getId()) + " Pour changer : .anim sorts on|off, .anim morts on|off.");
            return true;
        }
        if (words.length != 3 || !(words[1].equals("sorts") || words[1].equals("morts"))
                || !(words[2].equals("on") || words[2].equals("off"))) {
            player.sendMessage("Commande : .anim sorts on|off, .anim morts on|off, ou .anim pour voir le réglage.");
            return true;
        }
        boolean saved = set(player.getId(), words[1].equals("morts"), words[2].equals("on"));
        player.sendMessage(describe(player.getId()) + (saved ? "" : " (non enregistré : valable jusqu'au redémarrage)"));
        return true;
    }

    private static String describe(int playerId) {
        return "Animations en combat : sorts " + (off(playerId, false) ? "coupées" : "affichées")
                + ", morts " + (off(playerId, true) ? "coupées" : "affichées") + ".";
    }

    // ---------- paquets ----------

    /** « GA;300;lanceur;sort,case,image,niveau,type,animation,devant » : animation remplacee par -1. */
    static String silentSpell(String packet) {
        String[] parts = packet.split(";", -1);
        if (parts.length != 4) return packet;
        String[] values = parts[3].split(",", -1);
        if (values.length < 6 || values[5].equals("-2")) return packet;
        values[5] = "-1";
        parts[3] = String.join(",", values);
        return String.join(";", parts);
    }

    /** Numero d'action d'un paquet « GAn;action;... », ou -1. */
    static int action(String packet) {
        if (!packet.startsWith("GA")) return -1;
        int from = packet.indexOf(';') + 1, to = packet.indexOf(';', from);
        if (from == 0 || to < 0) return -1;
        try {
            return Integer.parseInt(packet.substring(from, to));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Appele a la place de l'envoi direct pour chaque paquet de combat et chaque destinataire. */
    public static void send(Fight fight, Player player, String packet) {
        if (!Modules.ANIMATIONS) {
            SocketManager.send(player, packet);
            return;
        }
        int action = action(packet);
        if (action == 1 || action == 5 || action == 50 || action == 51 || action == 306) state(fight).moved = true;
        else if (packet.startsWith("GTS")) state(fight).moved = false;

        if (action == 300 && off(player.getId(), false)) packet = silentSpell(packet);
        else if (action == 303 && off(player.getId(), false)) return;
        else if (action == 103 && off(player.getId(), true) && removeQuietly(fight, player, packet)) return;

        if (packet.startsWith("GTM")) forget(fight, player.getId());
        SocketManager.send(player, packet);
        if (action == 102) flush(fight, player);
    }

    /** Vrai si le GA 103 est remplace ; faux s'il doit partir tel quel. */
    private static boolean removeQuietly(Fight fight, Player player, String packet) {
        int id;
        try {
            id = Integer.parseInt(packet.substring(packet.lastIndexOf(';') + 1));
        } catch (NumberFormatException e) {
            return false;
        }
        Fighter dead = null;
        for (Fighter fighter : fight.getFighters(3))
            if (fighter.getId() == id) dead = fighter;
        Fighter current = fight.getFighterByGameOrder();
        // Le joueur lui-meme, le combattant dont c'est le tour (sa file d'animations est en cours), ses propres
        // invocations (compteur du client) et les porteurs / portes gardent le GA 103 normal.
        if (dead == null || current == null || id == player.getId() || current.getId() == id
                || (dead.getInvocator() != null && dead.getInvocator().getId() == player.getId())
                || dead.haveState(Constant.ETAT_PORTE) || dead.getHoldedBy() != null)
            return false;
        synchronized (STATES) {
            State state = state(fight);
            if (state.carriers.contains(id)) return false;
            state.pending.add(player.getId());
        }
        // Dernier mort de son camp : rien ne suivra, et la fin du combat arrive tout de suite.
        if (wiped(fight, dead.getTeam())) flush(fight, player);
        else TimerWaiter.addNext(() -> flush(fight, player), FLUSH_DELAY, TimeUnit.MILLISECONDS);
        return true;
    }

    private static boolean wiped(Fight fight, int team) {
        for (Fighter fighter : fight.getFighters(3))
            if (fighter.getTeam() == team && !fighter.isInvocation() && !fighter.isDead()) return false;
        return true;
    }

    private static void flush(Fight fight, Player player) {
        synchronized (STATES) {
            State state = STATES.get(fight);
            if (state == null || !state.pending.remove(player.getId())) return;
        }
        Fighter current = fight.getFighterByGameOrder();
        if (current == null) return;
        // GA 999 : le client execute le paquet joint a son tour dans la file des animations, donc apres les
        // degats et les deplacements deja envoyes.
        SocketManager.send(player, "GA;999;" + current.getId() + ";" + turnMiddle(fight, current));
    }

    /** Comme GAME_SEND_GTM_PACKET_TO_FIGHT, avec les PA et PM restants de celui qui joue. */
    private static String turnMiddle(Fight fight, Fighter current) {
        StringBuilder packet = new StringBuilder("GTM");
        for (Fighter fighter : fight.getFighters(3)) {
            packet.append('|').append(fighter.getId()).append(';');
            if (fighter.isDead() || fighter.getCell() == null) {
                packet.append('1');
                continue;
            }
            boolean playing = fighter == current;
            packet.append("0;").append(fighter.getPdv()).append(';')
                    .append(playing ? fight.getCurFighterPa() : fighter.getPa()).append(';')
                    .append(playing ? fight.getCurFighterPm() : fighter.getPm()).append(';')
                    .append(fighter.isHidden() ? "-1" : String.valueOf(fighter.getCell().getId()))
                    .append(";;").append(fighter.getPdvMax());
        }
        return packet.toString();
    }

    private static State state(Fight fight) {
        synchronized (STATES) {
            return STATES.computeIfAbsent(fight, key -> new State());
        }
    }

    private static void forget(Fight fight, int playerId) {
        synchronized (STATES) {
            State state = STATES.get(fight);
            if (state != null) state.pending.remove(playerId);
        }
    }

    /** A appeler quand un porteur meurt, avant que le serveur oublie qu'il portait quelqu'un. */
    public static void carrierDied(Fight fight, Fighter carrier) {
        synchronized (STATES) {
            state(fight).carriers.add(carrier.getId());
        }
    }

    // ---------- pauses du serveur ----------

    private static boolean fast(Fight fight) {
        if (!Modules.ANIMATIONS || fight == null) return false;
        boolean anyone = false;
        for (Fighter fighter : fight.getFighters(3)) {
            Player player = fighter.getPlayer();
            if (player == null || fighter.isInvocation() || fighter.hasLeft() || !player.isOnline()) continue;
            if (!off(player.getId(), false)) return false;
            anyone = true;
        }
        for (Player viewer : fight.getViewers())
            if (viewer != null && viewer.isOnline() && !off(viewer.getId(), false)) return false;
        return anyone;
    }

    /** Pause calee sur la duree d'une animation de sort. */
    public static int pause(Fight fight, int millis) {
        return fast(fight) ? Math.min(millis, FAST_PAUSE) : millis;
    }

    /** Pause d'une IA : gardee entiere si quelque chose vient de se deplacer. */
    public static int aiPause(Fight fight, int millis) {
        if (!fast(fight)) return millis;
        State state = state(fight);
        boolean moved = state.moved;
        state.moved = false;
        return moved ? millis : Math.min(millis, FAST_PAUSE);
    }
}
