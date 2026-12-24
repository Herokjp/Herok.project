package org.starloco.locos.module;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.starloco.locos.area.map.GameMap;
import org.starloco.locos.area.map.ScriptMapData;
import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.game.SaleOffer;
import org.starloco.locos.database.data.login.ObjectData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.entity.npc.Npc;
import org.starloco.locos.entity.npc.NpcTemplate;
import org.starloco.locos.event.EventManager;
import org.starloco.locos.game.action.ExchangeAction;
import org.starloco.locos.game.action.type.NpcDialogActionData;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.kernel.Main;
import org.starloco.locos.menu.MenuCatalog;
import org.starloco.locos.object.GameObject;
import org.starloco.locos.object.ObjectTemplate;
import org.starloco.locos.util.Pair;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PNJ poses, deplaces, retires ou renommes, boutiques et dialogues changes par le proprietaire du serveur.
 * Les scripts d'origine ne bougent pas : tout est dans module_pnj, relu au demarrage et applique par-dessus.
 * Une carte n'a qu'un exemplaire de chaque PNJ (deja la regle des scripts et des dialogues) : carte + modele le designent.
 * Carte 0 : le changement vaut partout ; un changement fait « seulement ici » passe avant.
 */
public final class Pnj {
    public static final int PARTOUT = 0, MAX_REPONSES = 6, MAX_TEXTE = 500, MAX_REPONSE = 90, MAX_VENTES = 100, MAX_NOM = 40;
    public static final long MAX_PRIX = 1_000_000_000L;
    private static final long RETIRE = -1;
    /** Nos reponses : au-dessus de celles du client (moins de 10000) et des questions de TextesClient. */
    private static final int PREMIER_TEXTE = 10101, MAX_TEXTES = 3000;
    /** « Continuer », en six exemplaires dans le client : remplace un texte qu'il ne connait pas encore. */
    private static final int[] CONTINUER = {1010, 1014, 1022, 1153, 1653, 472};
    private static final int BONJOUR = 1701; // « Bonjour #1, que puis-je faire pour toi ? »

    public static final class Refus extends RuntimeException {
        public Refus(String message) {
            super(message, null, false, false);
        }
    }

    public record Place(int cellule, int sens) {
        public boolean retire() {
            return cellule < 0;
        }
    }

    /** action : fermer, dire, teleporter, soigner, boutique, banque, donner. nombres : carte et cellule, ou objet et quantite. */
    public record Reponse(String texte, String action, String phrase, int a, int b) {
    }

    public record Dit(String texte, List<Reponse> reponses) {
    }

    private record Cle(int carte, int modele) {
    }

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Map<Integer, Map<Integer, Place>> PLACES = new ConcurrentHashMap<>();
    private static final Map<Cle, Map<Integer, Long>> VENTES = new ConcurrentHashMap<>();
    private static final Map<Cle, Dit> DITS = new ConcurrentHashMap<>();
    /** Noms changes, toujours partout : le client ne connait qu'un nom par modele. */
    private static final Map<Integer, TextesClient.Texte> NOMS = new ConcurrentHashMap<>();
    private static final Map<Integer, TextesClient.Texte> TEXTES = new TreeMap<>();
    /** Dialogue montre dans cette conversation : une modification faite pendant ce temps ne melange pas les reponses. */
    private static final Map<NpcDialogActionData, Dit> EN_COURS = Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile boolean pret;
    private static int fabrication;

    private Pnj() {
    }

    public static boolean actif() {
        return pret;
    }

    // region Demarrage

    /** Avant l'ouverture des cartes et du jeu. */
    public static synchronized void demarrer() {
        if (!Modules.PNJ) {
            TextesClient.remettreOrigine();
            return;
        }
        if (pret || !Base.create("CREATE TABLE IF NOT EXISTS `module_pnj` (`carte` INT NOT NULL, `modele` INT NOT NULL, `genre` VARCHAR(8) NOT NULL,"
                + " `valeur` TEXT NOT NULL, PRIMARY KEY (`carte`, `modele`, `genre`)) DEFAULT CHARSET=utf8mb4")) return;
        List<String[]> lignes = Base.read("SELECT `carte`, `modele`, `genre`, `valeur` FROM `module_pnj`");
        if (lignes == null) return;
        for (String[] ligne : lignes) {
            int carte = Integer.parseInt(ligne[0]), modele = Integer.parseInt(ligne[1]);
            try {
                relire(carte, modele, ligne[2], ligne[3]);
            } catch (RuntimeException | JsonProcessingException e) {
                Main.logger.error("PNJ : changement illisible, ignore (carte " + carte + ", PNJ " + modele + ", " + ligne[2] + ")");
            }
        }
        TextesClient.lire();
        fabrication = Math.max(fabrication, TextesClient.derniere());
        pret = true;
        // Phrases toutes faites du menu : fabriquees une fois, connues du client des sa premiere ouverture.
        for (String texte : PHRASES) numero(texte);
        fabriquer();
    }

