package org.starloco.locos.menu;

import com.fasterxml.jackson.databind.JsonNode;
import org.starloco.locos.area.map.GameCase;
import org.starloco.locos.area.map.GameMap;
import org.starloco.locos.area.map.ScriptMapData;
import org.starloco.locos.client.Account;
import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.game.ExperienceTables;
import org.starloco.locos.database.data.login.ObjectData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.entity.mount.Mount;
import org.starloco.locos.event.EventManager;
import org.starloco.locos.fight.spells.Spell;
import org.starloco.locos.game.GameClient;
import org.starloco.locos.game.scheduler.entity.WorldSave;
import org.starloco.locos.game.world.World;
import org.starloco.locos.job.JobStat;
import org.starloco.locos.kernel.Config;
import org.starloco.locos.module.Animations;
import org.starloco.locos.module.Donjons;
import org.starloco.locos.module.DutyFree;
import org.starloco.locos.module.Mj;
import org.starloco.locos.module.Modules;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.kernel.Main;
import org.starloco.locos.module.Autopilote;
import org.starloco.locos.module.Apparat;
import org.starloco.locos.module.FenetreForge;
import org.starloco.locos.module.FenetreFusion;
import org.starloco.locos.module.Modules;
import org.starloco.locos.object.GameObject;
import org.starloco.locos.object.ObjectTemplate;
import org.starloco.locos.util.generator.NameGenerator;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.NumberFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Ce que le menu sait faire. Les actions s'executent dans la boucle principale du jeu
 * (Main.runnables) en tenant le verrou du client concerne, donc jamais en meme temps
 * qu'un paquet envoye par ce personnage.
 */
final class MenuActions {
    static final Set<String> READS = avec(MenuPnj.READS, MenuObjets.READS, "/api/catalogue", "/api/etat", "/api/objets", "/api/cartes", "/api/heros", "/api/heros-nom", "/api/forge", "/api/apparats", "/api/fusions", "/api/fusion-objet", "/api/fusion-apercu", "/api/encyclo", "/api/encyclo-taux", "/api/encyclo-objet", "/api/encyclo-monstre");
    static final Set<String> ACTIONS = avec(MenuPnj.ACTIONS, MenuObjets.ACTIONS, "/api/objet", "/api/xp", "/api/niveau", "/api/kamas", "/api/caracteristiques",
            "/api/points-sorts", "/api/vie", "/api/energie", "/api/sort", "/api/sorts-max", "/api/metier", "/api/metier-oublier",
            "/api/zaaps", "/api/teleport", "/api/taux", "/api/donjons", "/api/dutyfree", "/api/sauver", "/api/autopilote", "/api/heros-action", "/api/heros-creer", "/api/animations", "/api/forge-rune", "/api/apparat", "/api/apparat-retirer", "/api/fusion");

    /** Ce qu'un joueur normal peut faire. Toute autre route, nouvelle ou oubliee ici, est reservee aux comptes MJ. */
    static final Set<String> JOUEUR = Set.of("/api/catalogue", "/api/etat", "/api/heros", "/api/heros-nom", "/api/forge", "/api/apparats", "/api/fusions", "/api/fusion-objet", "/api/fusion-apercu",
            "/api/encyclo", "/api/encyclo-taux", "/api/encyclo-objet", "/api/encyclo-monstre",
            "/api/autopilote", "/api/heros-action", "/api/heros-creer", "/api/animations", "/api/forge-rune", "/api/apparat", "/api/apparat-retirer", "/api/fusion");

    private static final long MAX_KAMAS = 1_000_000_000L; // meme plafond que la commande admin KAMAS
    private static final int MAX_QUANTITY = 10_000, MAX_STACK = 1_000_000, MAX_SINGLE = 10, MAX_LINES = 3_000;
    private static final String BROKEN_ITEM = "Cet objet est mal décrit dans la base du serveur. Il pourrait bloquer ton personnage : il n'a pas été donné.";
    private static final int MAX_CAPITAL = 10_000, MAX_SPELL_POINTS = 1_000, MAX_RATE = 1_000, PAGE = 60;

    private static Set<String> avec(Set<String> pnj, Set<String> objets, String... chemins) {
        Set<String> tous = new HashSet<>(pnj);
        tous.addAll(objets);
        tous.addAll(List.of(chemins));
        return tous;
    }

    /** Taux : nom dans le menu -> cle du fichier de configuration. */
    private static final Map<String, String> RATES = new LinkedHashMap<>();
    private static final String ALL_ZAAP = "system.server.game.allZaap";

    static {
        for (String rate : List.of("xp", "drop", "kamas", "job", "fm", "honor"))
            RATES.put(rate, "system.server.game.rate." + rate);
    }

    private final MenuCatalog catalog;
    private final AtomicBoolean saving = new AtomicBoolean();

    MenuActions(MenuCatalog catalog) {
        this.catalog = catalog;
    }

    // region Lectures

