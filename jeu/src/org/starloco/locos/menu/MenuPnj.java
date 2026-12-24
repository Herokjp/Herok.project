package org.starloco.locos.menu;

import com.fasterxml.jackson.databind.JsonNode;
import org.starloco.locos.area.map.GameMap;
import org.starloco.locos.area.map.ScriptMapData;
import org.starloco.locos.client.Player;
import org.starloco.locos.command.administration.Group;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.data.game.SaleOffer;
import org.starloco.locos.entity.npc.Npc;
import org.starloco.locos.entity.npc.NpcTemplate;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.kernel.Main;
import org.starloco.locos.module.Mj;
import org.starloco.locos.module.Modules;
import org.starloco.locos.module.Pnj;
import org.starloco.locos.module.TextesClient;
import org.starloco.locos.object.ObjectTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Mode MJ et onglet PNJ du menu Admin : lectures, controles et messages. Le droit est verifie par MenuActions, le travail fait par module/Pnj. */
final class MenuPnj {
    static final Set<String> READS = Set.of("/api/pnj", "/api/pnj-fiche", "/api/pnj-cherche", "/api/pnj-phrases");
    static final Set<String> ACTIONS = Set.of("/api/mj", "/api/pnj-poser", "/api/pnj-place", "/api/pnj-vente", "/api/pnj-dit", "/api/pnj-nom", "/api/pnj-annuler");
    private static final int FONDATEUR = 1, TROUVES = 40;
    private static final List<String> GESTES = List.of("fermer", "dire", "teleporter", "soigner", "boutique", "banque", "donner");
    /** Demande de confirmation : la page repose la question, puis renvoie la meme demande avec « confirme ». */
    private static final int A_CONFIRMER = 428;

    private static Map<Integer, String> noms;
    private static Map<Integer, Set<String>> roles;

    private MenuPnj() {
    }

    private static void exigerModule() {
        if (!Modules.PNJ) throw new MenuException("Le module PNJ est désactivé.");
    }

    // region Lectures

    static Object read(String path, Map<String, String> query, Player player) {
        exigerModule();
        switch (path) {
            case "/api/pnj":
                return liste(player);
            case "/api/pnj-fiche":
                return fiche(player, entier(query.get("pnj")));
            case "/api/pnj-cherche":
                return chercher(player, query.getOrDefault("q", ""));
            default:
                return phrases(query.getOrDefault("q", ""));
        }
    }

    private static int entier(String texte) {
        if (texte == null || !texte.matches("[0-9]{1,9}")) throw new MenuException(400, "Demande illisible.");
        return Integer.parseInt(texte);
    }

    private static Map<String, Object> liste(Player player) {
        GameMap carte = player.getCurMap();
        List<Object> presents = new ArrayList<>(), retires = new ArrayList<>(), changes = new ArrayList<>();
        carte.getNpcs().values().stream().sorted(Comparator.comparing(npc -> MenuCatalog.normalize(nom(npc.getTemplate().getId()))))
                .forEach(npc -> presents.add(resume(player, npc)));
        Pnj.places(carte.getId()).forEach((modele, place) -> {
            if (place.retire()) retires.add(Map.of("modele", modele, "nom", nom(modele)));
        });
        for (Object[] c : Pnj.changements()) {
            int numero = (int) c[0];
            ScriptMapData donnees = numero == 0 ? null : World.world.getMapData(numero).orElse(null);
            changes.add(Map.of("carte", numero, "modele", c[1], "nom", nom((int) c[1]), "genres", c[2],
                    "lieu", numero == 0 ? "partout" : donnees == null ? "carte " + numero
                            : MenuCatalog.zoneName(numero) + " [" + donnees.x + "," + donnees.y + "], carte " + numero));
        }
        return Map.of("carte", carte.getId(), "presents", presents, "retires", retires, "changes", changes, "textes", TextesClient.disponible());
    }

