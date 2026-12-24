package org.starloco.locos.menu;

import org.starloco.locos.area.map.ScriptMapData;
import org.starloco.locos.client.Player;
import org.starloco.locos.entity.monster.MobGroupDef;
import org.starloco.locos.entity.monster.Monster;
import org.starloco.locos.entity.monster.MonsterGrade;
import org.starloco.locos.entity.npc.NpcTemplate;
import org.starloco.locos.game.GameClient;
import org.starloco.locos.game.world.World;
import org.starloco.locos.job.Job;
import org.starloco.locos.kernel.Config;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.kernel.Main;
import org.starloco.locos.module.Archimonstres;
import org.starloco.locos.module.Butin;
import org.starloco.locos.module.ButinTiers;
import org.starloco.locos.module.Modules;
import org.starloco.locos.module.Pnj;
import org.starloco.locos.module.Tiers;
import org.starloco.locos.object.ObjectSet;
import org.starloco.locos.object.ObjectTemplate;
import org.starloco.locos.util.Pair;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Encyclopedie du menu : objets, monstres, et surtout qui lache quoi, ou et a quel taux. L'index est calcule une fois,
 * au demarrage ; les taux le sont a chaque demande, avec la prospection du personnage et le taux du serveur.
 *
 * Les taux suivent Fight.java (region Drop) et Tiers.addDrops : si l'un change, changer « chance » ici.
 */
public final class Encyclopedie {
    /** Fight : sans defi reussi, le butin est quand meme multiplie par 1 + 1/100. */
    private static final double DEFI = 1.01;
    /** Fight : arme etheree si getRandomValue(0, 100) >= 98, puis 5 % de base. */
    private static final double ETHEREE = 3 / 101.0, ETHEREE_BASE = 5;
    private static final Map<Integer, String> SETS = new HashMap<>();
    /** Objet, metier, niveau : ce qui se recolte (scripts/data/skills). */
    private static final String RECOLTES = "421 26 0;428 26 10;395 26 20;380 26 30;593 26 40;594 26 50;7059 26 50;289 28 0;400 28 10;"
            + "533 28 20;401 28 30;423 28 40;7018 28 50;532 28 50;405 28 60;425 28 70;303 2 0;473 2 10;476 2 20;460 2 30;2358 2 35;"
            + "2357 2 35;471 2 40;461 2 50;7013 2 50;474 2 60;449 2 70;7925 2 75;472 2 80;7016 2 80;470 2 90;7014 2 100;312 24 0;"
            + "441 24 10;442 24 20;443 24 30;445 24 40;444 24 50;7032 24 50;350 24 60;446 24 70;313 24 80;7033 24 100;1782 36 0;"
            + "1844 36 0;603 36 0;1847 36 10;1794 36 10;1779 36 40;1801 36 70;598 36 0;1757 36 0;1750 36 0;1805 36 20;600 36 20;"
            + "1784 36 50;602 36 75;2187 36 0;1759 36 0";

    private static final class Zone {
        final String nom;
        final boolean fixe;
        int cartes, carte, x, y, poids;
        MenuCatalog.Place entree;

        Zone(String nom, boolean fixe) {
            this.nom = nom;
            this.fixe = fixe;
        }
    }

    /** Ou vit un monstre, et combien de fois chacun de ses grades y est propose. */
    private static final class Presence {
        final Map<Integer, Integer> grades = new TreeMap<>();
        final Map<String, Zone> zones = new LinkedHashMap<>();
        boolean rare;

        void ajouter(ScriptMapData carte, Map<Integer, Integer> grades, boolean fixe) {
            grades.forEach((grade, fois) -> this.grades.merge(grade, fois, Integer::sum));
            Zone zone = zones.computeIfAbsent(carte.subAreaID + (fixe ? "f" : ""), cle -> new Zone(MenuCatalog.zoneName(carte.id), fixe));
            zone.cartes++;
            int poids = grades.values().stream().mapToInt(Integer::intValue).sum();
            if (poids > zone.poids || poids == zone.poids && carte.id < zone.carte) {
                zone.poids = poids;
                zone.carte = carte.id;
                zone.x = carte.x;
                zone.y = carte.y;
            }
        }
    }

    /** Ce qui multiplie le butin pour un personnage. */
    record Facteurs(String nom, int prospection, double conquete, int serveur) {
        double total() {
            return Math.max(1, prospection / 100.0) * conquete * DEFI * serveur;
        }
    }

    /** Un objet sur un monstre : taux moyen, minimum et maximum selon le grade, en % par monstre tue. */
    record Gain(Monster monstre, int objet, String condition, double taux, double min, double max, double butin, double equipement,
                double baseMin, double baseMax) {
    }