    Object read(String path, Map<String, String> query) {
        if (!JOUEUR.contains(path)) exigerMj(find(queryInt(query, "perso", 0, 1, Integer.MAX_VALUE)));
        if (MenuPnj.READS.contains(path))
            return locked(queryInt(query, "perso", 0, 1, Integer.MAX_VALUE), player -> MenuPnj.read(path, query, player));
        // Sans le verrou du client : MenuObjets n'en a pas besoin pour lire, et une modification les prend tous.
        if (MenuObjets.READS.contains(path)) return MenuObjets.read(path, query, find(queryInt(query, "perso", 0, 1, Integer.MAX_VALUE)));
        switch (path) {
            case "/api/catalogue":
                return catalogue();
            case "/api/etat":
                return state();
            case "/api/objets":
                return items(query);
            case "/api/cartes":
                return maps(queryInt(query, "x", 0, -500, 500), queryInt(query, "y", 0, -500, 500));
            case "/api/heros":
                return org.starloco.locos.module.CommandesHeros.menu(connected().stream()
                        .filter(player -> player.getId() == queryInt(query, "perso", 0, 0, Integer.MAX_VALUE)).findFirst().orElse(null));
            case "/api/heros-nom":
                return Map.of("nom", randomName());
            case "/api/forge":
                return locked(queryInt(query, "perso", 0, 1, Integer.MAX_VALUE), FenetreForge::etat);
            case "/api/apparats":
                return locked(queryInt(query, "perso", 0, 1, Integer.MAX_VALUE), Apparat::etat);
            case "/api/encyclo":
                return Encyclopedie.get().liste();
            case "/api/encyclo-taux":
                return Encyclopedie.get().taux(chooser(query));
            case "/api/encyclo-objet":
                return Encyclopedie.get().objet(queryInt(query, "id", 0, 1, Integer.MAX_VALUE), chooser(query));
            case "/api/encyclo-monstre":
                return Encyclopedie.get().monstre(queryInt(query, "id", 0, 1, Integer.MAX_VALUE), chooser(query));
            case "/api/fusions":
                return FenetreFusion.menu(connected().stream()
                        .filter(player -> player.getId() == queryInt(query, "perso", 0, 0, Integer.MAX_VALUE)).findFirst().orElse(null));
            case "/api/fusion-objet": {
                int guid = queryInt(query, "id", 0, 1, Integer.MAX_VALUE);
                return locked(queryInt(query, "perso", 0, 1, Integer.MAX_VALUE), player -> accepted(FenetreFusion.objet(player, guid)));
            }
            case "/api/fusion-apercu": {
                List<Integer> guids = guids(query.getOrDefault("exemplaires", "").split(",", 10));
                return locked(queryInt(query, "perso", 0, 1, Integer.MAX_VALUE), player -> accepted(FenetreFusion.apercu(player, guids)));
            }
            default:
                throw new MenuException(404, "Action inconnue.");
        }
    }

    /** Une reponse de FenetreFusion qui ne porte que « refus » est un refus explique au joueur. */
    private static Map<String, Object> accepted(Map<String, Object> answer) {
        if (answer.containsKey("refus")) throw new MenuException(String.valueOf(answer.get("refus")));
        return answer;
    }

    /** Trois numeros d'exemplaires. */
    private static List<Integer> guids(String[] values) {
        List<Integer> guids = new ArrayList<>();
        for (String value : values) {
            if (!value.matches("[1-9][0-9]{0,9}") || Long.parseLong(value) > Integer.MAX_VALUE) throw new MenuException(400, "Demande illisible.");
            guids.add(Integer.valueOf(value));
        }
        if (guids.size() != 3) throw new MenuException(400, "Il faut choisir trois objets.");
        return guids;
    }

    /** Meme generateur que le bouton du client. */
    private static String randomName() {
        for (int i = 0; i < 100; i++) {
            String name = NameGenerator.nameGenerator.compose(2 + (int) (Math.random() * 2));
            if (name.length() <= 12 && Account.isValidPlayerName(name) && !DatabaseManager.get(PlayerData.class).exist(name)) return name;
        }
        throw new MenuException("Aucun nom trouvé, réessaie.");
    }

    /** Personnage choisi dans le menu, ou null : les taux sont alors ceux d'une prospection de 100. */
    private static Player chooser(Map<String, String> query) {
        int id = queryInt(query, "perso", 0, 0, Integer.MAX_VALUE);
        return connected().stream().filter(player -> player.getId() == id).findFirst().orElse(null);
    }

    private Map<String, Object> catalogue() {
        List<Object> jobs = new ArrayList<>();
        MenuCatalog.JOBS.forEach((id, name) -> jobs.add(Map.of("id", id, "nom", name, "mage", false)));
        MenuCatalog.MAGE_JOBS.forEach((id, name) -> jobs.add(Map.of("id", id, "nom", name, "mage", true)));
        List<Object> spells = new ArrayList<>();
        catalog.spells.forEach((id, name) -> spells.add(Map.of("id", id, "nom", name)));
        List<Object> places = new ArrayList<>();
        for (MenuCatalog.Place place : catalog.places.values())
            places.add(Map.of("cle", place.key(), "groupe", place.group(), "nom", place.name(),
                    "carte", place.map(), "cellule", place.cell(), "x", place.x(), "y", place.y()));
        List<Object> types = new ArrayList<>();
        catalog.items.stream().map(MenuCatalog.Item::type).distinct().forEach(type -> types.add(MenuCatalog.typeInfo(type)));
        return Map.of("types", types, "metiers", jobs, "sorts", spells, "lieux", places,
                "niveauMax", World.world.getExperiences().players.maxLevel(),
                "metierMax", World.world.getExperiences().jobs.maxLevel(),
                "images", ImagesClient.get().disponible(), "quantiteMax", MAX_QUANTITY, "tauxMax", MAX_RATE,
                "modules", Map.of("forge", Modules.FORGEMAGIE && Modules.FMFENETRE, "apparat", Modules.APPARAT, "tiers", Modules.TIERS, "auto", Modules.AUTOPILOTE, "pnj", Modules.PNJ, "objets", Modules.OBJETS));
    }

    private Map<String, Object> state() {
        List<Object> players = new ArrayList<>();
        boolean mj = false;
        for (Player player : connected()) {
            players.add(describe(player));
            mj |= Mj.est(player);
        }
        if (!mj) return Map.of("persos", players);

        Map<String, Object> live = new LinkedHashMap<>();
        for (String rate : RATES.keySet()) live.put(rate, rate(rate));
        live.put("zaaps", Config.allZaap);
        Map<String, Object> saved = new LinkedHashMap<>();
        try {
            List<String> keys = new ArrayList<>(RATES.values());
            keys.add(ALL_ZAAP);
            Map<String, String> values = ConfigFile.read(configPath(), keys);
            RATES.forEach((rate, key) -> saved.put(rate, values.getOrDefault(key, "")));
            saved.put("zaaps", Boolean.parseBoolean(values.get(ALL_ZAAP)));
        } catch (IOException e) {
            saved.clear(); // la page indique alors que le fichier n'est pas lisible
        }
        return Map.of("persos", players, "taux", live, "enregistre", saved, "dutyfree", DutyFree.ouvert(),
                "donjons", Map.of("actif", Modules.DONJONS, "salles", Donjons.salles(), "min", Donjons.MIN, "max", Donjons.MAX));
    }