    private static final List<String> PHRASES = List.of("Au revoir.", "Montre-moi ce que tu vends.", "Emmène-moi.",
            "Soigne-moi.", "Ouvre ma banque.", "Donne-moi ça.", "Dis-m'en plus.");

    private static void relire(int carte, int modele, String genre, String valeur) throws JsonProcessingException {
        Cle cle = new Cle(carte, modele);
        switch (genre) {
            case "place": {
                String[] n = valeur.split(",");
                PLACES.computeIfAbsent(carte, c -> new ConcurrentHashMap<>()).put(modele, new Place(Integer.parseInt(n[0]), Integer.parseInt(n[1])));
                break;
            }
            case "vente": {
                Map<Integer, Long> prix = new LinkedHashMap<>();
                JSON.readValue(valeur, new TypeReference<LinkedHashMap<String, Long>>() {
                }).forEach((objet, montant) -> {
                    if (montant == RETIRE || montant > 0 && montant <= MAX_PRIX) prix.put(Integer.parseInt(objet), montant);
                });
                VENTES.put(cle, Collections.unmodifiableMap(prix));
                break;
            }
            case "dit":
                DITS.put(cle, JSON.readValue(valeur, Dit.class));
                break;
            case "nom":
            case "texte": {
                int espace = valeur.indexOf(' ');
                TextesClient.Texte texte = new TextesClient.Texte(valeur.substring(espace + 1), Integer.parseInt(valeur.substring(0, espace)));
                (genre.equals("nom") ? NOMS : TEXTES).put(modele, texte);
                fabrication = Math.max(fabrication, texte.depuis());
                break;
            }
            case "version": {
                String[] version = valeur.split(" ");
                fabrication = Math.max(fabrication, Integer.parseInt(version[0]));
                // Rien a refaire si le client est deja dirige vers cette fabrication.
                if (version.length > 1 && TextesClient.designee(Integer.parseInt(version[0]))) ecrit = version[1];
                break;
            }
            default:
        }
    }

    // endregion

    // region Places

    /** Appele quand une carte se charge, apres la pose des PNJ d'origine. */
    public static void surCarte(GameMap carte, ScriptMapData donnees) {
        Map<Integer, Place> places = pret ? PLACES.get(donnees.id) : null;
        if (places == null) return;
        places.forEach((modele, place) -> {
            Npc npc = carte.getNpcByTemplateId(modele);
            if (place.retire()) {
                if (npc != null) carte.RemoveNpc(npc.getId());
            } else if (World.world.getNPCTemplate(modele) == null || carte.getCase(place.cellule) == null) {
                Main.logger.error("PNJ : {} ne peut plus etre pose sur la carte {}", modele, donnees.id);
            } else if (npc == null) {
                carte.addNpc(modele, place.cellule, place.sens);
            } else {
                npc.setCellId(place.cellule);
                npc.setOrientation((byte) place.sens);
            }
        });
    }

    private static ScriptMapData donnees(GameMap carte) {
        return World.world.getMapData(carte.getId()).orElseThrow(() -> new Refus("Cette carte n'existe pas."));
    }

    public static boolean origine(GameMap carte, int modele) {
        return donnees(carte).getNPCs().containsKey(modele);
    }

    public static Map<Integer, Place> places(int carte) {
        return PLACES.getOrDefault(carte, Map.of());
    }

    /** Un PNJ n'a de dessin que dans les quatre sens impairs. */
    public static int sens(int orientation) {
        return (orientation & 1) == 1 ? orientation & 7 : orientation + 1 & 7;
    }

    private static Npc present(GameMap carte, int modele) {
        Npc npc = carte.getNpcByTemplateId(modele);
        if (npc == null) throw new Refus("Ce PNJ n'est plus sur cette carte.");
        if (!origine(carte, modele) && !places(carte.getId()).containsKey(modele))
            throw new Refus("Ce PNJ est là pour un événement : il partira tout seul.");
        return npc;
    }

