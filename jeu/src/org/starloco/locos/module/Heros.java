package org.starloco.locos.module;

import org.starloco.locos.area.map.GameMap;
import org.starloco.locos.client.Account;
import org.starloco.locos.client.Player;
import org.starloco.locos.client.other.Party;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.login.AccountData;
import org.starloco.locos.database.data.login.MountData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.fight.Fight;
import org.starloco.locos.fight.Fighter;
import org.starloco.locos.fight.spells.LaunchedSpell;
import org.starloco.locos.game.GameClient;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.util.TimerWaiter;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

/**
 * Mode heros : plusieurs personnages du joueur derriere une seule fenetre du jeu.
 * <p>
 * Chaque personnage a son GameClient. Un seul est relie a la fenetre (« joue ») ; les autres ont un client muet
 * ({@link SansFenetre}). Changer de personnage, c'est donner la fenetre a un autre : le client recoit le paquet
 * « personnage choisi » (ASK), le meme qu'a la connexion, et tout ce qu'il envoie ensuite vaut pour ce personnage.
 * Aucun mot de passe : un heros est sur le compte de la fenetre, ou sur un compte deja joue depuis ce PC.
 */
public final class Heros {
    private static final int MAX = 8; // un groupe et une equipe de combat

    private Heros() {
    }

    /** Une fenetre du jeu et ses personnages. */
    public static final class Equipe {
        /** Personnage choisi a la connexion : la fenetre appartient a son compte. */
        final Player principal;
        /** Principal puis heros, dans l'ordre d'arrivee. */
        final List<Player> membres = new CopyOnWriteArrayList<>();
        /** Personnage que les autres suivent hors combat, et a qui la fenetre revient apres un combat. */
        volatile Player meneur;
        volatile Player joue;
        /** null : le joueur est deconnecte en plein combat, les heros passent leur tour. */
        volatile GameClient fenetre;
        /** Demandes « GC1 » a ignorer : le client en envoie une apres chaque ASK. */
        private int ignored;
        private volatile long shownAt;
        private volatile boolean leaving;
        /** Derniere case de placement cliquee, pour ignorer un double clic. */
        private int placedCell = -1;

        Equipe(Player principal) {
            this.principal = this.meneur = this.joue = principal;
            this.fenetre = principal.getGameClient();
            this.membres.add(principal);
        }

        private Party party() {
            return meneur.getParty();
        }
    }

    /** Client d'un personnage sans fenetre : tout ce qui lui est envoye est perdu, sauf ce qui demande une reponse. */
    static final class SansFenetre extends GameClient {
        /** Vrai : le heros s'en va, plus aucun deplacement automatique. Protege par le verrou de ce client. */
        private boolean closed;

        SansFenetre(Player player) {
            super(new org.apache.mina.core.session.DummySession());
            attach(player);
        }

        @Override
        public void send(String packet) {
            // Fin ou abandon d'un combat : le client demanderait a revenir sur la carte.
            if (packet.startsWith("GE") || packet.equals("GV")) TimerWaiter.addNext(() -> backToMap(this), 500);
        }

        @Override
        public void kick() {
        }

        @Override
        public void disconnect() {
        }
    }

    public static boolean isHeadless(Player player) {
        return player != null && player.heroClient instanceof SansFenetre;
    }

    // region Connecter, deconnecter