    private static Map<String, Object> resume(Player player, Npc npc) {
        int modele = npc.getTemplate().getId(), carte = player.getCurMap().getId();
        List<String> notes = new ArrayList<>();
        Pnj.Place place = Pnj.places(carte).get(modele);
        if (!Pnj.origine(player.getCurMap(), modele)) notes.add(place == null ? "de passage" : "ajouté");
        else if (place != null) notes.add("déplacé");
        if (Pnj.nom(modele) != null) notes.add("renommé");
        if (!Pnj.prix(carte, modele).isEmpty() || !Pnj.prix(Pnj.PARTOUT, modele).isEmpty()) notes.add("boutique changée");
        if (Pnj.dit(carte, modele) != null || Pnj.dit(Pnj.PARTOUT, modele) != null) notes.add("dialogue changé");
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("modele", modele);
        info.put("nom", nom(modele));
        info.put("notes", notes);
        info.put("roles", roles(npc.getTemplate()));
        return info;
    }

    private static Map<String, Object> fiche(Player player, int modele) {
        Npc npc = player.getCurMap().getNpcByTemplateId(modele);
        if (npc == null) throw new MenuException(404, "Ce PNJ n'est plus sur cette carte.");
        int carte = player.getCurMap().getId();
        Map<String, Object> info = resume(player, npc);
        info.put("nomOrigine", Pnj.nom(modele) == null ? "" : nomOrigine(modele));
        info.put("nomVu", Pnj.nomVu(modele));
        info.put("place", Pnj.places(carte).containsKey(modele));
        info.put("origine", Pnj.origine(player.getCurMap(), modele));
        info.put("parler", Pnj.propose(modele, 3));
        info.put("acheter", Pnj.propose(modele, 1));
        Map<Integer, Long> ici = Pnj.prix(carte, modele), partout = Pnj.prix(Pnj.PARTOUT, modele);
        Set<Integer> origine = npc.getTemplate().salesList(player).stream().map(offre -> offre.itemTemplate.getId()).collect(Collectors.toSet());
        List<Object> ventes = new ArrayList<>(), enleves = new ArrayList<>();
        for (SaleOffer offre : Pnj.ventes(npc, player)) {
            int id = offre.itemTemplate.getId();
            Map<String, Object> vente = objet(offre.itemTemplate);
            vente.put("prix", offre.unitPrice);
            vente.put("monnaie", offre.currency.isItem() ? MenuCatalog.clean(offre.currency.item().getName())
                    : offre.currency == SaleOffer.Currency.POINTS ? "points" : "kamas");
            vente.put("ajoute", !origine.contains(id));
            vente.put("ici", ici.containsKey(id));
            vente.put("partout", partout.containsKey(id));
            ventes.add(vente);
        }
        Set<Integer> retires = new TreeSet<>();
        ici.forEach((id, prix) -> { if (prix < 0) retires.add(id); });
        partout.forEach((id, prix) -> { if (prix < 0 && !ici.containsKey(id)) retires.add(id); });
        for (int id : retires) {
            ObjectTemplate objet = World.world.getObjTemplate(id);
            if (objet == null) continue;
            Map<String, Object> enleve = objet(objet);
            enleve.put("ici", ici.containsKey(id));
            enleve.put("partout", partout.containsKey(id));
            enleves.add(enleve);
        }
        info.put("ventes", ventes);
        info.put("enleves", enleves);
        info.put("ditIci", dit(Pnj.dit(carte, modele)));
        info.put("ditPartout", dit(Pnj.dit(Pnj.PARTOUT, modele)));
        return info;
    }