    private static int caseLibre(Player player, int modele) {
        GameMap carte = player.getCurMap();
        int cellule = player.getCurCell().getId();
        ScriptMapData donnees = donnees(carte);
        if (!MenuCatalog.isFree(donnees, cellule) || donnees.cellHasMoveEndActions(cellule))
            throw new Refus("Cette case mène ailleurs ou sert déjà à autre chose. Mets-toi sur une autre case.");
        for (Npc autre : carte.getNpcs().values())
            if (autre.getCellId() == cellule && autre.getTemplate().getId() != modele)
                throw new Refus("Un autre PNJ est déjà sur cette case.");
        return cellule;
    }

    private static void placer(GameMap carte, int modele, Place place) {
        enregistrer(carte.getId(), modele, "place", place.cellule + "," + place.sens);
        PLACES.computeIfAbsent(carte.getId(), c -> new ConcurrentHashMap<>()).put(modele, place);
    }

    /** Montre le PNJ a sa place actuelle, avec un numero neuf : le client ne confond pas l'ancien et le nouveau. */
    private static void montrer(GameMap carte, int modele, int cellule, int sens) {
        cacher(carte, modele);
        Npc npc = carte.addNpc(modele, cellule, sens);
        if (npc != null) SocketManager.GAME_SEND_ADD_NPC_TO_MAP(carte, npc);
    }

    private static void cacher(GameMap carte, int modele) {
        Npc npc = carte.getNpcByTemplateId(modele);
        if (npc == null) return;
        carte.RemoveNpc(npc.getId());
        SocketManager.GAME_SEND_ERASE_ON_MAP_TO_MAP(carte, npc.getId());
    }

    public static synchronized void poser(Player player, int modele) {
        exiger();
        GameMap carte = player.getCurMap();
        if (World.world.getNPCTemplate(modele) == null) throw new Refus("Ce PNJ n'existe pas.");
        if (carte.getNpcByTemplateId(modele) != null)
            throw new Refus("Il est déjà sur cette carte. Déplace-le plutôt : le jeu n'accepte qu'un exemplaire par carte.");
        Place place = new Place(caseLibre(player, modele), sens(player.get_orientation()));
        placer(carte, modele, place);
        montrer(carte, modele, place.cellule, place.sens);
    }

    public static synchronized void deplacer(Player player, int modele) {
        exiger();
        GameMap carte = player.getCurMap();
        present(carte, modele);
        Place place = new Place(caseLibre(player, modele), sens(player.get_orientation()));
        placer(carte, modele, place);
        montrer(carte, modele, place.cellule, place.sens);
    }

    public static synchronized void tourner(Player player, int modele) {
        exiger();
        GameMap carte = player.getCurMap();
        Npc npc = present(carte, modele);
        Place place = new Place(npc.getCellId(), sens(npc.getOrientation() + 2));
        placer(carte, modele, place);
        montrer(carte, modele, place.cellule, place.sens);
    }

    /** Un PNJ ajoute disparait avec ses reglages « seulement ici » ; un PNJ d'origine peut toujours etre remis. */
    public static synchronized void retirer(GameMap carte, int modele) {
        exiger();
        present(carte, modele);
        if (origine(carte, modele)) placer(carte, modele, new Place(-1, 1));
        else {
            oublier(carte.getId(), modele);
            fabriquer();
        }
        cacher(carte, modele);
    }

    /** Remet a sa place d'origine un PNJ retire, deplace ou tourne. */
    public static synchronized void remettre(GameMap carte, int modele) {
        exiger();
        Pair<Integer, Integer> origine = donnees(carte).getNPCs().get(modele);
        if (origine == null) throw new Refus("Ce PNJ n'est pas d'ici à l'origine.");
        effacer(carte.getId(), modele, "place");
        Optional.ofNullable(PLACES.get(carte.getId())).ifPresent(places -> places.remove(modele));
        montrer(carte, modele, origine.first, origine.second);
    }

    private static void oublier(int carte, int modele) {
        for (String genre : List.of("place", "vente", "dit")) effacer(carte, modele, genre);
        Optional.ofNullable(PLACES.get(carte)).ifPresent(places -> places.remove(modele));
        VENTES.remove(new Cle(carte, modele));
        DITS.remove(new Cle(carte, modele));
        if (carte == PARTOUT) oublierNom(modele);
    }