    /** Connecte un personnage derriere la fenetre de « player ». Renvoie le message a afficher. */
    static synchronized String connect(Player player, String name) {
        if (name.isEmpty()) return "Écris .connecter suivi du nom du personnage.";
        Equipe team = player.equipe;
        if (team != null && team.membres.stream().anyMatch(p -> p.getName().equalsIgnoreCase(name))) return name + " est déjà dans ton équipe.";
        if (team != null && team.membres.size() >= MAX) return MAX + " personnages au maximum, toi compris.";
        String refusal = busy(player);
        if (refusal != null) return refusal;
        if (player.cantTP()) return "Impossible d'appeler un héros sur cette carte.";

        Player hero = World.world.getPlayerByName(name);
        if (hero == null) {
            PlayerData.Known known = DatabaseManager.get(PlayerData.class).knownCharacters(player.getAccount()).stream()
                    .filter(k -> k.name.equalsIgnoreCase(name)).findFirst().orElse(null);
            if (known != null && World.world.ensureAccountLoaded(known.account) != null) hero = World.world.getPlayerByName(name);
        }
        if (hero == null) return "Aucun personnage nommé " + name + " parmi les comptes déjà joués depuis ce PC.";
        if (hero == player) return "C'est déjà toi.";
        Account account = hero.getAccount();
        boolean sameAccount = account.getId() == player.getAccID();
        if (!sameAccount && (account.getLastIP() == null || !account.getLastIP().equals(player.getAccount().getCurrentIp())))
            return hero.getName() + " est sur un compte jamais joué depuis ce PC : connecte-le une fois normalement.";
        if (account.isBanned()) return "Le compte de " + hero.getName() + " est banni.";
        if (hero.equipe != null || hero.isOnline() || !sameAccount && account.getGameClient() != null)
            return "Le compte de " + hero.getName() + " est déjà connecté dans une autre fenêtre.";
        if (hero.getFight() != null) return hero.getName() + " est encore dans un combat.";
        if (hero.isDead() != 0 || hero.getEnergy() <= 0) return hero.getName() + " est mort : connecte-le normalement pour le ranimer.";
        if (hero.isInPrison()) return hero.getName() + " est en prison.";
        Party party = player.getParty();
        if (party != null && party.getPlayers().size() >= MAX) return "Ton groupe est complet.";
        if (party != null && !party.isChief(player.getId())) return "Il faut être le chef de ton groupe pour y appeler un héros.";

        if (team == null) {
            team = new Equipe(player);
            player.equipe = team;
        }
        hero.equipe = team;
        hero.heroClient = new SansFenetre(hero);
        team.membres.add(hero);
        if (!sameAccount) account.setCurrentIp(player.getAccount().getCurrentIp());
        try {
            hero.OnJoinGame();
            // Le compte d'un heros n'est pas « en jeu » : le joueur doit pouvoir s'y connecter dans une vraie fenetre.
            if (!sameAccount) DatabaseManager.get(AccountData.class).setLogged(account.getId(), 0);
            hero.setCurMap(player.getCurMap());
            hero.setCurCell(player.getCurCell());
            hero.sendGameCreate();
            group(team);
        } catch (RuntimeException e) {
            e.printStackTrace();
            release(hero);
            return hero.getName() + " n'a pas pu être connecté.";
        }
        return hero.getName() + " est connecté et te suit.";
    }

    /** « tous » ou le nom d'un heros. */
    static synchronized String disconnect(Player player, String name) {
        Equipe team = player.equipe;
        if (team == null) return "Tu n'as aucun héros connecté.";
        if (player.getFight() != null) return "Impossible en combat.";
        if (name.equalsIgnoreCase("tous") || name.equalsIgnoreCase(team.principal.getName())) {
            String refusal = team.joue == team.principal ? null : play(player, team.principal.getName());
            if (team.joue != team.principal) return refusal;
            dissolve(team);
            return "Tous tes héros sont déconnectés.";
        }
        Player hero = find(team, name);
        if (hero == null) return "Aucun héros connecté ne s'appelle « " + name + " ».";
        if (hero == team.joue) {
            String refusal = play(player, team.principal.getName());
            if (team.joue == hero) return refusal;
        }
        if (hero.getFight() != null) return hero.getName() + " est en combat.";
        release(hero);
        if (team.membres.size() == 1) dissolve(team);
        return hero.getName() + " est déconnecté.";
    }

    static Player find(Equipe team, String name) {
        for (Player member : team.membres) if (member.getName().equalsIgnoreCase(name)) return member;
        return null;
    }

    private static String busy(Player player) {
        if (player.getFight() != null) return "Impossible en combat.";
        if (player.isInPrison() || player.isGhost() || player.isDead() != 0) return "Impossible maintenant.";
        if (player.getExchangeAction() != null || player.isAway() || player.getDoAction()) return "Ferme d'abord la fenêtre ouverte.";
        GameClient client = player.getGameClient();
        if (client == null || client.isWalking()) return "Attends d'être arrêté.";
        return null;
    }