    private static Map<String, Object> objet(ObjectTemplate objet) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("id", objet.getId());
        info.put("nom", MenuCatalog.clean(objet.getName()));
        info.put("genre", objet.getType());
        info.put("revente", Pnj.revente(objet));
        return info;
    }

    private static Object dit(Pnj.Dit dit) {
        if (dit == null) return false;
        List<Object> reponses = new ArrayList<>();
        for (Pnj.Reponse r : dit.reponses()) {
            Map<String, Object> reponse = new LinkedHashMap<>();
            reponse.put("texte", r.texte());
            reponse.put("connu", Pnj.connu(r.texte()));
            reponse.put("action", r.action());
            reponse.put("phrase", r.phrase());
            reponse.put("a", r.a());
            reponse.put("b", r.b());
            if (r.action().equals("donner")) {
                ObjectTemplate objet = World.world.getObjTemplate(r.a());
                reponse.put("nom", objet == null ? "?" : MenuCatalog.clean(objet.getName()));
            } else if (r.action().equals("teleporter")) reponse.put("nom", MenuCatalog.zoneName(r.a()));
            reponses.add(reponse);
        }
        return Map.of("texte", dit.texte(), "reponses", reponses);
    }

    private static Map<String, Object> chercher(Player player, String texte) {
        if (texte.length() > 60) throw new MenuException(400, "Recherche trop longue.");
        String cherche = MenuCatalog.normalize(texte);
        List<String> mots = cherche.isEmpty() ? List.of() : List.of(cherche.split(" "));
        List<NpcTemplate> trouves = World.world.getNpcTemplates().stream()
                .filter(pnj -> cherche.equals(String.valueOf(pnj.getId())) || mots.stream().allMatch(MenuCatalog.normalize(nom(pnj.getId()) + " " + nomOrigine(pnj.getId()))::contains))
                .sorted(Comparator.comparing((NpcTemplate pnj) -> nom(pnj.getId()).startsWith("PNJ "))
                        .thenComparing(pnj -> !MenuCatalog.normalize(nom(pnj.getId())).startsWith(cherche))
                        .thenComparing(pnj -> MenuCatalog.normalize(nom(pnj.getId()))).thenComparing(NpcTemplate::getId))
                .collect(Collectors.toList());
        List<Object> lignes = new ArrayList<>();
        for (NpcTemplate pnj : trouves.subList(0, Math.min(TROUVES, trouves.size())))
            lignes.add(Map.of("modele", pnj.getId(), "nom", nom(pnj.getId()), "vend", pnj.fixedSales().size(),
                    "roles", roles(pnj), "ici", player.getCurMap().getNpcByTemplateId(pnj.getId()) != null));
        return Map.of("total", trouves.size(), "pnj", lignes);
    }

    /** Reponses que le client connait deja : elles s'affichent sans relancer le jeu. */
    private static Map<String, Object> phrases(String texte) {
        if (texte.length() > Pnj.MAX_REPONSE) throw new MenuException(400, "Recherche trop longue.");
        String cherche = MenuCatalog.normalize(texte);
        if (cherche.length() < 2) return Map.of("phrases", List.of());
        return Map.of("phrases", TextesClient.reponses().stream()
                .filter(phrase -> phrase.length() <= Pnj.MAX_REPONSE && phrase.equals(phrase.trim()) && MenuCatalog.normalize(phrase).contains(cherche))
                .sorted(Comparator.comparing((String phrase) -> !MenuCatalog.normalize(phrase).startsWith(cherche)).thenComparing(String::length))
                .limit(8).collect(Collectors.toList()));
    }

    // endregion

    // region Actions

    /** Passer ou quitter le mode MJ ne demande pas d'etre libre ; tout le reste, si. */
    static boolean libre(String path) {
        return !path.equals("/api/mj");
    }

    static String act(String path, JsonNode body, Player player) {
        try {
            if (path.equals("/api/mj")) return mode(player, oui(body, "actif"));
            exigerModule();
            switch (path) {
                case "/api/pnj-poser":
                    return poser(player, nombre(body, "pnj", 1, Integer.MAX_VALUE));
                case "/api/pnj-place":
                    return place(player, body);
                case "/api/pnj-vente":
                    return vente(player, body);
                case "/api/pnj-dit":
                    return dialogue(player, body);
                case "/api/pnj-nom":
                    return renommer(player, body);
                default:
                    return annuler(body);
            }
        } catch (Pnj.Refus e) {
            throw new MenuException(e.getMessage());
        }
    }

    private static String mode(Player player, boolean actif) {
        if (actif == Mj.groupe(player)) return player.getName() + (actif ? " est déjà en mode MJ." : " est déjà un joueur normal.");
        if (actif && Group.byId(FONDATEUR) == null) throw new MenuException(500, "Le groupe Fondateur n'existe pas sur ce serveur.");
        // Le groupe reste au personnage : il ne doit pas ouvrir l'administration a la fenetre d'un compte ordinaire.
        if (actif && !Mj.compte(player.getAccount()))
            throw new MenuException(403, "Le compte de " + player.getName() + " n'est pas un compte MJ : ce personnage ne peut pas passer en mode MJ.");
        player.setGroupe(actif ? FONDATEUR : -1, true);
        player.send(actif ? "BAIO" + player.getName() : "BAIC" + player.getName()); // ouvre ou ferme le droit a la console dans le client
        if (player.getFight() == null) SocketManager.GAME_SEND_ALTER_GM_PACKET(player.getCurMap(), player);
        return player.getName() + (actif ? " est en mode MJ." : " est de nouveau un joueur normal." + (Mj.est(player) ? "" : " Son compte n'est pas un compte MJ : le menu Admin disparaît."));
    }

    private static String poser(Player player, int modele) {
        Pnj.poser(player, modele);
        return nom(modele) + " est posé sur ta case.";
    }

    private static String place(Player player, JsonNode body) {
        int modele = nombre(body, "pnj", 1, Integer.MAX_VALUE);
        GameMap carte = player.getCurMap();
        switch (texte(body, "geste")) {
            case "ici":
                Pnj.deplacer(player, modele);
                return nom(modele) + " est venu sur ta case.";
            case "tourner":
                Pnj.tourner(player, modele);
                return nom(modele) + " s'est tourné.";
            case "remettre":
                Pnj.remettre(carte, modele);
                return nom(modele) + " est à sa place d'origine.";
            case "retirer":
                confirmerRole(modele, body, "Le retirer peut les bloquer sur cette carte. Tu pourras le remettre ici même.");
                Pnj.retirer(carte, modele);
                return nom(modele) + " est retiré.";
            default:
                throw new MenuException(400, "Demande illisible.");
        }
    }

    private static int portee(Player player, JsonNode body) {
        return oui(body, "partout") ? Pnj.PARTOUT : player.getCurMap().getId();
    }

    private static Npc present(Player player, int modele) {
        Npc npc = player.getCurMap().getNpcByTemplateId(modele);
        if (npc == null) throw new MenuException("Ce PNJ n'est plus sur cette carte.");
        return npc;
    }

    private static String vente(Player player, JsonNode body) {
        int modele = nombre(body, "pnj", 1, Integer.MAX_VALUE), portee = portee(player, body);
        Npc npc = present(player, modele);
        String ou = portee == Pnj.PARTOUT ? " partout" : " ici";
        String geste = texte(body, "geste");
        if (geste.equals("toutorigine")) {
            Pnj.ventesOrigine(portee, modele);
            return "Boutique d'origine" + ou + " pour " + nom(modele) + ".";
        }
        int id = nombre(body, "objet", 1, Integer.MAX_VALUE);
        ObjectTemplate objet = World.world.getObjTemplate(id);
        if (objet == null) throw new MenuException(400, "Aucun objet ne porte le numéro " + id + ".");
        String nom = MenuCatalog.clean(objet.getName());
        switch (geste) {
            case "retirer":
                Pnj.vendre(portee, modele, id, 0L);
                return nom + " n'est plus vendu" + ou + ".";
            case "origine":
                Pnj.vendre(portee, modele, id, null);
                return nom + " est comme à l'origine" + ou + ".";
            case "ajouter":
            case "prix": {
                long prix = geste.equals("ajouter") ? Math.max(1, objet.getPrice()) : nombre(body, "prix", 1, (int) Pnj.MAX_PRIX);
                if (geste.equals("ajouter") && Pnj.ventes(npc, player).stream().anyMatch(offre -> offre.itemTemplate.getId() == id))
                    throw new MenuException(nom + " est déjà en vente.");
                boolean kamas = npc.getTemplate().salesList(player).stream()
                        .noneMatch(offre -> offre.itemTemplate.getId() == id && offre.currency != SaleOffer.Currency.KAMAS);
                if (kamas && prix < Pnj.revente(objet) && !oui(body, "confirme"))
                    throw new MenuException(A_CONFIRMER, "À ce prix, tu gagnes des kamas sans rien faire : " + nom + " se revend "
                            + milliers(Pnj.revente(objet)) + " kamas. Garder " + milliers(prix) + " ?");
                Pnj.vendre(portee, modele, id, prix);
                return nom + " est vendu " + milliers(prix) + (kamas ? " kamas" : "") + ou + "."
                        + (Pnj.propose(modele, 1) ? "" : " « Acheter » apparaîtra sur ce PNJ après avoir relancé le jeu.")
                        + (portee == Pnj.PARTOUT && Pnj.prix(player.getCurMap().getId(), modele).containsKey(id) ? " Ici, ton réglage « seulement ici » passe avant." : "");
            }
            default:
                throw new MenuException(400, "Demande illisible.");
        }
    }

    private static String dialogue(Player player, JsonNode body) {
        int modele = nombre(body, "pnj", 1, Integer.MAX_VALUE), portee = portee(player, body);
        present(player, modele);
        String ou = portee == Pnj.PARTOUT ? " partout" : " ici";
        if (oui(body, "origine")) {
            Pnj.dire(portee, modele, null);
            return nom(modele) + " a retrouvé son dialogue d'origine" + ou + ".";
        }
        String phrase = propre(texte(body, "texte"));
        JsonNode liste = body.get("reponses");
        if (liste == null || !liste.isArray() || liste.size() > Pnj.MAX_REPONSES) throw new MenuException(400, "Demande illisible.");
        List<Pnj.Reponse> reponses = new ArrayList<>();
        for (JsonNode r : liste) reponses.add(reponse(r));
        if (Pnj.dit(portee, modele) == null)
            confirmerRole(modele, body, "Le nouveau dialogue remplace tout l'ancien" + ou + ". Tu pourras revenir à l'origine.");
        Pnj.dire(portee, modele, new Pnj.Dit(phrase, reponses));
        List<String> attente = reponses.stream().map(Pnj.Reponse::texte).filter(t -> !Pnj.connu(t)).collect(Collectors.toList());
        return "Dialogue enregistré" + ou + "."
                + (!TextesClient.disponible() && !attente.isEmpty() ? " Les textes du jeu sont introuvables sur ce PC : « Continuer » remplace tes réponses."
                : !attente.isEmpty() || !Pnj.propose(modele, 3) ? " Relance le jeu pour voir " + (Pnj.propose(modele, 3) ? "" : "« Parler » sur ce PNJ")
                + (attente.isEmpty() || Pnj.propose(modele, 3) ? "" : " et ") + (attente.isEmpty() ? "." : "tes réponses. D'ici là, « Continuer » les remplace.") : "");
    }

    private static String renommer(Player player, JsonNode body) {
        int modele = nombre(body, "pnj", 1, Integer.MAX_VALUE);
        present(player, modele);
        boolean ecrit = Pnj.renommer(modele, oui(body, "origine") ? null : propre(texte(body, "nom")));
        return (Pnj.nom(modele) == null ? "Nom d'origine remis : " : "Nouveau nom : ") + nom(modele) + "."
                + (ecrit ? " Ferme et rouvre le jeu pour le voir." : " Mais le fichier du jeu n'a pas pu être écrit : redémarre le serveur, puis le jeu.");
    }

    private static Pnj.Reponse reponse(JsonNode r) {
        String texte = propre(texte(r, "texte")), action = texte(r, "action");
        if (!GESTES.contains(action)) throw new MenuException(400, "Action de réponse inconnue.");
        String phrase = "";
        int a = 0, b = 0;
        if (action.equals("dire")) phrase = propre(texte(r, "phrase"));
        else if (action.equals("donner")) {
            a = nombre(r, "a", 1, Integer.MAX_VALUE);
            b = nombre(r, "b", 1, 100);
            ObjectTemplate objet = World.world.getObjTemplate(a);
            if (objet == null) throw new MenuException(400, "Aucun objet ne porte le numéro " + a + ".");
            if (objet.getType() == Constant.ITEM_TYPE_FAMILIER && b > 1) throw new MenuException("Un seul familier à la fois.");
            Pnj.verifier(objet);
        } else if (action.equals("teleporter")) {
            if (r.hasNonNull("lieu")) {
                MenuCatalog.Place lieu = MenuCatalog.get().places.get(r.get("lieu").asText());
                if (lieu == null) throw new MenuException(400, "Ce lieu n'existe pas.");
                a = lieu.map();
                b = lieu.cell();
            } else {
                a = nombre(r, "a", 1, Integer.MAX_VALUE);
                b = nombre(r, "b", -1, 10_000);
                ScriptMapData donnees = World.world.getMapData(a).orElse(null);
                if (donnees == null) throw new MenuException(400, "La carte " + a + " n'existe pas sur ce serveur.");
                if (b < 0) b = MenuCatalog.freeCell(donnees, -1);
                if (!MenuCatalog.isFree(donnees, b)) throw new MenuException(400, "On ne peut pas marcher sur cette case de la carte " + a + ".");
            }
        }
        return new Pnj.Reponse(texte, action, phrase, a, b);
    }

    private static String annuler(JsonNode body) {
        if (oui(body, "tout")) {
            int nombre = Pnj.changements().size();
            if (nombre == 0) return "Rien à annuler.";
            if (!oui(body, "confirme")) throw new MenuException(A_CONFIRMER, nombre + (nombre > 1 ? " PNJ retrouvent" : " PNJ retrouve")
                    + " nom, place, boutique et dialogue d'origine ; les PNJ ajoutés disparaissent. C'est définitif. Continuer ?");
            Pnj.toutAnnuler();
            return "Tous les PNJ sont comme à l'origine.";
        }
        int carte = nombre(body, "carte", 0, Integer.MAX_VALUE), modele = nombre(body, "pnj", 1, Integer.MAX_VALUE);
        Pnj.annuler(carte, modele);
        return "Changements annulés pour " + nom(modele) + ".";
    }

    private static void confirmerRole(int modele, JsonNode body, String suite) {
        Set<String> roles = roles(World.world.getNPCTemplate(modele));
        if (!roles.isEmpty() && !oui(body, "confirme"))
            throw new MenuException(A_CONFIRMER, nom(modele) + " sert à : " + String.join(", ", roles) + ". " + suite + " Continuer ?");
    }

    // endregion

    // region Validation

    private static String milliers(long nombre) {
        return NumberFormat.getIntegerInstance(Locale.FRENCH).format(nombre);
    }

    private static String texte(JsonNode body, String champ) {
        JsonNode node = body.get(champ);
        if (node == null || !node.isTextual()) throw new MenuException(400, "Demande illisible.");
        return node.asText();
    }

    /** Espaces en trop et guillemets de traitement de texte : le jeu affiche mieux les signes simples. */
    private static String propre(String texte) {
        return texte.replace('\u00A0', ' ').replace('\u202F', ' ').replaceAll("\\s+", " ").replace('’', '\'').trim();
    }

    private static boolean oui(JsonNode body, String champ) {
        JsonNode node = body.get(champ);
        if (node == null) return false;
        if (!node.isBoolean()) throw new MenuException(400, "Demande illisible.");
        return node.booleanValue();
    }

    private static int nombre(JsonNode body, String champ, int min, int max) {
        JsonNode node = body.get(champ);
        if (node == null || !node.isIntegralNumber() || !node.canConvertToInt() || node.intValue() < min || node.intValue() > max)
            throw new MenuException(400, champ.equals("prix") ? "Le prix doit être un nombre entier entre 1 et 1 000 000 000."
                    : champ.equals("b") && max == 100 ? "La quantité doit être entre 1 et 100." : "Demande illisible.");
        return node.intValue();
    }

    // endregion

    // region Noms et roles

    static String nom(int modele) {
        String choisi = Pnj.nom(modele);
        return choisi == null ? nomOrigine(modele) : choisi;
    }

    private static synchronized String nomOrigine(int modele) {
        if (noms == null) {
            noms = new HashMap<>();
            try (InputStream in = MenuPnj.class.getResourceAsStream("/menu/pnj.txt")) {
                if (in != null) new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().forEach(ligne -> {
                    int separateur = ligne.indexOf(';');
                    if (separateur > 0) noms.put(Integer.parseInt(ligne.substring(0, separateur)), ligne.substring(separateur + 1).trim());
                });
            } catch (IOException | RuntimeException e) {
                Main.logger.warn("PNJ : noms illisibles", e);
            }
        }
        String nom = noms.get(modele);
        return nom == null || nom.isEmpty() || nom.equals("???") ? "PNJ n° " + modele : nom;
    }

    /** A quoi sert ce PNJ dans le jeu, lu dans les scripts : de quoi prevenir avant de le retirer ou de changer son dialogue. */
    private static synchronized Set<String> roles(NpcTemplate pnj) {
        if (roles == null) {
            roles = new HashMap<>();
            Pattern definition = Pattern.compile("\\bNpc\\((\\d+)"), quete = Pattern.compile("\\bnpcI[dD]\\s*=\\s*(\\d+)"
                    + "|(?:TalkWithQuest|TalkAgainTo|ShowItem|BringItem|BringSouls|Escort)Objective\\(\\d+,\\s*(\\d+)");
            Map<String, String> signes = new LinkedHashMap<>();
            signes.put("quest(?!ion)", "quêtes");
            signes.put("openbank", "banque");
            signes.put("dungeon", "donjon");
            signes.put("teleport", "voyage");
            signes.put("learnjob", "métier");
            signes.put("barters", "échanges");
            scripts("npcs", script -> {
                String bas = script.toLowerCase(Locale.ROOT);
                for (Matcher m = definition.matcher(script); m.find(); )
                    signes.forEach((signe, role) -> { if (Pattern.compile(signe).matcher(bas).find()) role(Integer.parseInt(m.group(1)), role); });
            });
            scripts("quests", script -> {
                for (Matcher m = quete.matcher(script); m.find(); ) role(Integer.parseInt(m.group(m.group(1) != null ? 1 : 2)), "quêtes");
            });
            try { // maitres des Dopeuls : definis a part
                Matcher m = Pattern.compile("npc\\s*=\\s*\\{\\s*id\\s*=\\s*(\\d+)").matcher(Files.readString(Path.of("scripts", "data", "Dopples.lua")));
                while (m.find()) role(Integer.parseInt(m.group(1)), "quêtes");
            } catch (IOException e) {
                Main.logger.warn("PNJ : Dopples.lua illisible", e);
            }
            scripts("dungeons", script -> {
                for (Matcher m = definition.matcher(script); m.find(); ) role(Integer.parseInt(m.group(1)), "donjon");
            });
        }
        Set<String> trouves = new LinkedHashSet<>(roles.getOrDefault(pnj.getId(), Set.of()));
        if (pnj.isBankClerk()) trouves.add("banque");
        List<Integer> actions = TextesClient.actions(pnj.getId());
        if (actions != null && (actions.contains(5) || actions.contains(6))) trouves.add("hôtel de vente");
        if (actions != null && (actions.contains(4) || actions.contains(7))) trouves.add("familiers");
        return trouves;
    }

    private static void role(int modele, String role) {
        if (World.world.getNPCTemplate(modele) != null) roles.computeIfAbsent(modele, m -> new LinkedHashSet<>()).add(role);
    }

    private interface Script {
        void lire(String contenu);
    }

    /** Les scripts sont dans un dossier ou, chez le joueur, dans une archive du meme nom. */
    private static void scripts(String nom, Script script) {
        Path dossier = Path.of("scripts", "data", nom), archive = Path.of("scripts", "data", nom + ".zip");
        try {
            if (Files.isDirectory(dossier)) parcourir(dossier, script);
            else if (Files.isRegularFile(archive)) try (FileSystem zip = FileSystems.newFileSystem(archive, (ClassLoader) null)) {
                for (Path racine : zip.getRootDirectories()) parcourir(racine, script);
            }
        } catch (IOException | RuntimeException e) {
            Main.logger.warn("PNJ : roles illisibles dans " + nom, e);
        }
    }

    private static void parcourir(Path racine, Script script) throws IOException {
        try (Stream<Path> fichiers = Files.walk(racine)) {
            for (Path fichier : (Iterable<Path>) fichiers.filter(f -> f.toString().endsWith(".lua"))::iterator)
                script.lire(new String(Files.readAllBytes(fichier), StandardCharsets.UTF_8));
        }
    }

    // endregion
}