    // endregion

    // region Boutique

    /** Ce que ce PNJ vend a ce joueur. Remplace NpcTemplate.salesList partout ou le joueur achete. */
    public static List<SaleOffer> ventes(Npc npc, Player player) {
        List<SaleOffer> offres = npc.getTemplate().salesList(player);
        if (!pret) return offres;
        int modele = npc.getTemplate().getId();
        return changer(changer(offres, VENTES.get(new Cle(PARTOUT, modele))), VENTES.get(new Cle(player.getCurMap().getId(), modele)));
    }

    private static List<SaleOffer> changer(List<SaleOffer> offres, Map<Integer, Long> prix) {
        if (prix == null || prix.isEmpty()) return offres;
        List<SaleOffer> liste = new ArrayList<>();
        Set<Integer> vus = new HashSet<>();
        for (SaleOffer offre : offres) {
            Long montant = prix.get(offre.itemTemplate.getId());
            vus.add(offre.itemTemplate.getId());
            if (montant == null) liste.add(offre);
            else if (montant != RETIRE) liste.add(new SaleOffer(offre.itemTemplate, montant, offre.currency));
        }
        prix.forEach((objet, montant) -> {
            ObjectTemplate modele = World.world.getObjTemplate(objet);
            if (montant != RETIRE && modele != null && vus.add(objet)) liste.add(new SaleOffer(modele, montant));
        });
        return liste;
    }

    public static Map<Integer, Long> prix(int carte, int modele) {
        return VENTES.getOrDefault(new Cle(carte, modele), Map.of());
    }

    /** Ce qu'un joueur recoit en revendant cet objet a un PNJ (Player.sellItem). */
    public static long revente(ObjectTemplate objet) {
        return objet.getPrice() / 10;
    }

    /** montant : nouveau prix, 0 pour ne plus vendre, null pour revenir a l'origine. */
    public static synchronized void vendre(int carte, int modele, int objet, Long montant) {
        exiger();
        if (World.world.getNPCTemplate(modele) == null) throw new Refus("Ce PNJ n'existe pas.");
        Map<Integer, Long> prix = new LinkedHashMap<>(prix(carte, modele));
        if (montant == null) {
            if (prix.remove(objet) == null) throw new Refus("Cet objet est déjà comme à l'origine.");
        } else if (montant == 0) {
            prix.put(objet, RETIRE);
        } else {
            if (montant < 0 || montant > MAX_PRIX) throw new Refus("Le prix doit être entre 1 et 1 000 000 000.");
            ObjectTemplate modeleObjet = World.world.getObjTemplate(objet);
            if (modeleObjet == null) throw new Refus("Cet objet n'existe pas.");
            if (!prix.containsKey(objet)) {
                if (prix.size() >= MAX_VENTES) throw new Refus("Pas plus de " + MAX_VENTES + " changements par boutique.");
                // Deja vendu a l'origine : seul le prix change.
                if (World.world.getNPCTemplate(modele).fixedSales().stream().noneMatch(vente -> vente[0] == objet)) verifier(modeleObjet);
            }
            prix.put(objet, montant);
        }
        ventes(carte, modele, prix);
    }

    public static synchronized void ventesOrigine(int carte, int modele) {
        exiger();
        ventes(carte, modele, Map.of());
    }

    private static void ventes(int carte, int modele, Map<Integer, Long> prix) {
        Cle cle = new Cle(carte, modele);
        if (prix.isEmpty()) {
            effacer(carte, modele, "vente");
            VENTES.remove(cle);
        } else {
            enregistrer(carte, modele, "vente", json(prix));
            VENTES.put(cle, Collections.unmodifiableMap(prix));
        }
        fabriquer();
    }

