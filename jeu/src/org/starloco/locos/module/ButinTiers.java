package org.starloco.locos.module;

import org.starloco.locos.area.map.ScriptMapData;
import org.starloco.locos.client.Player;
import org.starloco.locos.entity.monster.MobGroupDef;
import org.starloco.locos.entity.monster.Monster;
import org.starloco.locos.entity.monster.MonsterGrade;
import org.starloco.locos.game.world.World;
import org.starloco.locos.menu.MenuCatalog;
import org.starloco.locos.object.ObjectTemplate;
import org.starloco.locos.util.Pair;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * Chaque monstre a une petite liste fixe d'equipements : ceux de son butin d'origine, ceux qui portent son nom, puis
 * d'autres de son niveau. Elle se recalcule a l'identique a chaque demarrage (aucun hasard, seulement les numeros).
 */
public final class ButinTiers {
    // ---------- Reglages ----------
    /** Equipements par monstre : taille normale, et maximum quand il en faut plus pour que chaque objet existe. */
    static final int SIZE = 6, MAX_SIZE = 8;
    /** Part, en %, du premier objet de la liste (l'objet « vedette ») ; les autres se partagent le reste. */
    static final int STAR = 50;
    /** Mots trop courants pour rapprocher un objet d'un monstre. */
    private static final Set<String> COMMON = Set.of("royal", "royale", "grand", "grande", "petit", "petite", "maitre", "chef", "noir",
            "noire", "blanc", "blanche", "rouge", "bleu", "bleue", "vert", "verte", "jaune", "rose", "violet", "guerrier", "sauvage", "jeune",
            "sombre", "malade", "ancien", "ancienne", "fou", "folle", "bois", "pierre", "terre", "chance", "force", "esprit", "gardien",
            "garde", "seigneur", "legendaire", "magique", "forgeron", "boulanger", "mineur", "chasseur", "voleur", "guerriere", "fantome",
            "invisible", "mort", "vivant", "glace", "geant", "geante", "sacre", "sacree", "dragon", "cochon", "champ", "champs", "plaines",
            "foret", "village", "marteau", "epee", "baton", "anneau", "amulette", "coiffe", "ceinture", "bottes", "baguette", "dague", "dagues",
            "pelle", "hache", "bouclier", "cape", "guerre", "eau", "feu", "air", "neutre", "aventurier", "dopeul", "disciple", "apprenti");

    record Mob(int id, String name, int level, List<Integer> own, boolean present) {
    }

    record Item(int id, String name, int level) {
    }

    /** Noms des monstres : le serveur ne les garde pas en memoire. Remplis par MonsterData. */
    private static final Map<Integer, String> NAMES = new HashMap<>();
    private static volatile Map<Integer, List<Integer>> lists = Map.of();
    private static volatile Set<Integer> present = Set.of();

    private ButinTiers() {
    }

    public static void name(int id, String name) {
        NAMES.put(id, name == null ? "" : name);
    }

    public static String nameOf(int id) {
        return NAMES.getOrDefault(id, "");
    }

    /** Part de chaque objet, entre 0 et 1, quand ce monstre lache un equipement : exactement ce que tire pick. */
    public static Map<Integer, Double> shares(Monster monster, int level) {
        List<Integer> list = list(monster.getId());
        Map<Integer, Double> shares = new LinkedHashMap<>();
        if (list.isEmpty()) {
            List<ObjectTemplate> near = Tiers.pool().stream().filter(item -> near(level, item.getLevel())).toList();
            near.forEach(item -> shares.put(item.getId(), 1.0 / near.size()));
        } else for (int i = 0; i < list.size(); i++)
            shares.merge(list.get(i), list.size() == 1 ? 1 : i == 0 ? STAR / 100.0 : (1 - STAR / 100.0) / (list.size() - 1), Double::sum);
        return shares;
    }

    /** Chance totale, en %, qu'un monstre de ce niveau lache un equipement de sa liste. */
    private static double total(Monster monster, int level, double prospecting) {
        return shares(monster, level).entrySet().stream()
                .mapToDouble(share -> share.getValue() * Tiers.chance(monster, World.world.getObjTemplate(share.getKey()).getLevel(), prospecting)).sum();
    }

    public static double total(Monster monster, double prospecting) {
        return total(monster, level(monster), prospecting);
    }

    private static String percent(double value) {
        return String.format(Locale.FRANCE, value < 1 ? "%.2f %%" : "%.1f %%", value);
    }

    // ---------- Calcul (sans serveur) ----------

    private static int mix(int monster, int item) {
        int h = monster * 0x9E3779B1 + item * 0x85EBCA6B;
        h ^= h >>> 15;
        h *= 0xC2B2AE35;
        return (h ^ h >>> 13) & 0x7FFFFFFF;
    }

    static Set<String> words(String name) {
        return Arrays.stream(MenuCatalog.normalize(name).split(" ")).map(word -> word.length() > 5 && (word.endsWith("s") || word.endsWith("x"))
                ? word.substring(0, word.length() - 1) : word).filter(word -> word.length() >= 4 && !COMMON.contains(word)).collect(Collectors.toSet());
    }