    /** Tous les membres dans le groupe du meneur, qui en est le chef et le maitre. */
    private static void group(Equipe team) {
        Player leader = team.meneur;
        for (Player member : team.membres) {
            if (member == leader || member.getParty() != null && member.getParty() == leader.getParty()) continue;
            if (member.getParty() != null) member.getParty().leave(member);
            Party party = leader.getParty();
            if (party == null) {
                party = new Party(leader, member);
                leader.setParty(party);
                member.setParty(party);
                welcome(leader, party);
            } else if (party.getPlayers().size() < MAX) {
                SocketManager.GAME_SEND_PM_ADD_PACKET_TO_GROUP(party, member);
                party.addPlayer(member);
                member.setParty(party);
            }
        }
        lead(team);
    }

    static void regroup(Equipe team) {
        if (team.meneur.getFight() != null) return;
        group(team);
        follow(team.meneur);
    }

    private static void welcome(Player player, Party party) {
        SocketManager.GAME_SEND_GROUP_CREATE(player.getGameClient(), party);
        SocketManager.GAME_SEND_PL_PACKET(player.getGameClient(), party);
        SocketManager.GAME_SEND_ALL_PM_ADD_PACKET(player.getGameClient(), party);
    }

    private static void lead(Equipe team) {
        Party party = team.party();
        if (party == null) return;
        party.setChief(team.meneur);
        party.setMaster(team.meneur);
        for (Player member : party.getPlayers()) member.send("PL" + team.meneur.getId());
    }

    /** Un heros s'en va : meme chose que la deconnexion d'un compte, sans toucher au compte (il peut servir au principal). */
    private static void release(Player hero) {
        Equipe team = hero.equipe;
        if (hero.getFight() != null) hero.getFight().leftFight(hero, null);
        // Un retour sur la carte en cours se termine d'abord ; les suivants sont annules.
        GameClient silent = hero.heroClient;
        if (silent instanceof SansFenetre) synchronized (silent) {
            ((SansFenetre) silent).closed = true;
        }
        if (hero.getExchangeAction() != null) GameClient.leaveExchange(hero);
        if (hero.getParty() != null) hero.getParty().leave(hero);
        if (hero.getMount() != null) DatabaseManager.get(MountData.class).update(hero.getMount());
        hero.resetVars();
        if (hero.getCurCell() != null) hero.getCurCell().removePlayer(hero);
        if (hero.getCurMap() != null) SocketManager.GAME_SEND_ERASE_ON_MAP_TO_MAP(hero.getCurMap(), hero.getId());
        hero.setOnline(false);
        team.membres.remove(hero);
        hero.heroClient = null;
        hero.equipe = null;
        Account account = hero.getAccount();
        if (account.getGameClient() == null) {
            account.setCurrentIp("");
            DatabaseManager.get(AccountData.class).update(account);
        }
        DatabaseManager.get(PlayerData.class).updateLogged(hero.getId(), 0);
        DatabaseManager.get(PlayerData.class).update(hero);
    }

    private static void dissolve(Equipe team) {
        team.leaving = true;
        for (Player member : team.membres) {
            if (member == team.principal) continue;
            try {
                release(member);
            } catch (RuntimeException e) {
                e.printStackTrace();
            }
        }
        team.principal.heroClient = null;
        team.principal.equipe = null;
    }

    // endregion

    // region Changer de personnage

