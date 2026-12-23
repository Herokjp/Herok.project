package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.client.other.Stats;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.login.ObjectData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.entity.monster.Monster;
import org.starloco.locos.fight.Fighter;
import org.starloco.locos.fight.spells.SpellEffect;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.GameObject;
import org.starloco.locos.object.ObjectTemplate;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * Equipements de tier I, II et III (jusqu'a V en changeant MAX). Un monstre peut lacher un equipement de son niveau ; trois exemplaires du meme objet
 * au meme tier se fusionnent en un exemplaire du tier suivant.
 *
 * Le tier est ecrit sur l'objet par l'effet 990 : le client 1.41.9 l'affiche tel quel (« #4 », texte libre) et rien
 * d'autre ne s'en sert dans le serveur. Un objet sans cette ligne est de tier 1. Module coupe : plus de butin ni de
 * fusion, mais les objets deja obtenus gardent leur tier.
 */
public final class Tiers {
    // ---------- Reglages ----------
    /**
     * Chance, en %, qu'un monstre lache un equipement en plus de son butin (une fois par monstre et par combat).
     * Reglable par « system.server.game.module.tiers.chance » ; les taux de butin du serveur ne la multiplient pas.
     */
    static double CHANCE = 10;
    private static final int ARCHI = 3, BOSS = 5;
    /** Tier le plus haut, de 2 a 5. Les tableaux ci-dessous sont deja remplis jusqu'au tier 5. Ne pas le baisser ensuite. */
    static final int MAX = 3;
    /** Part de chaque tier parmi les equipements laches, en % ; ce qui reste est de tier 1. */
    static final double[] SHARE = {0, 0, 5, 0.05, 0.005, 0.0005};
    /** Valeur des stats par tier, en % du jet normal. */
    private static final int[] PERCENT = {0, 100, 115, 130, 145, 160};
    /** Cout de la fusion depuis ce tier : niveau de l'objet x ce nombre. */
    private static final int[] COST = {0, 10, 50, 250, 1_000};
    static final int NEEDED = 3;
    /** Reussite de la fusion depuis ce tier, en %. Echec : le meilleur des trois est rendu tel quel, les deux autres sont perdus. */
    private static final int[] SUCCESS = {0, 100, 25, 15, 10};
    /** Stats courantes : arrondies au-dessus, et au moins +1 par tier. */
    private static final Set<Integer> LIGHT = Set.of(Constant.STATS_ADD_VITA, Constant.STATS_ADD_FORC, Constant.STATS_ADD_INTE,
            Constant.STATS_ADD_CHAN, Constant.STATS_ADD_AGIL, Constant.STATS_ADD_SAGE, Constant.STATS_ADD_INIT, Constant.STATS_ADD_PODS);
    /** Stats fortes : arrondies au plus proche. Toutes les autres (PA, PM, PO, invocations, critiques, % de resistance...) ne montent pas. */
    private static final Set<Integer> HEAVY = Set.of(Constant.STATS_ADD_DOMA, Constant.STATS_ADD_PERDOM, Constant.STATS_ADD_SOIN,
            Constant.STATS_ADD_PROS, Constant.STATS_ADD_TRAP_DOM, Constant.STATS_ADD_TRAP_PERDOM, Constant.STATS_ADD_R_FEU,
            Constant.STATS_ADD_R_NEU, Constant.STATS_ADD_R_TER, Constant.STATS_ADD_R_EAU, Constant.STATS_ADD_R_AIR);
    private static final Set<Integer> TYPES = Set.of(Constant.ITEM_TYPE_AMULETTE, Constant.ITEM_TYPE_ARC, Constant.ITEM_TYPE_BAGUETTE,
            Constant.ITEM_TYPE_BATON, Constant.ITEM_TYPE_DAGUES, Constant.ITEM_TYPE_EPEE, Constant.ITEM_TYPE_MARTEAU,
            Constant.ITEM_TYPE_PELLE, Constant.ITEM_TYPE_HACHE, Constant.ITEM_TYPE_ARBALETE, Constant.ITEM_TYPE_ANNEAU,
            Constant.ITEM_TYPE_CEINTURE, Constant.ITEM_TYPE_BOTTES, Constant.ITEM_TYPE_COIFFE, Constant.ITEM_TYPE_CAPE,
            Constant.ITEM_TYPE_SAC_DOS, Constant.ITEM_TYPE_BOUCLIER);

    /** Effet qui porte le tier. */
    public static final int MARKER = 990;
    private static final List<String> NAMES = List.of("", "Tier I", "Tier II", "Tier III", "Tier IV", "Tier V");
    /** Deux demandes identiques plus rapprochees que cela sont un double clic. */
    private static final long DOUBLE_CLICK = 1_500;

    private Tiers() {
    }

    // ---------- Lecture ----------

    public static int of(GameObject object) {
        return Math.max(1, NAMES.indexOf(object.getTxtStat().getOrDefault(MARKER, "")));
    }

    /** Maximums naturels d'un objet, montes selon son tier : la forgemagie traite un tier 3 comme un objet plus riche. */
    static Map<Integer, Integer> maximums(GameObject object, Map<Integer, Integer> natural) {
        int tier = of(object);
        if (tier > 1) natural.replaceAll((effect, max) -> bonus(effect, max, tier));
        return natural;
    }

    // ---------- Calcul (sans serveur) ----------

    /** Valeur au tier demande d'un jet naturel. Strictement croissante : elle s'inverse sans perte. */
    static int bonus(int effect, int jet, int tier) {
        if (tier <= 1 || jet <= 0) return jet;
        if (HEAVY.contains(effect)) return (jet * PERCENT[tier] + 50) / 100;
        if (!LIGHT.contains(effect)) return jet;
        int value = 0;
        for (int t = 2; t <= tier; t++) value = Math.max((jet * PERCENT[t] + 99) / 100, (t == 2 ? jet : value) + 1);
        return value;
    }

    /** Plus grand jet naturel dont la valeur a ce tier ne depasse pas « value ». */
    static int natural(int effect, int value, int tier) {
        int jet = Math.max(0, value);
        while (jet > 0 && bonus(effect, jet, tier) > value) jet--;
        return jet;
    }

    /**
     * Stats au nouveau tier. Le bonus porte toujours sur le jet naturel (au plus le maximum du modele), jamais sur un
     * bonus deja recu ; ce que des runes ont ajoute au-dela, et les exos, sont repris tels quels.
     */
    static Map<Integer, Integer> raise(Map<Integer, Integer> values, Map<Integer, Integer> natural, int from, int to) {
        Map<Integer, Integer> result = new HashMap<>(values);
        result.replaceAll((effect, value) -> {
            int jet = Math.min(natural(effect, value, from), natural.getOrDefault(effect, 0));
            return bonus(effect, jet, to) + value - bonus(effect, jet, from);
        });
        return result;
    }

    /** Tier d'un equipement lache ; « roll » est tire entre 0 et 100. */
    static int roll(double roll) {
        for (int tier = MAX; tier > 1; tier--) if ((roll -= SHARE[tier]) < 0) return tier;
        return 1;
    }

    // ---------- Objets concernes ----------

    /** Equipement ordinaire dont au moins une stat monte avec le tier. */
    public static boolean eligible(ObjectTemplate template) {
        if (template == null || !TYPES.contains(template.getType()) || !Butin.allowed(template)
                || Constant.isIncarnationWeapon(template.getId())) return false;
        int set = template.getPanoId();
        // Le serveur affiche les panoplies de classe avec les stats du modele : un bonus n'y serait pas visible.
        if (set >= 81 && set <= 92 || set >= 201 && set <= 212) return false;
        boolean rises = false;
        for (String line : template.getStrTemplate().split(",")) {
            int end = line.indexOf('#');
            if (end <= 0) continue;
            int effect = Integer.parseInt(line.substring(0, end), 16);
            if (effect == Constant.STATS_RESIST) return false; // arme etheree : elle s'use
            rises |= LIGHT.contains(effect);
        }
        return rises;
    }

    /** Part de chaque tier, en %, du tier 1 au plus haut. */
    public static double[] parts() {
        double[] parts = Arrays.copyOfRange(SHARE, 1, MAX + 1);
        parts[0] = 100 - Arrays.stream(parts).sum();
        return parts;
    }

    /** Ce que les monstres peuvent lacher en plus : les equipements qui se fabriquent, donc ni exclusifs ni objets MJ. */
    private static final class Pool {
        static final List<ObjectTemplate> ITEMS = World.world.getObjTemplates().stream()
                .filter(template -> World.world.getCraft(template.getId()) != null && droppable(template))
                .sorted(Comparator.comparingInt(ObjectTemplate::getLevel)).collect(Collectors.toList());

        private static boolean droppable(ObjectTemplate template) {
            String conditions = template.getConditions();
            // PJ : reserve a un metier ; Ps : a un alignement.
            return eligible(template) && (conditions == null || !conditions.contains("PJ") && !conditions.contains("Ps"));
        }
    }

    static List<ObjectTemplate> pool() {
        return Pool.ITEMS;
    }

    /** Un objet fort est plus rare : multiplicateur de la chance aux niveaux 1, 50, 100, 150 et 200. */
    private static final double[] RARITY = {1.5, 1.1, 0.7, 0.4, 0.2};

    static double rarity(int itemLevel) {
        double at = Math.max(0, Math.min(200, itemLevel)) / 50.0;
        int i = Math.min(3, (int) at);
        return RARITY[i] + (RARITY[i + 1] - RARITY[i]) * (at - i);
    }

    /** Effet adouci de la prospection : 100 -> x1, 300 -> x1,5, 500 -> x2. */
    public static double prospecting(double prospection) {
        return 1 + Math.max(0, prospection - 100) / 400;
    }

    /** Chance, en %, que ce monstre lache l'equipement de ce niveau quand c'est lui qui est tire dans sa liste. */
    public static double chance(Monster monster, int itemLevel, double prospecting) {
        boolean boss = monster.isBoss(), archi = !boss && (monster.isArchMonster() || Archimonstres.managed(monster));
        double base = CHANCE * rarity(itemLevel) * (boss ? BOSS : archi ? ARCHI : 1);
        // Etoiles et prospection ne poussent jamais un monstre normal au-dela de 20 % (archimonstre 45 %, boss 75 %).
        return Math.min(100, Math.max(base, Math.min(base * prospecting, boss ? 75 : archi ? 45 : 20)));
    }

    /** Bornes de niveau de l'objet pour un monstre de ce niveau. */
    static int[] levels(int monster) {
        int level = Math.max(1, Math.min(200, monster));
        return new int[]{Math.max(1, level * 85 / 100 - 4), level + 2};
    }

    static ObjectTemplate pick(int monsterLevel) {
        int[] range = levels(monsterLevel);
        List<ObjectTemplate> found = Pool.ITEMS.stream()
                .filter(template -> template.getLevel() >= range[0] && template.getLevel() <= range[1]).collect(Collectors.toList());
        return found.isEmpty() ? null : found.get(ThreadLocalRandom.current().nextInt(found.size()));
    }

    // ---------- Butin ----------

    /**
     * Un tirage par monstre battu. L'objet gagne rejoint le butin du combat, que le premier gagnant ramasse (action -2) ;
     * son tier est tire a la remise, comme pour tout equipement lache.
     */
    public static void addDrops(Collection<Fighter> losers, Collection<World.Drop> drops, Collection<Fighter> winners, double stars) {
        if (!Modules.TIERS) return;
        // Un seul tirage pour toute l'equipe : c'est sa prospection moyenne qui compte, et les etoiles du groupe.
        double factor = stars * prospecting(winners.stream().filter(fighter -> fighter.getPlayer() != null && !fighter.isInvocation())
                .mapToInt(fighter -> Fighter.prospection(fighter.getTotalStats())).average().orElse(100));
        for (Fighter fighter : losers) {
            if (fighter.isInvocation() || fighter.getMob() == null) continue;
            Monster monster = fighter.getMob().getTemplate();
            ObjectTemplate template = ButinTiers.pick(monster, fighter.getLvl());
            if (template != null && ThreadLocalRandom.current().nextDouble(100) < chance(monster, template.getLevel(), factor)) drops.add(World.Drop.sure(template.getId()));
        }
    }

    /**
     * Ecrit un butin dans la liste du paquet GE et tire le tier de chaque exemplaire, garde dans « tiers » pour la remise.
     * Les exemplaires de tier 2 ou plus passent en tete : le client ne montre que les dix premiers objets.
     */
    public static void append(StringBuilder drops, ObjectTemplate template, int quantity, Map<ObjectTemplate, int[]> tiers) {
        int[] rolled = new int[MAX + 1];
        rolled[1] = quantity;
        if (Modules.TIERS && eligible(template)) {
            for (int i = 0; i < quantity; i++) {
                int tier = roll(ThreadLocalRandom.current().nextDouble(100));
                rolled[1]--;
                rolled[tier]++;
            }
            tiers.put(template, rolled);
        }
        if (rolled[1] > 0 || quantity <= 0) drops.append(drops.length() > 0 ? "," : "").append(template.getId()).append('~').append(rolled[1]);
        String high = Aura.lignes(template.getId(), rolled);
        if (!high.isEmpty()) drops.insert(0, high + (drops.length() > 0 ? "," : ""));
    }

    /**
     * Donne les exemplaires de tier 2 ou plus tires par « append » et renvoie combien restent a donner normalement.
     * Appele en tenant le verrou du sac.
     */
    public static int giveDrops(Player owner, ObjectTemplate template, int quantity, int[] rolled) {
        if (rolled == null) return quantity;
        int normal = rolled[1];
        for (int tier = 2; tier < rolled.length; tier++)
            for (int i = 0; i < rolled[tier]; i++) if (!give(owner, template, tier)) normal++;
        return normal;
    }

    static boolean give(Player owner, ObjectTemplate template, int tier) {
        ObjectData data = DatabaseManager.get(ObjectData.class);
        GameObject object = template.createNewItem(1, false);
        if (object == null) return false;
        mark(object, tier);
        if (!data.updateSafely(object)) {
            data.delete(object);
            return false;
        }
        if (owner.addItem(object, true, false)) World.world.addGameObject(object);
        else data.delete(object); // regroupe avec un exemplaire identique : la ligne creee ne sert plus
        String text = owner.getName() + " gagne « " + template.getName() + " », +" + (PERCENT[tier] - 100) + " % de stats.";
        if (tier < Aura.SURPRISE) owner.sendMessage("<b>" + NAMES.get(tier) + " !</b> " + text + (tier < MAX ? " Trois exemplaires se fusionnent : écris .fusion" : ""));
        else announce(owner, tier, text);
        return true;
    }

    /** Un tier III ou plus est tres rare : trois lignes en couleur, et des rayons autour du personnage si le client sait les montrer. */
    private static void announce(Player owner, int tier, String text) {
        String stars = "\u2605".repeat(tier), line = stars + " " + NAMES.get(tier).toUpperCase(Locale.ROOT) + " ! " + stars;
        owner.send("cs<font color='#C25A00'><b>" + line + "\n" + text + "\n" + line + "</b></font>");
        Aura.surprise(owner, tier);
    }

    private static void mark(GameObject object, int tier) {
        object.setStats(new Stats(raise(object.getStats().getEffects(), Forgemagie.naturalMax(object), of(object), tier)));
        object.addTxtStat(MARKER, NAMES.get(tier));
    }

    // ---------- Fusion ----------

    /** Trois exemplaires choisis : le meilleur sert de base, les deux moins bons sont consommes. */
    static final class Group {
        final ObjectTemplate template;
        final int tier, count;
        final List<GameObject> chosen;

        Group(List<GameObject> stacks) {
            template = stacks.get(0).getTemplate();
            tier = of(stacks.get(0));
            count = stacks.stream().mapToInt(GameObject::getQuantity).sum();
            List<GameObject> units = new ArrayList<>();
            for (GameObject stack : stacks)
                for (int i = Math.min(NEEDED, stack.getQuantity()); i > 0; i--) units.add(stack);
            units.sort(Comparator.comparingDouble(Tiers::score).reversed());
            chosen = units.size() < NEEDED ? List.of()
                    : List.of(units.get(0), units.get(units.size() - 2), units.get(units.size() - 1));
        }

        boolean ready() {
            return !chosen.isEmpty();
        }

        long cost() {
            return (long) Math.max(1, template.getLevel()) * COST[tier];
        }

        /** Vide si rien n'est a confirmer, sinon ce qui designe exactement ces trois exemplaires. */
        String confirmation() {
            return chosen.stream().noneMatch(Tiers::modified) ? ""
                    : chosen.stream().map(object -> String.valueOf(object.getGuid())).collect(Collectors.joining("-"));
        }

        String label() {
            return template.getName() + " (" + NAMES.get(tier) + ")";
        }
    }

    /** Pile du sac qui peut servir : libre, sans apparence ni objet vivant attache. */
    private static boolean usable(GameObject object) {
        if (object == null || object.getQuantity() <= 0 || object.getPosition() != Constant.ITEM_POS_NO_EQUIPED
                || object.getTxtStat().containsKey(Constant.STATS_OWNER_1) || object.isMimibiote()) return false;
        for (int living = 970; living <= 974; living++)
            if (object.getStats().getEffects().containsKey(living)) return false;
        return eligible(object.getTemplate());
    }

    private static List<Group> groups(Player player) {
        Map<String, List<GameObject>> stacks = new HashMap<>();
        synchronized (player.getItems()) {
            for (GameObject object : player.getItems().values())
                if (usable(object) && of(object) < MAX)
                    stacks.computeIfAbsent(object.getTemplate().getId() + "-" + of(object), key -> new ArrayList<>()).add(object);
            return stacks.values().stream().map(Group::new).sorted(Comparator.comparingInt((Group group) -> group.tier).reversed()
                    .thenComparing(group -> -group.template.getLevel()).thenComparing(group -> group.template.getId())).collect(Collectors.toList());
        }
    }

    private static double score(GameObject object) {
        double score = 0;
        for (Map.Entry<Integer, Integer> stat : object.getStats().getEffects().entrySet())
            score += Forgemagie.unitWeight(stat.getKey()) * stat.getValue();
        return score;
    }

    /** Runes, exo, potion ou signature de forgemagie : perdues si l'exemplaire n'est pas la base. */
    private static boolean modified(GameObject object) {
        if (object.getPuit() > 0 || object.getTxtStat().containsKey(Constant.STATS_CHANGE_BY)) return true;
        Map<Integer, Integer> max = maximums(object, Forgemagie.naturalMax(object));
        for (Map.Entry<Integer, Integer> stat : object.getStats().getEffects().entrySet())
            if (Forgemagie.unitWeight(stat.getKey()) > 0 && stat.getValue() > max.getOrDefault(stat.getKey(), 0)) return true;
        Set<Integer> damage = object.getEffects().stream().map(SpellEffect::getEffectID).collect(Collectors.toSet());
        for (int[] line : Forgemagie.templateLines(object)) damage.remove(line[0]);
        return !damage.isEmpty();
    }

    private static String refusal(Player player) {
        if (!Modules.TIERS) return "La fusion est désactivée.";
        if (player.getFight() != null) return "Impossible de fusionner en combat.";
        if (player.isGhost() || player.isDead() != 0) return "Impossible de fusionner maintenant.";
        if (player.getExchangeAction() != null || player.getDoAction()) return "Ferme d'abord la fenêtre ouverte.";
        return null;
    }

    static final class Answer {
        final boolean done;
        final String text, confirmation;

        Answer(boolean done, String text, String confirmation) {
            this.done = done;
            this.text = text;
            this.confirmation = confirmation;
        }
    }

    private static Answer refuse(String text) {
        return new Answer(false, text, "");
    }

    private static final Map<Integer, Object[]> LAST = new HashMap<>();

    private static boolean doubled(Player player, String key, boolean remember) {
        synchronized (LAST) {
            Object[] last = LAST.get(player.getId());
            if (remember) LAST.put(player.getId(), new Object[]{key, System.nanoTime()});
            return last != null && last[0].equals(key) && System.nanoTime() - (long) last[1] < DOUBLE_CLICK * 1_000_000;
        }
    }

    /**
     * Fusionne trois exemplaires. « confirmation » doit reprendre celle annoncee pour ces trois exemplaires precis s'ils
     * portent des runes. Tout est enregistre dans une seule transaction, memes verrous et meme ordre que le concasseur.
     */
    static Answer fuse(Player player, int template, int tier, String confirmation) {
        String refusal = refusal(player);
        if (refusal != null) return refuse(refusal);
        String key = template + "-" + tier;
        PlayerData playerData = DatabaseManager.get(PlayerData.class);
        ObjectData objectData = DatabaseManager.get(ObjectData.class);
        ObjectData.CrusherBatch batch;
        Group group;
        GameObject result;
        boolean success;
        synchronized (player.getItems()) {
            if (doubled(player, key, false)) return refuse("Cette fusion vient d'être faite. Recommence dans un instant pour en faire une autre.");
            group = groups(player).stream().filter(g -> g.template.getId() == template && g.tier == tier).findFirst().orElse(null);
            if (group == null || !group.ready())
                return refuse("Il faut " + NEEDED + " exemplaires du même objet au même tier dans ton sac. Les objets équipés ne comptent pas.");
            if (player.getKamas() < group.cost())
                return refuse("Il faut " + group.cost() + " kamas pour fusionner " + group.label() + ".");
            String wanted = group.confirmation();
            if (!wanted.isEmpty() && !wanted.equals(confirmation))
                return new Answer(false, "<b>Attention</b> : " + group.label() + ", au moins un des trois exemplaires porte des runes ou un exo. "
                        + "Ceux du meilleur exemplaire (" + (modified(group.chosen.get(0)) ? "il en a" : "il n'en a pas")
                        + ") sont gardés, ceux des deux autres sont perdus. Pour continuer, écris : .fusion oui", wanted);

            result = group.chosen.get(0).getClone(1, false);
            success = ThreadLocalRandom.current().nextInt(100) < SUCCESS[tier];
            if (success) mark(result, tier + 1);
            Map<GameObject, Integer> used = new LinkedHashMap<>();
            for (GameObject object : group.chosen) used.merge(object, 1, Integer::sum);
            List<ObjectData.CrusherDebit> debits = new ArrayList<>();
            used.forEach((object, count) -> debits.add(new ObjectData.CrusherDebit(object, count)));
            synchronized (playerData) {
                synchronized (objectData) {
                    if (!player.addKamas(-group.cost())) return refuse("Il faut " + group.cost() + " kamas pour cette fusion.");
                    batch = objectData.persistFusion(player, result, debits, player.getKamas());
                    if (batch == null) {
                        player.addKamas(group.cost());
                        return refuse("La fusion n'a pas pu être enregistrée : rien n'a changé.");
                    }
                    batch.applyToMemory();
                }
            }
            doubled(player, key, true);
        }
        for (ObjectData.CrusherDebit debit : batch.getDebits())
            if (debit.removesCompleteStack()) SocketManager.GAME_SEND_REMOVE_ITEM_PACKET(player, debit.getSource().getGuid());
            else SocketManager.GAME_SEND_OBJECT_QUANTITY_PACKET(player, debit.getSource());
        SocketManager.GAME_SEND_OAKO_PACKET(player, result);
        SocketManager.GAME_SEND_Ow_PACKET(player);
        SocketManager.GAME_SEND_STATS_PACKET(player);
        if (!success) return new Answer(true, "<b>Fusion ratée</b> : ton meilleur " + group.label() + " est gardé, les deux autres sont perdus. Coût : "
                + group.cost() + " kamas.", "");
        if (tier + 1 >= Aura.SURPRISE) announce(player, tier + 1, player.getName() + " a fusionné « " + group.template.getName() + " », +" + (PERCENT[tier + 1] - 100) + " % de stats.");
        return new Answer(true, "<b>Fusion réussie</b> : " + group.template.getName() + " est maintenant " + NAMES.get(tier + 1)
                + " (+" + (PERCENT[tier + 1] - 100) + " % de stats). Coût : " + group.cost() + " kamas.", "");
    }

    // ---------- Commande .fusion ----------

    /** Derniere liste montree et derniere confirmation demandee a un personnage. */
    private static final class Shown {
        List<Group> list = List.of();
        int template, tier;
        String confirmation = "";
    }

    private static final Map<Integer, Shown> SHOWN = Collections.synchronizedMap(new HashMap<>());

    /** Vrai si la commande a ete traitee. Appele avec le verrou du client, comme tout paquet. */
    public static boolean handle(Player player, String message) {
        String[] words = message.trim().split("\\s+", 2);
        if (!Modules.TIERS || !words[0].equalsIgnoreCase(".fusion")) return false;
        player.sendMessage(command(player, words.length > 1 ? words[1].trim() : "",
                SHOWN.computeIfAbsent(player.getId(), id -> new Shown())));
        return true;
    }

    private static String command(Player player, String wish, Shown shown) {
        if (wish.isEmpty()) return list(player, shown);
        String refusal = refusal(player);
        if (refusal != null) return refusal;
        int template, tier;
        String confirmation = "";
        if (wish.equalsIgnoreCase("oui")) {
            if (shown.confirmation.isEmpty()) return "Aucune fusion à confirmer. Écris .fusion pour voir la liste.";
            template = shown.template;
            tier = shown.tier;
            confirmation = shown.confirmation;
        } else {
            Group group;
            if (wish.matches("\\d{1,4}")) {
                int number = Integer.parseInt(wish);
                if (number < 1 || number > shown.list.size()) return "Ce numéro n'est pas dans la liste. Écris .fusion pour la voir.";
                group = shown.list.get(number - 1);
            } else {
                String text = normalize(wish);
                List<Group> all = groups(player).stream().filter(Group::ready).collect(Collectors.toList());
                List<Group> found = all.stream().filter(g -> normalize(g.template.getName()).equals(text)).collect(Collectors.toList());
                if (found.isEmpty())
                    found = all.stream().filter(g -> !text.isEmpty() && normalize(g.template.getName()).contains(text)).collect(Collectors.toList());
                if (found.isEmpty()) return "Aucun objet de ce nom à fusionner : il en faut " + NEEDED + " au même tier, non équipés.";
                if (found.size() > 1) return "Plusieurs objets correspondent. Écris .fusion puis le numéro.";
                group = found.get(0);
            }
            template = group.template.getId();
            tier = group.tier;
        }
        Answer answer = fuse(player, template, tier, confirmation);
        shown.template = template;
        shown.tier = tier;
        shown.confirmation = answer.confirmation;
        return answer.text;
    }

    private static String normalize(String text) {
        return org.starloco.locos.menu.MenuCatalog.normalize(text);
    }

    private static String list(Player player, Shown shown) {
        List<Group> all = groups(player);
        shown.list = all.stream().filter(Group::ready).limit(20).collect(Collectors.toList());
        if (shown.list.isEmpty())
            return "Rien à fusionner. Il faut " + NEEDED + " exemplaires du même équipement au même tier dans ton sac, non équipés."
                    + all.stream().filter(group -> group.count == NEEDED - 1).limit(5).map(group -> "\nPlus qu'un : " + group.label())
                    .collect(Collectors.joining());
        StringBuilder text = new StringBuilder("<b>Fusions possibles</b> (écris .fusion et le numéro)");
        for (int i = 0; i < shown.list.size(); i++) {
            Group group = shown.list.get(i);
            text.append("\n").append(i + 1).append(". ").append(group.label()).append(" x").append(group.count).append(" : ")
                    .append(NAMES.get(group.tier + 1)).append(" pour ").append(group.cost()).append(" kamas, ").append(SUCCESS[group.tier]).append(" % de réussite")
                    .append(group.confirmation().isEmpty() ? "" : ", porte des runes");
        }
        return text.toString();
    }

    // ---------- Menu ----------

    public static Map<String, Object> menu(Player player) {
        List<Object> lines = new ArrayList<>();
        if (Modules.TIERS && player != null)
            for (Group group : groups(player))
                lines.add(Map.of("modele", group.template.getId(), "chance", SUCCESS[group.tier], "nom", group.template.getName(), "type", group.template.getType(),
                        "niveau", group.template.getLevel(), "tier", group.tier, "quantite", group.count, "possible", group.ready(),
                        "cout", group.cost(), "confirmation", group.confirmation()));
        return Map.of("actif", Modules.TIERS, "necessaire", NEEDED, "objets", lines);
    }

    /** {refus, reponse} : l'un des deux est null. */
    public static String[] menuFusion(Player player, int template, int tier, String confirmation) {
        Answer answer = fuse(player, template, tier, confirmation);
        String text = answer.text.replaceAll("<[^>]+>", "").replace(" Pour continuer, écris : .fusion oui", "");
        return answer.done ? new String[]{null, text} : new String[]{text, null};
    }
}
