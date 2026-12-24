package org.starloco.locos.menu;

import org.starloco.locos.area.SubArea;
import org.starloco.locos.area.map.CellsDataProvider;
import org.starloco.locos.area.map.ScriptMapData;
import org.starloco.locos.entity.map.InteractiveObjectTemplate;
import org.starloco.locos.fight.spells.Spell;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.ObjectTemplate;
import org.starloco.locos.util.Pair;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.stream.Collectors;

/** Listes affichees par le menu. Construites une fois le monde charge, puis en lecture seule. */
public final class MenuCatalog {
    record Item(int id, String name, String search, int type, int level, int pod) {
    }

    record Place(String key, String group, String name, int map, int cell, int x, int y) {
    }

    /** Type d'objet -> famille|nom. Les types absents de cette liste s'affichent « Type n ». */
    private static final Map<Integer, String> TYPES = new HashMap<>();
    /** Objets qui n'ont de sens que crees par un mecanisme du jeu : les donner tels quels casse l'inventaire. */
    private static final Set<Integer> BLOCKED_TYPES = Set.of(
            Constant.ITEM_TYPE_BENEDICTION, Constant.ITEM_TYPE_MALEDICTION, Constant.ITEM_TYPE_RP_BUFF,
            Constant.ITEM_TYPE_PERSO_SUIVEUR, Constant.ITEM_TYPE_CERTIFICAT_CHANIL,
            Constant.ITEM_TYPE_PIERRE_AME_PLEINE, Constant.ITEM_TYPE_FANTOME_FAMILIER, 124, 125);
    /** Fragment magique : son contenu vient du concasseur. */
    private static final int FRAGMENT = 8378;

    static final Map<Integer, String> JOBS = new LinkedHashMap<>();
    static final Map<Integer, String> MAGE_JOBS = new LinkedHashMap<>();

    /** Sorts enseignes par les parchemins de sort du serveur (table objectsactions, type 6). */
    private static final int[] SCROLL_SPELLS = {350, 364, 367, 368, 369, 370, 373, 390, 391, 392, 393, 394, 395, 396, 397,
            410, 412, 416, 418, 420, 421, 422, 423, 424, 425, 426, 427};

    private static final String[] AREAS = new String[51];
    /** Villes et villages : nom, carte. La cellule vient du zaap. */
    private static final Object[][] TOWNS = {
            {"Astrub", 7411}, {"Bonta", 4263}, {"Brâkmar", 5295}, {"Village d'Amakna", 951}, {"Sufokia", 1913},
            {"Port de Madrestam", 164}, {"Village des Brigandins", 6855}, {"Village des Éleveurs (Koalaks)", 8785},
            {"Village de Pandala", 8037}, {"Village côtier d'Otomaï", 10643}, {"Village de la Canopée", 11170},
            {"Village des Zoths", 11210}, {"Incarnam, sortie du temple", 10297}};
    /** Donjons : nom, carte d'entree (table donjons), premiere salle et sa cellule (Dungeons.lua), ou 0. */
    private static final Object[][] DUNGEONS = {
            {"Incarnam", 10359, 10360, 364}, {"Ensablé", 10155, 10156, 247}, {"Dragoeufs", 7858, 0, 0},
            {"Dragoeufs, sanctuaire", 9788, 0, 0}, {"Canidés", 9787, 9645, 451}, {"Minotoror, labyrinthe", 9538, 0, 0},
            {"Minotot", 9877, 0, 0}, {"Tofus", 1384, 9521, 451}, {"Tofu Royal", 9527, 0, 0}, {"Skeunk", 9503, 8969, 393},
            {"Bworks", 9470, 9750, 351}, {"Bworker", 4786, 7530, 385}, {"Dragon Cochon, labyrinthe", 9397, 0, 0},
            {"Dragon Cochon, antre", 8541, 0, 0}, {"Abraknydes", 9127, 8713, 292}, {"Chêne Mou", 8721, 8714, 112},
            {"Koulosse", 8905, 8950, 408}, {"Firefoux", 8467, 8279, 408}, {"Bulbes", 8244, 8289, 317},
            {"Kitsounes", 8236, 8502, 388}, {"Pandikazes", 8167, 8282, 444}, {"Champs", 7453, 9768, 306},
            {"Rat Noir (Brâkmar)", 6738, 10194, 450}, {"Rat Blanc (Bonta)", 6536, 10200, 50},
            {"Rats du château d'Amakna", 0, 10141, -1}, {"Qu'Tan", 4919, 11965, 366}, {"Ilyzaelle", 4383, 11971, 32},
            {"Maître Corbac", 2985, 9589, 436}, {"Squelettes", 2109, 2110, 118}, {"Bouftous", 1856, 2073, 409},
            {"Scarafeuilles", 1298, 9775, 436}, {"Forgerons", 1130, 2085, 408}, {"Craqueleurs", 749, 9578, 384},
            {"Tynril, laboratoire", 10509, 0, 0}, {"Grotte Hesque", 10722, 0, 0}, {"Arche d'Otomaï", 11066, 0, 0},
            {"Canopée du Kimbo", 11136, 0, 0}, {"Goulet du Rasboul", 11260, 0, 0}, {"Kralamoure géant, antre", 0, 10693, -1},
            {"Blops", 11878, 11881, 120}, {"Blop Multicolore", 11891, 11892, 436}, {"Fungus", 11927, 11931, 436},
            {"Familiers, sanctuaire", 0, 8979, -1}};

