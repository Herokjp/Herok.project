package org.starloco.locos.module;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** Simulation hors serveur, sur des extraits de la base (s-mon, s-obj, s-drop, s-map, s-fix .tsv) : couverture, butin par combat, fusions. */
public final class TiersSimu {
    private static List<String[]> read(Path file) throws IOException {
        return Arrays.stream(Files.readString(file).split("\n")).map(line -> line.replace("\r", "").split("\t", -1)).toList();
    }

    public static void main(String[] args) throws IOException {
        Path dir = Paths.get(args[0]);
        List<ButinTiers.Item> items = read(dir.resolve("s-obj.tsv")).stream()
                .map(c -> new ButinTiers.Item(Integer.parseInt(c[0]), c[1], Integer.parseInt(c[2]))).toList();
        Map<Integer, Integer> itemLevel = items.stream().collect(Collectors.toMap(ButinTiers.Item::id, ButinTiers.Item::level));
        Map<Integer, List<Integer>> own = new HashMap<>();
        for (String[] c : read(dir.resolve("s-drop.tsv"))) own.computeIfAbsent(Integer.parseInt(c[0]), k -> new ArrayList<>()).add(Integer.parseInt(c[1]));
        Set<Integer> seen = new HashSet<>();
        List<List<Integer>> maps = new ArrayList<>();
        for (String[] c : read(dir.resolve("s-map.tsv"))) {
            List<Integer> map = Arrays.stream(c[1].split("\\|")).filter(s -> !s.isBlank()).map(s -> Integer.parseInt(s.split(",")[0].trim())).toList();
            if (!map.isEmpty()) maps.add(map);
            seen.addAll(map);
        }
        for (String[] c : read(dir.resolve("s-fix.tsv"))) for (String mob : c[0].split(";")) if (!mob.isBlank()) seen.add(Integer.parseInt(mob.split(",")[0].trim()));
        List<ButinTiers.Mob> mobs = new ArrayList<>();
        for (String[] c : read(dir.resolve("s-mon.tsv"))) {
            int id = Integer.parseInt(c[0]);
            if (Archimonstres.normal(id) != id) continue;
            List<Integer> levels = Arrays.stream(c[3].split("\\|")).filter(s -> s.contains("@")).map(s -> Integer.parseInt(s.split("@")[0])).sorted().toList();
            int level = levels.isEmpty() ? 1 : levels.get(levels.size() / 2);
            mobs.add(new ButinTiers.Mob(id, c[1], level, own.getOrDefault(id, List.of()).stream()
                    .filter(item -> itemLevel.getOrDefault(item, 999) <= level * 13 / 10 + 15).toList(), seen.contains(id)));
        }
        Map<Integer, List<Integer>> plan = ButinTiers.plan(mobs, items);
        if (!plan.equals(ButinTiers.plan(mobs, items))) throw new IllegalStateException("liste instable");
        Set<Integer> found = seen.stream().flatMap(id -> plan.getOrDefault(id, List.of()).stream()).collect(Collectors.toSet());
        System.out.printf("couverture : %d / %d objets (%.1f %%) sur %d monstres%n", found.size(), items.size(), 100.0 * found.size() / items.size(), seen.size());
        System.out.println("absents : " + items.stream().filter(i -> !found.contains(i.id())).map(i -> i.name() + " " + i.level()).limit(12).toList());
        System.out.println("tailles : " + seen.stream().map(id -> plan.getOrDefault(id, List.of()).size()).collect(Collectors.groupingBy(n -> n, TreeMap::new, Collectors.counting())));
        for (ButinTiers.Mob mob : mobs) if (List.of(101, 134, 98, 970, 52, 63, 106, 98, 147, 113).contains(mob.id()))
            System.out.println("  " + mob.name() + " " + mob.level() + " : " + plan.get(mob.id()).stream().map(id -> items.stream().filter(i -> i.id() == id).map(ButinTiers.Item::name).findFirst().orElse("?" + id)).toList());

        Random random = new Random(5);
        double chance = args.length > 1 ? Double.parseDouble(args[1]) : Tiers.CHANCE;
        for (int size : new int[]{4, 8}) {
            int runs = 20_000;
            List<Integer> two = new ArrayList<>(), three = new ArrayList<>();
            double drops = 0, fights = 0;
            for (int run = 0; run < runs; run++) {
                List<Integer> map = maps.get(random.nextInt(maps.size()));
                List<List<Integer>> group = new ArrayList<>();
                for (int i = 0; i < size; i++) group.add(plan.getOrDefault(map.get(random.nextInt(map.size())), List.of()));
                Map<Integer, int[]> bag = new HashMap<>();
                int first2 = 0, first3 = 0, fight = 0;
                while (first3 == 0 && fight < 5_000) {
                    fight++;
                    for (List<Integer> list : group) {
                        if (list.isEmpty() || random.nextDouble() * 100 >= chance) continue;
                        drops++;
                        int[] own2 = bag.computeIfAbsent(ButinTiers.draw(list, random.nextDouble()), k -> new int[4]);
                        own2[Tiers.roll(random.nextDouble() * 100)]++;
                        if (own2[1] >= 3) { own2[1] -= 3; own2[2]++; if (first2 == 0) first2 = fight; }
                        if (own2[2] >= 3) { own2[2] -= 3; first3 = fight; }
                    }
                }
                fights += fight;
                two.add(first2 == 0 ? fight : first2);
                three.add(first3 == 0 ? fight : first3);
            }
            Collections.sort(two);
            Collections.sort(three);
            System.out.printf("%d monstres : %.2f equipement par combat ; Tier II par fusion en %.0f combats (mediane %d) ; Tier III en %.0f (mediane %d, 90 %% sous %d)%n",
                    size, drops / fights, two.stream().mapToInt(i -> i).average().orElse(0), two.get(runs / 2),
                    three.stream().mapToInt(i -> i).average().orElse(0), three.get(runs / 2), three.get(runs * 9 / 10));
        }
    }
}
