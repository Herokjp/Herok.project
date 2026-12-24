package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.menu.Effets;
import org.starloco.locos.object.GameObject;
import org.starloco.locos.object.ObjectTemplate;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Ce que montre la page Fusion du menu : le sac exemplaire par exemplaire, les stats de l'un d'eux, l'apercu d'une
 * fusion et la fusion elle-meme. Les regles et les calculs restent dans Tiers : l'apercu appelle le code de la fusion.
 * Une reponse {refus} n'a rien change.
 */
public final class FenetreFusion {
    private FenetreFusion() {
    }

    private static Map<String, Object> refus(String text) {
        return Map.of("refus", plain(text));
    }

    private static String plain(String text) {
        return text.replaceAll("<[^>]+>", "").replace(" Pour continuer, écris : .fusion oui", "");
    }

    /** « objets » : ce qui peut se fusionner, par objet et par tier. « autres » : les equipements qui ne peuvent pas, avec la raison. */
    public static Map<String, Object> menu(Player player) {
        List<Object> lines = new ArrayList<>(), others = new ArrayList<>();
        if (Modules.TIERS && player != null) {
            synchronized (player.getItems()) {
                for (Tiers.Group group : Tiers.groups(player)) {
                    Map<String, Object> line = head(group.template, group.tier);
                    line.put("chance", Tiers.chanceOf(group.tier));
                    line.put("quantite", group.count);
                    line.put("possible", group.ready());
                    line.put("cout", group.cost());
                    line.put("confirmation", group.confirmation());
                    line.put("auto", group.chosen.stream().map(GameObject::getGuid).collect(Collectors.toList()));
                    line.put("exemplaires", group.stacks.stream().sorted(Comparator.comparingDouble(Tiers::score).reversed()
                            .thenComparing(GameObject::getGuid)).map(FenetreFusion::unit).collect(Collectors.toList()));
                    lines.add(line);
                }
                player.getItems().values().stream().filter(object -> object != null && object.getQuantity() > 0 && Tiers.equipment(object.getTemplate())
                                && Tiers.unfit(object) != null)
                        .sorted(Comparator.comparing((GameObject object) -> object.getTemplate().getName()).thenComparing(GameObject::getGuid)).forEach(object -> {
                            Map<String, Object> line = head(object.getTemplate(), Tiers.of(object));
                            line.putAll(unit(object));
                            line.put("raison", Tiers.unfit(object));
                            others.add(line);
                        });
            }
        }
        return Map.of("actif", Modules.TIERS, "necessaire", Tiers.NEEDED, "objets", lines, "autres", others);
    }

    private static Map<String, Object> head(ObjectTemplate template, int tier) {
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("modele", template.getId());
        line.put("nom", template.getName());
        line.put("type", template.getType());
        line.put("niveau", template.getLevel());
        line.put("tier", tier);
        return line;
    }

    private static Map<String, Object> unit(GameObject object) {
        return Map.of("id", object.getGuid(), "quantite", object.getQuantity(), "jet", jet(object), "runes", Tiers.modified(object));
    }

    /** Valeur de l'exemplaire en % de l'exemplaire parfait a son tier, avec les poids qui designent le meilleur des trois. */
    private static int jet(GameObject object) {
        double best = 0;
        for (Map.Entry<Integer, Integer> line : Forgemagie.nativeMax(object).entrySet()) best += Forgemagie.unitWeight(line.getKey()) * line.getValue();
        return best <= 0 ? 100 : (int) (100 * Tiers.score(object) / best + 1e-6);
    }

    public static Map<String, Object> objet(Player player, int guid) {
        synchronized (player.getItems()) {
            GameObject object = player.getItems().get(guid);
            if (object == null || !Tiers.equipment(object.getTemplate())) return refus("Cet objet n'est plus dans ton sac.");
            return sheet(object);
        }
    }