    /** Refuse un objet que le jeu fabrique lui-meme, ou mal decrit : il bloquerait le personnage qui l'achete. */
    public static void verifier(ObjectTemplate objet) {
        String refus = MenuCatalog.refusal(objet);
        if (refus != null) throw new Refus(refus);
        if (objet.getType() == Constant.ITEM_TYPE_CERTIF_MONTURE) throw new Refus("Une monture ne peut pas être vendue ni donnée par un PNJ.");
        if (objet.getType() == Constant.ITEM_TYPE_FAMILIER) return;
        GameObject essai = null;
        try {
            essai = objet.createNewItem(1, false);
            essai.encodeItem();
            World.world.newObjet(essai.getGuid(), objet.getId(), 1, essai.getPosition(), essai.parseToSave(), essai.getPuit()).encodeItem();
        } catch (RuntimeException e) {
            throw new Refus("Cet objet est mal décrit dans la base du serveur. Il pourrait bloquer ton personnage.");
        } finally {
            if (essai != null) DatabaseManager.get(ObjectData.class).delete(essai);
        }
    }

    // endregion

    // region Dialogues

    public static Dit dit(int carte, int modele) {
        return DITS.get(new Cle(carte, modele));
    }

    public static synchronized void dire(int carte, int modele, Dit dit) {
        exiger();
        if (World.world.getNPCTemplate(modele) == null) throw new Refus("Ce PNJ n'existe pas.");
        Cle cle = new Cle(carte, modele);
        if (dit == null) {
            effacer(carte, modele, "dit");
            DITS.remove(cle);
        } else {
            question(dit.texte);
            Set<String> textes = new HashSet<>();
            if (dit.reponses.size() > MAX_REPONSES) throw new Refus("Pas plus de " + MAX_REPONSES + " réponses.");
            for (Reponse reponse : dit.reponses) {
                texte(reponse.texte, MAX_REPONSE, "Une réponse");
                if (!textes.add(reponse.texte)) throw new Refus("Deux réponses ont le même texte.");
                if (reponse.action.equals("dire")) question(reponse.phrase);
            }
            for (String texte : textes) numero(texte);
            enregistrer(carte, modele, "dit", json(dit));
            DITS.put(cle, dit);
        }
        fabriquer();
    }

    private static void texte(String texte, int max, String nom) {
        if (texte.isBlank()) throw new Refus(nom + " est vide.");
        if (texte.length() > max) throw new Refus(nom + " a " + texte.length() + " caractères, le maximum est " + max + ".");
        if (texte.chars().anyMatch(c -> c < ' ' || c > 0x24F && (c < 0x2010 || c > 0x20AC) || "<>`".indexOf(c) >= 0))
            throw new Refus(nom + " contient un signe que le jeu ne sait pas afficher.");
    }

    private static void question(String texte) {
        texte(texte, MAX_TEXTE, "La phrase");
        if (texte.indexOf(';') >= 0 || texte.indexOf('|') >= 0) throw new Refus("Enlève les « ; » et les « | » de la phrase : le jeu la couperait là.");
        if (TextesClient.question(texte) < 0) throw new Refus("Trop de virgules dans la phrase : 8 au maximum.");
    }

    /** Numero client d'une reponse : celle d'origine si le texte existe, sinon un numero a nous, garde pour toujours. */
    private static int numero(String texte) {
        Integer connu = TextesClient.reponse(texte);
        if (connu != null) return connu;
        for (Map.Entry<Integer, TextesClient.Texte> entree : TEXTES.entrySet())
            if (entree.getValue().texte().equals(texte)) return entree.getKey();
        if (!TextesClient.disponible()) return -1;
        if (TEXTES.size() >= MAX_TEXTES) throw new Refus("Trop de textes différents ont été écrits.");
        int id = TEXTES.isEmpty() ? PREMIER_TEXTE : Collections.max(TEXTES.keySet()) + 1, depuis = fabrication + 1;
        enregistrer(0, id, "texte", depuis + " " + texte);
        TEXTES.put(id, new TextesClient.Texte(texte, depuis));
        return id;
    }

    /** Vrai si le jeu ouvert en ce moment connait ce texte. */
    public static synchronized boolean connu(String texte) {
        if (TextesClient.reponse(texte) != null) return true;
        int vue = TextesClient.vue("dialog");
        return TEXTES.values().stream().anyMatch(t -> t.texte().equals(texte) && t.depuis() <= vue);
    }

    /** « Parler ». Vrai si le module a repondu a la place du script d'origine. */
    public static boolean parler(Player player, Npc npc) {
        if (!pret) return false;
        int modele = npc.getTemplate().getId();
        Dit dit = dit(player.getCurMap().getId(), modele);
        if (dit == null) dit = dit(PARTOUT, modele);
        if (dit == null) return false;
        NpcDialogActionData suivi = new NpcDialogActionData(npc.getTemplate(), -1);
        player.setExchangeAction(new ExchangeAction<>(ExchangeAction.TALKING_WITH, suivi));
        SocketManager.GAME_SEND_DIALOG_CREATE_PACKET(player.getGameClient(), npc.getId());
        demander(player, suivi, dit);
        return true;
    }

