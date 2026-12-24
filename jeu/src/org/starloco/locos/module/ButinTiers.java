package org.starloco.locos.module;

import org.starloco.locos.area.map.ScriptMapData;
import org.starloco.locos.client.Player;
import org.starloco.locos.entity.monster.MobGroupDef;
import org.starloco.locos.entity.monster.Monster;
import org.starloco.locos.entity.monster.MonsterGrade;
import org.starloco.locos.game.world.World;
import org.starloco.locos.menu.Encyclopedie;
import org.starloco.locos.menu.MenuCatalog;
import org.starloco.locos.object.ObjectTemplate;
import org.starloco.locos.util.Pair;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * Chaque monstre a une petite liste fixe d'equipements, ceux de sa famille (voir Familles). Elle se recalcule a l'identique a chaque demarrage (aucun hasard, seulement les numeros).
 */
public final class ButinTiers {
    // ---------- Reglages ----------
    /** Part, en %, du premier objet de la liste (l'objet « vedette ») ; les autres se partagent le reste. */
    static final int STAR = 30;
    /** Monstres d'entrainement : aucun butin, ni objets d'origine, ni equipement de Tier. 494 : Poutch Ingball. */
    private static final Set<Integer> SANS_BUTIN = Set.of(494);
    /** Noms des monstres : le serveur ne les garde pas en memoire. Remplis par MonsterData. */
    private static final Map<Integer, String> NAMES = new HashMap<>();
    private static volatile Map<Integer, List<Integer>> lists = Map.of();
    private static volatile Set<Integer> present = Set.of();

    private ButinTiers() {
    }

    public static boolean sansButin(int monster) {
        return SANS_BUTIN.contains(monster);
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
        if (sansButin(monster.getId())) return shares;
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

    /** Nombre fixe pour un couple monstre-objet : departage toujours pareil. */
    static int mix(int monster, int item) {
        int h = monster * 0x9E3779B1 + item * 0x85EBCA6B;
        h ^= h >>> 15;
        h *= 0xC2B2AE35;
        return (h ^ h >>> 13) & 0x7FFFFFFF;
    }

    static boolean near(int monster, int item) {
        int[] range = Tiers.levels(monster);
        return item >= range[0] && item <= range[1];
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

    private static boolean ready = false;

    /** Butin relu en base pendant que le serveur tourne : les familles sont a refaire. */
    public static void reload() {
        if (ready && Modules.FAMILLES) prepare();
    }

    /** Appele une fois, a la fin du chargement du serveur. */
    public static void prepare() {
        ready = true;
        if (!Modules.TIERS && !Modules.FAMILLES) return;
        try {
            Set<Integer> seen = new HashSet<>();
            for (ScriptMapData map : World.world.getMapsData()) {
                if (map.mobGroupsMaxCount > 0) for (MonsterGrade grade : map.mobPossibles) seen.add(grade.getTemplate().getId());
                for (MobGroupDef group : map.getStaticGroups())
                    for (Pair<Integer, List<Integer>> mob : group.gradesForMobs) seen.add(mob.first);
            }
            seen.removeAll(SANS_BUTIN);
            Butin.redress(seen);
            if (!Modules.TIERS) return;
            Familles.Plan families = Familles.plan(mobs(seen), items(), droppers(), recipes());
            Map<Integer, List<Integer>> plan = families.lists();
            present = seen;
            lists = plan;
            Set<Integer> found = seen.stream().flatMap(id -> plan.getOrDefault(id, List.of()).stream()).collect(Collectors.toSet());
            long count = Tiers.pool().stream().filter(item -> found.contains(item.getId())).count();
            World.world.logger.info("Module tiers : " + count + " equipements sur " + Tiers.pool().size() + " existent sur les " + seen.size() + " monstres des cartes.");
        } catch (RuntimeException e) {
            World.world.logger.error("Module tiers : listes non calculees, tirage par niveau", e);
        }
    }

    static List<Familles.Mob> mobs(Set<Integer> seen) {
        return World.world.getMonstres().stream().filter(monster -> monster != null && !sansButin(monster.getId()) && Archimonstres.normal(monster.getId()) == monster.getId())
                .map(monster -> new Familles.Mob(monster.getId(), nameOf(monster.getId()), level(monster), own(monster, level(monster)),
                        seen.contains(monster.getId()), monster.isBoss())).toList();
    }

    /** Les equipements qui se fabriquent, et ceux qui n'existent que dans un butin d'origine. */
    static List<Familles.Item> items() {
        Set<ObjectTemplate> all = new LinkedHashSet<>(Tiers.pool());
        for (Monster monster : World.world.getMonstres())
            if (monster != null) for (World.Drop drop : monster.getDrops()) if (drop.getAction() == -1 && Tiers.eligible(World.world.getObjTemplate(drop.getObjectId())))
                all.add(World.world.getObjTemplate(drop.getObjectId()));
        Set<ObjectTemplate> pool = new HashSet<>(Tiers.pool());
        return all.stream().map(item -> new Familles.Item(item.getId(), item.getName(), item.getLevel(), item.getType(), Math.max(0, item.getPanoId()),
                Encyclopedie.setName(item.getPanoId()), recipe(item.getId()), pool.contains(item))).toList();
    }

    private static Map<Integer, Integer> recipe(int item) {
        Map<Integer, Integer> recipe = new TreeMap<>();
        List<World.Couple<Integer, Integer>> craft = World.world.getCraft(item);
        if (craft != null) craft.forEach(part -> recipe.merge(part.first, part.second, Integer::sum));
        return recipe;
    }

    static Map<Integer, Map<Integer, Integer>> recipes() {
        return World.world.getObjTemplates().stream().map(ObjectTemplate::getId).filter(id -> World.world.getCraft(id) != null)
                .collect(Collectors.toMap(id -> id, ButinTiers::recipe, (a, b) -> a));
    }

    /** Ressource -> monstres dont elle est le butin. Une ligne valable pour tous les monstres ne dit rien : elle est ecartee. */
    static Map<Integer, Set<Integer>> droppers() {
        Map<Integer, Set<Integer>> result = new HashMap<>();
        for (Monster monster : World.world.getMonstres()) if (monster != null) for (World.Drop drop : monster.getDrops())
            if (drop.getAction() == -1) result.computeIfAbsent(drop.getObjectId(), id -> new TreeSet<>()).add(Archimonstres.normal(monster.getId()));
        result.values().removeIf(monsters -> monsters.size() > 200);
        return result;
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
        if (sansButin(monster.getId())) return null;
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