    private static Encyclopedie shared;

    private final Map<Integer, Presence> presences = new HashMap<>();
    private final List<World.Drop> partout = new ArrayList<>();
    /** Monstre -> objet -> condition -> lignes de butin ; un equipement du tirage a au moins la condition vide. */
    private final Map<Integer, Map<Integer, Map<String, List<World.Drop>>>> butins = new HashMap<>();
    /** Monstre -> objet -> part du tirage d'equipement, par grade. */
    private final Map<Integer, Map<Integer, Map<Integer, Double>>> parts = new HashMap<>();
    private final Map<Integer, Set<Monster>> sources = new HashMap<>();
    private final Map<Integer, List<int[]>> usages = new HashMap<>();
    private final Map<Integer, Integer> metiers = new HashMap<>();
    private final Map<Integer, int[]> recoltes = new HashMap<>();
    private final Map<Integer, Integer> panoplies = new HashMap<>();
    private final Map<Integer, List<Map<String, Object>>> vendeurs = new HashMap<>();
    private final Map<Integer, int[]> etherees = new HashMap<>();
    private volatile Map<String, Object> liste;

    /** Nom d'une panoplie, note par ObjectSetData : le serveur ne le garde pas. */
    public static void setName(int id, String nom) {
        SETS.put(id, nom == null ? "" : nom);
    }

    public static String setName(int id) {
        return SETS.getOrDefault(id, "");
    }

    static synchronized Encyclopedie get() {
        if (shared == null) shared = new Encyclopedie();
        return shared;
    }

    /** Les niveaux ont pu changer (module Objets). */
    static synchronized void relire() {
        if (shared != null) shared.liste = shared.construireListe();
    }

    // region Index

    private Encyclopedie() {
        long debut = System.currentTimeMillis();
        lireCartes();
        lireButin();
        lireObjets();
        this.liste = construireListe();
        Main.logger.info("Encyclopédie : " + ((List<?>) liste.get("objets")).size() + " objets, " + presences.size()
                + " monstres sur les cartes, prête en " + (System.currentTimeMillis() - debut) + " ms.");
    }