    static {
        types("Équipement", "1 Amulettes;9 Anneaux;10 Ceintures;11 Bottes;16 Coiffes;17 Capes;81 Sacs à dos;82 Boucliers;"
                + "23 Dofus;18 Familiers;97 Montures (certificats);113 Objets vivants");
        types("Armes et outils", "2 Arcs;3 Baguettes;4 Bâtons;5 Dagues;6 Épées;7 Marteaux;8 Pelles;19 Haches;20 Outils;21 Pioches;"
                + "22 Faux;102 Arbalètes;114 Armes magiques;83 Pierres d'âme;99 Filets de capture");
        types("Consommables", "12 Potions;13 Parchemins d'expérience;28 Nourriture à bonus;33 Pains;37 Bières;42 Bonbons;"
                + "43 Potions d'oubli de sort;44 Potions d'oubli de métier;45 Potions d'oubli de maîtrise;49 Poissons comestibles;"
                + "69 Viandes comestibles;70 Teintures;73 Maîtrises;74 Fées d'artifice;75 Parchemins de sort;"
                + "76 Parchemins de caractéristique;79 Boissons;86 Potions d'oubli percepteur;87 Parchemins de recherche;"
                + "89 Cadeaux;93 Objets d'élevage;94 Objets utilisables;100 Sacs et bourses;112 Prismes;116 Potions de familier");
        types("Ressources", "15 Ressources diverses;26 Potions de forgemagie;34 Céréales;35 Fleurs;36 Plantes;38 Bois;39 Minerais;"
                + "40 Alliages;41 Poissons;46 Fruits;47 Os;48 Poudres;50 Pierres précieuses;51 Pierres brutes;52 Farines;53 Plumes;"
                + "54 Poils;55 Étoffes;56 Cuirs;57 Laines;58 Graines;59 Peaux;60 Huiles;61 Peluches;62 Poissons vidés;63 Viandes;"
                + "64 Viandes conservées;65 Queues;66 Métarias;68 Légumes;71 Équipement d'alchimie;78 Runes de forgemagie;95 Planches;"
                + "96 Écorces;98 Racines;103 Pattes;104 Ailes;105 Oeufs;106 Oreilles;107 Carapaces;108 Bourgeons;109 Yeux;110 Gelées;"
                + "111 Coquilles;115 Fragments d'âme");
        types("Divers", "14 Dons;24 Objets de quête;25 Documents;27 Transformations;72 Oeufs de familier;80 Objets de mission;"
                + "29 Bénédictions;30 Malédictions;31 Bonus de rôle;32 Personnages suiveurs;77 Certificats de chanil;85 Pierres d'âme pleines;"
                + "90 Fantômes de familier;84 Clefs;88 Pierres magiques;119 Cartes d'archimonstre 1;120 Cartes d'archimonstre 2;121 Cartes d'archimonstre 3;"
                + "122 Cartes d'archimonstre 4;123 Paquets de cartes;126 Tourmenteurs, mutations");

        names(JOBS, "2 Bûcheron;11 Forgeur d'épées;13 Sculpteur d'arcs;14 Forgeur de marteaux;15 Cordonnier;16 Bijoutier;"
                + "17 Forgeur de dagues;18 Sculpteur de bâtons;19 Sculpteur de baguettes;20 Forgeur de pelles;24 Mineur;25 Boulanger;"
                + "26 Alchimiste;27 Tailleur;28 Paysan;31 Forgeur de haches;36 Pêcheur;41 Chasseur;56 Boucher;58 Poissonnier;"
                + "60 Forgeur de boucliers;65 Bricoleur");
        names(MAGE_JOBS, "43 Forgemage de dagues;44 Forgemage d'épées;45 Forgemage de marteaux;46 Forgemage de pelles;"
                + "47 Forgemage de haches;48 Sculptemage d'arcs;49 Sculptemage de baguettes;50 Sculptemage de bâtons;62 Cordomage;"
                + "63 Joaillomage;64 Costumage");

        Map<Integer, String> areas = new HashMap<>();
        names(areas, "0 Amakna;1 Île des Wabbits;2 Île de Moon;3 Prison;4 Tainéla;5 Sufokia;6 Forêt des Abraknydes;7 Bonta;"
                + "8 Plaine de Cania;11 Brâkmar;12 Lande de Sidimote;13 Territoire des Dopeuls;14 Village des Brigandins;"
                + "15 Foire du Trool;16 Foire du Trool;17 Tainéla;18 Astrub;19 Pandala;20 Pandala eau;21 Pandala terre;22 Pandala feu;"
                + "23 Pandala air;24 Pandala donjon;25 Champ du Repos;26 Labyrinthe du Dragon Cochon;27 Donjon Abraknyde;"
                + "28 Montagne des Koalaks;29 Donjon des Tofus;30 Île du Minotoror;31 Labyrinthe du Minotoror;"
                + "32 Bibliothèque du Maître Corbac;33 Donjon des Canidés;34 Caverne du Koulosse;35 Repaire de Skeunk;"
                + "36 Sanctuaire des Familiers;37 Donjon des Craqueleurs;38 Duty Free;39 Donjon des Bworks;"
                + "40 Donjon des Scarafeuilles;41 Donjon des Champs;42 Zone Arctique;43 Donjon du Dragon Cochon;"
                + "44 Donjon des Dragoeufs;45 Incarnam;46 Île d'Otomaï;47 Village des Zoths;48 Île de Frigost;49 Amakna;"
                + "50 Cimes de Cania");
        areas.forEach((id, name) -> AREAS[id] = name);
    }

