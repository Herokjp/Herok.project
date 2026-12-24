package org.starloco.locos.menu;

import com.fasterxml.jackson.databind.JsonNode;
import org.starloco.locos.client.Player;
import org.starloco.locos.entity.npc.NpcTemplate;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.kernel.Main;
import org.starloco.locos.module.Modules;
import org.starloco.locos.module.Objets;
import org.starloco.locos.module.Objets.Effet;
import org.starloco.locos.module.Objets.Fiche;
import org.starloco.locos.module.Pnj;
import org.starloco.locos.module.Tiers;
import org.starloco.locos.object.GameObject;
import org.starloco.locos.object.ObjectTemplate;

import java.text.NumberFormat;
import java.util.*;
import java.util.stream.Collectors;

/** Admin > Objets > Modifier : lectures, controles et messages. Le droit est verifie par MenuActions, le travail fait par module/Objets. */
final class MenuObjets {
    static final Set<String> READS = Set.of("/api/objets-fiche", "/api/objets-sac", "/api/objets-changes");
    static final Set<String> ACTIONS = Set.of("/api/objets-modele", "/api/objets-exemplaire", "/api/objets-annuler");
    /** Demande de confirmation : la page repose la question, puis renvoie la meme demande avec « confirme ». */
    private static final int A_CONFIRMER = 428;
    /** Prix et pods : une pile d'un million d'exemplaires tient encore dans les calculs du serveur. */
    private static final int MAX_PRIX = 10_000_000, MAX_PODS = 1_000;

    private MenuObjets() {
    }

    // region Lectures

    static Object read(String path, Map<String, String> query, Player player) {
        if (!Modules.OBJETS) throw new MenuException("Le module Objets est désactivé.");
        try {
            switch (path) {
                case "/api/objets-sac":
                    return Map.of("objets", sac(player));
                case "/api/objets-changes":
                    return changes();
                default:
                    return query.containsKey("guid") ? fiche(Objets.dansLeSac(player, entier(query.get("guid")))) : fiche(Objets.modele(entier(query.get("id"))), null);
            }
        } catch (Objets.Refus e) {
            throw new MenuException(e.getMessage());
        }
    }

    private static int entier(String texte) {
        if (texte == null || !texte.matches("[0-9]{1,9}")) throw new MenuException(400, "Demande illisible.");
        return Integer.parseInt(texte);
    }

    private static String nom(ObjectTemplate modele) {
        String nom = MenuCatalog.clean(modele.getName());
        return nom.isEmpty() ? "Objet " + modele.getId() : nom;
    }