    /** Donne la fenetre a « next ». Le client n'est pas prevenu ici. */
    private static void handOver(Equipe team, Player next) {
        GameClient window = team.fenetre;
        boolean locked = false;
        try {
            // Laisse finir le paquet en cours. Attente courte : ce fil peut tenir un verrou du combat.
            locked = window.actionLock.tryLock(300, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            team.joue.heroClient = new SansFenetre(team.joue);
            next.heroClient = window;
            window.attach(next);
            team.joue = next;
        } finally {
            if (locked) window.actionLock.unlock();
        }
    }

    /** Commande .jouer : hors combat, la fenetre devient celle d'un autre personnage, comme apres une reconnexion. */
    static synchronized String play(Player player, String name) {
        Equipe team = player.equipe;
        if (team == null || team.fenetre == null) return "Tu n'as aucun héros connecté.";
        Player next = name.isEmpty() ? team.membres.get((team.membres.indexOf(team.joue) + 1) % team.membres.size()) : find(team, name);
        if (next == null) return "Aucun héros connecté ne s'appelle « " + name + " ».";
        if (next == team.joue) return "Tu joues déjà " + next.getName() + ".";
        Fight fight = player.getFight();
        if (fight != null) {
            if (fight.getState() != Constant.FIGHT_STATE_PLACE || next.getFight() != fight)
                return "En combat, la fenêtre passe toute seule à chaque héros au début de son tour.";
            select(team, fight, next);
            return null;
        }
        String refusal = busy(player);
        if (refusal != null) return refusal;
        if (next.getFight() != null || next.getExchangeAction() != null) return next.getName() + " est occupé.";
        DatabaseManager.get(PlayerData.class).update(player);
        player.getGameClient().forgetWalk();
        handOver(team, next);
        team.meneur = next;
        next.OnJoinGame();
        STALE_BAR.add(team.fenetre);
        lead(team);
        TimerWaiter.addNext(() -> {
            if (next.getParty() != null && next.getGameClient() == team.fenetre) welcome(next, next.getParty());
        }, 1500);
        return null;
    }

    // Le client accroche sa barre de sorts a l'inventaire recu avec le 1er ASK : apres un autre ASK elle ne se met plus a jour
    // seule. SM (sort a une place) et SR (place vide) la redessinent.
    private static final java.util.Set<GameClient> STALE_BAR = java.util.Collections.synchronizedSet(java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>()));