    volatile List<Item> items;
    final Map<String, Place> places = new LinkedHashMap<>();
    final Map<Integer, String> spells = new LinkedHashMap<>();

    private static MenuCatalog shared;

    public record Destination(int carte, String nom) {
    }

    static synchronized MenuCatalog get() {
        if (shared == null) shared = new MenuCatalog();
        return shared;
    }

    /** Lieux dont le nom contient tous les mots ; un nom exact l'emporte, une carte n'est citee qu'une fois. */
    public static List<Destination> destinations(String query) {
        String text = normalize(query);
        if (text.isEmpty()) return List.of();
        List<Place> all = new ArrayList<>(get().places.values());
        List<Place> found = all.stream().filter(p -> normalize(p.name()).equals(text)).collect(Collectors.toList());
        if (found.isEmpty())
            found = all.stream().filter(p -> Arrays.stream(text.split(" ")).allMatch(normalize(p.name())::contains))
                    .collect(Collectors.toList());
        Map<Integer, Destination> byMap = new LinkedHashMap<>();
        for (Place p : found) byMap.putIfAbsent(p.map(), new Destination(p.map(), p.name()));
        return new ArrayList<>(byMap.values());
    }

    /** Les niveaux et les pods ont pu changer (module Objets). */
    void relire() {
        List<Item> items = new ArrayList<>();
        for (ObjectTemplate template : World.world.getObjTemplates()) {
            if (refusal(template) != null) continue;
            String name = clean(template.getName());
            if (name.isEmpty()) name = "Objet " + template.getId();
            items.add(new Item(template.getId(), name, normalize(name), template.getType(), template.getLevel(), template.getPod()));
        }
        items.sort(Comparator.comparing(Item::search).thenComparing(Item::id));
        this.items = Collections.unmodifiableList(items);
    }

