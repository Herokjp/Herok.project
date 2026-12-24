package org.starloco.locos.module;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.starloco.locos.auction.Auction;
import org.starloco.locos.auction.AuctionManager;
import org.starloco.locos.client.Player;
import org.starloco.locos.client.other.Stats;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.login.ObjectData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.fight.spells.SpellEffect;
import org.starloco.locos.game.GameClient;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.kernel.Main;
import org.starloco.locos.object.GameObject;
import org.starloco.locos.object.ObjectTemplate;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Objets changes par le proprietaire du serveur. Deux portees :
 * - le modele (« tous les exemplaires ») : garde dans module_objets et repose sur les donnees d'origine a chaque demarrage ;
 *   la table item_template ne change jamais ;
 * - un exemplaire : ses stats sont celles de sa ligne world_objects, comme apres une forgemagie ; module_objets garde
 *   seulement ses stats d'avant, pour pouvoir annuler.
 * Module coupe : modeles d'origine, les exemplaires gardent leurs stats.
 */
public final class Objets {
    public static final int MAX_EFFETS = 40;
    private static final Set<Integer> ARMES = Arrays.stream(Constant.ARMES_EFFECT_IDS).boxed().collect(Collectors.toUnmodifiableSet());
    private static final Set<Integer> EQUIPEMENTS = Set.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 16, 17, 19, 20, 21, 22, 23, 81, 82, 102, 114);

    public static final class Refus extends RuntimeException {
        public Refus(String message) {
            super(message, null, false, false);
        }
    }

    /**
     * Un effet modifiable. plafond : au-dela, refuse (les calculs du serveur sont des entiers 32 bits) ;
     * fort : au-dela, demande une confirmation, 0 = jamais ; propose : le serveur s'en sert vraiment, on peut l'ajouter.
     */
    public record Genre(int id, String groupe, int plafond, int fort, boolean propose) {
    }

    /** Pour une stat d'exemplaire, max vaut min. */
    public record Effet(int id, int min, int max) {
    }

    /** arme : PA, portee min, portee max, 1/critique, 1/echec, bonus critique ; null si ce n'est pas une arme. */
    public record Fiche(String stats, int niveau, int pods, int prix, String conditions, int[] arme) {
        boolean pareille(Fiche autre) {
            return stats.equals(autre.stats) && niveau == autre.niveau && pods == autre.pods && prix == autre.prix
                    && conditions.equals(autre.conditions) && Arrays.equals(arme, autre.arme);
        }
    }

    /** Etat d'un exemplaire avant sa premiere modification. */
    public record Avant(int modele, String stats, int puit) {
    }

    /** Dans l'ordre d'affichage de la page. */
    public static final Map<Integer, Genre> GENRES = new LinkedHashMap<>();
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Map<Integer, Fiche> ORIGINES = new ConcurrentHashMap<>(), MODELES = new ConcurrentHashMap<>();
    private static final Map<Integer, Avant> EXEMPLAIRES = new ConcurrentHashMap<>();
    private static volatile boolean pret;

    static {
        genres("Caractéristiques", 5_000, 0, true, 118, 126, 123, 119, 124);
        genres("Caractéristiques", 20_000, 0, true, 125);
        genres("Points et portée", 30, 2, true, 111, 128);
        genres("Points et portée", 30, 3, true, 117);
        genres("Points et portée", 30, 5, true, 182);
        genres("Autres bonus", 20_000, 0, true, 174, 158);
        genres("Autres bonus", 1_000, 0, true, 176, 178);
        genres("Autres bonus", 100, 0, true, 115);
        genres("Autres bonus", 1_000, 0, true, 160, 161);
        genres("Dommages", 1_000, 0, true, 121, 138, 142, 220, 225, 226);
        genres("Résistances fixes", 1_000, 0, true, 241, 242, 240, 243, 244);
        genres("Résistances en %", 100, 50, true, 214, 210, 213, 211, 212);
        genres("Résistances contre les joueurs", 1_000, 0, true, 264, 260, 263, 261, 262);
        genres("Résistances contre les joueurs", 100, 50, true, 254, 250, 253, 251, 252);
        genres("Résistances fixes", 1_000, 0, true, 184, 183);
        genres("Dégâts de l'arme", 5_000, 0, true, 100, 97, 99, 96, 98);
        genres("Vol de vie de l'arme", 5_000, 0, true, 95, 92, 94, 91, 93);
        genres("Autres effets de l'arme", 5_000, 0, true, 108);
        genres("Autres effets de l'arme", 20, 0, true, 101);
        // Le personnage de niveau 1 a 50 points de vie : un malus plus grand le laisserait sans vie.
        genres("Malus", 40, 0, true, 153);
        genres("Malus", 1_000, 0, true, 157, 155, 152, 154, 175, 177, 159, 145);
        genres("Malus", 5, 0, true, 168, 169, 116);
        genres("Malus", 100, 0, true, 219, 215, 218, 216, 217, 246, 247, 245, 248, 249);
        // Presents sur des objets d'origine, sans effet dans les combats de ce serveur : modifiables, pas proposes.
        genres("Malus", 1_000, 0, false, 122, 127, 156, 162, 163, 171, 179, 186, 187);
    }

    private static void genres(String groupe, int plafond, int fort, boolean propose, int... ids) {
        for (int id : ids) GENRES.put(id, new Genre(id, groupe, plafond, fort, propose));
    }

    private Objets() {
    }

    // region Demarrage

    /** Une fois tout charge, listes de butin comprises : changer un niveau ne redistribue pas le butin des monstres. */
    public static synchronized void demarrer() {
        if (!Modules.OBJETS || pret || !Base.create("CREATE TABLE IF NOT EXISTS `module_objets` (`genre` VARCHAR(12) NOT NULL, `id` INT NOT NULL,"
                + " `valeur` TEXT NOT NULL, PRIMARY KEY (`genre`, `id`)) DEFAULT CHARSET=utf8mb4")) return;
        List<String[]> lignes = Base.read("SELECT `genre`, `id`, `valeur` FROM `module_objets`");
        if (lignes == null) return;
        for (String[] ligne : lignes) {
            int id = Integer.parseInt(ligne[1]);
            try {
                if (ligne[0].equals("exemplaire")) {
                    EXEMPLAIRES.put(id, JSON.readValue(ligne[2], Avant.class));
                    continue;
                }
                ObjectTemplate modele = World.world.getObjTemplate(id);
                if (modele == null) throw new IllegalStateException("objet absent");
                Fiche fiche = JSON.readValue(ligne[2], Fiche.class);
                ORIGINES.put(id, fiche(modele));
                poser(modele, fiche);
                MODELES.put(id, fiche);
            } catch (RuntimeException | JsonProcessingException e) {
                Main.logger.error("Objets : changement illisible, ignore (" + ligne[0] + " " + id + ")");
            }
        }
        pret = true;
        if (!MODELES.isEmpty()) Main.logger.info("Module objets : " + MODELES.size() + " objets modifies.");
    }

    /** La commande RELOAD ITEMS vient de remettre les donnees d'origine. */
    public static synchronized void reappliquer() {
        if (!pret) return;
        MODELES.forEach((id, fiche) -> {
            ObjectTemplate modele = World.world.getObjTemplate(id);
            ORIGINES.put(id, fiche(modele));
            poser(modele, fiche);
        });
    }

    private static void exiger() {
        if (!pret) throw new Refus(Modules.OBJETS ? "La table des objets n'est pas disponible. Regarde les journaux du serveur." : "Le module Objets est désactivé.");
    }

    // endregion

    // region Lecture

    public static ObjectTemplate modele(int id) {
        ObjectTemplate modele = World.world.getObjTemplate(id);
        if (modele == null) throw new Refus("Aucun objet ne porte le numéro " + id + ".");
        return modele;
    }

    public static Fiche fiche(ObjectTemplate m) {
        return new Fiche(m.getStrTemplate(), m.getLevel(), m.getPod(), m.getPrice(), Objects.requireNonNullElse(m.getConditions(), ""), m.getPACost() <= 0 ? null
                : new int[]{m.getPACost(), m.getPOmin(), m.getPOmax(), m.getTauxCC(), m.getTauxEC(), m.getBonusCC()});
    }

    public static Fiche origine(ObjectTemplate modele) {
        return MODELES.containsKey(modele.getId()) ? ORIGINES.get(modele.getId()) : fiche(modele);
    }

    public static boolean change(int modele) {
        return MODELES.containsKey(modele);
    }

    public static boolean exemplaireChange(int guid) {
        return EXEMPLAIRES.containsKey(guid);
    }

    public static Set<Integer> modeles() {
        return new TreeSet<>(MODELES.keySet());
    }

    /** Exemplaires modifies qui existent encore : guid -> modele. Les autres (vendus, fusionnes, detruits) sont oublies. */
    public static synchronized Map<Integer, Integer> exemplaires() {
        exiger();
        Map<Integer, Integer> restants = new TreeMap<>();
        if (EXEMPLAIRES.isEmpty()) return restants;
        Map<Integer, Integer> presents = DatabaseManager.get(ObjectData.class).modeles(EXEMPLAIRES.keySet());
        if (presents == null) throw new Refus("La base n'a pas répondu. Réessaie.");
        for (Map.Entry<Integer, Avant> e : new ArrayList<>(EXEMPLAIRES.entrySet()))
            if (Objects.equals(presents.get(e.getKey()), e.getValue().modele)) restants.put(e.getKey(), e.getValue().modele);
            else if (Base.write("DELETE FROM `module_objets` WHERE `genre` = 'exemplaire' AND `id` = ?", e.getKey())) EXEMPLAIRES.remove(e.getKey());
        return restants;
    }

    /** Pourquoi les effets de cet objet ne se modifient pas ici, ou null. */
    public static String refusEffets(ObjectTemplate modele) {
        int type = modele.getType(), panoplie = modele.getPanoId();
        if (type == Constant.ITEM_TYPE_FAMILIER) return "Les effets d'un familier viennent de sa nourriture.";
        if (type == Constant.ITEM_TYPE_OBJET_VIVANT) return "Les effets d'un objet vivant sont son humeur et son apparence.";
        if (!EQUIPEMENTS.contains(type)) return "Cet objet ne s'équipe pas : il n'a pas d'effets à changer.";
        if (Constant.isIncarnationWeapon(modele.getId())) return "Cette arme d'incarnation monte de niveau toute seule.";
        // Le serveur decrit ces objets avec leur modele, et la page de sorts du client avec leurs effets.
        if (panoplie >= 81 && panoplie <= 92 || panoplie >= 201 && panoplie <= 212) return "Les objets de panoplie de classe changent des sorts : leurs effets ne se modifient pas ici.";
        return null;
    }

    private static int norme(int effet) {
        return effet == 112 ? Constant.STATS_ADD_DOMA : effet;
    }

    /** Effets modifiables d'une chaine de stats de modele. Une stat ecrite deux fois est additionnee, des degats restent separes. */
    public static List<Effet> effets(String stats) {
        List<Effet> liste = new ArrayList<>();
        for (String ligne : stats.split(",")) {
            Effet effet = lire(ligne);
            if (effet == null) continue;
            int rang = -1;
            if (!ARMES.contains(effet.id)) for (int i = 0; i < liste.size(); i++) if (liste.get(i).id == effet.id) rang = i;
            if (rang < 0) liste.add(effet);
            else liste.set(rang, new Effet(effet.id, liste.get(rang).min + effet.min, liste.get(rang).max + effet.max));
        }
        return liste;
    }

    /** null si la ligne n'est pas un effet modifiable : elle est alors gardee telle quelle. */
    private static Effet lire(String ligne) {
        String[] mots = ligne.split("#");
        if (mots.length < 5) return null;
        try {
            int id = norme(Integer.parseInt(mots[0], 16)), a = mots[1].isEmpty() ? 0 : Integer.parseInt(mots[1], 16), b = mots[2].isEmpty() ? 0 : Integer.parseInt(mots[2], 16);
            if (!GENRES.containsKey(id) || a <= 0 && b <= 0) return null;
            return b <= 0 ? new Effet(id, a, a) : a <= 0 ? new Effet(id, b, b) : new Effet(id, Math.min(a, b), Math.max(a, b));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Lignes du modele que la page ne sait pas changer (arme de chasse, usure, sorts...). */
    public static String autres(String stats) {
        return Arrays.stream(stats.split(",")).filter(ligne -> !ligne.isEmpty() && lire(ligne) == null).collect(Collectors.joining(","));
    }

    /** Effets d'un exemplaire, degats d'abord. */
    public static List<Effet> effets(GameObject objet) {
        List<Effet> liste = new ArrayList<>();
        for (SpellEffect effet : objet.getEffects()) {
            Effet lu = degats(effet);
            if (lu != null) liste.add(lu);
        }
        for (int id : GENRES.keySet()) {
            int valeur = objet.getStats().get(id);
            if (valeur > 0 && !ARMES.contains(id)) liste.add(new Effet(id, valeur, valeur));
        }
        return liste;
    }

    private static Effet degats(SpellEffect effet) {
        String[] mots = effet.getArgs().split(";");
        return ARMES.contains(effet.getEffectID()) ? lire(Integer.toHexString(effet.getEffectID()) + "#" + mots[0] + "#" + mots[1] + "#0#0") : null;
    }

    // endregion

    // region Ecriture des effets

    private static String de(int min, int max) {
        return max > min ? "1d" + (max - min + 1) + "+" + (min - 1) : "0d0+" + min;
    }

    /** Chaine de stats au format du serveur, fabriquee uniquement a partir de nombres verifies et des lignes d'origine. */
    public static String ecrire(List<Effet> effets, String autres) {
        StringJoiner lignes = new StringJoiner(",");
        for (Effet e : effets)
            lignes.add(Integer.toHexString(e.id) + "#" + Integer.toHexString(e.min) + "#" + (e.max > e.min || ARMES.contains(e.id) ? Integer.toHexString(e.max) : "0") + "#0#" + de(e.min, e.max));
        if (!autres.isEmpty()) lignes.add(autres);
        return lignes.toString();
    }

    /** Refuse tout ce que le serveur ne saurait pas calculer. « reference » : une valeur deja la peut rester, meme au-dela du plafond. */
    public static void verifier(ObjectTemplate modele, List<Effet> effets, List<Effet> reference, boolean exemplaire) {
        String refus = refusEffets(modele);
        if (refus != null) throw new Refus(refus);
        if (effets.size() > MAX_EFFETS) throw new Refus("Pas plus de " + MAX_EFFETS + " effets par objet.");
        Set<Integer> vus = new HashSet<>();
        for (Effet e : effets) {
            Genre genre = GENRES.get(e.id);
            if (genre == null) throw new Refus("Effet inconnu : " + e.id + ".");
            boolean arme = ARMES.contains(e.id);
            if (arme && modele.getPACost() <= 0) throw new Refus("Les dégâts d'arme ne vont que sur une arme.");
            if (!arme && !vus.add(e.id)) throw new Refus("Le même effet est là deux fois.");
            int plafond = Math.max(genre.plafond, reference.stream().filter(r -> r.id == e.id).mapToInt(Effet::max).max().orElse(0));
            if (e.min < 1 || e.max < e.min || e.max > plafond) throw new Refus("Valeur refusée : de 1 à " + plafond + ", et le minimum pas au-dessus du maximum.");
            if (exemplaire && !arme && e.min != e.max) throw new Refus("Un exemplaire a une seule valeur par effet.");
        }
    }

    // endregion

    // region Modele

    private static void poser(ObjectTemplate modele, Fiche f) {
        modele.modifier(f.stats, f.niveau, f.pods, f.prix, f.conditions, f.arme);
    }

    /**
     * Change le modele ; « exemplaires » : refait aussi ceux qui existent. Renvoie le nombre d'emplacements refaits.
     * Une fiche egale a l'originale efface le changement.
     */
    public static int modifier(int id, Fiche voulue, boolean exemplaires, boolean parfait) {
        exiger();
        ObjectTemplate modele = modele(id);
        return calme(() -> {
            Fiche origine = origine(modele);
            if (voulue.pareille(origine)) {
                oublier(modele);
            } else {
                enregistrer("modele", id, voulue);
                ORIGINES.putIfAbsent(id, origine);
                poser(modele, voulue);
                MODELES.put(id, voulue);
            }
            return exemplaires ? refaire(modele, parfait) : 0;
        });
    }

    private static void oublier(ObjectTemplate modele) {
        if (!MODELES.containsKey(modele.getId())) return;
        effacer("modele", modele.getId());
        MODELES.remove(modele.getId());
        poser(modele, ORIGINES.remove(modele.getId()));
    }

    /** Remet le modele d'origine, et ses exemplaires si on le demande. */
    public static int annuler(int id, boolean exemplaires) {
        exiger();
        ObjectTemplate modele = modele(id);
        if (!MODELES.containsKey(id)) throw new Refus("Cet objet est déjà comme à l'origine.");
        return calme(() -> {
            oublier(modele);
            return exemplaires ? refaire(modele, false) : 0;
        });
    }

    /**
     * Refait tous les exemplaires avec le modele actuel, comme s'ils venaient d'etre crees ; tier, proprietaire, apparence
     * et objet vivant restent. Pas touches : ceux qui sont en vente (ils y sont ranges par stats) et ceux regles un par un.
     */
    private static int refaire(ObjectTemplate modele, boolean parfait) {
        if (refusEffets(modele) != null) return 0;
        Set<Integer> exclus = new HashSet<>(EXEMPLAIRES.keySet());
        List<String[]> ventes = Base.read("SELECT `itemID` FROM `hdvs_items`"), encheres = Base.read("SELECT `object` FROM `auctions`");
        if (ventes == null || encheres == null) throw new Refus("L'objet est changé, mais les ventes en cours n'ont pas pu être lues : les exemplaires déjà là gardent leurs stats.");
        ventes.forEach(ligne -> exclus.add(Integer.parseInt(ligne[0])));
        encheres.forEach(ligne -> exclus.add(Integer.parseInt(ligne[0])));
        for (Auction enchere : new ArrayList<>(AuctionManager.getInstance().getAuctions())) exclus.add(enchere.getObject().getGuid());

        Map<Integer, GameObject> faits = DatabaseManager.get(ObjectData.class).refaire(modele.getId(), exclus, objet -> neuf(objet, parfait));
        if (faits == null) throw new Refus("L'objet est changé, mais les exemplaires déjà là n'ont pas pu être enregistrés : ils gardent leurs stats.");
        for (Player joueur : World.world.getOnlinePlayers()) {
            List<GameObject> siens;
            synchronized (joueur.getItems()) {
                siens = joueur.getItems().values().stream().filter(objet -> faits.containsKey(objet.getGuid())).toList();
            }
            montrer(joueur, siens);
        }
        return faits.size();
    }

    private static GameObject neuf(GameObject actuel, boolean parfait) {
        ObjectTemplate modele = actuel.getTemplate();
        GameObject neuf = habiller(actuel, modele.generateNewStatsFromTemplate(modele.getStrTemplate(), parfait),
                modele.getEffectTemplate(modele.getStrTemplate()), modele.getSpellStatsTemplate(), 0);
        neuf.getTxtStat().remove(Constant.STATS_CHANGE_BY); // signature du forgemage : son travail est perdu
        Tiers.remonter(neuf);
        return neuf;
    }

    /** Copie detachee de l'exemplaire avec d'autres effets ; ce qui n'est pas un effet (tier, apparence, objet vivant...) reste. */
    private static GameObject habiller(GameObject actuel, Stats stats, List<SpellEffect> effets, List<String> sorts, int puit) {
        for (int vivant = 970; vivant <= 974; vivant++) {
            stats.getEffects().remove(vivant);
            Integer valeur = actuel.getStats().getEffects().get(vivant);
            if (valeur != null) stats.getEffects().put(vivant, valeur);
        }
        GameObject neuf = new GameObject(actuel.getGuid(), actuel.getTemplate().getId(), actuel.getQuantity(), actuel.getPosition(), stats,
                new ArrayList<>(effets), new HashMap<>(actuel.getSoulStat()), new HashMap<>(actuel.getTxtStat()), puit);
        neuf.getSpellStats().addAll(sorts);
        return neuf;
    }

    // endregion

    // region Exemplaire

    public static GameObject dansLeSac(Player joueur, int guid) {
        GameObject objet = joueur.getItems().get(guid);
        if (objet == null || objet.getTemplate() == null || objet.getQuantity() <= 0) throw new Refus("Cet objet n'est plus dans ton sac.");
        return objet;
    }

    /** Un seul exemplaire du sac ou de l'equipement. Pris dans une pile, il en sort. Appele joueur libre, verrou de son client tenu. */
    public static synchronized GameObject modifierExemplaire(Player joueur, int guid, List<Effet> effets) {
        exiger();
        Map<Integer, GameObject> sac = joueur.getItems();
        GameObject resultat;
        boolean separe;
        synchronized (sac) {
            GameObject objet = dansLeSac(joueur, guid);
            verifier(objet.getTemplate(), effets, effets(objet), true);
            Stats stats = new Stats(new TreeMap<>(objet.getStats().getEffects()));
            GENRES.keySet().forEach(stats.getEffects()::remove);
            List<SpellEffect> coups = new ArrayList<>();
            for (Effet e : effets)
                if (ARMES.contains(e.id)) coups.add(new SpellEffect(e.id, Integer.toHexString(e.min) + ";" + Integer.toHexString(e.max) + ";-1;-1;0;" + de(e.min, e.max), 0, -1));
                else stats.getEffects().put(e.id, e.min);
            for (SpellEffect autre : objet.getEffects()) if (degats(autre) == null) coups.add(autre.clone());
            GameObject neuf = habiller(objet, stats, coups, objet.getSpellStats(), objet.getPuit());
            Avant avant = EXEMPLAIRES.getOrDefault(guid, new Avant(objet.getTemplate().getId(), objet.parseToSave(), objet.getPuit()));
            separe = objet.getQuantity() > 1;
            ObjectData base = DatabaseManager.get(ObjectData.class);
            if (separe) {
                neuf.setId(-1);
                neuf.setQuantity(1);
                neuf.setPosition(Constant.ITEM_POS_NO_EQUIPED);
                PlayerData joueurs = DatabaseManager.get(PlayerData.class);
                synchronized (joueurs) { // memes verrous et meme ordre que la fusion
                    synchronized (base) {
                        ObjectData.CrusherBatch lot = base.persistFusion(joueur, neuf, List.of(new ObjectData.CrusherDebit(objet, 1)), joueur.getKamas());
                        if (lot == null) throw new Refus("Le changement n'a pas pu être enregistré. Rien n'a changé.");
                        lot.applyToMemory();
                    }
                }
                resultat = neuf;
                noter(neuf.getGuid(), avant);
                SocketManager.GAME_SEND_OBJECT_QUANTITY_PACKET(joueur, objet);
                SocketManager.GAME_SEND_OAKO_PACKET(joueur, neuf);
            } else {
                boolean nouveau = !EXEMPLAIRES.containsKey(guid);
                if (nouveau) enregistrer("exemplaire", guid, avant);
                synchronized (base) {
                    if (!base.updateSafely(neuf)) {
                        if (nouveau) effacer("exemplaire", guid);
                        throw new Refus("Le changement n'a pas pu être enregistré. Rien n'a changé.");
                    }
                    objet.remplacer(neuf);
                }
                EXEMPLAIRES.put(guid, avant);
                resultat = objet;
            }
        }
        montrer(joueur, separe ? List.of() : List.of(resultat));
        return resultat;
    }

    /** L'exemplaire est deja change et enregistre : sans cette note, il ne manque que la possibilite d'annuler. */
    private static void noter(int guid, Avant avant) {
        try {
            enregistrer("exemplaire", guid, avant);
            EXEMPLAIRES.put(guid, avant);
        } catch (Refus e) {
            Main.logger.error("Objets : l'exemplaire " + guid + " ne pourra pas etre annule");
        }
    }

    /** Rend a l'exemplaire ses stats d'avant, ou qu'il soit (sac, banque, coffre, autre personnage). */
    public static void annulerExemplaire(int guid) {
        exiger();
        if (!exemplaires().containsKey(guid)) throw new Refus("Cet exemplaire n'existe plus, ou n'est plus modifié.");
        calme(() -> {
            Avant avant = EXEMPLAIRES.get(guid);
            GameObject objet = World.world.getGameObject(guid);
            if (avant == null || objet == null || objet.getTemplate().getId() != avant.modele) throw new Refus("Cet exemplaire n'existe plus.");
            List<String[]> vente = Base.read("SELECT `itemID` FROM `hdvs_items` WHERE `itemID` = ? UNION SELECT `object` FROM `auctions` WHERE `object` = ?", guid, guid);
            if (vente == null || !vente.isEmpty()) throw new Refus("Cet exemplaire est en vente. Reprends-le d'abord.");
            GameObject ancien = new GameObject(guid, avant.modele, objet.getQuantity(), objet.getPosition(), avant.stats, avant.puit);
            GameObject neuf = habiller(objet, ancien.getStats(), ancien.getEffects(), ancien.getSpellStats(), avant.puit);
            ObjectData base = DatabaseManager.get(ObjectData.class);
            synchronized (base) {
                if (!base.updateSafely(neuf)) throw new Refus("L'annulation n'a pas pu être enregistrée. Rien n'a changé.");
                objet.remplacer(neuf);
            }
            effacer("exemplaire", guid);
            EXEMPLAIRES.remove(guid);
            for (Player joueur : World.world.getOnlinePlayers()) if (joueur.getItems().get(guid) == objet) montrer(joueur, List.of(objet));
            return 0;
        });
    }

    // endregion

    // region Joueurs

    /** Le client recoit les nouvelles stats ; si l'objet est porte, le personnage est recalcule. */
    private static void montrer(Player joueur, List<GameObject> objets) {
        for (GameObject objet : objets) SocketManager.GAME_SEND_UPDATE_OBJECT_DISPLAY_PACKET(joueur, objet);
        if (objets.stream().anyMatch(objet -> objet.getPosition() != Constant.ITEM_POS_NO_EQUIPED)) {
            joueur.refreshStats();
            SocketManager.GAME_SEND_STATS_PACKET(joueur);
            if (joueur.getParty() != null) SocketManager.GAME_SEND_PM_MOD_PACKET_TO_GROUP(joueur.getParty(), joueur);
        }
        SocketManager.GAME_SEND_Ow_PACKET(joueur);
    }

    /**
     * Execute pendant qu'aucun personnage n'est en combat ni devant une fenetre (banque, coffre, echange, atelier, boutique...),
     * verrous de tous les clients tenus : aucun objet ne bouge pendant ce temps.
     */
    private static synchronized int calme(Supplier<Integer> action) {
        List<GameClient> tenus = new ArrayList<>();
        try {
            for (Player joueur : World.world.getOnlinePlayers()) {
                GameClient client = joueur.getGameClient();
                if (client == null) continue;
                if (!client.actionLock.tryLock(2, TimeUnit.SECONDS)) throw new Refus("Le jeu est occupé, réessaie dans un instant.");
                tenus.add(client);
            }
            for (Player joueur : new ArrayList<>(World.world.getPlayers())) {
                if (joueur.getFight() != null) throw new Refus(joueur.getName() + " est en combat. Termine-le d'abord.");
                if (!joueur.isOnline()) continue;
                if (joueur.getExchangeAction() != null) throw new Refus(joueur.getName() + " a une fenêtre ouverte (PNJ, échange, banque, métier...). Ferme-la d'abord.");
                if (joueur.getDoAction()) throw new Refus(joueur.getName() + " est en train de faire une action. Attends qu'elle se termine.");
            }
            return action.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Refus("Action interrompue.");
        } finally {
            tenus.forEach(client -> client.actionLock.unlock());
        }
    }

    // endregion

    private static void enregistrer(String genre, int id, Object valeur) {
        try {
            if (Base.write("REPLACE INTO `module_objets` VALUES (?, ?, ?)", genre, id, JSON.writeValueAsString(valeur))) return;
        } catch (JsonProcessingException e) {
            Main.logger.error("Objets : fiche illisible", e);
        }
        throw new Refus("Le changement n'a pas pu être enregistré. Rien n'a changé.");
    }

    private static void effacer(String genre, int id) {
        if (!Base.write("DELETE FROM `module_objets` WHERE `genre` = ? AND `id` = ?", genre, id))
            throw new Refus("Le changement n'a pas pu être enregistré. Rien n'a changé.");
    }
}