    private static Map<String, Object> describe(Player player) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("id", player.getId());
        info.put("nom", player.getName());
        // La fenetre peut passer d'un heros a l'autre : la page suit l'equipe
        info.put("equipe", Modules.HEROS ? org.starloco.locos.module.Heros.members(player).stream().map(Player::getName).toList() : List.of());
        info.put("mj", Mj.est(player));
        info.put("console", Mj.groupe(player));
        if (Modules.ANIMATIONS) {
            info.put("sansSorts", Animations.off(player.getId(), false));
            info.put("sansMorts", Animations.off(player.getId(), true));
        }
        GameClient client = player.getGameClient();
        boolean locked = false;
        try {
            locked = client != null && client.actionLock.tryLock(500, TimeUnit.MILLISECONDS);
            info.put("niveau", player.getLevel());
            info.put("classe", className(player.getClasse()));
            info.put("xp", player.getExp());
            ExperienceTables.ExperienceTable table = World.world.getExperiences().players;
            info.put("xpDebut", table.minXpAt(player.getLevel()));
            info.put("xpFin", table.maxXpAt(player.getLevel()));
            info.put("kamas", player.getKamas());
            info.put("energie", Math.max(0, player.getEnergy()));
            info.put("energieMax", (int) Player.maxEnergy);
            info.put("capital", player.getCapital());
            info.put("pointsSorts", player.get_spellPts());
            info.put("carte", player.getCurMap().getId());
            info.put("cellule", player.getCurCell() == null ? -1 : player.getCurCell().getId());
            info.put("x", player.getCurMap().getX());
            info.put("y", player.getCurMap().getY());
            info.put("zone", MenuCatalog.zoneName(player.getCurMap().getId()));
            info.put("occupe", Optional.ofNullable(busy(player)).orElse(""));
            info.put("auto", Autopilote.etat(player));
            if (locked) {
                info.put("vie", player.getCurPdv());
                info.put("vieMax", player.getMaxPdv());
                info.put("pods", player.getPodUsed());
                info.put("podsMax", player.getMaxPod());
                info.put("prospection", org.starloco.locos.fight.Fighter.prospection(player.getTotalStats(true)));
                Map<Integer, Integer> jobs = new LinkedHashMap<>();
                for (JobStat job : player.getMetiers().values()) jobs.put(job.getTemplate().getId(), job.get_lvl());
                info.put("metiers", jobs);
                List<Integer> spells = new ArrayList<>();
                for (Spell.SortStats spell : player.getSpells()) spells.add(spell.getSpellID());
                info.put("sorts", spells);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            if (locked) client.actionLock.unlock();
        }
        return info;
    }

    private Map<String, Object> items(Map<String, String> query) {
        String text = query.getOrDefault("q", "");
        if (text.length() > 60) throw new MenuException(400, "Recherche trop longue.");
        List<MenuCatalog.Item> found = catalog.search(text, queryInt(query, "type", -1, -1, 1000),
                queryInt(query, "min", 0, 0, 1000), queryInt(query, "max", 1000, 0, 1000));
        int from = Math.min(found.size(), queryInt(query, "debut", 0, 0, 100_000));
        List<Object> lines = new ArrayList<>();
        for (MenuCatalog.Item item : found.subList(from, Math.min(found.size(), from + PAGE)))
            lines.add(Map.of("id", item.id(), "nom", item.name(), "genre", item.type(), "type", MenuCatalog.typeInfo(item.type()).get("nom"),
                    "niveau", item.level(), "pods", item.pod()));
        return Map.of("total", found.size(), "objets", lines);
    }

    private static Map<String, Object> maps(int x, int y) {
        List<Object> found = new ArrayList<>();
        World.world.getMapsData().stream().filter(data -> data.x == x && data.y == y)
                .sorted(Comparator.comparingInt(data -> data.id)).limit(40)
                .filter(data -> MenuCatalog.freeCell(data, -1) >= 0)
                .forEach(data -> found.add(Map.of("carte", data.id, "zone", MenuCatalog.zoneName(data.id))));
        return Map.of("cartes", found);
    }

    // endregion

    // region Actions