    private static void demander(Player player, NpcDialogActionData suivi, Dit dit) {
        List<Integer> numeros = numeros(dit);
        String texte = dit.texte.replace("[nom]", player.getName());
        int question = TextesClient.question(texte);
        if (question < 0 || TextesClient.vue("dialog") < 1) { // le jeu a ete ouvert avant l'installation du module
            player.sendMessage(texte);
            question = BONJOUR;
            texte = player.getName();
        }
        EN_COURS.put(suivi, dit);
        suivi.setQuestionId(question);
        suivi.setAnswers(numeros);
        SocketManager.GAME_SEND_QUESTION_PACKET(player.getGameClient(), question, numeros, texte);
    }

    private static synchronized List<Integer> numeros(Dit dit) {
        int vue = TextesClient.vue("dialog");
        List<Integer> numeros = new ArrayList<>();
        for (Reponse reponse : dit.reponses) {
            int id = numero(reponse.texte);
            TextesClient.Texte texte = TEXTES.get(id);
            numeros.add(id < 0 || texte != null && texte.depuis() > vue ? -1 : id);
        }
        for (int i = 0; i < numeros.size(); i++)
            if (numeros.get(i) < 0)
                for (int remplacant : CONTINUER)
                    if (!numeros.contains(remplacant)) {
                        numeros.set(i, remplacant);
                        break;
                    }
        return numeros;
    }

    /** Reponse choisie. Vrai si elle appartient a un dialogue du module. */
    public static boolean repondre(Player player, Npc npc, NpcDialogActionData suivi, int numero, List<Integer> numeros) {
        Dit dit = EN_COURS.get(suivi);
        if (dit == null) return false;
        int rang = numeros.indexOf(numero);
        if (rang < 0 || rang >= dit.reponses.size()) {
            fermer(player);
            return true;
        }
        Reponse reponse = dit.reponses.get(rang);
        if (reponse.action.equals("dire")) {
            demander(player, suivi, new Dit(reponse.phrase, List.of()));
            return true;
        }
        fermer(player);
        switch (reponse.action) {
            case "teleporter":
                teleporter(player, reponse.a, reponse.b);
                break;
            case "soigner":
                if (player.isGhost() || player.isDead() != 0) player.sendMessage("Trop tard pour les soins : va d'abord te faire ressusciter.");
                else player.fullPDV();
                break;
            case "boutique":
                boutique(player, npc);
                break;
            case "banque":
                player.openBank();
                break;
            case "donner":
                donner(player, reponse.a, reponse.b);
                break;
            default: // fermer
        }
        return true;
    }

    private static void fermer(Player player) {
        player.setAway(false);
        player.setExchangeAction(null);
        SocketManager.GAME_SEND_END_DIALOG_PACKET(player.getGameClient());
    }

    private static void teleporter(Player player, int carte, int cellule) {
        ScriptMapData donnees = World.world.getMapData(carte).orElse(null);
        if (donnees == null || !MenuCatalog.isFree(donnees, cellule)) player.sendMessage("Cet endroit n'existe plus.");
        else if (player.isInPrison() || EventManager.isInEvent(player) || player.getFight() != null) player.sendMessage("Impossible de partir maintenant.");
        else {
            player.getGameClient().forgetWalk();
            player.teleport(carte, cellule);
        }
    }

    /** Memes paquets que lorsque le client demande « Acheter/Vendre ». */
    private static void boutique(Player player, Npc npc) {
        List<SaleOffer> offres = ventes(npc, player);
        player.setExchangeAction(new ExchangeAction<>(ExchangeAction.TRADING_WITH_NPC, npc.getId()));
        SocketManager.GAME_SEND_ECK_PACKET(player.getGameClient(), 0, String.valueOf(npc.getId()));
        SocketManager.GAME_SEND_ITEM_VENDOR_LIST_PACKET(player.getGameClient(), offres);
    }