    /** {sort, place} de la barre ; place 126 : sort sans raccourci. */
    private static List<int[]> spellPlaces(Player player) {
        List<int[]> places = new ArrayList<>();
        for (String spell : player.encodeSpellListForSL().split(";")) {
            String[] parts = spell.split("~");
            if (parts.length == 3) places.add(new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[2], 16)});
        }
        return places;
    }

    /** Barre de « previous » remplacee par celle de « next ». */
    private static void drawBar(GameClient window, Player previous, Player next) {
        List<int[]> places = spellPlaces(next);
        if (places.isEmpty()) return;
        for (int[] old : spellPlaces(previous))
            if (old[1] <= 30 && places.stream().noneMatch(spell -> spell[1] == old[1])) {
                window.send("SM" + places.get(0)[0] + "|" + old[1]);
                window.send("SR" + old[1]);
            }
        for (int[] spell : places) if (spell[1] <= 30) window.send("SM" + spell[0] + "|" + spell[1]);
    }

    /**
     * Debut du combat (« GS » vient d'etre envoye). Le client n'affiche les PA et PM que des personnages qu'il jouait
     * a ce moment-la : on lui fait jouer chaque heros un instant.
     */
    public static void fightStarted(Fight fight) {
        for (Fighter fighter : fight.getFighters(3)) {
            Player player = fighter.getPlayer();
            Equipe team = player == null || fighter.isInvocation() ? null : player.equipe;
            if (team != null && team.joue == player) listen(team, fight);
        }
    }

    private static void listen(Equipe team, Fight fight) {
        synchronized (team) {
            GameClient window = team.fenetre;
            if (window == null) return;
            int starts = 0;
            for (Player member : team.membres) {
                if (member == team.joue || member.getFight() != fight || fight.getFighterByPerso(member) == null) continue;
                present(team, window, member);
                window.send("GS");
                starts++;
            }
            if (starts == 0) return;
            // Chaque GS ouvre ou ferme la barre des tours : elle doit finir ouverte.
            if (starts % 2 == 1) window.send("GS");
            present(team, window, team.joue);
            dress(window, team.joue, team.joue);
        }
    }

    /** Le client joue desormais « next ». */
    private static void present(Equipe team, GameClient window, Player next) {
        team.ignored++;
        SocketManager.GAME_SEND_ASK(window, next);
        Fight fight = next.getFight();
        Fighter fighter = fight == null ? null : fight.getFighterByPerso(next);
        if (fighter != null && fighter.getCell() != null) window.send(fighter.getGmPacket('+', true));
    }

    /** Ce que le client oublie a chaque ASK : panoplies, sorts, caracteristiques, raccourcis. */
    private static void dress(GameClient window, Player previous, Player next) {
        for (int set = 1; set < World.world.getItemSetNumber(); set++)
            if (next.getNumbEquipedItemOfPanoplie(set) != 0) SocketManager.GAME_SEND_OS_PACKET(next, set);
        SocketManager.GAME_SEND_SPELL_LIST(next);
        SocketManager.GAME_SEND_STATS_PACKET(next);
        SocketManager.GAME_SEND_Ow_PACKET(next);
        next.sendItemShortcuts();
        STALE_BAR.add(window);
        drawBar(window, previous, next);
    }

    /** Juste apres le debut de tour annonce au client : PA, PM et sorts en recharge de ce personnage. */
    public static void turnStarted(Fight fight, Fighter current) {
        Player player = current.getPlayer();
        if (player == null || current.isInvocation() || player.getGameClient() == null || !STALE_BAR.contains(player.getGameClient())) return;
        for (LaunchedSpell spell : new ArrayList<>(current.getLaunchedSorts()))
            if (spell.getCooldown() > 0) player.send("SC" + spell.getSpellId() + ";" + spell.getCooldown());
        // Le client ne redessine que ce qui change : une fausse valeur, puis la vraie.
        player.send(points(fight, current, 1));
        player.send(points(fight, current, 0));
    }

    /** Meme paquet que SocketManager.GAME_SEND_GTM_PACKET_TO_FIGHT, avec « extra » PA et PM en plus pour un combattant. */
    private static String points(Fight fight, Fighter current, int extra) {
        StringBuilder packet = new StringBuilder("GTM");
        for (Fighter f : fight.getFighters(3)) {
            packet.append('|').append(f.getId()).append(';');
            if (f.isDead() || f.getCell() == null) {
                packet.append('1');
                continue;
            }
            int more = f == current ? extra : 0;
            packet.append("0;").append(f.getPdv()).append(';').append(f.getPa() + more).append(';').append(f.getPm() + more).append(';')
                    .append(f.isHidden() ? -1 : f.getCell().getId()).append(";;").append(f.getPdvMax());
        }
        return packet.toString();
    }

    /** En combat : meme fenetre, meme carte, seulement un autre personnage. */
    private static void show(Equipe team, Player next) {
        Player previous;
        synchronized (team) {
            previous = team.joue;
            if (team.fenetre == null || previous == next) return;
            handOver(team, next);
            team.shownAt = System.currentTimeMillis();
            present(team, team.fenetre, next);
            dress(team.fenetre, previous, next);
        }
    }

    // endregion

    // region Placement

    /** Le client n'envoie rien quand on clique sur une case occupee : apres chaque placement, la main passe donc au suivant. */
    private static void place(Equipe team, Fight fight, Player player, int cell) {
        // Double clic : le second ne doit pas deplacer le personnage suivant.
        if (cell == team.placedCell && System.currentTimeMillis() - team.shownAt < 700) return;
        Player other = occupant(team, fight, cell);
        if (other == player) return;
        if (other != null) fight.swapPlaces(player, other);
        else fight.exchangePlace(player, cell);
        if (occupant(team, fight, cell) != player) return; // refuse : pas une case de depart, prise par un ami, deja pret
        team.placedCell = cell;
        int size = team.membres.size(), index = team.membres.indexOf(player);
        for (int i = 1; i < size; i++) {
            Player next = team.membres.get((index + i) % size);
            if (next.getFight() != fight) continue;
            select(team, fight, next);
            return;
        }
    }

    /** Drapeau pose sur un autre de ses personnages : c'est lui qu'on place ; s'il n'y a plus de case libre, ils echangent. */
    private static boolean flag(Equipe team, Fight fight, Player player, int cell) {
        Player other = occupant(team, fight, cell);
        if (other == null || other == player) return false;
        if (fight.isStartFull(fight.getFighterByPerso(player))) place(team, fight, player, cell);
        else select(team, fight, other);
        return true;
    }

    private static Player occupant(Equipe team, Fight fight, int cell) {
        for (Player member : team.membres) {
            Fighter fighter = member.getFight() == fight ? fight.getFighterByPerso(member) : null;
            if (fighter != null && fighter.getCell() != null && fighter.getCell().getId() == cell) return member;
        }
        return null;
    }

    private static void select(Equipe team, Fight fight, Player next) {
        synchronized (team) {
            // Le combat a pu commencer entre-temps : la fenetre est deja revenue au meneur.
            if (fight.getState() != Constant.FIGHT_STATE_PLACE) return;
            show(team, next);
        }
        next.sendMessage("Place maintenant <b>" + next.getName() + "</b> : clique sur une case de départ libre, ou sur « Prêt ».");
    }

    static boolean isPlacing(Player player) {
        Fight fight = player.getFight();
        return fight != null && fight.getState() == Constant.FIGHT_STATE_PLACE;
    }

    /** Le combat commence (« GS » pas encore envoye) : la fenetre revient au meneur, meme si personne n'a clique sur « Pret ». */
    public static void fightStarting(Fight fight) {
        for (Fighter fighter : fight.getFighters(3)) {
            Player player = fighter.getPlayer();
            Equipe team = player == null || fighter.isInvocation() ? null : player.equipe;
            if (team == null || player != team.meneur) continue;
            team.placedCell = -1;
            show(team, player);
        }
    }

    // endregion

    // region Appels du jeu

    /** Paquet recu d'une fenetre qui a des heros. Vrai : deja traite. */
    public static boolean intercept(GameClient window, Player player, String packet) {
        Equipe team = player.equipe;
        if (team == null || team.fenetre != window) return false;
        if (packet.startsWith("GC")) {
            synchronized (team) {
                if (team.ignored == 0) return false;
                team.ignored--;
                return true;
            }
        }
        Fight fight = player.getFight();
        if ((packet.startsWith("Gp") || packet.startsWith("Gf")) && isPlacing(player)) {
            int cell;
            try {
                cell = Integer.parseInt(packet.substring(2));
            } catch (NumberFormatException e) {
                return true;
            }
            if (packet.charAt(1) == 'f') return flag(team, fight, player, cell);
            place(team, fight, player, cell);
            return true;
        }
        // Double clic sur « fin de tour » : le second ne doit pas faire passer le tour du heros suivant.
        if (packet.equals("Gt") && System.currentTimeMillis() - team.shownAt < 700) return true;
        if (packet.startsWith("GR") && fight != null && fight.getState() == Constant.FIGHT_STATE_PLACE) {
            // « Pret » vaut pour toute l'equipe ; un heros pas encore entre entre maintenant.
            if (packet.equals("GR1")) for (Player member : team.membres)
                if (member.getFight() == null && member != team.meneur && isWith(team, member)) fight.joinFight(member, team.meneur.getId());
            show(team, team.meneur);
            return false;
        }
        if (packet.equals("GQ") && fight != null) {
            // Abandonner vaut aussi pour toute l'equipe : personne ne jouerait plus les autres.
            team.leaving = true;
            try {
                show(team, team.meneur);
                for (Player member : team.membres)
                    if (member != team.meneur && member.getFight() == fight) fight.leftFight(member, null);
                if (team.meneur.getFight() == fight) fight.leftFight(team.meneur, null);
            } finally {
                team.leaving = false;
            }
            return true;
        }
        if (packet.startsWith("PV")) {
            Player target = null;
            for (Player member : team.membres) if (packet.equals("PV" + member.getId())) target = member;
            if (!packet.equals("PV") && target == null) return false;
            player.sendMessage(disconnect(player, target == null ? "tous" : target.getName()));
            return true;
        }
        return false;
    }

    private static boolean isWith(Equipe team, Player member) {
        Party party = team.party();
        return party != null && party.getMaster() == team.meneur && party.getPlayers().contains(member)
                && member.getCurMap() == team.meneur.getCurMap() && !member.isGhost() && member.isDead() == 0;
    }

    /** Debut de tour. Vrai : personne ne peut jouer ce tour (heros dont le joueur est deconnecte). */
    public static boolean startTurn(Fight fight, Fighter current) {
        Player player = current.getPlayer();
        Equipe team = player == null || current.isInvocation() ? null : player.equipe;
        if (team == null || team.leaving) return false;
        if (team.fenetre == null) return player != team.principal;
        Party party = player.getParty();
        Party.MasterOption option = party == null || party.getMaster() == null ? null : party.getOptionByPlayer(player);
        if (option == null || !option.passAuto()) show(team, player);
        return false;
    }

    /** Un personnage de l'equipe sort d'un combat : la fenetre revient au meneur avant l'ecran de fin. */
    public static void leaveFight(Player player) {
        Equipe team = player.equipe;
        if (team != null && team.fenetre != null && team.joue != team.meneur
                && (player == team.joue || player.getFight().getState() >= Constant.FIGHT_STATE_FINISHED)) show(team, team.meneur);
    }

    /** Le meneur arrive sur une carte : ses heros l'y rejoignent. */
    public static void follow(Player player) {
        Equipe team = player.equipe;
        if (team == null || team.leaving || player != team.meneur || player.getFight() != null) return;
        TimerWaiter.addNext(() -> {
            for (Player member : team.membres) if (member != team.meneur) join(team, member);
        }, 0);
    }

    private static void join(Equipe team, Player member) {
        GameClient silent = member.heroClient;
        if (silent instanceof SansFenetre) synchronized (silent) {
            if (!((SansFenetre) silent).closed) joinNow(team, member);
        }
    }

    private static void joinNow(Equipe team, Player member) {
        Player leader = team.meneur;
        GameMap map = leader.getCurMap();
        Party party = team.party();
        if (member.equipe != team || team.leaving || leader.getFight() != null || member.getFight() != null || member.getCurMap() == map
                || party == null || party.getMaster() != leader || member.isGhost() || member.isDead() != 0 || member.isInPrison()
                || leader.isInPrison() || !isHeadless(member)) return;
        member.teleport(map.getId(), leader.getCurCell().getId());
    }

    private static void backToMap(SansFenetre client) {
        Player player = client.getPlayer();
        synchronized (client) {
            if (client.closed || player.heroClient != client || player.getFight() != null) return;
            try {
                client.parsePacket("GC1");
                client.parsePacket("GI");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        Equipe team = player.equipe;
        if (team != null) join(team, player);
    }

    /** La fenetre se ferme : elle redevient celle du principal, pour que la deconnexion habituelle s'applique a lui. */
    public static void windowClosed(GameClient window) {
        Player player = window.getPlayer();
        Equipe team = player == null ? null : player.equipe;
        if (team == null || team.fenetre != window) return;
        synchronized (team) {
            if (team.joue != team.principal) handOver(team, team.principal);
            team.fenetre = null;
            team.meneur = team.principal;
            team.ignored = 0;
            team.principal.heroClient = null;
        }
    }

    /** Juste avant la deconnexion d'un compte. Le principal peut revenir dans son combat ; sinon tout le monde part. */
    public static void beforeDisconnect(Player player) {
        Equipe team = player.equipe;
        if (team == null || player != team.principal) return;
        Fight fight = player.getFight();
        Fighter fighter = fight == null ? null : fight.getFighterByPerso(player);
        if (fighter != null && fight.getState() < Constant.FIGHT_STATE_FINISHED && fighter.getNbrDisconnection() < 5 && !fighter.hasLeft()) return;
        dissolve(team);
    }

    /** Le joueur est de retour dans son combat : il reprend la main sur ses heros. */
    public static void windowBack(Player player) {
        Equipe team = player.equipe;
        if (team == null || team.fenetre != null || player != team.principal || player.getGameClient() == null) return;
        team.fenetre = player.getGameClient();
        group(team);
        Fight fight = player.getFight();
        if (fight == null || fight.getState() != Constant.FIGHT_STATE_ACTIVE) return;
        listen(team, fight);
        SocketManager.GAME_SEND_GTL_PACKET(player, fight);
    }

    /** A la connexion : un heros laisse dans un combat n'est pas celui que la fenetre doit reprendre. */
    public static boolean isHero(Player player) {
        return player.equipe != null && player.equipe.principal != player;
    }

    /** Un heros est choisi normalement a l'ecran des personnages : il quitte d'abord l'autre fenetre. */
    public static synchronized void takeBack(Player player) {
        Equipe team = player.equipe;
        if (team == null) return;
        if (team.fenetre != null && team.joue == player && player != team.principal) show(team, team.principal);
        if (player == team.principal) dissolve(team);
        else release(player);
    }

    public static List<Player> members(Player player) {
        return player.equipe == null ? new ArrayList<>(List.of(player)) : player.equipe.membres;
    }
    // endregion
}