    /** Un message pour le joueur, ou une reponse complete (Map avec « ok » et « message »). */
    Object act(String path, JsonNode body) {
        if (!JOUEUR.contains(path)) exigerMj(find(body));
        if (MenuPnj.ACTIONS.contains(path))
            return withPlayer(find(body), player -> MenuPnj.act(path, body, player), MenuPnj.libre(path));
        if (MenuObjets.ACTIONS.contains(path)) return with(body, player -> MenuObjets.act(path, body, player));
        switch (path) {
            case "/api/taux":
                return rates(body);
            case "/api/donjons":
                return dungeons(body);
            case "/api/dutyfree":
                return dutyFree(body);
            case "/api/sauver":
                return save();
            case "/api/objet": {
                int id = number(body, "id", 1, Integer.MAX_VALUE, "L'objet");
                int quantity = number(body, "quantite", 1, MAX_QUANTITY, "La quantité");
                boolean perfect = flag(body, "parfait");
                return with(body, player -> giveItem(player, id, quantity, perfect));
            }
            case "/api/xp": {
                long amount = longNumber(body, "montant", 1, 10_000_000_000L, "L'expérience");
                return with(body, player -> addXp(player, amount));
            }
            case "/api/niveau": {
                int level = number(body, "niveau", 2, World.world.getExperiences().players.maxLevel(), "Le niveau");
                return with(body, player -> reachLevel(player, level));
            }
            case "/api/kamas": {
                long amount = longNumber(body, "montant", -MAX_KAMAS, MAX_KAMAS, "Le nombre de kamas");
                if (amount == 0) throw new MenuException(400, "Indique un nombre de kamas.");
                return with(body, player -> addKamas(player, amount));
            }
            case "/api/caracteristiques": {
                int points = number(body, "points", 1, MAX_CAPITAL, "Le nombre de points");
                return with(body, player -> {
                    if (player.getCapital() + points > MAX_CAPITAL)
                        throw new MenuException("Pas plus de " + format(MAX_CAPITAL) + " points en réserve.");
                    player.addCapital(points);
                    SocketManager.GAME_SEND_STATS_PACKET(player);
                    return plural(points, "point") + " de caractéristiques en plus pour " + player.getName() + ".";
                });
            }
            case "/api/points-sorts": {
                int points = number(body, "points", 1, MAX_SPELL_POINTS, "Le nombre de points");
                return with(body, player -> {
                    if (player.get_spellPts() + points > MAX_SPELL_POINTS)
                        throw new MenuException("Pas plus de " + format(MAX_SPELL_POINTS) + " points de sorts en réserve.");
                    player.addSpellPoint(points);
                    SocketManager.GAME_SEND_STATS_PACKET(player);
                    return plural(points, "point") + " de sorts en plus pour " + player.getName() + ".";
                });
            }
            case "/api/vie":
                return with(body, player -> {
                    if (player.isGhost() || player.isDead() != 0)
                        throw new MenuException(player.getName() + " est mort. Utilise d'abord « Énergie pleine ».");
                    player.fullPDV();
                    return "Vie pleine : " + player.getCurPdv() + " points de vie.";
                });
            case "/api/energie":
                return with(body, player -> {
                    if (player.isDead() != 0 && !player.isGhost())
                        throw new MenuException("Libère d'abord l'âme de " + player.getName() + " en jeu, puis recommence.");
                    if (player.isGhost()) player.setAlive();
                    player.setEnergy(Player.maxEnergy);
                    SocketManager.GAME_SEND_STATS_PACKET(player);
                    return "Énergie pleine : " + format(Player.maxEnergy) + ".";
                });
            case "/api/sort": {
                int id = number(body, "id", 1, Integer.MAX_VALUE, "Le sort");
                if (!catalog.spells.containsKey(id)) throw new MenuException(400, "Ce sort ne peut pas être appris ici.");
                return with(body, player -> {
                    refuseIncarnation(player);
                    if (player.hasSpell(id)) throw new MenuException(player.getName() + " connaît déjà ce sort.");
                    if (!player.learnSpell(id, 1, false, true, true)) throw new MenuException("Ce sort n'a pas pu être appris.");
                    return "Sort appris : " + catalog.spells.get(id) + ".";
                });
            }
            case "/api/sorts-max":
                return with(body, MenuActions::raiseSpells);
            case "/api/metier": {
                int id = job(body);
                int level = number(body, "niveau", 1, World.world.getExperiences().jobs.maxLevel(), "Le niveau du métier");
                return with(body, player -> raiseJob(player, id, level));
            }
            case "/api/metier-oublier": {
                int id = job(body);
                return with(body, player -> {
                    if (!player.unlearnJob(id)) throw new MenuException(player.getName() + " n'a pas ce métier.");
                    SocketManager.GAME_SEND_Ow_PACKET(player);
                    return "Métier oublié : " + jobName(id) + ".";
                });
            }
            case "/api/animations": {
                // Aucun objet ni caracteristique en jeu : permis en combat, sans passer par with().
                if (!Modules.ANIMATIONS) throw new MenuException("Le module animations est désactivé.");
                boolean spells = flag(body, "sorts"), deaths = flag(body, "morts");
                Player player = find(body);
                boolean saved = Animations.set(player.getId(), false, !spells)
                        & Animations.set(player.getId(), true, !deaths);
                return "Animations de " + player.getName() + " : sorts " + (spells ? "coupées" : "affichées")
                        + ", morts " + (deaths ? "coupées" : "affichées")
                        + (saved ? "." : ". Non enregistré : valable jusqu'au redémarrage.");
            }
            case "/api/zaaps":
                return with(body, player -> {
                    int added = player.learnAllZaaps();
                    return added == 0 ? player.getName() + " connaît déjà tous les zaaps."
                            : plural(added, "zaap") + " en plus dans la liste de " + player.getName() + ".";
                });
            case "/api/teleport":
                return teleport(body);
            case "/api/autopilote":
                return autopilot(body);
            case "/api/heros-action": {
                String action = body.path("action").asText(), name = body.path("nom").asText();
                // « Placer » ne sert que pendant la preparation d'un combat.
                return withPlayer(find(body), player -> {
                    String[] answer = org.starloco.locos.module.CommandesHeros.menuAction(player, action, name);
                    if (answer[0] != null) throw new MenuException(answer[0]);
                    return answer[1];
                }, !action.equals("placer"));
            }
            case "/api/heros-creer": {
                String name = text(body, "nom").trim();
                if (name.isEmpty()) throw new MenuException(400, "Donne un nom à ton personnage.");
                String shown = name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1); // comme le client
                int breed = number(body, "classe", 1, 12, "La classe"), sex = number(body, "sexe", 0, 1, "Le sexe");
                int[] colors = {number(body, "couleur1", -1, 0xFFFFFF, "La couleur"), number(body, "couleur2", -1, 0xFFFFFF, "La couleur"), number(body, "couleur3", -1, 0xFFFFFF, "La couleur")};
                boolean call = flag(body, "appeler");
                return with(body, player -> {
                    String[] answer = org.starloco.locos.module.CommandesHeros.create(player, shown, breed, sex, colors, call);
                    if (answer[0] != null) throw new MenuException(answer[0]);
                    return answer[1];
                });
            }
            case "/api/forge-rune": {
                int rune = number(body, "rune", 1, Integer.MAX_VALUE, "La rune");
                // L'atelier doit etre ouvert : pas de controle « personnage libre » ici, FenetreForge verifie.
                return withPlayer(find(body), player -> FenetreForge.fusionner(player, rune), false);
            }
            case "/api/apparat": {
                String slot = text(body, "case");
                int source = number(body, "source", 1, Integer.MAX_VALUE, "L'objet");
                return with(body, player -> Apparat.poser(player, slot, source));
            }
            case "/api/apparat-retirer": {
                String slot = text(body, "case");
                return with(body, player -> Apparat.retirer(player, slot));
            }
            case "/api/fusion": {
                String confirmation = body.path("confirmation").asText();
                Map<String, Object> answer = new LinkedHashMap<>();
                if (body.has("exemplaires")) {
                    if (!body.get("exemplaires").isArray() || body.get("exemplaires").size() != 3) throw new MenuException(400, "Il faut choisir trois objets.");
                    String[] values = new String[3];
                    for (int i = 0; i < 3; i++) values[i] = body.get("exemplaires").get(i).isIntegralNumber() ? body.get("exemplaires").get(i).asText() : "";
                    List<Integer> guids = guids(values);
                    with(body, player -> {
                        answer.putAll(accepted(FenetreFusion.fusionner(player, guids, confirmation)));
                        return "";
                    });
                } else {
                    int template = number(body, "modele", 1, Integer.MAX_VALUE, "L'objet"), tier = number(body, "tier", 1, 5, "Le tier");
                    with(body, player -> {
                        answer.putAll(accepted(FenetreFusion.fusionner(player, template, tier, confirmation)));
                        return "";
                    });
                }
                answer.put("ok", true);
                return answer;
            }
            default:
                throw new MenuException(404, "Action inconnue.");
        }
    }

    private static String giveItem(Player player, int id, int quantity, boolean perfect) {
        ObjectTemplate template = World.world.getObjTemplate(id);
        if (template == null) throw new MenuException(400, "Aucun objet ne porte le numéro " + id + ".");
        String refusal = MenuCatalog.refusal(template);
        if (refusal != null) throw new MenuException(refusal);

        // Un familier ou une monture est un etre unique : une ligne d'inventaire par exemplaire.
        boolean mount = template.getType() == Constant.ITEM_TYPE_CERTIF_MONTURE;
        boolean single = mount || template.getType() == Constant.ITEM_TYPE_FAMILIER;
        if (single && quantity > MAX_SINGLE) throw new MenuException("Pas plus de " + MAX_SINGLE + " à la fois pour cet objet.");
        if (player.getItems().size() + (single ? quantity : 1) > MAX_LINES) throw new MenuException("L'inventaire contient trop d'objets différents.");

        long free = (long) player.getMaxPod() - player.getPodUsed();
        if (template.getPod() > 0 && (long) template.getPod() * quantity > free) {
            long possible = Math.max(0, free / template.getPod());
            throw new MenuException("Trop lourd : il reste " + format(Math.max(0, free)) + " pods, soit "
                    + (possible == 0 ? "aucun exemplaire." : format(possible) + " au maximum."));
        }
        List<GameObject> same = new ArrayList<>();
        synchronized (player.getItems()) {
            for (GameObject item : player.getItems().values())
                if (item != null && item.getTemplate().getId() == id) same.add(item);
        }
        if (same.stream().mapToLong(GameObject::getQuantity).sum() + quantity > MAX_STACK)
            throw new MenuException("Pas plus de " + format(MAX_STACK) + " exemplaires du même objet.");

        ObjectData storage = DatabaseManager.get(ObjectData.class);
        for (int i = 0; i < (single ? quantity : 1); i++) {
            GameObject item;
            try {
                item = template.createNewItem(single ? 1 : quantity, perfect);
            } catch (RuntimeException e) {
                throw new MenuException(BROKEN_ITEM);
            }
            if (item == null) throw new MenuException(500, "L'objet n'a pas pu être enregistré.");
            if (mount) attachMount(player, item, storage);
            if (!isReadable(item)) {
                storage.delete(item);
                throw new MenuException(BROKEN_ITEM);
            }
            if (player.addItem(item, true, true)) {
                World.world.addGameObject(item);
            } else {
                // Regroupe avec une pile existante : la ligne creee en base ne sert plus.
                storage.delete(item);
                same.forEach(storage::update);
            }
        }
        SocketManager.GAME_SEND_Ow_PACKET(player);
        return format(quantity) + " × " + MenuCatalog.clean(template.getName()) + " pour " + player.getName() + ".";
    }

    /**
     * Quelques modeles ont des effets mal ecrits en base. Un seul objet illisible dans l'inventaire
     * empeche le personnage de se reconnecter : on essaie donc sa forme actuelle et sa forme relue.
     */
    private static boolean isReadable(GameObject item) {
        try {
            item.encodeItem();
            World.world.newObjet(item.getGuid(), item.getTemplate().getId(), item.getQuantity(), item.getPosition(),
                    item.parseToSave(), item.getPuit()).encodeItem();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Meme traitement que la commande admin ITEM pour un certificat de monture. */
    private static void attachMount(Player player, GameObject item, ObjectData storage) {
        Mount mount = new Mount(Constant.getMountColorByParchoTemplate(item.getTemplate().getId()), player.getId(), false);
        item.clearStats();
        item.getStats().addOneStat(995, mount.getId());
        item.getTxtStat().put(996, player.getName());
        item.getTxtStat().put(997, mount.getName());
        mount.setToMax();
        storage.update(item);
    }

    private static String addXp(Player player, long amount) {
        refuseIncarnation(player);
        ExperienceTables.ExperienceTable table = World.world.getExperiences().players;
        long room = table.minXpAt(table.maxLevel()) - player.getExp();
        if (player.getLevel() >= table.maxLevel() || room <= 0)
            throw new MenuException(player.getName() + " est déjà au niveau maximum.");
        long given = Math.min(amount, room);
        int before = player.getLevel();
        player.addXp(given);
        return format(given) + " points d'expérience" + (player.getLevel() > before ? ", niveau " + player.getLevel() + " atteint." : ".");
    }

    private static String reachLevel(Player player, int level) {
        refuseIncarnation(player);
        if (player.getLevel() >= level)
            throw new MenuException(player.getName() + " est déjà niveau " + player.getLevel() + ". Un niveau ne peut pas baisser.");
        while (player.getLevel() < level && player.levelUp(false, true)) ;
        SocketManager.GAME_SEND_NEW_LVL_PACKET(player.getGameClient(), player.getLevel());
        SocketManager.GAME_SEND_STATS_PACKET(player);
        SocketManager.GAME_SEND_SPELL_LIST(player);
        return player.getName() + " est maintenant niveau " + player.getLevel() + ".";
    }

    private static String addKamas(Player player, long amount) {
        long current = player.getKamas();
        long change = amount > 0 ? Math.min(amount, MAX_KAMAS - current) : Math.max(amount, -current);
        if (amount > 0 && change <= 0) throw new MenuException("Le maximum est de " + format(MAX_KAMAS) + " kamas.");
        if (change == 0) throw new MenuException(player.getName() + " n'a plus de kamas.");
        if (!player.modKamasDisplay(change)) throw new MenuException("Les kamas n'ont pas pu être modifiés.");
        return format(Math.abs(change)) + " kamas " + (change > 0 ? "ajoutés" : "retirés") + ". Total : " + format(player.getKamas()) + ".";
    }

    private static String raiseSpells(Player player) {
        refuseIncarnation(player);
        int raised = 0;
        for (Spell.SortStats known : player.getSpells()) {
            Spell spell = known.getSpell();
            for (int level = 6; spell != null && level > known.getLevel(); level--) {
                Spell.SortStats stats = spell.getStatsByLevel(level);
                if (stats == null || stats.getReqLevel() > player.getLevel()) continue;
                if (player.ensureSpellLevelSilent(spell.getId(), level, false).changed) raised++;
                break;
            }
        }
        if (raised == 0) throw new MenuException("Tous les sorts sont déjà au maximum pour ce niveau.");
        SocketManager.GAME_SEND_SPELL_LIST(player);
        SocketManager.GAME_SEND_STATS_PACKET(player);
        return plural(raised, "sort") + (raised > 1 ? " montés" : " monté") + " au maximum pour le niveau " + player.getLevel() + ".";
    }

    private static String raiseJob(Player player, int id, int level) {
        JobStat stat = player.getMetierByID(id);
        boolean learned = stat == null;
        if (learned) {
            // Player.learnJob ecrase un metier existant quand les emplacements sont pris : on verifie avant.
            int first = MenuCatalog.MAGE_JOBS.containsKey(id) ? 3 : 0;
            Set<Integer> used = player.getMetiers().keySet();
            if (player.getMetiers().size() >= 6 || used.containsAll(List.of(first, first + 1, first + 2)))
                throw new MenuException("Trois " + (first == 0 ? "métiers" : "métiers de forgemagie")
                        + " au maximum. Oublie-en un d'abord.");
            if (World.world.getMetier(id) == null || player.learnJob(World.world.getMetier(id)) < 0)
                throw new MenuException("Ce métier n'a pas pu être appris.");
            stat = player.getMetierByID(id);
        } else if (stat.get_lvl() >= level) {
            throw new MenuException(jobName(id) + " est déjà niveau " + stat.get_lvl() + ".");
        }
        long missing = World.world.getExperiences().jobs.minXpAt(level) - stat.getXp();
        if (missing > 0) {
            stat.addXp(player, missing);
            SocketManager.GAME_SEND_JX_PACKET(player, new ArrayList<>(List.of(stat)));
        }
        SocketManager.GAME_SEND_Ow_PACKET(player);
        return jobName(id) + (learned ? " appris, niveau " : " monté au niveau ") + stat.get_lvl() + ".";
    }

    private String teleport(JsonNode body) {
        int mapId, wanted;
        String name;
        if (body.hasNonNull("lieu")) {
            MenuCatalog.Place place = catalog.places.get(body.get("lieu").asText());
            if (place == null) throw new MenuException(400, "Ce lieu n'existe pas.");
            mapId = place.map();
            wanted = place.cell();
            name = place.name();
        } else {
            mapId = number(body, "carte", 1, Integer.MAX_VALUE, "Le numéro de carte");
            wanted = body.hasNonNull("cellule") ? number(body, "cellule", 0, 10_000, "La cellule") : -1;
            name = null;
        }
        ScriptMapData data = World.world.getMapData(mapId).orElse(null);
        if (data == null) throw new MenuException(400, "La carte " + mapId + " n'existe pas sur ce serveur.");
        if (wanted >= data.cellsData.cellCount())
            throw new MenuException(400, "La cellule " + wanted + " n'existe pas sur la carte " + mapId + ".");
        if (wanted >= 0 && !MenuCatalog.isFree(data, wanted))
            throw new MenuException(400, "On ne peut pas marcher sur la cellule " + wanted + " de la carte " + mapId + ".");
        if (DutyFree.interdit(mapId)) throw new MenuException(409, DutyFree.MESSAGE + " Il s'ouvre dans l'onglet Serveur.");
        int cell = wanted >= 0 ? wanted : MenuCatalog.freeCell(data, -1);
        if (cell < 0) throw new MenuException(400, "La carte " + mapId + " n'a aucune cellule où se poser.");

        waitUntilStopped(find(body));
        return with(body, player -> {
            GameClient client = player.getGameClient();
            if (client.isWalking()) throw new MenuException(player.getName() + " est en train de marcher. Réessaie une fois arrêté.");
            if (EventManager.isInEvent(player)) throw new MenuException(player.getName() + " participe à un événement.");
            GameMap map = World.world.getMap(mapId);
            GameCase target = map.getCase(cell);
            if (target == null || !target.isWalkable(false)) throw new MenuException("Cette cellule n'est pas libre.");
            client.forgetWalk();
            player.teleport(mapId, cell);
            if (player.getCurMap().getId() != mapId || player.getCurCell().getId() != cell)
                throw new MenuException("La téléportation a été refusée par le jeu.");
            return player.getName() + " est arrivé. " + (name != null ? name : MenuCatalog.zoneName(mapId))
                    + " [" + data.x + "," + data.y + "].";
        });
    }

    private String autopilot(JsonNode body) {
        if (!Modules.AUTOPILOTE) throw new MenuException("Le module Autopilote est désactivé.");
        if (flag(body, "stop")) {
            Player player = find(body);
            if (!Autopilote.arreter(player, "Autopilote arrêté depuis le menu.")) return "Aucun trajet en cours.";
            return "Autopilote arrêté pour " + player.getName() + ".";
        }
        if (body.hasNonNull("lieu")) {
            MenuCatalog.Place place = catalog.places.get(body.get("lieu").asText());
            if (place == null) throw new MenuException(400, "Ce lieu n'existe pas.");
            return with(body, player -> said(player, Autopilote.aller(player, place.map(), place.name())));
        }
        if (body.hasNonNull("carte")) {
            int map = number(body, "carte", 1, Integer.MAX_VALUE, "Le numéro de carte");
            if (World.world.getMapData(map).isEmpty()) throw new MenuException(400, "La carte " + map + " n'existe pas sur ce serveur.");
            return with(body, player -> said(player, Autopilote.aller(player, map, MenuCatalog.zoneName(map))));
        }
        int x = number(body, "x", -500, 500, "X"), y = number(body, "y", -500, 500, "Y");
        return with(body, player -> said(player, Autopilote.aller(player, x, y)));
    }

    /** Aussi dans la discussion : le panneau en jeu se ferme au depart. */
    private static String said(Player player, String text) {
        player.sendMessage(text);
        return text;
    }

    /** Laisse finir le deplacement en cours (une traversee de carte dure quelques secondes). */
    private static void waitUntilStopped(Player player) {
        GameClient client = player.getGameClient();
        try {
            for (int i = 0; i < 80 && client != null && client.isWalking(); i++) Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private String rates(JsonNode body) {
        Map<String, Integer> wanted = new LinkedHashMap<>();
        for (String rate : RATES.keySet()) wanted.put(rate, number(body, rate, 1, MAX_RATE, "Chaque taux"));
        boolean zaaps = flag(body, "zaaps"), keep = flag(body, "garder");

        // Le fichier d'abord : s'il ne peut pas etre ecrit, rien ne change et le message le dit.
        if (keep) {
            Map<String, String> values = new LinkedHashMap<>();
            wanted.forEach((rate, value) -> values.put(RATES.get(rate), String.valueOf(value)));
            values.put(ALL_ZAAP, String.valueOf(zaaps));
            try {
                ConfigFile.write(configPath(), values);
            } catch (IOException e) {
                Main.logger.error("Menu : game.config.properties n'a pas pu etre ecrit ({})", e.getClass().getSimpleName());
                throw new MenuException(500, "Le fichier de configuration n'a pas pu être écrit. Rien n'a été changé.");
            }
        }
        inGame(() -> {
            Config.rateXp = wanted.get("xp").shortValue();
            Config.rateDrop = wanted.get("drop").shortValue();
            Config.rateKamas = wanted.get("kamas").shortValue();
            Config.rateJob = wanted.get("job").shortValue();
            Config.rateFm = wanted.get("fm").shortValue();
            Config.rateHonor = wanted.get("honor").shortValue();
            Config.allZaap = zaaps;
            return "";
        });
        if (zaaps) for (Player player : connected()) {
            try {
                withPlayer(player, p -> String.valueOf(p.learnAllZaaps()));
            } catch (MenuException e) {
                // Personnage occupe : ses zaaps seront ajoutes a sa prochaine connexion.
            }
        }
        return keep ? "Taux appliqués et enregistrés. Ils resteront après un redémarrage."
                : "Taux appliqués jusqu'au prochain redémarrage du serveur.";
    }

    /** Donjons courts : tout de suite, et garde apres un redemarrage. */
    private String dungeons(JsonNode body) {
        boolean active = flag(body, "actif");
        int rooms = number(body, "salles", Donjons.MIN, Donjons.MAX, "Le nombre de salles");
        String key = "system.server.game.module.donjons";
        try {
            ConfigFile.write(configPath(), Map.of(key, String.valueOf(active), key + ".salles", String.valueOf(rooms)));
        } catch (IOException e) {
            Main.logger.error("Menu : game.config.properties n'a pas pu etre ecrit ({})", e.getClass().getSimpleName());
            throw new MenuException(500, "Le fichier de configuration n'a pas pu être écrit. Rien n'a été changé.");
        }
        return inGame(() -> {
            Donjons.regler(active, rooms);
            return active ? "Donjons courts : " + rooms + " salles au plus, boss compris. Le réglage est enregistré."
                    : "Donjons d'origine, avec toutes leurs salles. Le réglage est enregistré.";
        });
    }

    /** Duty Free ouvert ou ferme : tout de suite, et garde apres un redemarrage. */
    private String dutyFree(JsonNode body) {
        boolean open = flag(body, "ouvert");
        try {
            ConfigFile.write(configPath(), Map.of("system.server.game.module.dutyfree", String.valueOf(open)));
        } catch (IOException e) {
            Main.logger.error("Menu : game.config.properties n'a pas pu etre ecrit ({})", e.getClass().getSimpleName());
            throw new MenuException(500, "Le fichier de configuration n'a pas pu être écrit. Rien n'a été changé.");
        }
        return inGame(() -> {
            DutyFree.regler(open);
            return open ? "Duty Free ouvert. Le réglage est enregistré." : "Duty Free fermé pour tout le monde. Le réglage est enregistré.";
        });
    }

    private String save() {
        if (Config.isSaving || !saving.compareAndSet(false, true)) throw new MenuException("Une sauvegarde est déjà en cours.");
        CompletableFuture<Void> done = new CompletableFuture<>();
        Thread thread = new Thread(() -> {
            try {
                WorldSave.cast(1);
            } finally {
                saving.set(false);
                done.complete(null);
            }
        }, "Menu-sauvegarde");
        thread.start();
        try {
            done.get(60, TimeUnit.SECONDS);
            return "Sauvegarde terminée.";
        } catch (TimeoutException e) {
            return "La sauvegarde est lancée et continue en arrière-plan.";
        } catch (InterruptedException | ExecutionException e) {
            throw new MenuException(500, "La sauvegarde a été interrompue.");
        }
    }

    // endregion

    // region Execution dans le jeu

    private static List<Player> connected() {
        List<Player> players = new ArrayList<>();
        for (GameClient client : Config.gameServer.getClients()) {
            Player player = client.getPlayer();
            if (player != null && player.isOnline() && player.getGameClient() == client && player.getCurMap() != null)
                players.add(player);
        }
        players.sort(Comparator.comparing(Player::getName));
        return players;
    }

    /** Lecture d'un personnage connecte, avec son verrou. */
    private static Object locked(int id, Function<Player, Object> reader) {
        Player player = connected().stream().filter(p -> p.getId() == id).findFirst()
                .orElseThrow(() -> new MenuException("Ce personnage n'est plus connecté."));
        GameClient client = player.getGameClient();
        if (client == null) throw new MenuException("Ce personnage n'est plus connecté.");
        boolean locked = false;
        try {
            locked = client.actionLock.tryLock(3, TimeUnit.SECONDS);
            if (!locked) throw new MenuException("Le jeu est occupé, réessaie dans un instant.");
            return reader.apply(player);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MenuException(500, "Action interrompue.");
        } finally {
            if (locked) client.actionLock.unlock();
        }
    }

    private static String text(JsonNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null || !node.isTextual()) throw new MenuException(400, "Demande illisible.");
        return node.asText();
    }

    /** L'action vise toujours le personnage nomme dans la demande : donner le numero d'un MJ n'aide que ce MJ. */
    private static void exigerMj(Player player) {
        if (!Mj.est(player)) throw new MenuException(403, "Réservé aux comptes MJ. Le compte qui joue " + player.getName() + " est un compte joueur.");
    }

    private static Player find(JsonNode body) {
        if (connected().isEmpty()) return find(0);
        return find(number(body, "perso", 1, Integer.MAX_VALUE, "Le personnage"));
    }

    private static Player find(int id) {
        List<Player> players = connected();
        if (players.isEmpty()) throw new MenuException("Aucun personnage connecté. Entre en jeu avec ton personnage, puis recommence.");
        return players.stream().filter(player -> player.getId() == id).findFirst()
                .orElseThrow(() -> new MenuException("Ce personnage n'est plus connecté."));
    }

    private static String with(JsonNode body, Function<Player, String> action) {
        return withPlayer(find(body), action);
    }

    /** Execute une action sur un personnage libre, puis l'enregistre en base. */
    private static String withPlayer(Player player, Function<Player, String> action) {
        return withPlayer(player, action, true);
    }

    private static String withPlayer(Player player, Function<Player, String> action, boolean mustBeFree) {
        GameClient client = player.getGameClient();
        if (client == null) throw new MenuException("Ce personnage n'est plus connecté.");
        return inGame(() -> {
            boolean locked = false;
            try {
                locked = client.actionLock.tryLock(3, TimeUnit.SECONDS);
                if (!locked) throw new MenuException("Le jeu est occupé, réessaie dans un instant.");
                if (!player.isOnline() || player.getGameClient() != client || client.getPlayer() != player)
                    throw new MenuException("Ce personnage n'est plus connecté.");
                String busy = mustBeFree ? busy(player) : null;
                if (busy != null) throw new MenuException(player.getName() + " " + busy);
                try {
                    return action.apply(player);
                } finally {
                    DatabaseManager.get(PlayerData.class).update(player);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new MenuException(500, "Action interrompue.");
            } finally {
                if (locked) client.actionLock.unlock();
            }
        });
    }

    private static String inGame(Supplier<String> action) {
        CompletableFuture<String> result = new CompletableFuture<>();
        AtomicBoolean taken = new AtomicBoolean();
        Main.runnables.add(() -> {
            if (!taken.compareAndSet(false, true)) return; // abandonnee par le delai d'attente
            try {
                result.complete(action.get());
            } catch (Throwable e) {
                result.completeExceptionally(e);
            }
        });
        try {
            try {
                return result.get(8, TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                if (taken.compareAndSet(false, true))
                    throw new MenuException(503, "Le jeu ne répond pas. Rien n'a été fait, réessaie.");
                return result.get(20, TimeUnit.SECONDS);
            }
        } catch (TimeoutException e) {
            throw new MenuException(503, "L'action prend du temps. Vérifie en jeu avant de recommencer.");
        } catch (ExecutionException e) {
            if (e.getCause() instanceof MenuException) throw (MenuException) e.getCause();
            throw new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MenuException(500, "Action interrompue.");
        }
    }

    /** Pourquoi le personnage ne peut pas recevoir d'action maintenant, ou null. */
    private static String busy(Player player) {
        if (player.getFight() != null) return "est en combat. Termine-le d'abord.";
        if (player.getExchangeAction() != null) return "a une fenêtre ouverte (PNJ, échange, banque, métier...). Ferme-la d'abord.";
        if (player.getDoAction()) return "est en train de faire une action. Attends qu'elle se termine.";
        return null;
    }

    private static void refuseIncarnation(Player player) {
        if (player.getMorphMode()) throw new MenuException("Retire d'abord l'incarnation de " + player.getName() + ".");
    }

    // endregion

    // region Validation et textes

    private static int number(JsonNode body, String field, int min, int max, String label) {
        return (int) longNumber(body, field, min, max, label);
    }

    private static long longNumber(JsonNode body, String field, long min, long max, String label) {
        JsonNode node = body.get(field);
        if (node == null || !node.isIntegralNumber() || !node.canConvertToLong() || node.longValue() < min || node.longValue() > max)
            throw new MenuException(400, label + " doit être un nombre entier"
                    + (max == Integer.MAX_VALUE ? " valide." : " entre " + format(min) + " et " + format(max) + "."));
        return node.longValue();
    }

    private static boolean flag(JsonNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null) return false;
        if (!node.isBoolean()) throw new MenuException(400, "Demande illisible.");
        return node.booleanValue();
    }

    private static int queryInt(Map<String, String> query, String field, int absent, int min, int max) {
        String value = query.get(field);
        if (value == null || value.isEmpty()) return absent;
        try {
            int number = Integer.parseInt(value);
            if (number >= min && number <= max) return number;
        } catch (NumberFormatException e) {
            // meme message que hors bornes
        }
        throw new MenuException(400, "Valeur refusée : elle doit être entre " + min + " et " + max + ".");
    }

    private static int job(JsonNode body) {
        int id = number(body, "id", 1, Integer.MAX_VALUE, "Le métier");
        if (jobName(id) == null) throw new MenuException(400, "Ce métier n'existe pas.");
        return id;
    }

    private static String jobName(int id) {
        return MenuCatalog.JOBS.getOrDefault(id, MenuCatalog.MAGE_JOBS.get(id));
    }

    private static short rate(String name) {
        switch (name) {
            case "xp": return Config.rateXp;
            case "drop": return Config.rateDrop;
            case "kamas": return Config.rateKamas;
            case "job": return Config.rateJob;
            case "fm": return Config.rateFm;
            default: return Config.rateHonor;
        }
    }

    private static Path configPath() {
        return Paths.get(Config.path);
    }

    static String className(int id) {
        String[] names = {"Féca", "Osamodas", "Enutrof", "Sram", "Xélor", "Écaflip", "Éniripsa", "Iop", "Crâ", "Sadida", "Sacrieur", "Pandawa"};
        return id >= 1 && id <= names.length ? names[id - 1] : "Classe " + id;
    }

    private static String format(long number) {
        return NumberFormat.getIntegerInstance(Locale.FRENCH).format(number);
    }

    private static String plural(long count, String word) {
        return format(count) + " " + word + (count > 1 ? "s" : "");
    }

    // endregion
}