    static boolean near(int monster, int item) {
        int[] range = Tiers.levels(monster);
        return item >= range[0] && item <= range[1];
    }

    static Map<Integer, List<Integer>> plan(List<Mob> mobs, List<Item> items) {
        Map<Integer, List<Integer>> result = new TreeMap<>();
        Map<Integer, Set<String>> itemWords = new HashMap<>();
        items.forEach(item -> itemWords.put(item.id, words(item.name)));
        for (Mob mob : mobs) {
            Set<String> words = words(mob.name);
            List<Integer> list = new ArrayList<>(mob.own.stream().distinct().limit(SIZE - 1).toList());
            Map<Integer, Integer> common = new HashMap<>();
            for (Item item : items)
                if (item.level <= mob.level * 12 / 10 + 10 && item.level >= mob.level / 2 - 10) {
                    int count = (int) itemWords.get(item.id).stream().filter(words::contains).count();
                    if (count > 0) common.put(item.id, count);
                }
            common.keySet().stream().filter(id -> !list.contains(id)).sorted(Comparator.comparingInt((Integer id) -> -common.get(id))
                    .thenComparingInt(id -> mix(mob.id, id)).thenComparingInt(id -> id)).limit(Math.max(0, SIZE - 1 - list.size())).forEach(list::add);
            result.put(mob.id, list);
        }
        // Chaque objet sur au moins un monstre present en jeu : celui de son niveau dont la liste est la plus courte.
        List<Mob> present = mobs.stream().filter(Mob::present).toList();
        Set<Integer> covered = present.stream().flatMap(mob -> result.get(mob.id).stream()).collect(Collectors.toSet());
        for (Item item : items.stream().sorted(Comparator.comparingInt((Item item) -> -item.level).thenComparingInt(Item::id)).toList()) {
            if (covered.contains(item.id)) continue;
            present.stream().filter(mob -> result.get(mob.id).size() < MAX_SIZE)
                    .min(Comparator.comparingInt((Mob mob) -> near(mob.level, item.level) ? 0 : Math.abs(mob.level - item.level) + 1)
                            .thenComparingInt(mob -> result.get(mob.id).size()).thenComparingInt(mob -> mix(mob.id, item.id)).thenComparingInt(Mob::id))
                    .ifPresent(mob -> result.get(mob.id).add(item.id));
        }
        for (Mob mob : mobs) {
            List<Integer> list = result.get(mob.id);
            items.stream().filter(item -> near(mob.level, item.level) && !list.contains(item.id))
                    .sorted(Comparator.comparingInt((Item item) -> mix(mob.id, item.id)).thenComparingInt(Item::id))
                    .limit(Math.max(0, SIZE - list.size())).forEach(item -> list.add(item.id));
        }
        return result;
    }

    /** Objet tire dans une liste ; « roll » est entre 0 et 1. */
    static int draw(List<Integer> list, double roll) {
        double star = STAR / 100.0;
        if (list.size() == 1 || roll < star) return list.get(0);
        return list.get(1 + Math.min(list.size() - 2, (int) ((roll - star) / (1 - star) * (list.size() - 1))));
    }

    // ---------- Serveur ----------

    private static int level(Monster monster) {
        List<Integer> levels = monster.getGrades().values().stream().filter(Objects::nonNull).map(MonsterGrade::getLevel).sorted().toList();
        return levels.isEmpty() ? 1 : levels.get(levels.size() / 2);
    }

    /** Appele une fois, a la fin du chargement du serveur. */
    public static void prepare() {
        if (!Modules.TIERS) return;
        try {
            Set<Integer> seen = new HashSet<>();
            for (ScriptMapData map : World.world.getMapsData()) {
                if (map.mobGroupsMaxCount > 0) for (MonsterGrade grade : map.mobPossibles) seen.add(grade.getTemplate().getId());
                for (MobGroupDef group : map.getStaticGroups())
                    for (Pair<Integer, List<Integer>> mob : group.gradesForMobs) seen.add(mob.first);
            }
            List<Item> items = Tiers.pool().stream().map(item -> new Item(item.getId(), item.getName(), item.getLevel())).toList();
            List<Mob> mobs = new ArrayList<>();
            for (Monster monster : World.world.getMonstres()) {
                if (monster == null || Archimonstres.normal(monster.getId()) != monster.getId()) continue;
                int level = level(monster);
                mobs.add(new Mob(monster.getId(), NAMES.getOrDefault(monster.getId(), ""), level, own(monster, level), seen.contains(monster.getId())));
            }
            mobs.sort(Comparator.comparingInt(Mob::id));
            Map<Integer, List<Integer>> plan = plan(mobs, items);
            present = seen;
            lists = plan;
            Set<Integer> found = seen.stream().flatMap(id -> plan.getOrDefault(id, List.of()).stream()).collect(Collectors.toSet());
            long count = items.stream().filter(item -> found.contains(item.id)).count();
            World.world.logger.info("Module tiers : " + count + " equipements sur " + items.size() + " existent sur les " + seen.size() + " monstres des cartes.");
        } catch (RuntimeException e) {
            World.world.logger.error("Module tiers : listes non calculees, tirage par niveau", e);
        }
    }

