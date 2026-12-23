package org.starloco.locos.module;

import org.starloco.locos.entity.monster.Monster;
import org.starloco.locos.entity.monster.MonsterGrade;
import org.starloco.locos.entity.monster.MonsterGroup;
import org.starloco.locos.fight.Fighter;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Config;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;

/**
 * Archimonstres : quand un groupe aleatoire apparait sur une carte, un de ses monstres normaux est remplace
 * par son archimonstre si celui-ci est disponible. Un seul exemplaire de chaque archimonstre a la fois ;
 * tue par des joueurs, il revient apres 1 h 30 (niveau 1) a 9 h (niveau 200).
 *
 * Les archimonstres tues sont gardes dans archimonstres.txt (dossier du serveur). Les groupes, eux, sont
 * recrees a chaque demarrage : un archimonstre vivant n'a donc pas besoin d'etre enregistre.
 */
public final class Archimonstres {
    private static final String FILE = "archimonstres.txt";

    /** Monstre, archimonstre (285 paires, verifiees dans la base et dans le client 1.41.9). */
    private static final int[] PAIRS = {
            31, 2574, 34, 2332, 46, 2331, 47, 2309, 48, 2358, 52, 2310, 53, 2418, 54, 2319, 55, 2487, 56, 2371,
            57, 2376, 59, 2323, 61, 2336, 62, 2430, 63, 2327, 64, 2304, 65, 2403, 68, 2402, 72, 2294, 74, 2417,
            75, 2367, 76, 2377, 78, 2352, 79, 2348, 82, 2451, 87, 2450, 88, 2372, 89, 2449, 90, 2369, 91, 2445,
            93, 2448, 94, 2446, 95, 2447, 96, 2293, 97, 2308, 98, 2355, 99, 2498, 101, 2317, 102, 2337, 103, 2349,
            104, 2353, 106, 2436, 108, 2276, 110, 2321, 111, 2357, 112, 2549, 118, 2335, 119, 2328, 123, 2325, 124, 2532,
            126, 2354, 127, 2302, 134, 2315, 148, 2324, 149, 2316, 150, 2542, 153, 2318, 154, 2522, 155, 2314, 159, 2333,
            170, 2368, 171, 2379, 178, 2494, 179, 2305, 194, 2282, 198, 2281, 200, 2465, 207, 2431, 208, 2292, 209, 2573,
            211, 2502, 212, 2506, 213, 2507, 214, 2505, 215, 2301, 216, 2495, 217, 2484, 218, 2541, 220, 2297, 221, 2295,
            222, 2296, 223, 2298, 228, 2408, 229, 2538, 231, 2419, 233, 2300, 236, 2347, 240, 2283, 241, 2280, 249, 2543,
            253, 2388, 254, 2389, 255, 2393, 256, 2299, 259, 2311, 261, 2439, 263, 2428, 273, 2404, 274, 2406, 275, 2405,
            276, 2407, 277, 2396, 278, 2399, 279, 2400, 280, 2401, 281, 2437, 287, 2503, 288, 2286, 290, 2322, 291, 2320,
            292, 2422, 293, 2438, 297, 2279, 298, 2285, 299, 2378, 300, 2520, 301, 2589, 343, 2420, 344, 2397, 371, 2359,
            378, 2467, 379, 2468, 380, 2563, 384, 2384, 385, 2391, 386, 2433, 387, 2493, 388, 2508, 389, 2525, 390, 2539,
            391, 2540, 392, 2585, 393, 2289, 396, 2421, 397, 2440, 442, 2273, 449, 2275, 465, 2350, 466, 2313, 467, 2277,
            473, 2356, 474, 2312, 475, 2334, 483, 2326, 489, 2344, 490, 2345, 491, 2341, 492, 2343, 493, 2342, 495, 2616,
            496, 2524, 498, 2486, 515, 2413, 517, 2592, 518, 2415, 519, 2414, 520, 2392, 522, 2434, 523, 2329, 524, 2548,
            525, 2412, 527, 2303, 528, 2278, 529, 2526, 530, 2511, 531, 2510, 532, 2512, 534, 2591, 535, 2527, 537, 2597,
            546, 2398, 547, 2590, 548, 2411, 549, 2598, 566, 2593, 583, 2469, 584, 2564, 585, 2374, 586, 2370, 587, 2483,
            588, 2477, 589, 2471, 590, 2472, 594, 2473, 595, 2474, 596, 2475, 597, 2470, 598, 2476, 603, 2432, 650, 2385,
            651, 2386, 652, 2427, 653, 2426, 654, 2424, 655, 2425, 668, 2568, 744, 2519, 745, 2307, 746, 2306, 747, 2442,
            748, 2517, 749, 2497, 751, 2509, 752, 2513, 753, 2516, 754, 2518, 755, 2528, 756, 2514, 758, 2531, 759, 2429,
            760, 2534, 761, 2482, 763, 2462, 783, 2567, 784, 2270, 785, 2515, 786, 2271, 829, 2287, 830, 2615, 834, 2533,
            835, 2529, 836, 2521, 848, 2457, 853, 2464, 855, 2461, 858, 2458, 862, 2452, 876, 2416, 878, 2454, 879, 2456,
            884, 2459, 885, 2453, 886, 2455, 905, 2460, 920, 2340, 921, 2338, 922, 2346, 923, 2272, 924, 2339, 926, 2351,
            932, 2466, 1019, 2547, 1020, 2382, 1022, 2555, 1025, 2561, 1026, 2556, 1029, 2565, 1041, 2546, 1043, 2383, 1044, 2570,
            1046, 2577, 1047, 2381, 1048, 2588, 1049, 2545, 1052, 2578, 1053, 2566, 1054, 2569, 1055, 2562, 1056, 2587, 1057, 2614,
            1058, 2361, 1059, 2363, 1060, 2557, 1061, 2558, 1062, 2560, 1063, 2559, 1064, 2581, 1065, 2582, 1066, 2584, 1067, 2583,
            1068, 2580, 1069, 2571, 1070, 2572, 1073, 2550, 1074, 2579, 1075, 2360, 1076, 2554, 1077, 2544, 1096, 2575, 1153, 2601,
            1154, 2553, 1155, 2552, 1156, 2600, 1157, 2373, 1158, 2551
    };
    private static final Map<Integer, Integer> ARCHI = new HashMap<>();
    private static final Set<Integer> IDS = new HashSet<>();
    private static final Map<Integer, Integer> NORMAL = new HashMap<>();