    MenuCatalog() {
        relire();

        for (Object[] town : TOWNS) addPlace("ville", (String) town[0], (int) town[1], -1);
        new TreeMap<>(Constant.ZAAPS).entrySet().stream()
                .sorted(Comparator.comparing(zaap -> normalize(zoneName(zaap.getKey()))))
                .forEach(zaap -> addPlace("zaap", zoneName(zaap.getKey()), zaap.getKey(), zaap.getValue()));
        Arrays.stream(DUNGEONS).sorted(Comparator.comparing(dungeon -> normalize((String) dungeon[0]))).forEach(dungeon -> {
            addPlace("donjon", dungeon[0] + " : entrée", (int) dungeon[1], -1);
            addPlace("donjon", dungeon[0] + " : 1re salle", (int) dungeon[2], (int) dungeon[3]);
        });
        for (int id : SCROLL_SPELLS) {
            Spell spell = World.world.getSort(id);
            if (spell != null && spell.getStatsByLevel(1) != null) spells.put(id, clean(spell.getName()));
        }
    }

    /** Pourquoi cet objet ne peut pas etre donne, ou null s'il peut l'etre. */
    public static String refusal(ObjectTemplate template) {
        int type = template.getType();
        if (BLOCKED_TYPES.contains(type) || template.getId() == FRAGMENT)
            return "Cet objet est créé par le jeu lui-même et ne peut pas être donné.";
        if (type == Constant.ITEM_TYPE_FAMILIER && World.world.getPets(template.getId()) == null)
            return "Ce familier n'est pas configuré sur le serveur.";
        if (type == Constant.ITEM_TYPE_OBJET_ELEVAGE && template.getStrTemplate().isEmpty())
            return "Cet objet d'élevage n'est pas configuré sur le serveur.";
        if (type == Constant.ITEM_TYPE_CERTIF_MONTURE && template.getId() != 7806
                && Constant.getMountColorByParchoTemplate(template.getId()) < 1)
            return "Cette monture n'est pas configurée sur le serveur.";
        return null;
    }

    static Map<String, Object> typeInfo(int type) {
        String[] parts = TYPES.getOrDefault(type, "Divers|Type " + type).split("\\|");
        return Map.of("id", type, "famille", parts[0], "nom", parts[1]);
    }

    List<Item> search(String query, int type, int minLevel, int maxLevel) {
        String text = normalize(query);
        String[] words = text.isEmpty() ? new String[0] : text.split(" ");
        Integer id = text.matches("[0-9]{1,6}") ? Integer.valueOf(text) : null;
        return items.stream()
                .filter(item -> type < 0 || item.type == type)
                .filter(item -> item.level >= minLevel && item.level <= maxLevel)
                .filter(item -> id != null && item.id == id || Arrays.stream(words).allMatch(item.search::contains))
                .sorted(Comparator.comparingInt(item -> id != null && item.id == id ? 0 : item.search.equals(text) ? 1
                        : item.search.startsWith(text) ? 2 : 3))
                .collect(Collectors.toList());
    }

    private void addPlace(String group, String name, int map, int cell) {
        if (map <= 0) return;
        ScriptMapData data = World.world.getMapData(map).orElse(null);
        if (data == null) return;
        if (cell < 0 && data.zaapCell != null) cell = data.zaapCell;
        if (cell < 0 || !isFree(data, cell)) cell = freeCell(data, cell);
        if (cell < 0) return;
        String key = group + "-" + map;
        places.put(key, new Place(key, group, name, map, cell, data.x, data.y));
    }

