package org.starloco.locos.module;

import org.starloco.locos.area.SubArea;
import org.starloco.locos.area.map.GameCase;
import org.starloco.locos.area.map.GameMap;
import org.starloco.locos.area.map.ScriptMapData;
import org.starloco.locos.client.Player;
import org.starloco.locos.event.EventManager;
import org.starloco.locos.game.GameClient;
import org.starloco.locos.game.world.World;
import org.starloco.locos.menu.MenuCatalog;
import org.starloco.locos.util.TimerWaiter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Autopilote : le personnage marche de carte en carte jusqu'a la destination.
 * <p>
 * Graphe = sorties de cartes des scripts (moveEndTeleport), decoupe en zones marchables d'un seul tenant :
 * une carte coupee en deux par un mur compte pour deux etapes distinctes.
 * Chaque carte est un deplacement normal (le meme chemin de code qu'un clic du joueur : {@link GameClient#autoWalk}),
 * donc avec les memes controles, les memes sorties et les suiveurs du maitre.
 */
public final class Autopilote {
    private static final long PERIODE = 200, APRES_CHARGEMENT = 150, MARCHE_MAX = 15_000, CHARGEMENT_MAX = 20_000;
    /** Cartes jamais traversees : prison, sorties speciales (mariage, piege d'Ilot, depart). */
    private static final Set<Integer> INTERDITES = Set.of(666, 8726, 2019, 9588, 6824);
    private static final Pattern MAPDEF = Pattern.compile("MapDef\\(\\s*(\\d+)\\s*,");
    private static final Pattern SORTIE = Pattern.compile("\\[(\\d+)\\]\\s*=\\s*moveEndTeleport\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*\\)");
    private static final Pattern COORD = Pattern.compile("\\[?\\s*(-?\\d{1,3})\\s*[ ,;]\\s*(-?\\d{1,3})\\s*\\]?");
    /** dx, dy en demi-cases a l'ecran, lettre de direction du protocole, cout. */
    private static final int[][] DIRS = {{2, 0, 'a', 17}, {1, 1, 'b', 10}, {0, 2, 'c', 11}, {-1, 1, 'd', 10},
            {-2, 0, 'e', 17}, {-1, -1, 'f', 10}, {0, -2, 'g', 11}, {1, -1, 'h', 10}};

    private static final Map<Integer, Trajet> TRAJETS = new ConcurrentHashMap<>();
    private static final Map<Integer, int[]> ZONES = new ConcurrentHashMap<>();
    private static volatile Map<Integer, List<int[]>> sorties; // carte -> {case, carte d'arrivee, case d'arrivee}

    private static final class Trajet {
        Player p;
        GameClient client;
        Set<Integer> buts;
        String nom;
        final Set<Long> exclus = new HashSet<>(); // passages bloques (groupe agressif, sortie fermee)
        boolean groupe;                           // un passage a ete ecarte a cause d'un groupe
        int carte, chargee, suivante = -1, sortie = -1, faites, reste;
        boolean marche, ecart;
        long depuis, charge, attente;
    }

    private Autopilote() {
    }

    /** Au demarrage : le graphe est calcule a part, pour que le premier trajet ne fige pas le jeu. */
    public static void preparer() {
        if (!Modules.AUTOPILOTE) return;
        Thread fil = new Thread(() -> {
            long debut = System.currentTimeMillis();
            try {
                sorties().keySet().forEach(Autopilote::zones);
                World.world.logger.info("Autopilote : graphe prêt, " + sorties().size() + " cartes en "
                        + (System.currentTimeMillis() - debut) + " ms");
            } catch (Exception e) {
                World.world.logger.error("Autopilote : graphe impossible à préparer", e);
            }
        }, "Autopilote-graphe");
        fil.setDaemon(true);
        fil.setPriority(Thread.MIN_PRIORITY);
        fil.start();
    }

    // region Commande et menu

    /** .auto, .auto stop, .auto 4 -19, .auto astrub */
    public static void commande(Player p, String reste) {
        String q = reste.trim();
        if (q.isEmpty()) {
            String etat = etat(p);
            p.sendMessage((etat.isEmpty() ? "Autopilote : " : etat + " ")
                    + ".auto 4 -19 (position), .auto astrub (lieu, zaap ou donjon), .auto stop.");
        } else if (q.equalsIgnoreCase("stop")) {
            if (!arreter(p, "Autopilote arrêté.")) p.sendMessage("Autopilote : aucun trajet en cours.");
        } else {
            Matcher m = COORD.matcher(q);
            if (m.matches()) {
                p.sendMessage(aller(p, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))));
                return;
            }
            List<MenuCatalog.Destination> lieux = MenuCatalog.destinations(q);
            if (lieux.isEmpty()) p.sendMessage("Autopilote : lieu inconnu. Essaie une position, par exemple .auto 4 -19.");
            else if (lieux.size() > 1) {
                StringJoiner noms = new StringJoiner(", ");
                lieux.stream().limit(8).forEach(l -> noms.add(l.nom()));
                p.sendMessage("Autopilote : plusieurs lieux correspondent : " + noms + ".");
            } else p.sendMessage(aller(p, lieux.get(0).carte(), lieux.get(0).nom()));
        }
    }

    /** Vers une position de la carte du monde (meme continent). Retourne le message a afficher. */
    public static String aller(Player p, int x, int y) {
        if (p.getCurMap() == null) return "Autopilote : impossible maintenant.";
        String nom = "[" + x + "," + y + "]";
        int continent = continent(p.getCurMap().data.subAreaID);
        List<Integer> buts = new ArrayList<>();
        for (org.starloco.locos.area.map.MapData d : World.world.getMapsData())
            if (d.x == x && d.y == y && continent(d.subAreaID) == continent && !INTERDITES.contains(d.id)) buts.add(d.id);
        if (buts.isEmpty()) return "Autopilote : aucune carte en " + nom + " sur ce continent.";
        if (p.getCurMap().getX() == x && p.getCurMap().getY() == y) return "Autopilote : tu es déjà en " + nom + ".";
        return demarrer(p, buts, nom);
    }

    /** Vers une carte precise (zaap, ville, entree de donjon). */
    public static String aller(Player p, int carte, String nom) {
        if (DutyFree.interdit(carte)) return "Autopilote : " + DutyFree.MESSAGE;
        if (p.getCurMap() == null) return "Autopilote : impossible maintenant.";
        if (p.getCurMap().getId() == carte) return "Autopilote : tu es déjà à destination (" + nom + ").";
        return demarrer(p, List.of(carte), nom);
    }

    private static String demarrer(Player p, List<Integer> candidats, String nom) {
        String refus = empechement(p);
        if (refus != null) return "Autopilote : impossible, " + refus + ".";
        if (p.getCurCell() == null || p.getGameClient() == null) return "Autopilote : impossible maintenant.";
        Trajet t = new Trajet();
        t.p = p;
        t.client = p.getGameClient();
        t.nom = nom;
        t.carte = t.chargee = p.getCurMap().getId();
        long debut = System.currentTimeMillis();
        List<int[]> route = route(t.carte, p.getCurCell().getId(), new HashSet<>(candidats), t.exclus);
        World.world.logger.info("Autopilote : trajet vers " + nom + " calculé en " + (System.currentTimeMillis() - debut) + " ms");
        if (route == null) return "Autopilote : aucun chemin à pied jusqu'à " + nom + ".";
        int arrivee = route.get(route.size() - 1)[1];
        t.buts = Set.of(arrivee); // la carte exterieure a cette position, pas une cave qui a les memes coordonnees
        t.reste = route.size();
        t.depuis = System.currentTimeMillis();
        TRAJETS.put(p.getId(), t);
        TimerWaiter.addNext(() -> boucle(t), PERIODE);
        return "Autopilote vers " + nom + " : " + route.size() + (route.size() > 1 ? " cartes" : " carte")
                + ". Clique pour marcher ou tape .auto stop pour l'arrêter.";
    }

    public static String etat(Player p) {
        Trajet t = TRAJETS.get(p.getId());
        return t == null ? "" : "En route vers " + t.nom + " (encore " + t.reste + (t.reste > 1 ? " cartes)." : " carte).");
    }

    // endregion

    // region Evenements du jeu

    /** Le client a fini de charger la carte (paquet GI). */
    public static void carteChargee(Player p) {
        if (p == null) return;
        Trajet t = TRAJETS.get(p.getId());
        if (t == null || p.getCurMap() == null) return;
        t.chargee = p.getCurMap().getId();
        t.charge = System.currentTimeMillis();
        TimerWaiter.addNext(() -> tic(t), APRES_CHARGEMENT);
    }

    /** Le joueur reprend la main (clic pour marcher, interaction, combat demande...). */
    public static void manuel(Player p) {
        if (p != null) arreter(p, "Autopilote arrêté : tu as repris la main.");
    }

    public static boolean arreter(Player p, String message) {
        if (TRAJETS.remove(p.getId()) == null) return false;
        if (message != null) p.sendMessage(message);
        return true;
    }

    // endregion

    // region Deroulement

    private static void boucle(Trajet t) {
        tic(t);
        if (TRAJETS.get(t.p.getId()) == t) TimerWaiter.addNext(() -> boucle(t), PERIODE);
    }

    private static void tic(Trajet t) {
        // Jamais en meme temps qu'un paquet du joueur ; occupe : on repasse au prochain tic.
        if (!t.client.actionLock.tryLock()) return;
        try {
            if (TRAJETS.get(t.p.getId()) == t) avancer(t);
        } catch (Exception e) {
            World.world.logger.error("Autopilote : trajet abandonné", e);
            fin(t, "Autopilote arrêté (erreur).");
        } finally {
            t.client.actionLock.unlock();
        }
    }

    private static void fin(Trajet t, String message) {
        if (TRAJETS.remove(t.p.getId(), t) && message != null) t.p.sendMessage(message);
    }

    private static String empechement(Player p) {
        if (p.getFight() != null) return "tu es en combat";
        if (p.isDead() == 1 || p.isGhost()) return "ton personnage est mort";
        if (p.getExchangeAction() != null) return "une fenêtre est ouverte (PNJ, échange, banque, métier...)";
        if (p.getDoAction()) return "une action est en cours";
        if (p.isInPrison()) return "tu es en prison";
        if (EventManager.isInEvent(p)) return "tu participes à un événement";
        if (p.getBlockMovement()) return "ton personnage ne peut pas bouger";
        if (p.getPodUsed() > p.getMaxPod() && !p.getMorphMode()) return "tu es surchargé";
        return null;
    }

    private static void avancer(Trajet t) {
        Player p = t.p;
        if (!p.isOnline() || p.getGameClient() != t.client || p.getCurMap() == null || p.getCurCell() == null) {
            fin(t, null);
            return;
        }
        String refus = empechement(p);
        if (refus != null) {
            fin(t, "Autopilote arrêté : " + refus + ".");
            return;
        }
        long maintenant = System.currentTimeMillis();
        GameMap map = p.getCurMap();
        int ici = map.getId(), cellule = p.getCurCell().getId();
        if (t.marche) {
            if (ici != t.carte) {
                if (ici != t.suivante) {
                    fin(t, "Autopilote arrêté : tu as changé de carte.");
                    return;
                }
                t.marche = false;
                t.carte = ici;
                t.faites++;
                t.depuis = maintenant;
            } else if (t.client.isWalking()) {
                if (maintenant - t.depuis > MARCHE_MAX - 1000) {
                    t.client.forgetWalk();
                    fin(t, "Autopilote arrêté : le jeu n'a pas confirmé le déplacement.");
                }
                return;
            } else if (t.ecart) {
                t.marche = false;
            } else if (cellule == t.sortie) {
                t.marche = false;
                t.exclus.add(passage(t.carte, t.suivante)); // sortie fermee : on cherche ailleurs
                World.world.logger.info("Autopilote : sortie " + t.sortie + " de la carte " + t.carte + " sans effet");
            } else {
                fin(t, "Autopilote arrêté : déplacement interrompu.");
                return;
            }
        } else if (ici != t.carte) {
            fin(t, "Autopilote arrêté : tu as changé de carte.");
            return;
        }
        if (t.buts.contains(ici)) {
            World.world.logger.info("Autopilote : " + p.getName() + " arrivé, " + t.faites + " cartes, "
                    + (t.faites == 0 ? 0 : t.attente / t.faites) + " ms d'attente moyenne après chargement");
            fin(t, "Autopilote : arrivé à " + t.nom + " !");
            return;
        }
        if (t.chargee != ici) {
            if (maintenant - t.depuis > CHARGEMENT_MAX) fin(t, "Autopilote arrêté : la carte ne s'est pas chargée.");
            return;
        }
        if (maintenant - t.charge < APRES_CHARGEMENT || t.client.isWalking()) return;

        while (true) {
            List<int[]> route = route(ici, cellule, t.buts, t.exclus);
            if (route == null) {
                fin(t, t.groupe ? "Autopilote arrêté : un groupe agressif barre la route."
                        : "Autopilote arrêté : plus de chemin jusqu'à " + t.nom + ".");
                return;
            }
            t.reste = route.size();
            int suivante = route.get(0)[1];
            Set<Integer> cases = new HashSet<>();
            boolean piege = false;
            for (int[] s : sorties().get(ici)) {
                if (s[1] != suivante || zoneArrivee(s[1], s[2]) != route.get(0)[3]) continue;
                if (t.buts.contains(s[1]) || !coince(p, ici, s[1], s[2])) cases.add(s[0]);
                else piege = true;
            }
            if (piege && cases.isEmpty()) t.groupe = true;
            boolean surSortie = cases.remove(cellule) && cases.isEmpty(); // deja sur la sortie : s'ecarter puis revenir
            IntPredicate passe = c -> libre(map, c);
            IntPredicate sansGroupe = passe.and(c -> !map.isAggroByMob(p, c));
            String chemin;
            if (surSortie) chemin = chemin(map.data.width, cellule, sansGroupe, sansGroupe);
            else chemin = chemin(map.data.width, cellule, sansGroupe, cases::contains);
            if (chemin == null) {
                if (!surSortie && chemin(map.data.width, cellule, passe, cases::contains) != null) t.groupe = true;
                t.exclus.add(passage(ici, suivante));
                World.world.logger.info("Autopilote : passage " + ici + " -> " + suivante + " écarté depuis la case "
                        + cellule + " (" + (t.groupe ? "groupe" : "pas de chemin") + ")");
                continue;
            }
            t.suivante = suivante;
            t.sortie = World.world.getCryptManager().cellCode_To_ID(chemin.substring(chemin.length() - 2));
            t.ecart = surSortie;
            t.marche = true;
            t.depuis = maintenant;
            if (t.charge > 0) t.attente += maintenant - t.charge;
            t.client.autoWalk(chemin);
            if (p.getCurMap().getId() == ici && !t.client.isWalking() && p.getCurCell().getId() == cellule)
                fin(t, "Autopilote arrêté : le jeu a refusé le déplacement.");
            return;
        }
    }

    // endregion

    // region Chemin sur une carte

    /** En arrivant la, un groupe agressif ne laisserait au mieux que le demi-tour : on n'y entre pas. */
    private static boolean coince(Player p, int origine, int carte, int arrivee) {
        GameMap map = World.world.getMap(carte);
        Set<Integer> portes = new HashSet<>();
        for (int[] s : sorties().getOrDefault(carte, List.of())) if (s[1] != origine) portes.add(s[0]);
        portes.remove(arrivee);
        return chemin(map.data.width, arrivee, c -> libre(map, c) && !map.isAggroAt(p, c), portes::contains) == null;
    }

    /** Case ou l'on peut passer sans rien declencher. */
    private static boolean libre(GameMap map, int c) {
        GameCase gc = map.getCase(c);
        return gc != null && gc.isWalkable(true, false, -1) && !map.data.cellHasMoveEndActions(c);
    }

    private static int voisine(int width, int count, int cell, int dx, int dy) {
        int stride = 2 * width - 1, rem = cell % stride;
        int x = (rem < width ? 2 * rem : 2 * (rem - width) + 1) + dx;
        int y = 2 * (cell / stride) + (rem < width ? 0 : 1) + dy;
        if (x < 0 || y < 0 || x > 2 * width - 2) return -1;
        int c = (y / 2) * stride + ((y & 1) == 0 ? x / 2 : width + (x - 1) / 2);
        return c < count ? c : -1;
    }

    /** Vrai si le pas ne coupe pas le coin d'un obstacle (directions droites de deux demi-cases). */
    private static boolean pasSur(int width, int count, int cell, int[] d, IntPredicate passe) {
        if (d[0] != 0 && d[1] != 0) return true;
        for (int s = -1; s <= 1; s += 2) {
            int c = voisine(width, count, cell, d[0] == 0 ? s : d[0] / 2, d[1] == 0 ? s : d[1] / 2);
            if (c < 0 || !passe.test(c)) return false;
        }
        return true;
    }

    /**
     * Chemin le plus court (format du paquet GA001, sans la case de depart) vers la premiere case « but » atteinte.
     * On ne traverse que les cases « passe » ; une case but peut etre une sortie, on s'y arrete. null si aucun.
     */
    static String chemin(int width, int depart, IntPredicate passe, IntPredicate but) {
        int count = 2048;
        Map<Integer, Integer> cout = new HashMap<>(), avant = new HashMap<>();
        Map<Integer, Character> sens = new HashMap<>();
        PriorityQueue<int[]> file = new PriorityQueue<>((a, b) -> Integer.compare(a[0], b[0]));
        cout.put(depart, 0);
        file.add(new int[]{0, depart});
        while (!file.isEmpty()) {
            int[] tete = file.poll();
            int c = tete[1];
            if (tete[0] > cout.get(c)) continue;
            if (c != depart && but.test(c)) {
                StringBuilder chemin = new StringBuilder();
                char dernier = 0;
                for (int i = c; i != depart; i = avant.get(i)) {
                    if (sens.get(i) != dernier)
                        chemin.insert(0, sens.get(i) + World.world.getCryptManager().cellID_To_Code(i));
                    dernier = sens.get(i);
                }
                return chemin.toString();
            }
            if (c != depart && !passe.test(c)) continue;
            for (int[] d : DIRS) {
                int n = voisine(width, count, c, d[0], d[1]);
                if (n < 0 || !(passe.test(n) || but.test(n)) || !pasSur(width, count, c, d, passe)) continue;
                int total = tete[0] + d[3];
                if (total >= cout.getOrDefault(n, Integer.MAX_VALUE)) continue;
                cout.put(n, total);
                avant.put(n, c);
                sens.put(n, (char) d[2]);
                file.add(new int[]{total, n});
            }
        }
        return null;
    }

    // endregion

    // region Graphe du monde

    private static int continent(int sousZone) {
        SubArea s = World.world.getSubArea(sousZone);
        return s == null || s.getArea() == null ? -1 : s.getArea().getSuperArea();
    }

    private static boolean marchable(ScriptMapData d, int c) {
        return c >= 0 && c < d.cellsData.cellCount() && d.cellsData.active(c) && d.cellsData.movement(c) > 0
                && World.world.getObjectBySprite(d.cellsData.object2(c)).map(o -> o.isWalkable()).orElse(true);
    }

    /** Zone d'un seul tenant de chaque case (0 = obstacle ou sortie). */
    private static int[] zones(int carte) {
        return ZONES.computeIfAbsent(carte, id -> {
            ScriptMapData d = World.world.getMapData(id).orElseThrow(IllegalStateException::new);
            int count = d.cellsData.cellCount();
            Set<Integer> portes = new HashSet<>(); // sorties du graphe : bien plus rapide que d'interroger Lua case par case
            for (int[] s : sorties().getOrDefault(id, List.of())) portes.add(s[0]);
            IntPredicate passe = c -> marchable(d, c) && !portes.contains(c);
            int[] zone = new int[count];
            int numero = 0;
            for (int depart = 0; depart < count; depart++) {
                if (zone[depart] != 0 || !passe.test(depart)) continue;
                zone[depart] = ++numero;
                ArrayDeque<Integer> file = new ArrayDeque<>(List.of(depart));
                while (!file.isEmpty()) {
                    int c = file.poll();
                    for (int[] dir : DIRS) {
                        int n = voisine(d.width, count, c, dir[0], dir[1]);
                        if (n < 0 || zone[n] != 0 || !passe.test(n) || !pasSur(d.width, count, c, dir, passe)) continue;
                        zone[n] = numero;
                        file.add(n);
                    }
                }
            }
            return zone;
        });
    }

    /** Zones depuis lesquelles on est (case sur une sortie : les zones voisines). */
    private static Set<Integer> zonesDe(int carte, int cell) {
        int[] zone = zones(carte);
        if (cell >= 0 && cell < zone.length && zone[cell] != 0) return Set.of(zone[cell]);
        int width = World.world.getMapData(carte).orElseThrow(IllegalStateException::new).width;
        Set<Integer> autour = new HashSet<>();
        for (int[] d : DIRS) {
            int n = voisine(width, zone.length, cell, d[0], d[1]);
            if (n >= 0 && zone[n] != 0) autour.add(zone[n]);
        }
        return autour;
    }

    private static int zoneArrivee(int carte, int cell) {
        return zonesDe(carte, cell).stream().min(Integer::compare).orElse(0);
    }

    private static boolean touche(int carte, int sortie, Set<Integer> zonesDepart) {
        int[] zone = zones(carte);
        int width = World.world.getMapData(carte).orElseThrow(IllegalStateException::new).width;
        for (int[] d : DIRS) {
            int n = voisine(width, zone.length, sortie, d[0], d[1]);
            if (n >= 0 && zonesDepart.contains(zone[n])
                    && pasSur(width, zone.length, sortie, d, c -> zone[c] != 0)) return true;
        }
        return false;
    }

    private static long passage(int de, int vers) {
        return ((long) de << 32) | vers;
    }

    /**
     * Suite d'etapes {carte quittee, carte d'arrivee, case d'arrivee, zone d'arrivee} vers une des cartes « buts »,
     * ou null. Entre plusieurs cartes a la meme position, la mieux reliee a ses voisines (l'exterieur) gagne.
     */
    private static List<int[]> route(int carte, int cell, Set<Integer> buts, Set<Long> exclus) {
        Map<Integer, List<int[]>> graphe = sorties();
        Map<Long, int[]> avant = new HashMap<>();
        Map<Long, Long> pere = new HashMap<>();
        ArrayDeque<long[]> file = new ArrayDeque<>();
        Set<Integer> departs = zonesDe(carte, cell);
        file.add(new long[]{carte, -1});
        long meilleur = -1;
        int note = -1;
        Set<Integer> vues = new HashSet<>();
        while (!file.isEmpty()) {
            long[] n = file.poll();
            int m = (int) n[0];
            Set<Integer> zonesIci = n[1] < 0 ? departs : Set.of((int) n[1]);
            for (int[] s : graphe.getOrDefault(m, List.of())) {
                if (exclus.contains(passage(m, s[1])) || !touche(m, s[0], zonesIci)) continue;
                int zone = zoneArrivee(s[1], s[2]);
                long cle = passage(s[1], zone);
                if (zone == 0 || avant.containsKey(cle) || (s[1] == carte && departs.contains(zone))) continue;
                avant.put(cle, new int[]{m, s[1], s[2], zone});
                pere.put(cle, n[1] < 0 ? -1L : passage(m, (int) n[1]));
                if (buts.contains(s[1]) && vues.add(s[1])) {
                    int ouverture = ouverture(s[1]);
                    if (ouverture > note) {
                        note = ouverture;
                        meilleur = cle;
                    }
                    if (buts.size() == 1 || ouverture >= 3) break;
                }
                file.add(new long[]{s[1], zone});
            }
            if (meilleur >= 0 && (buts.size() == 1 || note >= 3)) break;
        }
        if (meilleur < 0) return null;
        LinkedList<int[]> route = new LinkedList<>();
        for (long k = meilleur; k >= 0; k = pere.get(k)) route.addFirst(avant.get(k));
        return route;
    }

    /** Nombre de directions (N, S, E, O) vers lesquelles la carte a une sortie : une carte du monde exterieur. */
    private static int ouverture(int carte) {
        ScriptMapData d = World.world.getMapData(carte).orElseThrow(IllegalStateException::new);
        Set<String> cotes = new HashSet<>();
        for (int[] s : sorties().getOrDefault(carte, List.of())) {
            ScriptMapData v = World.world.getMapData(s[1]).orElseThrow(IllegalStateException::new);
            if (Math.abs(v.x - d.x) + Math.abs(v.y - d.y) == 1) cotes.add((v.x - d.x) + "," + (v.y - d.y));
        }
        return cotes.size();
    }

    private static Map<Integer, List<int[]>> sorties() {
        Map<Integer, List<int[]>> g = sorties;
        if (g != null) return g;
        synchronized (Autopilote.class) {
            if (sorties != null) return sorties;
            Map<Integer, List<int[]>> lu = new HashMap<>();
            // Comme ScriptVM : l'archive maps.zip si elle existe (serveur installe), sinon le dossier.
            Path dossier = Paths.get("scripts", "data", "maps"), archive = Paths.get("scripts", "data", "maps.zip");
            try (FileSystem zip = Files.exists(archive) ? FileSystems.newFileSystem(archive) : null;
                 Stream<Path> fichiers = Files.walk(zip == null ? dossier : zip.getPath("/"))) {
                fichiers.filter(f -> f.toString().endsWith(".lua")).forEach(f -> lire(f, lu));
            } catch (IOException e) {
                throw new IllegalStateException("scripts des cartes illisibles", e);
            }
            return sorties = lu;
        }
    }

    private static void lire(Path fichier, Map<Integer, List<int[]>> graphe) {
        String texte;
        try {
            texte = new String(Files.readAllBytes(fichier), StandardCharsets.ISO_8859_1);
        } catch (IOException e) {
            return;
        }
        Matcher def = MAPDEF.matcher(texte);
        if (!def.find()) return;
        ScriptMapData ici = World.world.getMapData(Integer.parseInt(def.group(1))).orElse(null);
        if (ici == null || INTERDITES.contains(ici.id)) return;
        Matcher m = SORTIE.matcher(texte);
        while (m.find()) {
            int cell = Integer.parseInt(m.group(1)), carte = Integer.parseInt(m.group(2)), arrivee = Integer.parseInt(m.group(3));
            ScriptMapData la = World.world.getMapData(carte).orElse(null);
            // Seulement ce que le serveur fera vraiment : case declencheuse marchable, arrivee praticable.
            if (la == null || carte == ici.id || INTERDITES.contains(carte) || !marchable(ici, cell)
                    || !ici.cellHasMoveEndActions(cell) || !marchable(la, arrivee)) continue;
            graphe.computeIfAbsent(ici.id, k -> new ArrayList<>()).add(new int[]{cell, carte, arrivee});
        }
    }

    // endregion
}