    /** Archimonstre -> groupe ou il se trouve. Le groupe disparait de la memoire avec sa carte ou son combat. */
    private static final Map<Integer, WeakReference<MonsterGroup>> ALIVE = new HashMap<>();
    /** Archimonstre tue -> heure de son retour. */
    private static final Map<Integer, Long> DEAD = new TreeMap<>();
    private static boolean loaded = false;

    static {
        for (int i = 0; i < PAIRS.length; i += 2) {
            ARCHI.put(PAIRS[i], PAIRS[i + 1]);
            IDS.add(PAIRS[i + 1]);
            NORMAL.put(PAIRS[i + 1], PAIRS[i]);
        }
    }

    private Archimonstres() {
    }

    /** Vrai pour un archimonstre que ce module gere : il ne doit pas apparaitre autrement (monstres « extra »). */
    public static boolean managed(Monster monster) {
        return Modules.ARCHIMONSTRES && monster != null && IDS.contains(monster.getId());
    }

    /** Monstre normal d'un archimonstre ; tout autre numero est rendu tel quel. */
    public static int normal(int id) {
        return NORMAL.getOrDefault(id, id);
    }

    /** Archimonstre d'un monstre, ou 0. */
    public static int archi(int id) {
        return Modules.ARCHIMONSTRES ? ARCHI.getOrDefault(id, 0) : 0;
    }

    /** Delai de retour en ms : 1 h 30 au niveau 1, 9 h au niveau 200. */
    static long delay(int level) {
        int n = Math.max(1, Math.min(200, level));
        return (90L + (n - 1) * 450L / 199L) * 60_000L;
    }