    private void lireCartes() {
        Map<Integer, String> noms = lireNoms();
        Map<Integer, List<ScriptMapData>> parZone = new HashMap<>();
        Map<Integer, Map<ScriptMapData, Integer>> pnj = new HashMap<>();
        Collection<ScriptMapData> cartes = World.world.getMapsData();
        for (ScriptMapData carte : cartes.stream().sorted(Comparator.comparingInt(c -> c.id)).toList()) {
            if (carte.mobGroupsMaxCount > 0) {
                Map<Integer, Map<Integer, Integer>> ici = new HashMap<>();
                for (MonsterGrade grade : carte.mobPossibles)
                    ici.computeIfAbsent(grade.getTemplate().getId(), id -> new HashMap<>()).merge(grade.getGrade(), 1, Integer::sum);
                ici.forEach((id, grades) -> presence(id).ajouter(carte, grades, false));
                if (!ici.isEmpty()) parZone.computeIfAbsent(carte.subAreaID, id -> new ArrayList<>()).add(carte);
            }
            Map<Integer, Map<Integer, Integer>> fixes = new HashMap<>();
            for (MobGroupDef groupe : carte.getStaticGroups())
                for (Pair<Integer, List<Integer>> monstre : groupe.gradesForMobs)
                    for (int grade : monstre.second) fixes.computeIfAbsent(monstre.first, id -> new HashMap<>()).merge(grade, 1, Integer::sum);
            fixes.forEach((id, grades) -> presence(id).ajouter(carte, grades, true));
            carte.getNPCs().keySet().forEach(id -> pnj.computeIfAbsent(id, cle -> new LinkedHashMap<>()).merge(carte, 1, Integer::sum));
        }
        // Un archimonstre remplace son monstre normal dans un groupe ordinaire.
        for (int id : List.copyOf(presences.keySet())) {
            int archi = Archimonstres.archi(id);
            Monster monstre = World.world.getMonstre(archi);
            if (archi == 0 || monstre == null) continue;
            List<Map.Entry<String, Zone>> zones = presences.get(id).zones.entrySet().stream().filter(zone -> !zone.getValue().fixe).toList();
            if (zones.isEmpty()) continue;
            Presence presence = presence(archi);
            zones.forEach(zone -> presence.zones.put(zone.getKey(), zone.getValue()));
            hasard(presence, monstre);
        }
        World.world.getExtraMonsters().forEach((id, lieux) -> {
            Monster monstre = World.world.getMonstre(id);
            if (monstre == null || Archimonstres.managed(monstre) || presences.containsKey(id)) return;
            Presence presence = new Presence();
            lieux.forEach((regions, zones) -> zones.keySet().stream().flatMap(texte -> Arrays.stream(texte.split(",")))
                    .map(String::trim).filter(texte -> texte.matches("\\d+")).map(Integer::valueOf).distinct()
                    .forEach(zone -> parZone.getOrDefault(zone, List.of()).forEach(carte -> presence.ajouter(carte, Map.of(1, 1), false))));
            if (presence.zones.isEmpty()) return;
            presence.grades.clear();
            hasard(presence, monstre);
            presences.put(id, presence);
        });
        presences.keySet().removeIf(id -> World.world.getMonstre(id) == null);

        // Salle de donjon connue du menu : proposer l'entree plutot que la salle.
        Map<Integer, MenuCatalog.Place> entrees = new HashMap<>();
        MenuCatalog.Place derniere = null;
        for (MenuCatalog.Place lieu : MenuCatalog.get().places.values()) {
            if (!lieu.group().equals("donjon")) continue;
            if (lieu.name().endsWith(" : entrée")) derniere = lieu;
            String donjon = lieu.name().replaceAll(" : [^:]+$", "");
            MenuCatalog.Place entree = derniere != null && derniere.name().startsWith(donjon + " : ") ? derniere : lieu;
            if (lieu != entree) World.world.getMapData(lieu.map()).ifPresent(carte -> entrees.putIfAbsent(carte.subAreaID, entree));
        }
        presences.values().forEach(presence -> presence.zones.values().stream().filter(zone -> zone.fixe)
                .forEach(zone -> World.world.getMapData(zone.carte).ifPresent(carte -> zone.entree = entrees.get(carte.subAreaID))));

        pnj.forEach((id, lieux) -> {
            NpcTemplate modele = World.world.getNPCTemplate(id);
            if (modele == null) return;
            try {
                ScriptMapData carte = lieux.keySet().iterator().next();
                for (int[] vente : modele.fixedSales()) {
                    Map<String, Object> vendeur = new LinkedHashMap<>();
                    vendeur.put("pnj", id);
                    vendeur.put("nom", noms.getOrDefault(id, "Marchand"));
                    vendeur.put("prix", vente[1]);
                    vendeur.put("monnaie", vente[2] > 0 && World.world.getObjTemplate(vente[2]) != null ? nom(World.world.getObjTemplate(vente[2])) : vente[2] == 0 || vente[2] == -1 ? "kamas" : "points");
                    vendeur.put("zone", MenuCatalog.zoneName(carte.id));
                    vendeur.put("carte", carte.id);
                    vendeur.put("x", carte.x);
                    vendeur.put("y", carte.y);
                    vendeurs.computeIfAbsent(vente[0], cle -> new ArrayList<>()).add(vendeur);
                }
            } catch (RuntimeException e) {
                Main.logger.warn("Encyclopédie : ventes du PNJ " + id + " illisibles (" + e.getMessage() + ")");
            }
        });
    }

    private Presence presence(int monstre) {
        return presences.computeIfAbsent(monstre, id -> new Presence());
    }

    /** Monstre tire avec Monster.getRandomGrade : un des cinq premiers grades, au hasard. */
    private static void hasard(Presence presence, Monster monstre) {
        presence.rare = true;
        monstre.getGrades().keySet().stream().sorted().limit(5).forEach(grade -> presence.grades.put(grade, 1));
    }

    private static Map<Integer, String> lireNoms() {
        Map<Integer, String> noms = new HashMap<>();
        try (InputStream in = Encyclopedie.class.getResourceAsStream("/menu/pnj.txt")) {
            if (in != null) new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().map(ligne -> ligne.split(";", 2))
                    .forEach(ligne -> noms.put(Integer.valueOf(ligne[0]), ligne[1]));
        } catch (IOException e) {
            Main.logger.warn("Encyclopédie : noms des PNJ illisibles");
        }
        return noms;
    }