    /** Stats exactes d'un exemplaire, avec le jet possible a son tier ; les lignes ajoutees par des runes n'en ont pas. */
    private static Map<String, Object> sheet(GameObject object) {
        Map<String, Object> sheet = head(object.getTemplate(), Tiers.of(object));
        sheet.putAll(unit(object));
        Map<Integer, Integer> max = Forgemagie.nativeMax(object), min = new HashMap<>();
        for (int[] line : Forgemagie.templateLines(object))
            min.merge(Forgemagie.norm(line[0]), Tiers.bonus(Forgemagie.norm(line[0]), line[1], Tiers.of(object)), Integer::sum);
        List<Object> lines = new ArrayList<>();
        stats(object).forEach((effect, value) -> {
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("nom", name(effect));
            line.put("valeur", signed(effect, value));
            if (max.containsKey(effect)) {
                line.put("min", signed(effect, min.get(effect)));
                line.put("max", signed(effect, max.get(effect)));
            }
            line.put("dessus", value > max.getOrDefault(effect, 0));
            lines.add(line);
        });
        sheet.put("stats", lines);
        // Degats d'une arme : ils ne montent pas avec le tier.
        sheet.put("degats", object.getEffects().isEmpty() ? List.of() : Effets.lire(object.encodeStats()).stream()
                .filter(line -> line.get(1).equals("degats")).map(line -> line.get(0)).collect(Collectors.toList()));
        return sheet;
    }

    /** Stats dans l'ordre de l'objet, puis celles que des runes ont ajoutees. Un effet sans texte connu n'est pas montre. */
    private static Map<Integer, Integer> stats(GameObject object) {
        Map<Integer, Integer> values = new TreeMap<>(Forgemagie.current(object)), ordered = new LinkedHashMap<>();
        for (int[] line : Forgemagie.templateLines(object)) {
            int effect = Forgemagie.norm(line[0]);
            if (values.containsKey(effect)) ordered.put(effect, values.get(effect));
        }
        values.forEach(ordered::putIfAbsent);
        ordered.entrySet().removeIf(line -> line.getValue() == 0 || Effets.gabarit(line.getKey()) == null);
        return ordered;
    }

    /** « +# Force » : Force, et « -# Force » : Force avec une valeur negative. */
    private static String name(int effect) {
        String name = Effets.gabarit(effect).replaceFirst("[+-]?# ", "");
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private static int signed(int effect, int value) {
        return Effets.gabarit(effect).startsWith("-") ? -value : value;
    }

    /** Resultat d'une fusion reussie, calcule par Tiers sur une copie : ni le sac, ni la base, ni les kamas ne changent. */
    public static Map<String, Object> apercu(Player player, List<Integer> guids) {
        if (!Modules.TIERS) return refus("La fusion est désactivée.");
        synchronized (player.getItems()) {
            Tiers.Group group;
            try {
                group = Tiers.chosen(player, guids);
            } catch (Tiers.Refus e) {
                return refus(e.getMessage());
            }
            GameObject base = group.chosen.get(0), raised = group.raised();
            Map<Integer, Integer> before = stats(base);
            List<Object> lines = new ArrayList<>();
            stats(raised).forEach((effect, value) -> lines.add(Map.of("nom", name(effect),
                    "avant", signed(effect, before.getOrDefault(effect, 0)), "apres", signed(effect, value))));
            Map<String, Object> answer = head(group.template, group.tier + 1);
            answer.put("stats", lines);
            answer.put("chance", Tiers.chanceOf(group.tier));
            answer.put("cout", group.cost());
            answer.put("confirmation", group.confirmation());
            // Dans l'ordre : celui qui sert de base, garde meme en cas d'echec, puis les deux qui disparaissent.
            answer.put("exemplaires", group.chosen.stream().map(FenetreFusion::unit).collect(Collectors.toList()));
            String refusal = Tiers.refusal(player);
            answer.put("empeche", refusal != null ? refusal : player.getKamas() < group.cost() ? "Il te manque " + (group.cost() - player.getKamas()) + " kamas." : "");
            return answer;
        }
    }

    public static Map<String, Object> fusionner(Player player, List<Integer> guids, String confirmation) {
        return answer(Tiers.fuse(player, () -> Tiers.chosen(player, guids), confirmation));
    }

    public static Map<String, Object> fusionner(Player player, int template, int tier, String confirmation) {
        return answer(Tiers.fuse(player, template, tier, confirmation));
    }

    private static Map<String, Object> answer(Tiers.Answer answer) {
        if (!answer.done) return refus(answer.text);
        return Map.of("message", plain(answer.text), "reussi", answer.success, "objet", sheet(answer.result));
    }
}