    static String zoneName(int map) {
        SubArea zone = World.world.getMapData(map).map(data -> World.world.getSubArea(data.subAreaID)).orElse(null);
        if (zone == null) return "Zone inconnue";
        String name = clean(zone.getName());
        if (name.endsWith(" la Canop")) name += "ée"; // nom coupe dans la base
        if (!name.isEmpty()) name = name.substring(0, 1).toUpperCase(Locale.FRENCH) + name.substring(1);
        int area = zone.getArea() == null ? -1 : zone.getArea().getId();
        String areaName = area >= 0 && area < AREAS.length ? AREAS[area] : null;
        return areaName == null || normalize(name).contains(normalize(areaName)) ? name : name + " (" + areaName + ")";
    }

    /** La cellule existe, on peut s'y tenir et rien d'interactif n'y est pose. */
    public static boolean isFree(ScriptMapData data, int cell) {
        CellsDataProvider cells = data.cellsData;
        return cell >= 0 && cell < cells.cellCount() && cells.active(cell) && cells.movement(cell) > 0
                && World.world.getObjectBySprite(cells.object2(cell)).map(InteractiveObjectTemplate::isWalkable).orElse(true);
    }

    /**
     * Choisit une cellule d'arrivee dans la plus grande partie accessible de la carte, sans declencheur
     * (sortie, piege...), pres de la cellule demandee, sinon du PNJ, sinon du centre. -1 s'il n'y en a pas.
     */
    static int freeCell(ScriptMapData data, int near) {
        int count = data.cellsData.cellCount(), width = data.width, stride = 2 * width - 1;
        List<Integer> best = List.of();
        boolean[] seen = new boolean[count];
        for (int start = 0; start < count; start++) {
            if (seen[start] || !isFree(data, start)) continue;
            List<Integer> zone = new ArrayList<>(List.of(start));
            seen[start] = true;
            for (int i = 0; i < zone.size(); i++) {
                int cell = zone.get(i), column = cell % stride;
                int[] next = {column == width - 1 ? -1 : cell + width, column == 0 ? -1 : cell + width - 1,
                        column == 0 ? -1 : cell - width, column == width - 1 ? -1 : cell - width + 1};
                for (int other : next) {
                    if (other < 0 || other >= count || seen[other] || !isFree(data, other)) continue;
                    seen[other] = true;
                    zone.add(other);
                }
            }
            if (zone.size() > best.size()) best = zone;
        }
        if (near < 0 || near >= count) {
            Iterator<Pair<Integer, Integer>> npcs = data.getNPCs().values().iterator();
            near = npcs.hasNext() ? npcs.next().first : count / 2;
        }
        int target = near;
        return best.stream()
                .filter(cell -> cell != target && !data.cellHasMoveEndActions(cell))
                .min(Comparator.comparingDouble(cell -> distance(cell, target, width))).orElse(-1);
    }

    private static double distance(int a, int b, int width) {
        int stride = 2 * width - 1;
        int columnA = a % stride, columnB = b % stride;
        int x = (columnA < width ? 2 * columnA : 2 * (columnA - width) + 1) - (columnB < width ? 2 * columnB : 2 * (columnB - width) + 1);
        int y = 2 * (a / stride) + (columnA < width ? 0 : 1) - 2 * (b / stride) - (columnB < width ? 0 : 1);
        return Math.hypot(x, y);
    }

    /** Corrige les noms enregistres deux fois en UTF-8 (« BiÃ¨re ») et retire les espaces en trop. */
    static String clean(String name) {
        if (name == null) return "";
        if (name.indexOf('Ã') >= 0) {
            String fixed = new String(name.getBytes(Charset.forName("windows-1252")), StandardCharsets.UTF_8);
            if (fixed.indexOf('\uFFFD') < 0 && fixed.indexOf('?') == name.indexOf('?')) name = fixed;
        }
        return name.trim().replaceAll("\\s+", " ");
    }

    public static String normalize(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.FRENCH).replace("œ", "oe").replace("æ", "ae"), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static void types(String family, String list) {
        Map<Integer, String> names = new HashMap<>();
        names(names, list);
        names.forEach((id, name) -> TYPES.put(id, family + "|" + name));
    }

    private static void names(Map<Integer, String> target, String list) {
        for (String entry : list.split(";")) {
            int space = entry.indexOf(' ');
            target.put(Integer.parseInt(entry.substring(0, space)), entry.substring(space + 1));
        }
    }
}
