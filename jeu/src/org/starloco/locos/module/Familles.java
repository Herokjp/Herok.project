package org.starloco.locos.module;

import org.starloco.locos.menu.MenuCatalog;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Rattache chaque equipement a une famille de monstres (butin d'origine, nom, recette, panoplie), puis le repartit entre
 * les monstres de cette famille : petites pieces sur les petits, meilleures sur les gros, panoplie complete sur le boss.
 * Aucun hasard et aucun acces au serveur : memes donnees, memes listes. Les familles sont dans module/familles.txt.
 */
final class Familles {
    // ---------- Reglages ----------
    /** Poids d'une preuve : objet lache par la famille, nom, recette (au mieux). */
    private static final double ORIGIN = 6, NAME = 12, RECIPE = 6;
    /** En dessous, le lien est trop faible pour choisir une famille. */
    private static final double WEAK = 0.25;
    /** Equipements par monstre : on complete jusqu'a SIZE, on accepte MAX pour que tout existe, BOSS pour une panoplie entiere. */
    static final int SIZE = 6, MAX = 8, BOSS = 12;
    /** Pieces de panoplie reservees d'abord a chaque monstre, et longueur en dessous de laquelle on cherche aussi dans la region. */
    private static final int PIECES = 4, FEW = 3;

    /** Pourquoi un objet est dans la liste d'un monstre, du plus sur au moins sur. */
    enum Link { ORIGINE, RECETTE, NOM, PANOPLIE, ZONE, NIVEAU }

    record Mob(int id, String name, int level, List<Integer> own, boolean present, boolean boss) {
    }

    /** « recipe » : ingredient -> quantite ; « set » : 0 sans panoplie ; « common » : faux pour un objet propre a son butin d'origine. */
    record Item(int id, String name, int level, int type, int set, String setName, Map<Integer, Integer> recipe, boolean common) {
    }

    record Plan(Map<Integer, List<Integer>> lists, Map<Integer, Map<Integer, Link>> links, Map<Integer, String> families, Familles source) {
        /** Lien entre un monstre et n'importe quel objet, qu'il soit dans sa liste ou non : sert a comparer deux repartitions. */
        Link reason(Mob mob, int item) {
            Family family = source.familyOf.get(mob.id);
            if (mob.own.contains(item)) return Link.ORIGINE;
            List<Choice> found = source.choices.getOrDefault(item, List.of());
            Link link = family == null ? Link.ZONE : source.reason(item, family);
            if (link != Link.ZONE) return link;
            return family != null && !found.isEmpty() && found.get(0).family.world.equals(family.world) ? Link.ZONE : Link.NIVEAU;
        }
    }

    private static final class Family {
        final String name, world;
        final List<Set<String>> words = new ArrayList<>();
        final List<Mob> mobs = new ArrayList<>();

        Family(String name, String world, String words) {
            this.name = name;
            this.world = world;
            for (String word : words.split(" ")) if (!word.isEmpty()) this.words.add(Set.of(word.split("\\+")));
        }
    }

    /** Un choix possible : la famille, son score, et la preuve la plus forte. */
    private record Choice(Family family, double score, Link link) {
    }

    private final List<Family> families = new ArrayList<>();
    private final Map<Integer, Family> familyOf = new HashMap<>();
    /** Variantes (Incarnam, Nowel) : elles donnent les objets de la famille, mais aucun n'existe que sur elles. */
    private final Set<Integer> variants = new HashSet<>();
    private final Map<Integer, Mob> mobs = new TreeMap<>();
    private final Map<Integer, Item> items = new TreeMap<>();
    /** Ingredient -> monstres qui le lachent. */
    private final Map<Integer, Set<Integer>> droppers;
    private final Map<Integer, Map<Integer, Integer>> recipes;
    private final Map<Integer, Set<Family>> origins = new HashMap<>();
    /** Mots d'un monstre (numero) ou d'un objet (numero negatif). */
    private final Map<Integer, Set<String>> stems = new HashMap<>();
    private final Map<Integer, Map<Integer, Double>> resources = new HashMap<>();
    private final Map<Integer, List<Choice>> choices = new HashMap<>();
    private final Map<Integer, Map<Family, Double>> strengths = new HashMap<>();
    private final Map<Integer, List<Integer>> lists = new TreeMap<>();
    private final Map<Integer, Map<Integer, Link>> links = new HashMap<>();

    /** « recipes » contient aussi les recettes des ingredients qui se fabriquent. */
    /** Un equipement du butin normal a deplacer : des monstres d'une autre famille vers ceux de la sienne (vide s'ils l'ont deja). */
    record Move(int item, Set<Integer> from, Set<Integer> to, String family) {
    }

    /** Couleurs qui separent les monstres d'une meme famille : un Blop Coco ne donne pas les pieces du Blop Griotte. */
    private static final Set<String> COLORS = Set.of("coco", "griotte", "indigo", "reinette", "rouge", "bleu", "vert", "blanc", "noir", "flamme", "glace")
            .stream().map(Familles::stem).collect(Collectors.toSet());
    /** Lien assez net pour deplacer un objet : son nom ou sa panoplie, ou une recette presque entierement propre a une famille. */
    private static final double SURE = 4;

    /** « loot » : equipement -> monstres qui le lachent sans condition ; « own » des monstres ne doit contenir que le butin d'origine du serveur. */
    static List<Move> moves(Collection<Mob> mobs, Collection<Item> items, Map<Integer, Set<Integer>> droppers, Map<Integer, Map<Integer, Integer>> recipes,
                            Map<Integer, Set<Integer>> loot) {
        Familles data = new Familles(mobs, items, droppers, recipes);
        data.link();
        List<Move> moves = new ArrayList<>();
        new TreeMap<>(loot).forEach((id, monsters) -> data.move(data.items.get(id), monsters).ifPresent(moves::add));
        return moves;
    }

    private Optional<Move> move(Item item, Set<Integer> monsters) {
        if (item == null || choices.get(item.id).isEmpty()) return Optional.empty();
        Choice home = choices.get(item.id).get(0);
        if (home.score < SURE) return Optional.empty();
        Set<String> colors = colors(-item.id, item.name + " " + item.setName);
        Set<Integer> from = new TreeSet<>();
        for (int id : monsters) {
            Family family = familyOf.get(id);
            if (family == null) continue;
            if (strength(item.id, family) < home.score / 2 || family == home.family && clash(mobs.get(id), item)) from.add(id);
        }
        List<Mob> fit = home.family.mobs.stream().filter(mob -> real(mob) && fits(mob, item, true)).toList();
        if (!colors.isEmpty() && fit.stream().anyMatch(mob -> !Collections.disjoint(colors(mob.id, mob.name), colors)))
            fit = fit.stream().filter(mob -> !Collections.disjoint(colors(mob.id, mob.name), colors)).toList();
        // Un boss a deja son butin : il ne recoit rien quand un monstre ordinaire de la famille convient.
        if (fit.stream().anyMatch(mob -> !mob.boss)) fit = fit.stream().filter(mob -> !mob.boss).toList();
        // Dans la famille, ceux dont le nom ressemble le plus a l'objet : les gardes d'Akwadala pour la panoplie Akwadala.
        long most = fit.stream().mapToLong(mob -> common(mob, item)).max().orElse(0);
        Set<Integer> to = fit.stream().filter(mob -> common(mob, item) == most).map(Mob::id).collect(Collectors.toCollection(TreeSet::new));
        if (from.isEmpty() || to.isEmpty()) return Optional.empty();
        // Deja dans sa famille : rien a donner de plus.
        if (home.family.mobs.stream().anyMatch(mob -> real(mob) && (mob.own.contains(item.id) || monsters.contains(mob.id) && !from.contains(mob.id)))) to.clear();
        return Optional.of(new Move(item.id, from, to, home.family.name));
    }

    private boolean clash(Mob mob, Item item) {
        Set<String> color = colors(mob.id, mob.name), other = colors(-item.id, item.name + " " + item.setName);
        return !color.isEmpty() && !other.isEmpty() && Collections.disjoint(color, other);
    }

    private Set<String> colors(int key, String name) {
        Set<String> found = new HashSet<>(stems.computeIfAbsent(key, id -> stems(name)));
        found.retainAll(COLORS);
        return found;
    }

    private long common(Mob mob, Item item) {
        Set<String> name = stems.computeIfAbsent(mob.id, id -> stems(mob.name));
        return stems.computeIfAbsent(-item.id, id -> stems(item.name + " " + item.setName)).stream().filter(name::contains).count();
    }

    static Plan plan(Collection<Mob> mobs, Collection<Item> items, Map<Integer, Set<Integer>> droppers, Map<Integer, Map<Integer, Integer>> recipes) {
        return new Familles(mobs, items, droppers, recipes).build();
    }

    private Familles(Collection<Mob> mobs, Collection<Item> items, Map<Integer, Set<Integer>> droppers, Map<Integer, Map<Integer, Integer>> recipes) {
        this.droppers = droppers;
        this.recipes = recipes;
        mobs.forEach(mob -> this.mobs.put(mob.id, mob));
        items.forEach(item -> this.items.put(item.id, item));
        read();
    }

    private void read() {
        List<String> lines;
        try (InputStream in = Familles.class.getResourceAsStream("/module/familles.txt")) {
            lines = new String(Objects.requireNonNull(in, "module/familles.txt").readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        } catch (IOException e) {
            throw new IllegalStateException("module/familles.txt", e);
        }
        for (String line : lines) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] parts = line.split(";", -1);
            Family family = new Family(parts[0], parts[1], parts[2]);
            families.add(family);
            for (String text : parts[3].trim().split(" ")) {
                if (text.isEmpty()) continue;
                int id = Integer.parseInt(text.replace("~", ""));
                if (text.startsWith("~")) variants.add(id);
                familyOf.put(id, family);
                Mob mob = mobs.get(id);
                if (mob != null && mob.present) family.mobs.add(mob);
            }
            family.mobs.sort(Comparator.comparingInt(Mob::level).thenComparingInt(Mob::id));
        }
    }

    // ---------- Lien objet -> famille ----------

    private static Set<String> split(String name) {
        return new HashSet<>(Arrays.asList(MenuCatalog.normalize(name).split(" ")));
    }

    /** « blanches », « blanc » : meme mot ; « vertes », « vert » aussi. */
    private static String stem(String word) {
        return word.replaceAll("[sx]$", "").replaceAll("h?e+$", "");
    }

    private static Set<String> stems(String name) {
        return split(name).stream().filter(word -> word.length() >= 4).map(Familles::stem).collect(Collectors.toSet());
    }

    /** Longueur du mot de la famille trouve au debut ou a la fin d'un mot de l'objet ; 0 sans rapport. */
    private static int match(Family family, Set<String> words) {
        int best = 0;
        for (Set<String> all : family.words)
            if (all.stream().allMatch(key -> words.stream().anyMatch(word -> word.startsWith(key) || key.length() >= 4 && word.endsWith(key))))
                best = Math.max(best, all.stream().mapToInt(String::length).sum());
        return best;
    }

    /** Familles dont le nom apparait dans ces mots : la correspondance la plus longue seulement. */
    private List<Family> named(Set<String> words) {
        int[] found = families.stream().mapToInt(family -> match(family, words)).toArray();
        int longest = Math.max(1, Arrays.stream(found).max().orElse(0));
        List<Family> result = new ArrayList<>();
        for (int i = 0; i < found.length; i++) if (found[i] == longest) result.add(families.get(i));
        return result;
    }

    /** Part de chaque famille dans la recette, de 0 a 1 : une ressource propre a une famille pese, une ressource commune presque pas. */
    private Map<Family, Double> recipe(Map<Integer, Integer> recipe) {
        Map<Family, Double> result = new LinkedHashMap<>();
        double[] total = {0.5};
        recipe.forEach((resource, quantity) -> {
            double amount = 1 + Math.log10(Math.max(1, quantity));
            Map<Integer, Double> from = resource(resource, 0);
            Map<Family, Double> parts = new LinkedHashMap<>();
            from.forEach((mob, part) -> { if (familyOf.containsKey(mob)) parts.merge(familyOf.get(mob), part, Math::max); });
            double best = parts.values().stream().mapToDouble(d -> d).max().orElse(0);
            total[0] += amount * best;
            parts.forEach((family, part) -> result.merge(family, part * amount, Double::sum));
        });
        result.replaceAll((family, part) -> part / total[0]);
        return result;
    }

    /** Monstre -> poids de cette ressource pour sa famille. Un ingredient fabrique vaut ce que valent ses propres ingredients, en moins fort. */
    private Map<Integer, Double> resource(int id, int depth) {
        Map<Integer, Double> known = resources.get(id);
        if (known != null) return known;
        Map<Integer, Double> result = new TreeMap<>();
        Set<Integer> from = droppers.getOrDefault(id, Set.of());
        long count = from.stream().map(familyOf::get).filter(Objects::nonNull).distinct().count();
        if (count > 0) for (int mob : from) result.put(mob, Math.pow(count, -1.5));
        else if (depth < 3) recipes.getOrDefault(id, Map.of()).keySet()
                .forEach(part -> resource(part, depth + 1).forEach((mob, weight) -> result.merge(mob, weight * 0.5, Math::max)));
        if (depth == 0 || count > 0) resources.put(id, result);
        return result;
    }

    private void link() {
        for (Mob mob : mobs.values()) if (familyOf.containsKey(mob.id))
            for (int item : mob.own) origins.computeIfAbsent(item, id -> new HashSet<>()).add(familyOf.get(mob.id));
        Map<Integer, Map<Family, Double>> sets = new HashMap<>();
        Map<Integer, Map<Family, Double>> scores = new HashMap<>();
        Map<Integer, Map<Family, Link>> why = new HashMap<>();
        for (Item item : items.values()) {
            Map<Family, Double> score = new LinkedHashMap<>();
            Map<Family, Link> link = new HashMap<>();
            recipe(item.recipe).forEach((family, part) -> { score.merge(family, RECIPE * part, Double::sum); link.put(family, Link.RECETTE); });
            Set<String> own = split(item.name);
            for (Family family : named(own)) {
                score.merge(family, NAME, Double::sum);
                link.putIfAbsent(family, Link.NOM);
            }
            for (Family family : origins.getOrDefault(item.id, Set.of())) {
                score.merge(family, ORIGIN, Double::sum);
                link.put(family, Link.ORIGINE);
            }
            scores.put(item.id, score);
            why.put(item.id, link);
            if (item.set > 0) score.forEach((family, value) -> sets.computeIfAbsent(item.set, id -> new LinkedHashMap<>()).merge(family, value, Double::sum));
        }
        Map<Integer, Long> sizes = items.values().stream().collect(Collectors.groupingBy(Item::set, Collectors.counting()));
        for (Item item : items.values()) if (item.set > 0) {
            Map<Family, Double> score = new LinkedHashMap<>(sets.getOrDefault(item.set, Map.of()));
            score.replaceAll((family, value) -> value / sizes.get(item.set));
            for (Family family : named(split(item.setName))) score.merge(family, NAME, Double::sum);
            scores.put(item.id, score);
        }
        for (Item item : items.values()) {
            scores.get(item.id).values().removeIf(value -> value < WEAK);
            strengths.put(item.id, scores.get(item.id));
            choices.put(item.id, scores.get(item.id).entrySet().stream()
                    .map(entry -> new Choice(entry.getKey(), entry.getValue(), why.get(item.id).getOrDefault(entry.getKey(), Link.PANOPLIE)))
                    .sorted(Comparator.comparingDouble((Choice choice) -> -choice.score).thenComparingInt(choice -> families.indexOf(choice.family))).toList());
        }
    }

    // ---------- Repartition ----------

    private static int level(Mob mob) {
        return Math.min(200, mob.level);
    }

    /** Un monstre ne donne ni un objet bien trop fort pour lui, ni un objet ridicule, sauf un boss avec une panoplie de sa famille. */
    private boolean fits(Mob mob, Item item, boolean strong) {
        if (clash(mob, item)) return false;
        int level = level(mob);
        if (!strong) return item.level <= level * 12 / 10 + 10 && item.level >= level * 6 / 10 - 5;
        return item.level <= level * 13 / 10 + 15 && (item.level >= level / 2 - 10 || mob.boss && emblem(mob, item));
    }

    /** Objet propre a la famille de ce boss : piece de panoplie, ou nom de la famille. */
    private boolean emblem(Mob boss, Item item) {
        List<Choice> found = choices.get(item.id);
        if (found.isEmpty() || found.get(0).family != familyOf.get(boss.id)) return false;
        return item.set > 0 || found.get(0).score >= NAME && item.level >= level(boss) / 10;
    }

    private static double tie(int monster, int item) {
        return ButinTiers.mix(monster, item) / (double) Integer.MAX_VALUE;
    }

    /** Affinite d'un objet avec un monstre precis de sa famille, sans compter le niveau. */
    private double affinity(Mob mob, Item item, double score) {
        double value = Math.min(12, score) / 2;
        if (mob.own.contains(item.id)) value += 4;
        value += 3 * common(mob, item);
        double from = 0;
        for (int resource : item.recipe.keySet()) from = Math.max(from, resource(resource, 0).getOrDefault(mob.id, 0.0));
        return value + 2 * from;
    }

    private double score(Mob mob, Item item, double score) {
        boolean together = item.set > 0 && lists.get(mob.id).stream().anyMatch(id -> items.get(id).set == item.set);
        return affinity(mob, item, score) + (together ? 3 : 0) - Math.abs(level(mob) - item.level) / 8.0 + tie(mob.id, item.id) / 4;
    }

    private void add(Mob mob, int item, Link link) {
        if (lists.get(mob.id).contains(item)) return;
        lists.get(mob.id).add(item);
        links.computeIfAbsent(mob.id, id -> new HashMap<>()).put(item, link);
    }

    private double strength(int item, Family family) {
        return strengths.get(item).getOrDefault(family, 0.0);
    }

    private Plan build() {
        link();
        for (Mob mob : mobs.values()) {
            lists.put(mob.id, new ArrayList<>());
            mob.own.stream().filter(id -> items.containsKey(id) && fits(mob, items.get(id), true)).sorted(Comparator.comparingDouble((Integer id) -> -score(mob, items.get(id), strength(id, familyOf.get(mob.id)))))
                    .limit(SIZE - 1).forEach(id -> add(mob, id, Link.ORIGINE));
        }
        bosses();
        pieces();
        cover();
        fill();
        complete();
        for (Mob mob : mobs.values()) star(mob);
        Map<Integer, String> names = new HashMap<>();
        familyOf.forEach((id, family) -> names.put(id, family.name));
        return new Plan(lists, links, names, this);
    }

    /** Panoplies dont la famille principale est celle-ci. */
    private Map<Integer, List<Item>> sets(Family family) {
        return items.values().stream().filter(item -> item.common && item.set > 0 && !choices.get(item.id).isEmpty() && choices.get(item.id).get(0).family == family)
                .collect(Collectors.groupingBy(Item::set, TreeMap::new, Collectors.toList()));
    }

    /** Chaque boss recoit une panoplie entiere de sa famille : celle qui lui ressemble le plus. */
    private void bosses() {
        for (Family family : families) {
            Map<Integer, List<Item>> sets = sets(family);
            for (Mob boss : family.mobs) if (boss.boss)
                sets.values().stream().filter(set -> set.stream().allMatch(item -> fits(boss, item, true)))
                        .max(Comparator.comparingDouble(set -> set.stream().mapToDouble(item -> score(boss, item, strength(item.id, family))).average().orElse(0)))
                        .ifPresent(set -> set.forEach(item -> add(boss, item.id, reason(item.id, family))));
        }
    }

    /** Quelques pieces des panoplies de la famille sur chaque monstre, d'abord celles que personne n'a encore. */
    private void pieces() {
        for (Family family : families) {
            List<Item> all = sets(family).values().stream().flatMap(List::stream).filter(item -> strength(item.id, family) >= ORIGIN).toList();
            Map<Integer, Integer> times = new HashMap<>();
            for (Mob mob : family.mobs) {
                List<Integer> list = lists.get(mob.id);
                while (list.size() < PIECES) {
                    Optional<Item> next = all.stream().filter(item -> !list.contains(item.id) && fits(mob, item, true)).max(Comparator.comparingDouble((Item item) ->
                            score(mob, item, strength(item.id, family)) - times.getOrDefault(item.id, 0)).thenComparingInt(item -> -item.id));
                    if (next.isEmpty()) break;
                    add(mob, next.get().id, reason(next.get().id, family));
                    if (real(mob)) times.merge(next.get().id, 1, Integer::sum);
                }
            }
        }
    }

    private Link reason(int item, Family family) {
        return choices.getOrDefault(item, List.of()).stream().filter(choice -> choice.family == family).map(Choice::link).findFirst().orElse(Link.ZONE);
    }

    /** Chaque objet sur au moins un vrai monstre des cartes : sa famille, sinon les suivantes, sinon la meme region, sinon le niveau. */
    private void cover() {
        Set<Integer> covered = lists.entrySet().stream().filter(entry -> mobs.get(entry.getKey()).present && !variants.contains(entry.getKey()))
                .flatMap(entry -> entry.getValue().stream()).collect(Collectors.toSet());
        // Les liens les plus nets d'abord : ils choisissent leur monstre avant que les listes se remplissent.
        List<Item> order = items.values().stream().filter(item -> item.common && !covered.contains(item.id)).sorted(Comparator.comparingDouble((Item item) ->
                -choices.get(item.id).stream().mapToDouble(Choice::score).findFirst().orElse(0)).thenComparingInt(Item::id)).toList();
        // D'abord toutes les familles nettement liees, ensuite seulement les objets qui n'y ont pas trouve de place.
        List<Item> left = order.stream().filter(item -> choices.get(item.id).stream()
                .filter(choice -> choice.score >= choices.get(item.id).get(0).score / 2).noneMatch(choice -> place(item, choice))).toList();
        for (Item item : left) {
            List<Choice> found = choices.get(item.id);
            boolean done = !found.isEmpty() && region(item, found.get(0).family);
            for (int i = 1; i < found.size() && !done; i++) done = place(item, found.get(i));
            for (int i = 1; i < Math.min(3, found.size()) && !done; i++) done = region(item, found.get(i).family);
            if (!done && !place(item, mobs.values(), 0, Link.NIVEAU, false)) mobs.values().stream().filter(this::real)
                    .min(Comparator.comparingInt((Mob mob) -> Math.abs(level(mob) - item.level) / 5 + lists.get(mob.id).size()).thenComparingInt(Mob::id))
                    .ifPresent(mob -> add(mob, item.id, Link.NIVEAU));
        }
    }

    private boolean place(Item item, Choice choice) {
        return place(item, choice.family.mobs, choice.score, choice.link, choice.score >= 3);
    }

    private boolean region(Item item, Family near) {
        return place(item, families.stream().filter(family -> family.world.equals(near.world)).flatMap(family -> family.mobs.stream()).toList(), 0, Link.ZONE, false);
    }

    private boolean real(Mob mob) {
        return mob.present && familyOf.containsKey(mob.id) && !variants.contains(mob.id);
    }

    private boolean place(Item item, Collection<Mob> among, double score, Link link, boolean strong) {
        Optional<Mob> best = among.stream().filter(mob -> real(mob) && lists.get(mob.id).size() < (mob.boss && score > 0 ? BOSS : MAX) && fits(mob, item, strong))
                .max(Comparator.comparingDouble((Mob mob) -> score(mob, item, score) - lists.get(mob.id).size() / 2.0).thenComparingInt(mob -> -mob.id));
        best.ifPresent(mob -> add(mob, item.id, link));
        return best.isPresent();
    }

    /** Complete les listes courtes avec les objets de la famille seulement : mieux vaut trois objets logiques que six au hasard. */
    private void fill() {
        for (Mob mob : mobs.values()) {
            Family family = familyOf.get(mob.id);
            List<Integer> list = lists.get(mob.id);
            if (family == null || list.size() >= SIZE) continue;
            best(mob, SIZE - list.size(), item -> {
                double mine = strength(item.id, family);
                return mine >= 1 && mine >= choices.get(item.id).get(0).score * 0.6 && fits(mob, item, mine >= 3);
            }).forEach(item -> add(mob, item.id, reason(item.id, family)));
        }
    }

    /** Les meilleurs objets pour ce monstre parmi ceux qui conviennent ; un objet propre a une autre famille passe apres les autres. */
    private List<Item> best(Mob mob, int count, java.util.function.Predicate<Item> filter) {
        Family family = familyOf.get(mob.id);
        List<Integer> list = lists.get(mob.id);
        Map<Item, Double> scores = new HashMap<>();
        for (Item item : items.values()) if (item.common && !list.contains(item.id) && filter.test(item)) {
            boolean other = !choices.get(item.id).isEmpty() && choices.get(item.id).get(0).score >= 3 && choices.get(item.id).get(0).family != family;
            scores.put(item, score(mob, item, family == null ? 0 : strength(item.id, family)) - (other ? 4 : 0));
        }
        return scores.entrySet().stream().sorted(Comparator.comparingDouble((Map.Entry<Item, Double> entry) -> -entry.getValue())
                .thenComparingInt(entry -> entry.getKey().id)).limit(count).map(Map.Entry::getKey).toList();
    }

    /** Liste presque vide : les liens faibles de la famille, puis les objets de la region, puis ceux de son niveau. */
    private void complete() {
        for (Mob mob : mobs.values()) {
            Family family = familyOf.get(mob.id);
            for (Link link : List.of(Link.RECETTE, Link.ZONE, Link.NIVEAU)) {
                int size = lists.get(mob.id).size();
                // Un seul objet logique vaut mieux que deux de plus pris au hasard.
                if (size >= FEW || family == null && link != Link.NIVEAU || size > 0 && link == Link.NIVEAU) continue;
                best(mob, FEW - size, item -> fits(mob, item, false) && switch (link) {
                    case RECETTE -> strength(item.id, family) >= WEAK;
                    case ZONE -> !choices.get(item.id).isEmpty() && choices.get(item.id).get(0).family.world.equals(family.world);
                    default -> true;
                }).forEach(item -> add(mob, item.id, link == Link.RECETTE ? reason(item.id, family) : link));
            }
        }
    }

    /** L'objet vedette passe en tete : le plus proche du monstre, une coiffe ou une cape a egalite. */
    private void star(Mob mob) {
        List<Integer> list = lists.get(mob.id);
        Family family = familyOf.get(mob.id);
        if (list.size() < 2) return;
        list.sort(Comparator.comparingDouble((Integer id) -> {
            Item item = items.get(id);
            return -(affinity(mob, item, strength(id, family)) + (item.type == 16 ? 1.5 : item.type == 17 ? 1 : 0) - Math.abs(level(mob) - item.level) / 40.0);
        }).thenComparingInt(id -> id));
    }
}