    private void lireButin() {
        // DropData donne le meme objet Drop a tous les monstres quand la ligne vaut pour tous.
        Map<World.Drop, Integer> fois = new IdentityHashMap<>();
        List<Monster> monstres = World.world.getMonstres().stream().filter(Objects::nonNull).toList();
        for (Monster monstre : monstres) for (World.Drop drop : monstre.getDrops()) fois.merge(drop, 1, Integer::sum);
        fois.forEach((drop, nombre) -> { if (nombre > 1) partout.add(drop); });
        Set<World.Drop> communs = Collections.newSetFromMap(new IdentityHashMap<>());
        communs.addAll(partout);
        for (Monster monstre : monstres) {
            Map<Integer, Map<String, List<World.Drop>>> butin = new LinkedHashMap<>();
            butins.put(monstre.getId(), butin);
            for (World.Drop drop : monstre.getDrops()) {
                if (communs.contains(drop)) continue;
                sources.computeIfAbsent(drop.getObjectId(), id -> new LinkedHashSet<>()).add(monstre);
                butin.computeIfAbsent(drop.getObjectId(), id -> new LinkedHashMap<>()).computeIfAbsent(condition(drop), id -> new ArrayList<>()).add(drop);
            }
            if (!Modules.TIERS) continue;
            Map<Integer, Map<Integer, Double>> objets = new HashMap<>();
            for (Map.Entry<Integer, MonsterGrade> grade : monstre.getGrades().entrySet())
                if (grade.getValue() != null) ButinTiers.shares(monstre, grade.getValue().getLevel()).forEach((objet, part) ->
                        objets.computeIfAbsent(objet, id -> new HashMap<>()).put(grade.getKey(), part));
            parts.put(monstre.getId(), objets);
            objets.keySet().forEach(objet -> {
                sources.computeIfAbsent(objet, id -> new LinkedHashSet<>()).add(monstre);
                butin.computeIfAbsent(objet, id -> new LinkedHashMap<>()).computeIfAbsent("", id -> new ArrayList<>());
            });
        }
        int maximum = World.world.getExperiences().players.maxLevel();
        List<ObjectTemplate> armes = World.world.getObjTemplates().stream().filter(objet -> etheree(objet) && objet.getType() != 93).toList();
        for (int niveau = 1; niveau <= maximum; niveau++) {
            // Meme choix que Fight : la derniere arme de World.getEtherealWeapons, dans l'ordre de la table des objets.
            ObjectTemplate choix = null;
            for (ObjectTemplate arme : armes) if (Math.max(0, niveau - 5) < arme.getLevel() && arme.getLevel() < niveau + 5) choix = arme;
            if (choix == null) continue;
            int n = niveau;
            etherees.compute(choix.getId(), (id, bornes) -> bornes == null ? new int[]{n, n} : new int[]{bornes[0], n});
        }
    }

    private static boolean etheree(ObjectTemplate objet) {
        return objet.getStrTemplate().contains("32c#");
    }

    private void lireObjets() {
        for (Job metier : World.world.getJobs())
            for (List<Integer> objets : metier.getCrafts().values()) for (int objet : objets) metiers.putIfAbsent(objet, metier.getId());
        for (ObjectTemplate objet : World.world.getObjTemplates()) {
            List<World.Couple<Integer, Integer>> recette = World.world.getCraft(objet.getId());
            if (recette != null) for (World.Couple<Integer, Integer> ingredient : recette)
                usages.computeIfAbsent(ingredient.first, id -> new ArrayList<>()).add(new int[]{objet.getId(), ingredient.second});
        }
        for (int id : SETS.keySet()) {
            ObjectSet panoplie = World.world.getItemSet(id);
            if (panoplie != null) for (ObjectTemplate objet : panoplie.getItemTemplates()) panoplies.putIfAbsent(objet.getId(), id);
        }
        for (String recolte : RECOLTES.split(";")) {
            String[] mots = recolte.split(" ");
            recoltes.put(Integer.valueOf(mots[0]), new int[]{Integer.parseInt(mots[1]), Integer.parseInt(mots[2])});
        }
    }

    private Map<String, Object> construireListe() {
        Set<Integer> seDrop = partout.stream().map(World.Drop::getObjectId).collect(Collectors.toSet());
        sources.forEach((objet, monstres) -> { if (monstres.stream().anyMatch(m -> presences.containsKey(m.getId()))) seDrop.add(objet); });
        seDrop.addAll(etherees.keySet());
        List<Object> objets = new ArrayList<>(), monstres = new ArrayList<>();
        Set<Integer> types = new TreeSet<>();
        for (ObjectTemplate objet : World.world.getObjTemplates()) {
            types.add(objet.getType());
            objets.add(List.of(objet.getId(), nom(objet), objet.getType(), objet.getLevel(), seDrop.contains(objet.getId()) ? 1 : 0, etheree(objet) ? 1 : 0));
        }
        for (Monster monstre : World.world.getMonstres()) {
            if (monstre == null || ButinTiers.nameOf(monstre.getId()).isBlank()) continue;
            int[] niveaux = niveaux(monstre);
            monstres.add(List.of(monstre.getId(), nom(monstre), genre(monstre), niveaux[0], niveaux[1], presences.containsKey(monstre.getId()) ? 1 : 0));
        }
        return Map.of("objets", objets, "monstres", monstres, "types", types.stream().map(MenuCatalog::typeInfo).toList());
    }