    private static void donner(Player player, int objet, int quantite) {
        ObjectTemplate modele = World.world.getObjTemplate(objet);
        if (modele == null) return;
        if ((long) modele.getPod() * quantite > (long) player.getMaxPod() - player.getPodUsed()) {
            player.sendMessage("Tu es trop chargé pour prendre " + quantite + " × " + modele.getName() + ".");
            return;
        }
        ObjectData base = DatabaseManager.get(ObjectData.class);
        GameObject neuf = modele.createNewItem(quantite, false);
        if (neuf == null) return;
        if (player.addItem(neuf, true, true)) World.world.addGameObject(neuf);
        else { // ajoute a une pile existante : la ligne creee en base ne sert plus
            base.delete(neuf);
            synchronized (player.getItems()) {
                for (GameObject pile : player.getItems().values()) if (pile.getTemplate().getId() == objet) base.update(pile);
            }
        }
        SocketManager.GAME_SEND_Ow_PACKET(player);
        DatabaseManager.get(PlayerData.class).update(player);
    }

    // endregion

    // region Noms

    /** Nom choisi pour ce PNJ, ou null s'il a gardé le sien. */
    public static String nom(int modele) {
        TextesClient.Texte nom = pret ? NOMS.get(modele) : null;
        return nom == null ? null : nom.texte();
    }

    /** Vrai si le jeu ouvert en ce moment montre le nom choisi. */
    public static synchronized boolean nomVu(int modele) {
        TextesClient.Texte nom = NOMS.get(modele);
        return nom == null || nom.depuis() <= TextesClient.vue("npc");
    }

    /** nom : null pour remettre celui d'origine. Faux si le nom est enregistre mais que le fichier du client n'a pas pu etre ecrit. */
    public static synchronized boolean renommer(int modele, String nom) {
        exiger();
        if (World.world.getNPCTemplate(modele) == null) throw new Refus("Ce PNJ n'existe pas.");
        if (nom != null && nom.equals(TextesClient.nom(modele))) nom = null;
        if (nom == null) {
            if (!NOMS.containsKey(modele)) throw new Refus("Il a déjà son nom d'origine.");
            oublierNom(modele);
            return fabriquer();
        }
        texte(nom, MAX_NOM, "Le nom");
        if (!NOM.matcher(nom).matches()) throw new Refus("Le nom accepte seulement des lettres, des chiffres, des espaces et les signes ' - . ! ? ( ) [ ].");
        if (nom.equals(nom(modele))) throw new Refus("Il porte déjà ce nom.");
        if (!TextesClient.disponible()) throw new Refus("Les textes du jeu sont introuvables sur ce PC : le nom ne peut pas être changé.");
        if (TextesClient.nom(modele) == null) throw new Refus("Le jeu ne connaît pas ce PNJ : son nom ne peut pas être changé.");
        TextesClient.Texte neuf = new TextesClient.Texte(nom, fabrication + 1);
        enregistrer(PARTOUT, modele, "nom", neuf.depuis() + " " + nom);
        NOMS.put(modele, neuf);
        return fabriquer();
    }

    /** Au moins une lettre ou un chiffre ; aucun separateur du protocole ni balise. */
    private static final java.util.regex.Pattern NOM = java.util.regex.Pattern.compile("(?=.*[\\p{L}\\p{N}])[\\p{L}\\p{N} '.!?()\\[\\]-]+");

    private static void oublierNom(int modele) {
        effacer(PARTOUT, modele, "nom");
        NOMS.remove(modele);
    }

    // endregion

    // region Annulation et enregistrement

    /** Nombre de PNJ changes, toutes cartes confondues, avec le detail : {carte, modele, genres}. */
    public static List<Object[]> changements() {
        Map<Cle, List<String>> liste = new HashMap<>();
        PLACES.forEach((carte, places) -> places.keySet().forEach(modele -> liste.computeIfAbsent(new Cle(carte, modele), c -> new ArrayList<>()).add("place")));
        VENTES.keySet().forEach(cle -> liste.computeIfAbsent(cle, c -> new ArrayList<>()).add("vente"));
        DITS.keySet().forEach(cle -> liste.computeIfAbsent(cle, c -> new ArrayList<>()).add("dit"));
        NOMS.keySet().forEach(modele -> liste.computeIfAbsent(new Cle(PARTOUT, modele), c -> new ArrayList<>()).add("nom"));
        List<Object[]> tries = new ArrayList<>();
        liste.entrySet().stream().sorted(Comparator.comparingInt((Map.Entry<Cle, List<String>> e) -> e.getKey().carte).thenComparingInt(e -> e.getKey().modele))
                .forEach(e -> tries.add(new Object[]{e.getKey().carte, e.getKey().modele, e.getValue()}));
        return tries;
    }