    /**
     * Remplace au plus un monstre du groupe (jamais « extra », le monstre special impose par la carte).
     * Renvoie l'archimonstre pose, ou null.
     */
    public static synchronized MonsterGrade replace(MonsterGroup group, Map<Integer, MonsterGrade> mobs, MonsterGrade extra) {
        if (!Modules.ARCHIMONSTRES) return null;
        load();
        long now = System.currentTimeMillis();
        List<Map.Entry<Integer, MonsterGrade>> entries = new ArrayList<>(mobs.entrySet());
        Collections.shuffle(entries);
        for (Map.Entry<Integer, MonsterGrade> entry : entries) {
            if (entry.getValue() == extra) continue;
            Integer id = ARCHI.get(entry.getValue().getTemplate().getId());
            if (id == null || !available(id, now)) continue;
            Monster monster = World.world.getMonstre(id);
            MonsterGrade grade = monster == null || monster.getGrades().isEmpty() ? null : monster.getRandomGrade();
            if (grade == null) continue;
            grade = grade.getCopy();
            entry.setValue(grade);
            DEAD.remove(id);
            ALIVE.put(id, new WeakReference<>(group));
            return grade;
        }
        return null;
    }

    private static boolean available(int id, long now) {
        WeakReference<MonsterGroup> reference = ALIVE.get(id);
        if (reference != null && reference.get() != null) return false;
        return DEAD.getOrDefault(id, 0L) <= now;
    }

    /** Fin d'un combat contre des monstres. Perdu par les joueurs : l'archimonstre peut reapparaitre aussitot. */
    public static synchronized void fightEnd(MonsterGroup group, Collection<Fighter> monsters, boolean won) {
        if (!Modules.ARCHIMONSTRES || group == null) return;
        load();
        boolean changed = false;
        for (Fighter fighter : monsters) {
            if (fighter.getMob() == null || fighter.isInvocation()) continue;
            int id = fighter.getMob().getTemplate().getId();
            // Seulement celui que ce module a pose : ni commande d'administration, ni pierre d'ame.
            WeakReference<MonsterGroup> reference = ALIVE.get(id);
            if (reference == null || reference.get() != group) continue;
            ALIVE.remove(id);
            if (won) {
                DEAD.put(id, System.currentTimeMillis() + delay(fighter.getMob().getLevel()));
                changed = true;
            }
        }
        if (changed) save();
    }

    private static Path file() {
        Path config = Config.path == null ? null : Paths.get(Config.path).toAbsolutePath().getParent();
        return config == null ? Paths.get(FILE) : config.resolve(FILE);
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (Files.isRegularFile(file())) DEAD.putAll(parse(new String(Files.readAllBytes(file()), StandardCharsets.UTF_8), System.currentTimeMillis()));
        } catch (IOException | RuntimeException e) {
            World.world.logger.error("archimonstres.txt illisible : tous les archimonstres sont disponibles.", e);
        }
    }

    /** Une ligne « archimonstre heure » par mort. Ligne abimee, archimonstre inconnu ou date absurde : ignore. */
    static Map<Integer, Long> parse(String text, long now) {
        Map<Integer, Long> result = new TreeMap<>();
        for (String line : text.split("\\R")) {
            String[] parts = line.trim().split("\\s+");
            if (parts.length < 2) continue;
            try {
                int id = Integer.parseInt(parts[0]);
                long back = Long.parseLong(parts[1]);
                if (IDS.contains(id) && back > now && back <= now + delay(200)) result.put(id, back);
            } catch (NumberFormatException ignored) {
                // ligne abimee ou commentaire
            }
        }
        return result;
    }

    private static void save() {
        long now = System.currentTimeMillis();
        DEAD.values().removeIf(back -> back <= now);
        StringBuilder text = new StringBuilder("# Archimonstres tues : numero, heure de retour. Ecrit par le serveur ; supprimer ce fichier les fait tous revenir.\n");
        DEAD.forEach((id, back) -> text.append(id).append(' ').append(back).append('\n'));
        Path target = file();
        Path temp = null;
        try {
            temp = Files.createTempFile(target.toAbsolutePath().getParent(), FILE, ".tmp");
            Files.write(temp, text.toString().getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            World.world.logger.error("archimonstres.txt n'a pas pu etre ecrit.", e);
            try {
                if (temp != null) Files.deleteIfExists(temp);
            } catch (IOException ignored) {
                // rien de plus a faire
            }
        }
    }
}