    // endregion

    // region Taux

    private static Facteurs facteurs(Player joueur) {
        int serveur = Config.rateDrop;
        if (joueur == null) return new Facteurs("", 100, 1, serveur);
        GameClient client = joueur.getGameClient();
        boolean verrou = false;
        try {
            verrou = client != null && client.actionLock.tryLock(50, TimeUnit.MILLISECONDS);
            return new Facteurs(joueur.getName(), org.starloco.locos.fight.Fighter.prospection(joueur.getTotalStats(true)),
                    World.world.getConquestBonus(joueur), serveur);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Facteurs(joueur.getName(), 100, 1, serveur);
        } finally {
            if (verrou) client.actionLock.unlock();
        }
    }

    /** Chance en %, pour un monstre de ce grade, que le jet de Fight reussisse. */
    private static double chance(World.Drop drop, int grade, Facteurs f) {
        World.Drop copie = drop.copy(grade);
        if (copie == null) return 0;
        if (drop.getAction() == 1) return borner(copie.getLocalPercent() * f.prospection / 100);
        if (drop.getAction() == 4) return 100; // etape de quete en cours : toujours gagne
        if (drop.getCeil() * Butin.threshold() > (int) (f.prospection * DEFI)) return 0;
        return borner(copie.getLocalPercent() * f.total());
    }

    private static double borner(double taux) {
        return Math.max(0, Math.min(100, taux));
    }

    private Map<Integer, Integer> grades(Monster monstre) {
        Presence presence = presences.get(monstre.getId());
        if (presence != null && !presence.grades.isEmpty()) return presence.grades;
        return monstre.getGrades().keySet().stream().collect(Collectors.toMap(grade -> grade, grade -> 1, (a, b) -> a, TreeMap::new));
    }

    /** Tout le butin d'un monstre, ou un seul objet (0 : tous), sans ce que tous les monstres lachent. */
    private List<Gain> gains(Monster monstre, int seul, Facteurs f) {
        Map<Integer, Map<String, List<World.Drop>>> tout = butins.getOrDefault(monstre.getId(), Map.of()),
                groupes = seul == 0 ? tout : tout.containsKey(seul) ? Map.of(seul, tout.get(seul)) : Map.of();
        Map<Integer, Map<Integer, Double>> equipements = parts.getOrDefault(monstre.getId(), Map.of());
        Map<Integer, Integer> grades = grades(monstre);
        List<Gain> gains = new ArrayList<>();
        groupes.forEach((objet, conditions) -> conditions.forEach((condition, drops) -> {
            double somme = 0, butins = 0, equipes = 0, min = 100, max = 0, baseMin = Double.MAX_VALUE, baseMax = 0;
            int poids = 0;
            for (Map.Entry<Integer, Integer> grade : grades.entrySet()) {
                double rate = 1, base = 0;
                for (World.Drop drop : drops) {
                    rate *= 1 - chance(drop, grade.getKey(), f) / 100;
                    World.Drop copie = drop.copy(grade.getKey());
                    if (copie != null) base += copie.getLocalPercent();
                }
                double equipement = condition.isEmpty() && Modules.TIERS ? Tiers.chance(monstre, World.world.getObjTemplate(objet).getLevel(), Tiers.prospecting(f.prospection)) * equipements.getOrDefault(objet, Map.of()).getOrDefault(grade.getKey(), 0.0) : 0;
                double butin = 100 * (1 - rate), total = 100 * (1 - rate * (1 - equipement / 100));
                poids += grade.getValue();
                somme += total * grade.getValue();
                butins += butin * grade.getValue();
                equipes += equipement * grade.getValue();
                min = Math.min(min, total);
                max = Math.max(max, total);
                baseMin = Math.min(baseMin, base);
                baseMax = Math.max(baseMax, base);
            }
            if (poids > 0 && max > 0)
                gains.add(new Gain(monstre, objet, condition, somme / poids, min, max, butins / poids, equipes / poids, baseMin, baseMax));
        }));
        gains.sort(Comparator.comparingDouble((Gain gain) -> -gain.taux).thenComparingInt(Gain::objet));
        return gains;
    }