    /** Annule tout ce qui a ete change pour ce PNJ sur cette carte (ou partout pour la carte 0). */
    public static synchronized void annuler(int carte, int modele) {
        exiger();
        defaire(carte, modele);
        fabriquer();
    }

    private static void defaire(int carte, int modele) {
        boolean place = places(carte).containsKey(modele);
        oublier(carte, modele);
        if (place) World.world.getMapData(carte).ifPresent(donnees -> {
            GameMap map = World.world.getMap(carte);
            Pair<Integer, Integer> origine = donnees.getNPCs().get(modele);
            if (origine == null) cacher(map, modele);
            else montrer(map, modele, origine.first, origine.second);
        });
    }

    public static synchronized int toutAnnuler() {
        exiger();
        List<Object[]> liste = changements();
        for (Object[] changement : liste) defaire((int) changement[0], (int) changement[1]);
        fabriquer();
        return liste.size();
    }

    private static void exiger() {
        if (!pret) throw new Refus(Modules.PNJ ? "La table des PNJ n'est pas disponible. Regarde les journaux du serveur." : "Le module PNJ est désactivé.");
    }

    private static void enregistrer(int carte, int modele, String genre, String valeur) {
        if (!Base.write("REPLACE INTO `module_pnj` VALUES (?, ?, ?, ?)", carte, modele, genre, valeur))
            throw new Refus("Le changement n'a pas pu être enregistré. Rien n'a changé.");
    }

    private static void effacer(int carte, int modele, String genre) {
        if (!Base.write("DELETE FROM `module_pnj` WHERE `carte` = ? AND `modele` = ? AND `genre` = ?", carte, modele, genre))
            throw new Refus("Le changement n'a pas pu être enregistré. Rien n'a changé.");
    }

    private static String json(Object valeur) {
        try {
            return JSON.writeValueAsString(valeur);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String ecrit; // empreinte de la derniere fabrication

    /** Met a jour les fichiers de textes du client si leur contenu doit changer. Faux s'ils n'ont pas pu etre ecrits. */
    private static boolean fabriquer() {
        if (!TextesClient.disponible()) return false;
        Map<Integer, String> textes = new TreeMap<>();
        TEXTES.forEach((id, texte) -> textes.put(id, texte.texte()));
        // Parler (3) et Acheter/Vendre (1) n'apparaissent que si le client les propose pour ce PNJ.
        Map<Integer, List<Integer>> menus = new TreeMap<>();
        DITS.keySet().forEach(cle -> proposer(menus, cle.modele, 3));
        VENTES.forEach((cle, prix) -> {
            if (prix.values().stream().anyMatch(montant -> montant > 0)) proposer(menus, cle.modele, 1);
        });
        String contenu = Integer.toHexString(json(List.of(textes, menus)).hashCode());
        Map<Integer, String> noms = new TreeMap<>();
        NOMS.forEach((modele, nom) -> noms.put(modele, nom.texte()));
        if (!noms.isEmpty()) contenu += "-" + UUID.nameUUIDFromBytes(json(noms).getBytes(StandardCharsets.UTF_8)); // sans nom change : empreinte d'avant
        if (contenu.equals(ecrit)) return true;
        int numero = fabrication + 1;
        if (Base.write("REPLACE INTO `module_pnj` VALUES (0, 0, 'version', ?)", numero + " " + contenu) && TextesClient.ecrire(numero, textes, menus, noms) == numero) {
            fabrication = numero;
            ecrit = contenu;
            return true;
        }
        return false;
    }

    private static void proposer(Map<Integer, List<Integer>> menus, int modele, int action) {
        List<Integer> actions = menus.getOrDefault(modele, TextesClient.actions(modele));
        if (actions.contains(action)) return;
        List<Integer> plus = new ArrayList<>(actions);
        plus.add(action);
        Collections.sort(plus);
        menus.put(modele, plus);
    }

    /** Le menu du client propose-t-il cette action pour ce PNJ, maintenant ? Vrai si on ne sait pas. */
    public static synchronized boolean propose(int modele, int action) {
        List<Integer> actions = TextesClient.actions(modele);
        return actions == null || actions.contains(action);
    }

    // endregion
}