    /** Equipements du butin d'origine, sans condition de quete et pas trop au-dessus du monstre. */
    private static List<Integer> own(Monster monster, int level) {
        return monster.getDrops().stream().filter(drop -> drop.getAction() == -1).map(drop -> World.world.getObjTemplate(drop.getObjectId()))
                .filter(template -> Tiers.eligible(template) && template.getLevel() <= level * 13 / 10 + 15).map(ObjectTemplate::getId)
                .distinct().sorted(Comparator.comparingInt(id -> mix(monster.getId(), id))).toList();
    }

    private static List<Integer> list(int monster) {
        return lists.getOrDefault(Archimonstres.normal(monster), List.of());
    }

    static ObjectTemplate pick(Monster monster, int level) {
        List<Integer> list = list(monster.getId());
        return list.isEmpty() ? Tiers.pick(level) : World.world.getObjTemplate(draw(list, ThreadLocalRandom.current().nextDouble()));
    }

    // ---------- Commandes .butin et .ou ----------

    public static boolean handle(Player player, String message) {
        String[] words = message.trim().split("\\s+", 2);
        String command = MenuCatalog.normalize(words[0]), text = words.length > 1 ? words[1] : "";
        if (!Modules.TIERS || !command.equals("butin") && !command.equals("ou")) return false;
        List<String> lines = command.equals("butin") ? loot(text) : where(text);
        player.sendMessage(String.join("\n", lines));
        return true;
    }

    private static String describe(Monster monster) {
        return NAMES.getOrDefault(monster.getId(), "Monstre " + monster.getId()) + " (niveau " + level(monster) + ")";
    }

    /** Un nom exact l'emporte sur un nom qui contient la demande. */
    private static <T> List<T> search(Collection<T> all, java.util.function.Function<T, String> name, String wish) {
        String text = MenuCatalog.normalize(wish);
        if (text.isEmpty()) return List.of();
        List<T> found = all.stream().filter(one -> MenuCatalog.normalize(name.apply(one)).equals(text)).toList();
        return !found.isEmpty() ? found : all.stream().filter(one -> MenuCatalog.normalize(name.apply(one)).contains(text)).toList();
    }

    public static List<String> loot(String wish) {
        List<Monster> known = World.world.getMonstres().stream().filter(monster -> monster != null
                && (present.contains(Archimonstres.normal(monster.getId())))).sorted(Comparator.comparingInt(Monster::getId)).toList();
        List<Monster> found = search(known, monster -> NAMES.getOrDefault(monster.getId(), ""), wish);
        if (found.isEmpty()) return List.of("Aucun monstre de ce nom en jeu. Exemple : .butin bouftou");
        if (found.stream().map(monster -> NAMES.get(monster.getId())).distinct().count() > 1)
            return List.of("Plusieurs monstres : " + found.stream().map(ButinTiers::describe).distinct().limit(10).collect(Collectors.joining(", ")));
        List<String> lines = new ArrayList<>();
        Monster monster = found.get(0);
        List<Integer> list = list(monster.getId());
        lines.add("<b>" + describe(monster) + "</b> : " + percent(total(monster, 1)) + " de chance de lâcher un de ces équipements (plus avec la prospection et les étoiles)");
        shares(monster, level(monster)).forEach((id, share) -> {
            ObjectTemplate item = World.world.getObjTemplate(id);
            lines.add(item.getName() + " (niveau " + item.getLevel() + ") : " + percent(share * Tiers.chance(monster, item.getLevel(), 1)));
        });
        return lines;
    }

    public static List<String> where(String wish) {
        List<ObjectTemplate> found = search(Tiers.pool(), ObjectTemplate::getName, wish);
        if (found.isEmpty()) return List.of("Aucun équipement de ce nom dans le butin des monstres. Exemple : .ou coiffe du bouftou");
        if (found.size() > 1) return List.of("Plusieurs objets : " + found.stream().limit(10).map(ObjectTemplate::getName).collect(Collectors.joining(", ")));
        int id = found.get(0).getId();
        List<String> lines = new ArrayList<>();
        lines.add("<b>" + found.get(0).getName() + "</b> (niveau " + found.get(0).getLevel() + ") tombe sur :");
        present.stream().filter(monster -> list(monster).contains(id)).sorted(Comparator.comparingInt((Integer monster) -> list(monster).get(0) == id ? 0 : 1)
                .thenComparingInt(monster -> level(World.world.getMonstre(monster))).thenComparingInt(monster -> monster)).limit(9)
                .forEach(monster -> lines.add(describe(World.world.getMonstre(monster)) + (list(monster).get(0) == id ? ", souvent" : "")));
        if (lines.size() == 1) return List.of(found.get(0).getName() + " ne tombe sur aucun monstre des cartes.");
        return lines;
    }
}