    /** Condition d'un butin en francais ; vide s'il n'y en a pas. */
    private static String condition(World.Drop drop) {
        String texte = drop.getCondition();
        switch (drop.getAction()) {
            case 1:
                return "Viande : arme de chasse équipée et métier Chasseur niveau " + Math.max(1, drop.getLevel());
            case 2:
            case 7:
                String zones = Arrays.stream(texte.split(",")).filter(id -> id.trim().matches("\\d+")).map(id -> MenuCatalog.zoneName(Integer.parseInt(id.trim())))
                        .distinct().limit(3).collect(Collectors.joining(", "));
                return "Seulement à cet endroit : " + (zones.isEmpty() ? "carte " + texte : zones) + (drop.getAction() == 7 ? ", si tu n'en as pas déjà" : "");
            case 3:
                return texte.equals("1") ? "Seulement en territoire de Bonta" : texte.equals("0") || texte.equals("2") ? "Seulement en territoire de Brâkmar"
                        : texte.equals("3") ? "Seulement en territoire mercenaire" : "";
            case 4:
                return "Seulement pendant la quête qui le demande";
            case 5:
                return "Seulement si tu n'en as pas déjà";
            case 6:
                ObjectTemplate objet = texte.matches("\\d+") ? World.world.getObjTemplate(Integer.parseInt(texte)) : null;
                return "Il faut avoir « " + (objet == null ? "objet " + texte : nom(objet)) + " » sur soi" + (texte.equals("2039") ? ", sur la carte 7388" : "");
            case 8:
                return "Par lot de " + texte.replace(",", " à ");
            default:
                return "";
        }
    }

    // endregion

    // region Reponses

    Map<String, Object> liste() {
        return liste;
    }

    private static Map<String, Object> calcul(Facteurs f) {
        return Map.of("nom", f.nom, "prospection", f.prospection, "serveur", f.serveur, "conquete", arrondi(f.conquete), "facteur", arrondi(f.total()));
    }

    /** Meilleur taux de chaque objet, sur les monstres presents. */
    Map<String, Object> taux(Player joueur) {
        Facteurs f = facteurs(joueur);
        Map<Integer, Double> meilleurs = new HashMap<>();
        Map<Integer, Double> rares = new HashMap<>(); // un archimonstre ne compte que s'il est seul a lacher l'objet
        for (int id : presences.keySet())
            for (Gain gain : gains(World.world.getMonstre(id), 0, f)) (presences.get(id).rare ? rares : meilleurs).merge(gain.objet, arrondi(gain.taux), Math::max);
        for (World.Drop drop : partout) meilleurs.merge(drop.getObjectId(), arrondi(chance(drop, 1, f)), Math::max);
        rares.forEach(meilleurs::putIfAbsent);
        return Map.of("calcul", calcul(f), "meilleurs", meilleurs);
    }

