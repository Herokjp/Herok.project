package org.starloco.locos.module;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** Listes de butin hors serveur, sur des extraits du serveur (mon, obj, craft, drop, map, set, avant .tsv) : chiffres et tableau par famille. */
public final class FamillesSimu {
    private static List<String[]> read(Path file) throws IOException {
        return Files.readAllLines(file).stream().map(line -> line.split("\t", -1)).toList();
    }

    public static void main(String[] args) throws IOException {
        Path dir = Paths.get(args[0]);
        Set<Integer> seen = new TreeSet<>();
        for (String[] c : read(dir.resolve("map.tsv"))) for (String id : c[5].split(",")) seen.add(Integer.parseInt(id));
        Map<Integer, String> sets = read(dir.resolve("set.tsv")).stream().collect(Collectors.toMap(c -> Integer.parseInt(c[0]), c -> c[1]));
        Map<Integer, Map<Integer, Integer>> recipes = new TreeMap<>();
        for (String[] c : read(dir.resolve("craft.tsv")))
            recipes.computeIfAbsent(Integer.parseInt(c[0]), k -> new TreeMap<>()).merge(Integer.parseInt(c[1]), Integer.parseInt(c[2]), Integer::sum);
        Map<Integer, String[]> objects = read(dir.resolve("obj.tsv")).stream().collect(Collectors.toMap(c -> Integer.parseInt(c[0]), c -> c));
        Map<Integer, Integer> level = new HashMap<>();
        objects.forEach((id, c) -> level.put(id, Integer.parseInt(c[2])));
        Map<Integer, Set<Integer>> droppers = new HashMap<>(), loot = new HashMap<>();
        for (String[] c : read(dir.resolve("drop.tsv"))) if (c[2].equals("-1")) {
            droppers.computeIfAbsent(Integer.parseInt(c[1]), k -> new TreeSet<>()).add(Archimonstres.normal(Integer.parseInt(c[0])));
            loot.computeIfAbsent(Integer.parseInt(c[0]), k -> new TreeSet<>()).add(Integer.parseInt(c[1]));
        }
        droppers.values().removeIf(all -> all.size() > 200);
        List<Familles.Mob> mobs = new ArrayList<>();
        Set<Integer> used = new TreeSet<>();
        for (String[] c : read(dir.resolve("mon.tsv"))) {
            int id = Integer.parseInt(c[0]), l = Integer.parseInt(c[2]);
            if (Archimonstres.normal(id) != id) continue;
            List<Integer> own = loot.getOrDefault(id, Set.of()).stream().filter(o -> objects.get(o)[6].equals("1") && level.get(o) <= l * 13 / 10 + 15).toList();
            used.addAll(own);
            mobs.add(new Familles.Mob(id, c[1], l, own, seen.contains(id), c[3].equals("true")));
        }
        Set<Integer> pool = objects.keySet().stream().filter(id -> objects.get(id)[5].equals("1")).collect(Collectors.toCollection(TreeSet::new));
        used.addAll(pool);
        List<Familles.Item> items = used.stream().map(id -> {
            String[] c = objects.get(id);
            int set = Math.max(0, Integer.parseInt(c[4]));
            return new Familles.Item(id, c[1], level.get(id), Integer.parseInt(c[3]), set, sets.getOrDefault(set, ""), recipes.getOrDefault(id, Map.of()), pool.contains(id));
        }).toList();
        long time = System.nanoTime();
        Familles.Plan plan = Familles.plan(mobs, items, droppers, recipes);
        time = System.nanoTime() - time;
        List<Familles.Mob> shuffled = new ArrayList<>(mobs);
        List<Familles.Item> mixed = new ArrayList<>(items);
        Collections.shuffle(shuffled, new Random(3));
        Collections.shuffle(mixed, new Random(4));
        if (!plan.lists().equals(Familles.plan(shuffled, mixed, droppers, recipes).lists())) throw new IllegalStateException("liste instable");

        Map<Integer, List<Integer>> before = new TreeMap<>();
        for (String[] c : read(dir.resolve("avant.tsv"))) before.computeIfAbsent(Integer.parseInt(c[0]), k -> new ArrayList<>()).add(Integer.parseInt(c[1]));
        List<Familles.Mob> here = mobs.stream().filter(Familles.Mob::present).toList();
        long again = System.nanoTime();
        Familles.plan(mobs, items, droppers, recipes);
        System.out.println("calcul : " + time / 1_000_000 + " ms a froid, " + (System.nanoTime() - again) / 1_000_000 + " ms ensuite");
        report("avant", before, here, plan, level, pool);
        report("apres", plan.lists(), here, plan, level, pool);
        System.out.println("vides : " + here.stream().filter(m -> plan.lists().get(m.id()).isEmpty()).map(m -> m.name() + " " + m.level()).toList());

        try (PrintStream out = new PrintStream(Files.newOutputStream(Paths.get(args[1])), true, StandardCharsets.UTF_8)) {
            out.println("BUTIN D'EQUIPEMENT PAR FAMILLE. Le premier objet est la vedette (30 %). * = boss. Chiffre = niveau.\n"
                    + "(o) butin normal de la famille, (r) recette, (n) nom, (p) panoplie, (z) meme region, (h) niveau seulement.");
            Map<String, List<Familles.Mob>> families = new TreeMap<>();
            here.forEach(mob -> families.computeIfAbsent(plan.families().getOrDefault(mob.id(), "Sans famille"), k -> new ArrayList<>()).add(mob));
            families.forEach((name, all) -> {
                out.println("\n===== " + name.toUpperCase(Locale.FRENCH) + " =====");
                all.stream().sorted(Comparator.comparingInt(Familles.Mob::level).thenComparingInt(Familles.Mob::id)).forEach(mob ->
                        out.println(mob.name() + (mob.boss() ? "*" : "") + " " + mob.level() + " : " + plan.lists().get(mob.id()).stream().map(id -> objects.get(id)[1] + " " + level.get(id)
                                + " (" + "ornpzh".charAt(plan.links().get(mob.id()).get(id).ordinal()) + ")").collect(Collectors.joining(", "))));
            });
        }
    }

    private static void report(String title, Map<Integer, List<Integer>> lists, List<Familles.Mob> here, Familles.Plan plan, Map<Integer, Integer> level, Set<Integer> pool) {
        Map<Object, Long> links = new TreeMap<>(Comparator.comparing(Object::toString));
        List<Integer> gaps = new ArrayList<>();
        Set<Integer> found = new HashSet<>();
        for (Familles.Mob mob : here) for (int id : lists.getOrDefault(mob.id(), List.of())) {
            links.merge(plan.reason(mob, id), 1L, Long::sum);
            gaps.add(level.get(id) - Math.min(200, mob.level()));
            found.add(id);
        }
        Collections.sort(gaps);
        found.retainAll(pool);
        System.out.println(title + " : " + gaps.size() + " liens, " + links.entrySet().stream().map(e -> e.getKey() + String.format(" %.1f %%", 100.0 * e.getValue() / gaps.size())).toList());
        System.out.println("   couverts " + found.size() + "/" + pool.size() + " ; tailles " + here.stream().collect(Collectors.groupingBy(m -> lists.getOrDefault(m.id(), List.of()).size(), TreeMap::new, Collectors.counting()))
                + " ; objet - monstre : min " + gaps.get(0) + ", 5 % " + gaps.get(gaps.size() / 20) + ", mediane " + gaps.get(gaps.size() / 2) + ", 95 % " + gaps.get(gaps.size() * 19 / 20) + ", max " + gaps.get(gaps.size() - 1));
    }
}