    private static Map<String, Object> resume(ObjectTemplate modele) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("modele", modele.getId());
        info.put("nom", nom(modele));
        info.put("genre", modele.getType());
        info.put("type", MenuCatalog.typeInfo(modele.getType()).get("nom"));
        info.put("niveau", modele.getLevel());
        return info;
    }

    private static Map<String, Object> resume(GameObject objet) {
        Map<String, Object> info = resume(objet.getTemplate());
        info.put("guid", objet.getGuid());
        info.put("tier", Tiers.of(objet));
        info.put("quantite", objet.getQuantity());
        info.put("porte", objet.getPosition() != Constant.ITEM_POS_NO_EQUIPED);
        info.put("change", Objets.exemplaireChange(objet.getGuid()));
        return info;
    }

    private static List<Object> sac(Player player) {
        List<GameObject> objets;
        synchronized (player.getItems()) {
            objets = new ArrayList<>(player.getItems().values());
        }
        return objets.stream().filter(objet -> objet.getTemplate() != null && Objets.refusEffets(objet.getTemplate()) == null)
                .sorted(Comparator.comparing((GameObject objet) -> objet.getPosition() == Constant.ITEM_POS_NO_EQUIPED)
                        .thenComparing(objet -> MenuCatalog.normalize(nom(objet.getTemplate()))).thenComparing(GameObject::getGuid))
                .map(objet -> (Object) resume(objet)).toList();
    }

    private static Map<String, Object> changes() {
        List<Object> modeles = new ArrayList<>(), exemplaires = new ArrayList<>();
        for (int id : Objets.modeles()) modeles.add(resume(Objets.modele(id)));
        Objets.exemplaires().forEach((guid, modele) -> {
            Map<String, Object> info = resume(Objets.modele(modele));
            info.put("guid", guid);
            info.put("lieu", lieu(guid));
            exemplaires.add(info);
        });
        return Map.of("modeles", modeles, "exemplaires", exemplaires);
    }

    private static String lieu(int guid) {
        for (Player joueur : new ArrayList<>(World.world.getPlayers())) {
            GameObject objet = joueur.getItems().get(guid);
            if (objet != null) return (objet.getPosition() == Constant.ITEM_POS_NO_EQUIPED ? "dans le sac de " : "porté par ") + joueur.getName();
        }
        return "pas sur un personnage en jeu";
    }

    private static Map<String, Object> fiche(GameObject objet) {
        Map<String, Object> info = fiche(objet.getTemplate(), objet);
        info.putAll(resume(objet));
        return info;
    }

    private static Map<String, Object> fiche(ObjectTemplate modele, GameObject objet) {
        Fiche f = Objets.fiche(modele), origine = Objets.origine(modele);
        String refus = Objets.refusEffets(modele);
        Map<String, Object> info = resume(modele);
        info.put("modeleChange", Objets.change(modele.getId()));
        info.put("refus", Objects.requireNonNullElse(refus, ""));
        info.put("effets", refus == null ? nombres(Objets.effets(f.stats())) : List.of());
        info.put("autres", Effets.lire(refus == null ? Objets.autres(f.stats()) : f.stats()));
        if (objet != null) info.put("effetsExemplaire", refus == null ? nombres(Objets.effets(objet)) : List.of());
        info.put("pods", f.pods());
        info.put("prix", f.prix());
        info.put("arme", f.arme() == null ? false : f.arme());
        info.put("origine", Map.of("niveau", origine.niveau(), "pods", origine.pods(), "prix", origine.prix(), "arme", origine.arme() == null ? false : origine.arme(),
                "effets", refus == null ? nombres(Objets.effets(origine.stats())) : List.of()));
        info.put("conditions", Effets.conditions(origine.conditions()));
        info.put("sansConditions", f.conditions().isEmpty() && !origine.conditions().isEmpty());
        info.put("genres", Objets.GENRES.values().stream().map(genre -> Map.of("id", genre.id(), "groupe", genre.groupe(), "propose", genre.propose(), "max", genre.plafond(),
                "nom", nomEffet(genre), "texte", Effets.gabarit(genre.id()))).toList());
        return info;
    }

    private static List<int[]> nombres(List<Effet> effets) {
        return effets.stream().map(e -> new int[]{e.id(), e.min(), e.max()}).toList();
    }

    private static final Map<Integer, String> NOMS = Map.of(101, "PA retirés à la cible", 108, "Points de vie rendus", 220, "Dommages renvoyés", 121, "Dommages",
            182, "Invocations", 115, "Coups critiques", 117, "Portée (PO)");

    private static String nomEffet(Objets.Genre genre) {
        if (NOMS.containsKey(genre.id())) return NOMS.get(genre.id());
        String texte = Effets.gabarit(genre.id());
        if (texte.contains("volés")) return "Vol de vie " + texte.replaceAll(".*\\((.*)\\).*", "$1");
        String nom = texte.replaceAll("[+-]?# ?", "");
        nom = nom.substring(0, 1).toUpperCase(Locale.FRENCH) + nom.substring(1);
        return genre.groupe().equals("Malus") ? nom + " en moins" : nom;
    }

    // endregion

    // region Actions

    static String act(String path, JsonNode body, Player player) {
        if (!Modules.OBJETS) throw new MenuException("Le module Objets est désactivé.");
        try {
            switch (path) {
                case "/api/objets-modele":
                    return modele(body);
                case "/api/objets-exemplaire":
                    return exemplaire(body, player);
                default:
                    return annuler(body);
            }
        } catch (Objets.Refus e) {
            throw new MenuException(e.getMessage());
        } finally {
            rafraichir();
        }
    }

    /** Les listes de la recherche et de l'encyclopedie retiennent le niveau et les pods. */
    private static void rafraichir() {
        try {
            MenuCatalog.get().relire();
            Encyclopedie.relire();
        } catch (RuntimeException e) {
            Main.logger.error("Objets : listes du menu non refaites", e);
        }
    }

    private static String modele(JsonNode body) {
        ObjectTemplate modele = Objets.modele(nombre(body, "id", 1, Integer.MAX_VALUE, "L'objet"));
        Fiche actuelle = Objets.fiche(modele), origine = Objets.origine(modele);
        boolean exemplaires = oui(body, "exemplaires"), parfait = oui(body, "parfait");
        String refus = Objets.refusEffets(modele), stats = actuelle.stats();
        List<String> alertes = new ArrayList<>();
        if (refus == null) {
            List<Effet> voulus = effets(body), avant = Objets.effets(origine.stats());
            if (voulus.equals(avant)) stats = origine.stats();
            else if (!voulus.equals(Objets.effets(stats))) {
                List<Effet> reference = new ArrayList<>(avant);
                reference.addAll(Objets.effets(stats));
                Objets.verifier(modele, voulus, reference, false);
                stats = Objets.ecrire(voulus, Objets.autres(origine.stats()));
                fortes(voulus, reference, alertes);
            }
        } else if (exemplaires || body.path("effets").size() > 0) throw new Objets.Refus(refus);

        int[] arme = actuelle.arme() == null ? null : arme(body.get("arme"), origine.arme());
        Fiche voulue = new Fiche(stats, borne(body, "niveau", 1, 200, origine.niveau(), "Le niveau"), borne(body, "pods", 0, MAX_PODS, origine.pods(), "Le poids"),
                borne(body, "prix", 0, MAX_PRIX, origine.prix(), "Le prix"), oui(body, "sansConditions") ? "" : origine.conditions(), arme);
        boolean pareil = stats.equals(actuelle.stats()) && voulue.niveau() == actuelle.niveau() && voulue.pods() == actuelle.pods() && voulue.prix() == actuelle.prix()
                && voulue.conditions().equals(actuelle.conditions()) && Arrays.equals(arme, actuelle.arme());
        if (pareil && !exemplaires) return "Rien à enregistrer : aucune valeur n'a changé.";
        if (voulue.prix() > actuelle.prix()) vendeurs(modele, voulue.prix(), alertes);
        if (exemplaires) alertes.add(PERTE);
        confirmer(body, alertes);

        Objets.modifier(modele.getId(), voulue, exemplaires, parfait);
        String nom = nom(modele);
        boolean effets = !stats.equals(actuelle.stats()), infobulle = voulue.niveau() != actuelle.niveau() || !voulue.conditions().equals(actuelle.conditions()) || !Arrays.equals(arme, actuelle.arme());
        return (Objets.change(modele.getId()) ? nom + " est changé, et le restera." : nom + " est de nouveau comme à l'origine.")
                + (exemplaires ? " Les exemplaires déjà là sont refaits." : effets ? " Les exemplaires déjà là gardent leurs stats." : "")
                + (infobulle ? " L'infobulle du jeu montre toujours le niveau, les conditions et les PA d'origine." : "");
    }

    private static final String PERTE = "Les exemplaires déjà là (sacs, équipements, banques, coffres, tous les personnages) sont refaits : leurs jets, leurs runes et leurs exos actuels sont perdus. "
            + "Le tier reste. Ceux en vente et ceux modifiés un par un ne changent pas.";

    private static String exemplaire(JsonNode body, Player player) {
        GameObject objet = Objets.dansLeSac(player, nombre(body, "guid", 1, Integer.MAX_VALUE, "L'objet"));
        List<Effet> voulus = effets(body), avant = Objets.effets(objet);
        String nom = nom(objet.getTemplate());
        if (voulus.equals(avant)) return "Rien à enregistrer : aucune valeur n'a changé.";
        Objets.verifier(objet.getTemplate(), voulus, avant, true);
        List<String> alertes = new ArrayList<>();
        fortes(voulus, avant, alertes);
        confirmer(body, alertes);
        boolean pile = objet.getQuantity() > 1;
        Objets.modifierExemplaire(player, objet.getGuid(), voulus);
        return "Cet exemplaire de " + nom + " est changé, et le restera." + (pile ? " Il est sorti de sa pile ; les autres n'ont pas bougé." : "");
    }

    private static String annuler(JsonNode body) {
        boolean exemplaires = oui(body, "exemplaires");
        if (oui(body, "tout")) {
            Set<Integer> modeles = Objets.modeles(), seuls = Objets.exemplaires().keySet();
            if (modeles.isEmpty() && seuls.isEmpty()) return "Rien à annuler.";
            confirmer(body, List.of("Tous les objets modifiés reviennent à l'origine. C'est définitif.", exemplaires ? PERTE : "Les exemplaires déjà créés gardent leurs stats, sauf ceux modifiés un par un."));
            for (int guid : new ArrayList<>(seuls)) Objets.annulerExemplaire(guid);
            for (int id : modeles) Objets.annuler(id, exemplaires && Objets.refusEffets(Objets.modele(id)) == null);
            return "Tous les objets sont comme à l'origine.";
        }
        int id = nombre(body, "id", 1, Integer.MAX_VALUE, "L'objet");
        if (texte(body, "genre").equals("exemplaire")) {
            Objets.annulerExemplaire(id);
            return "Cet exemplaire a retrouvé ses stats d'avant.";
        }
        if (exemplaires) confirmer(body, List.of(PERTE));
        Objets.annuler(id, exemplaires);
        return nom(Objets.modele(id)) + " est de nouveau comme à l'origine." + (exemplaires ? " Les exemplaires déjà là sont refaits." : " Les exemplaires déjà créés gardent leurs stats.");
    }

    // endregion

    // region Controles

    private static void confirmer(JsonNode body, List<String> alertes) {
        if (!alertes.isEmpty() && !oui(body, "confirme")) throw new MenuException(A_CONFIRMER, String.join(" ", alertes) + " Continuer ?");
    }

    private static void fortes(List<Effet> voulus, List<Effet> avant, List<String> alertes) {
        String fortes = voulus.stream().filter(e -> {
            int fort = Objets.GENRES.get(e.id()).fort();
            return fort > 0 && e.max() > fort && avant.stream().noneMatch(a -> a.id() == e.id() && a.max() >= e.max());
        }).map(e -> Effets.stat(e.id(), e.min(), e.max())).collect(Collectors.joining(", "));
        if (!fortes.isEmpty()) alertes.add("C'est beaucoup pour un seul objet : " + fortes + ". Les combats peuvent devenir très faciles.");
    }

    /** Un PNJ qui vend a prix fixe sous la revente donne des kamas a volonte. */
    private static void vendeurs(ObjectTemplate modele, int prix, List<String> alertes) {
        long revente = prix / 10, moins = Long.MAX_VALUE;
        String qui = "";
        for (NpcTemplate pnj : World.world.getNpcTemplates()) {
            try {
                for (int[] vente : pnj.fixedSales())
                    if (vente[0] == modele.getId() && vente[2] <= 0 && vente[3] == 1 && vente[1] < Math.min(revente, moins)) {
                        moins = vente[1];
                        qui = MenuPnj.nom(pnj.getId());
                    }
            } catch (RuntimeException e) {
                // ventes illisibles : ce PNJ ne vend rien non plus en jeu
            }
        }
        for (Object[] change : Pnj.changements()) {
            Long vente = Pnj.prix((int) change[0], (int) change[1]).get(modele.getId());
            if (vente != null && vente > 0 && vente < Math.min(revente, moins)) {
                moins = vente;
                qui = MenuPnj.nom((int) change[1]);
            }
        }
        if (!qui.isEmpty()) alertes.add("À ce prix, l'objet se revend " + milliers(revente) + " kamas alors que " + qui + " le vend " + milliers(moins) + " : on gagne des kamas sans rien faire.");
    }

    private static List<Effet> effets(JsonNode body) {
        JsonNode liste = body.get("effets");
        if (liste == null || !liste.isArray() || liste.size() > Objets.MAX_EFFETS) throw new MenuException(400, "Pas plus de " + Objets.MAX_EFFETS + " effets par objet.");
        List<Effet> effets = new ArrayList<>();
        for (JsonNode e : liste) {
            if (!e.isArray() || e.size() != 3) throw new MenuException(400, "Demande illisible.");
            int[] n = new int[3];
            for (int i = 0; i < 3; i++) {
                if (!e.get(i).isIntegralNumber() || !e.get(i).canConvertToInt()) throw new MenuException(400, "Chaque effet demande des nombres entiers.");
                n[i] = e.get(i).intValue();
            }
            effets.add(new Effet(n[0], n[1], n[2]));
        }
        return effets;
    }

    private static int[] arme(JsonNode node, int[] origine) {
        if (node == null || !node.isArray() || node.size() != 6) throw new MenuException(400, "Demande illisible.");
        String[] noms = {"Le coût en PA", "La portée minimum", "La portée maximum", "Le coup critique", "L'échec critique", "Le bonus critique"};
        int[] mins = {1, 0, 1, 0, 0, 0}, maxs = {20, 63, 63, 1_000, 1_000, 1_000}, arme = new int[6];
        for (int i = 0; i < 6; i++) {
            JsonNode n = node.get(i);
            int max = Math.max(maxs[i], origine[i]);
            if (!n.isIntegralNumber() || !n.canConvertToInt() || n.intValue() < Math.min(mins[i], origine[i]) || n.intValue() > max)
                throw new MenuException(400, noms[i] + " doit être un nombre entier entre " + mins[i] + " et " + milliers(max) + ".");
            arme[i] = n.intValue();
        }
        if (arme[1] > arme[2]) throw new MenuException(400, "La portée minimum dépasse la portée maximum.");
        if (arme[4] == 1 && origine[4] != 1) throw new MenuException(400, "Échec critique 1/1 : l'arme raterait à chaque coup. Mets 0 pour ne jamais rater.");
        return arme;
    }

    private static int borne(JsonNode body, String champ, int min, int max, int origine, String nom) {
        return nombre(body, champ, Math.min(min, origine), Math.max(max, origine), nom);
    }

    private static int nombre(JsonNode body, String champ, int min, int max, String nom) {
        JsonNode node = body.get(champ);
        if (node == null || !node.isIntegralNumber() || !node.canConvertToInt() || node.intValue() < min || node.intValue() > max)
            throw new MenuException(400, max == Integer.MAX_VALUE ? "Demande illisible." : nom + " doit être un nombre entier entre " + milliers(min) + " et " + milliers(max) + ".");
        return node.intValue();
    }

    private static boolean oui(JsonNode body, String champ) {
        JsonNode node = body.get(champ);
        if (node == null) return false;
        if (!node.isBoolean()) throw new MenuException(400, "Demande illisible.");
        return node.booleanValue();
    }

    private static String texte(JsonNode body, String champ) {
        JsonNode node = body.get(champ);
        if (node == null || !node.isTextual()) throw new MenuException(400, "Demande illisible.");
        return node.asText();
    }

    private static String milliers(long nombre) {
        return NumberFormat.getIntegerInstance(Locale.FRENCH).format(nombre);
    }

    // endregion
}