    Map<String, Object> objet(int id, Player joueur) {
        ObjectTemplate objet = World.world.getObjTemplate(id);
        if (objet == null) throw new MenuException(404, "Cet objet n'existe pas.");
        Facteurs f = facteurs(joueur);
        Map<String, Object> fiche = resume(objet);
        fiche.put("pods", objet.getPod());
        fiche.put("refus", Objects.requireNonNullElse(MenuCatalog.refusal(objet), ""));
        fiche.put("effets", Effets.lire(objet));
        fiche.put("conditions", Effets.conditions(objet.getConditions()));
        fiche.put("calcul", calcul(f));
        if (Modules.TIERS && Tiers.eligible(objet)) fiche.put("tiers", Tiers.parts());

        List<Gain> gains = new ArrayList<>();
        for (Monster monstre : sources.getOrDefault(id, Set.of())) gains.addAll(gains(monstre, id, f));
        gains.sort(Comparator.comparing((Gain gain) -> !presences.containsKey(gain.monstre.getId())).thenComparing(gain -> presences.containsKey(gain.monstre.getId()) && presences.get(gain.monstre.getId()).rare).thenComparingDouble(gain -> -gain.taux)
                .thenComparingInt(gain -> gain.monstre.getId()));
        fiche.put("drops", gains.stream().map(gain -> {
            Map<String, Object> ligne = resume(gain.monstre);
            taux(ligne, gain);
            return ligne;
        }).toList());
        partout.stream().filter(drop -> drop.getObjectId() == id).findFirst().ifPresent(drop -> fiche.put("partout", commun(drop, f)));
        int[] niveaux = etherees.get(id);
        if (niveaux != null) fiche.put("etheree", Map.of("min", niveaux[0], "max", niveaux[1], "taux", arrondi(ETHEREE * borner(ETHEREE_BASE * f.total()))));

        Integer panoplie = panoplies.get(id);
        if (panoplie != null) {
            ObjectSet ensemble = World.world.getItemSet(panoplie);
            List<Object> bonus = new ArrayList<>();
            for (int nombre = 2; nombre <= ensemble.getItemTemplates().size(); nombre++) {
                String texte = bonus(ensemble, nombre);
                if (!texte.isEmpty()) bonus.add(List.of(nombre, texte));
            }
            fiche.put("panoplie", Map.of("nom", MenuCatalog.clean(SETS.get(panoplie)), "bonus", bonus,
                    "objets", ensemble.getItemTemplates().stream().distinct().map(Encyclopedie::resume).toList()));
        }
        List<World.Couple<Integer, Integer>> recette = World.world.getCraft(id);
        if (recette != null && !recette.isEmpty()) {
            Map<String, Object> fabrication = new LinkedHashMap<>();
            fabrication.put("metier", metier(metiers.getOrDefault(id, 0)));
            fabrication.put("niveau", niveauRecette(recette.size()));
            fabrication.put("objets", recette.stream().map(ingredient -> quantite(ingredient.first, ingredient.second)).filter(Objects::nonNull).toList());
            fiche.put("recette", fabrication);
        }
        fiche.put("usages", usages.getOrDefault(id, List.of()).stream().map(usage -> quantite(usage[0], usage[1])).filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(usage -> (int) usage.get("niveau"))).toList());
        fiche.put("vendeurs", vendeurs.getOrDefault(id, List.of()).stream().map(vendeur -> { // renomme depuis Admin > PNJ
            String nom = Pnj.nom((int) vendeur.get("pnj"));
            if (nom == null) return vendeur;
            Map<String, Object> copie = new LinkedHashMap<>(vendeur);
            copie.put("nom", nom);
            return copie;
        }).toList());
        int[] recolte = recoltes.get(id);
        if (recolte != null) fiche.put("recolte", Map.of("metier", metier(recolte[0]), "niveau", Math.max(1, recolte[1])));
        return fiche;
    }

    private static String bonus(ObjectSet panoplie, int nombre) {
        try {
            return panoplie.getBonusStatByItemNumb(nombre).getEffects().entrySet().stream().filter(stat -> stat.getValue() != 0)
                    .map(stat -> Effets.stat(stat.getKey(), stat.getValue(), stat.getValue())).filter(Objects::nonNull).collect(Collectors.joining(", "));
        } catch (IndexOutOfBoundsException e) {
            return "";
        }
    }

    Map<String, Object> monstre(int id, Player joueur) {
        Monster monstre = World.world.getMonstre(id);
        if (monstre == null) throw new MenuException(404, "Ce monstre n'existe pas.");
        Facteurs f = facteurs(joueur);
        Map<String, Object> fiche = resume(monstre);
        fiche.put("calcul", calcul(f));
        Set<Integer> vus = grades(monstre).keySet();
        fiche.put("grades", monstre.getGrades().entrySet().stream().filter(grade -> grade.getValue() != null && vus.contains(grade.getKey()))
                .sorted(Map.Entry.comparingByKey()).map(grade -> List.of(grade.getValue().getLevel(), grade.getValue().getPdv(),
                        grade.getValue().getPa(), grade.getValue().getPm(), grade.getValue().getBaseXp())).toList());
        Presence presence = presences.get(id);
        fiche.put("lieux", presence == null ? List.of() : presence.zones.values().stream()
                .sorted(Comparator.comparingInt((Zone zone) -> -zone.cartes)).map(zone -> {
                    Map<String, Object> lieu = new LinkedHashMap<>();
                    lieu.put("nom", zone.nom);
                    lieu.put("cartes", zone.cartes);
                    lieu.put("carte", zone.carte);
                    lieu.put("x", zone.x);
                    lieu.put("y", zone.y);
                    lieu.put("fixe", zone.fixe);
                    if (zone.entree != null) lieu.put("entree", Map.of("cle", zone.entree.key(), "nom", zone.entree.name()));
                    return lieu;
                }).toList());
        int autre = Archimonstres.normal(id) != id ? Archimonstres.normal(id) : Archimonstres.archi(id);
        if (autre != 0 && World.world.getMonstre(autre) != null) fiche.put("autre", resume(World.world.getMonstre(autre)));
        if (Modules.TIERS && !parts.getOrDefault(id, Map.of()).isEmpty()) fiche.put("tirage", arrondi(ButinTiers.total(monstre, Tiers.prospecting(f.prospection))));
        fiche.put("butin", gains(monstre, 0, f).stream().filter(gain -> World.world.getObjTemplate(gain.objet) != null).map(gain -> {
            Map<String, Object> ligne = resume(World.world.getObjTemplate(gain.objet));
            taux(ligne, gain);
            return ligne;
        }).toList());
        fiche.put("partout", partout.stream().sorted(Comparator.comparingDouble(drop -> -chance(drop, 1, f))).map(drop -> {
            Map<String, Object> ligne = resume(World.world.getObjTemplate(drop.getObjectId()));
            ligne.putAll(commun(drop, f));
            return ligne;
        }).toList());
        return fiche;
    }

    private static Map<String, Object> commun(World.Drop drop, Facteurs f) {
        double taux = arrondi(chance(drop, 1, f)), base = drop.copy(1) == null ? 0 : arrondi(drop.copy(1).getLocalPercent());
        return Map.of("taux", taux, "min", taux, "max", taux, "butin", taux, "equipement", 0, "base", List.of(base, base), "condition", condition(drop));
    }

    private static void taux(Map<String, Object> ligne, Gain gain) {
        ligne.put("taux", arrondi(gain.taux));
        ligne.put("min", arrondi(gain.min));
        ligne.put("max", arrondi(gain.max));
        ligne.put("butin", arrondi(gain.butin));
        ligne.put("equipement", arrondi(gain.equipement));
        ligne.put("base", List.of(arrondi(gain.baseMin), arrondi(gain.baseMax)));
        ligne.put("condition", gain.condition);
    }

    private static Map<String, Object> resume(ObjectTemplate objet) {
        Map<String, Object> resume = new LinkedHashMap<>();
        resume.put("id", objet.getId());
        resume.put("nom", nom(objet));
        resume.put("type", objet.getType());
        resume.put("genre", MenuCatalog.typeInfo(objet.getType()).get("nom"));
        resume.put("niveau", objet.getLevel());
        return resume;
    }

    private Map<String, Object> resume(Monster monstre) {
        Map<String, Object> resume = new LinkedHashMap<>();
        int[] niveaux = niveaux(monstre);
        Presence presence = presences.get(monstre.getId());
        resume.put("id", monstre.getId());
        resume.put("nom", nom(monstre));
        resume.put("sorte", genre(monstre));
        resume.put("niveaux", niveaux);
        resume.put("present", presence != null);
        resume.put("rare", presence != null && presence.rare);
        List<String> zones = presence == null ? List.of() : presence.zones.values().stream()
                .sorted(Comparator.comparingInt((Zone zone) -> -zone.cartes)).map(zone -> zone.nom).distinct().toList();
        resume.put("zones", zones.subList(0, Math.min(2, zones.size())));
        resume.put("autresZones", Math.max(0, zones.size() - 2));
        return resume;
    }

    private static Map<String, Object> quantite(int id, int quantite) {
        ObjectTemplate objet = World.world.getObjTemplate(id);
        if (objet == null) return null;
        Map<String, Object> resume = resume(objet);
        resume.put("quantite", quantite);
        return resume;
    }

    private int[] niveaux(Monster monstre) {
        IntSummaryStatistics niveaux = grades(monstre).keySet().stream().map(monstre.getGrades()::get).filter(Objects::nonNull)
                .mapToInt(MonsterGrade::getLevel).summaryStatistics();
        return niveaux.getCount() == 0 ? new int[]{0, 0} : new int[]{niveaux.getMin(), niveaux.getMax()};
    }

    /** 0 : normal, 1 : archimonstre, 2 : boss. */
    private static int genre(Monster monstre) {
        return monstre.isBoss() ? 2 : monstre.isArchMonster() || Archimonstres.managed(monstre) ? 1 : 0;
    }

    private static String nom(ObjectTemplate objet) {
        String nom = MenuCatalog.clean(objet.getName().replaceAll("`SRVT:[A-Z_]*`?", "")); // renvois a un texte du client
        return nom.isEmpty() ? "Objet " + objet.getId() : nom;
    }

    private static String nom(Monster monstre) {
        String nom = MenuCatalog.clean(ButinTiers.nameOf(monstre.getId()));
        return nom.isEmpty() ? "Monstre " + monstre.getId() : nom;
    }

    static String metier(int id) {
        return MenuCatalog.JOBS.getOrDefault(id, MenuCatalog.MAGE_JOBS.getOrDefault(id, id == 1 ? "Tout le monde" : ""));
    }

    /** Premier niveau de metier qui ouvre assez de cases (JobConstant.getTotalCaseByJobLevel). */
    private static int niveauRecette(int cases) {
        for (int niveau = 1; niveau <= 100; niveau++)
            if (org.starloco.locos.job.JobConstant.getTotalCaseByJobLevel(niveau) >= cases) return niveau;
        return 100;
    }

    private static double arrondi(double valeur) {
        if (valeur == 0) return 0;
        return new java.math.BigDecimal(valeur).round(new java.math.MathContext(6)).doubleValue();
    }

    // endregion
}
