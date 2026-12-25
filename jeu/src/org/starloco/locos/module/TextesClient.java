package org.starloco.locos.module;

import org.starloco.locos.kernel.Main;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Textes de dialogue ajoutes au client sans le modifier. Le client ne connait un texte que par son numero et le lit dans
 * « dialog_fr_N.swf », servi par notre serveur web (dossier web/lang de ce PC). On ecrit a cote de l'original un second
 * fichier : le meme, plus nos lignes, sous un numero de version superieur ; versions_fr.txt le designe. Le client le
 * telecharge a sa prochaine ouverture. Meme chose pour « npc_fr_N.swf », qui donne le nom de chaque PNJ (le serveur n'envoie
 * que son numero de modele) et dit lesquels proposent Parler ou Acheter.
 * Et pour « maps_fr_N.swf » : position et nom de nos cartes (module Cartes), avec sa propre numerotation.
 * Les fichiers d'origine ne sont jamais modifies ; module coupe, versions_fr.txt les designe de nouveau.
 */
public final class TextesClient {
    /** Questions « #1 », « #1,#2 »... : le texte part dans le paquet, coupe aux virgules. Visible sans relancer le jeu. */
    private static final int QUESTION = 10001, MORCEAUX = 9;
    /** Nos versions : version d'origine x 100000 + numero de fabrication. */
    private static final int PAS = 100_000;
    private static final int GARDES = 10;

    /** Texte ajoute et fabrication a partir de laquelle le client le connait. */
    public record Texte(String texte, int depuis) {
    }

    private record Fichier(String genre, int version, byte[] corps, byte signature, byte format) {
    }

    private static Path dossier;
    /** Reponses d'origine du client : texte -> plus petit numero. */
    private static Map<String, Integer> reponses = Map.of();
    /** Actions du menu de chaque PNJ dans le client : 1 acheter et vendre, 3 parler... */
    private static Map<Integer, List<Integer>> actions = Map.of();
    /** Nom d'origine de chaque PNJ dans le client. */
    private static Map<Integer, String> noms = Map.of();

    private TextesClient() {
    }

    static Path dossier() {
        String choisi = System.getProperty("menu.web");
        return Path.of(choisi == null || choisi.isBlank() ? "../web" : choisi, "lang").toAbsolutePath().normalize();
    }

    /** Lit les fichiers d'origine. Faux si le dossier des textes n'est pas sur ce PC : les textes libres sont alors impossibles. */
    static synchronized boolean lire() {
        dossier = null;
        Path ici = dossier();
        try {
            if (!Files.isRegularFile(ici.resolve("versions_fr.txt"))) {
                Main.logger.warn("PNJ : textes du client introuvables dans " + ici);
                return false;
            }
            Map<String, Integer> lues = new LinkedHashMap<>();
            Map<Integer, List<Integer>> menus = new HashMap<>();
            Map<Integer, String> connus = new HashMap<>();
            objets(origine(ici, "dialog").corps, "a", (id, valeur) -> {
                if (valeur instanceof String) lues.merge((String) valeur, id, Math::min);
            });
            objets(origine(ici, "npc").corps, "d", (id, valeur) -> {
                if (valeur instanceof Map && ((Map<?, ?>) valeur).get("n") instanceof String) connus.put(id, (String) ((Map<?, ?>) valeur).get("n"));
                if (valeur instanceof Map && ((Map<?, ?>) valeur).get("a") instanceof List) {
                    List<Integer> a = new ArrayList<>();
                    for (Object n : (List<?>) ((Map<?, ?>) valeur).get("a")) if (n instanceof Integer) a.add((Integer) n);
                    Collections.sort(a);
                    menus.put(id, a);
                }
            });
            if (lues.size() < 1000 || menus.size() < 100 || connus.size() < 100) throw new IOException("contenu inattendu");
            reponses = lues;
            actions = menus;
            noms = connus;
            dossier = ici;
            return true;
        } catch (IOException | RuntimeException e) {
            Main.logger.error("PNJ : textes du client illisibles", e);
            return false;
        }
    }

    public static synchronized boolean disponible() {
        return dossier != null;
    }

    /** Actions du client pour ce PNJ, ou null si on ne sait pas. */
    public static synchronized List<Integer> actions(int pnj) {
        return dossier == null ? null : actions.getOrDefault(pnj, List.of());
    }

    /** Nom d'origine de ce PNJ dans le client, ou null s'il ne le connait pas. */
    static synchronized String nom(int pnj) {
        return dossier == null ? null : noms.get(pnj);
    }

    /** Numero d'une reponse que le client connait deja, ou null. */
    public static synchronized Integer reponse(String texte) {
        return reponses.get(texte);
    }

    public static synchronized Set<String> reponses() {
        return reponses.keySet();
    }

    // ---------- question dont le texte est un parametre ----------

    /** Numero de question pour ce texte, ou -1 s'il a trop de virgules. */
    static int question(String texte) {
        int morceaux = texte.split(",", -1).length;
        return morceaux > MORCEAUX ? -1 : QUESTION + morceaux - 1;
    }

    /** Fabrication que le client a lue a sa derniere ouverture (0 : fichiers d'origine). web.jar la note a chaque ouverture du jeu. */
    static synchronized int vue(String genre) {
        if (dossier == null) return 0;
        try {
            int version = version(Files.readString(dossier.resolve("vu_fr.txt"), StandardCharsets.ISO_8859_1), genre);
            return version < PAS ? 0 : version % PAS;
        } catch (IOException | RuntimeException e) {
            return 0;
        }
    }

    // ---------- ecriture ----------

    /**
     * Fabrique « dialog » avec les textes donnes (numero -> texte), et « npc » avec les actions ajoutees (pnj -> actions)
     * et les noms changes (pnj -> nom). Sans action ni nom, « npc » redevient l'original. Renvoie la fabrication utilisee, ou 0 en cas d'echec.
     */
    static synchronized int ecrire(int numero, Map<Integer, String> textes, Map<Integer, List<Integer>> menus, Map<Integer, String> noms) {
        if (dossier == null) return 0;
        try {
            ByteArrayOutputStream code = new ByteArrayOutputStream();
            StringBuilder modele = new StringBuilder();
            for (int i = 1; i <= MORCEAUX; i++) {
                modele.append(i > 1 ? ",#" : "#").append(i);
                ligne(code, "q", QUESTION + i - 1, modele.toString());
            }
            for (Map.Entry<Integer, String> texte : textes.entrySet()) ligne(code, "a", texte.getKey(), texte.getValue());
            int dialog = fabriquer(dossier, origine(dossier, "dialog"), numero, code.toByteArray());

            Fichier npc = origine(dossier, "npc");
            int menu = npc.version;
            if (!menus.isEmpty() || !noms.isEmpty()) {
                code.reset();
                for (Map.Entry<Integer, List<Integer>> pnj : menus.entrySet()) {
                    membre(code, pnj.getKey(), "a");
                    List<Integer> liste = pnj.getValue();
                    for (int i = liste.size() - 1; i >= 0; i--) pousser(code, liste.get(i));
                    pousser(code, liste.size());
                    code.write(0x42);
                    code.write(0x4F);
                }
                for (Map.Entry<Integer, String> pnj : noms.entrySet()) {
                    membre(code, pnj.getKey(), "n");
                    pousser(code, pnj.getValue());
                    code.write(0x4F);
                }
                menu = fabriquer(dossier, npc, numero, code.toByteArray());
            }
            designer(dossier, Map.of("dialog", dialog, "npc", menu));
            nettoyer(dossier, A_NOUS, numero);
            return numero;
        } catch (IOException | RuntimeException e) {
            Main.logger.error("PNJ : les textes du client n'ont pas pu etre ecrits", e);
            return 0;
        }
    }

    /** Plus grande fabrication presente sur le disque ou connue du client. */
    static synchronized int derniere() {
        int derniere = Math.max(vue("dialog"), vue("npc"));
        if (dossier == null) return derniere;
        try (Stream<Path> fichiers = Files.list(dossier.resolve("swf"))) {
            return Math.max(derniere, fichiers.mapToInt(f -> fabrication(A_NOUS, f)).max().orElse(0));
        } catch (IOException e) {
            return derniere;
        }
    }

    /** Vrai si versions_fr.txt envoie deja le client vers cette fabrication. */
    static boolean designee(int numero) {
        Path ici = dossier();
        try {
            int version = version(Files.readString(ici.resolve("versions_fr.txt"), StandardCharsets.ISO_8859_1), "dialog");
            return version >= PAS && version % PAS == numero && Files.isRegularFile(ici.resolve("swf/dialog_fr_" + version + ".swf"));
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** Module coupe : le client reprend les fichiers d'origine a sa prochaine ouverture. */
    static synchronized void remettreOrigine() {
        Path ici = dossier();
        if (!Files.isRegularFile(ici.resolve("versions_fr.txt"))) return;
        try {
            dossier = ici;
            String liste = Files.readString(ici.resolve("versions_fr.txt"), StandardCharsets.ISO_8859_1);
            Map<String, Integer> retour = new HashMap<>();
            for (String genre : List.of("dialog", "npc")) {
                int version = version(liste, genre);
                if (version >= PAS) retour.put(genre, version / PAS);
            }
            if (!retour.isEmpty()) designer(ici, retour);
        } catch (IOException | RuntimeException e) {
            Main.logger.error("PNJ : versions_fr.txt n'a pas pu etre remis", e);
        } finally {
            dossier = null;
        }
    }

    /**
     * Nos cartes dans « maps » : position (carte -> {x, y, zone}) et nom de chaque zone. Aucune carte : l'original revient.
     * Le numero de version ne change que si le contenu change : le client ne recharge pas ce fichier pour rien.
     */
    static synchronized void cartes(Map<Integer, int[]> cartes, Map<Integer, String> zones) throws IOException {
        Path ici = dossier();
        String liste = Files.readString(ici.resolve("versions_fr.txt"), StandardCharsets.ISO_8859_1);
        int actuelle = version(liste, "maps");
        if (cartes.isEmpty()) {
            if (actuelle >= PAS) designer(ici, Map.of("maps", actuelle / PAS));
            return;
        }
        ByteArrayOutputStream code = new ByteArrayOutputStream();
        zones.forEach((zone, nom) -> {
            element(code, "sa", zone);
            pousser(code, "n");
            pousser(code, nom);
            pousser(code, "a");
            pousser(code, Cartes.REGION);
            for (String vide : List.of("m", "v")) { // musiques et zones voisines
                pousser(code, vide);
                pousser(code, 0);
                code.write(0x42);
            }
            pousser(code, 4);
            code.write(0x43);
            code.write(0x4F);
        });
        cartes.forEach((carte, place) -> {
            element(code, "m", carte);
            int i = 0;
            for (String champ : List.of("x", "y", "sa", "ep")) {
                pousser(code, champ);
                pousser(code, i < place.length ? place[i++] : 1);
            }
            pousser(code, 4);
            code.write(0x43);
            code.write(0x4F);
        });
        Path swf = ici.resolve("swf");
        Fichier base = origine(ici, "maps");
        int numero;
        try (Stream<Path> fichiers = Files.list(swf)) {
            numero = fichiers.mapToInt(f -> fabrication(CARTES, f)).max().orElse(0);
        }
        Path derniere = swf.resolve("maps_fr_" + (base.version * PAS + numero) + ".swf");
        byte[] avant = numero > 0 && Files.isRegularFile(derniere) ? Files.readAllBytes(derniere) : null;
        // Refait sous le meme numero : identique, rien n'a change ; sinon, numero suivant et l'ancien fichier est remis.
        int version = fabriquer(ici, base, Math.max(1, numero), code.toByteArray());
        if (avant != null && !Arrays.equals(avant, Files.readAllBytes(derniere))) {
            remplacer(derniere, avant);
            version = fabriquer(ici, base, ++numero, code.toByteArray());
        }
        if (version != actuelle) designer(ici, Map.of("maps", version));
        nettoyer(ici, CARTES, numero);
    }

    /** Debut de « MA.table[id] = ... ». */
    private static void element(ByteArrayOutputStream code, String table, int id) {
        pousser(code, "MA");
        code.write(0x1C);
        pousser(code, table);
        code.write(0x4E);
        pousser(code, id);
    }

    private static void nettoyer(Path ici, Pattern nous, int numero) throws IOException {
        // Un jeu deja ouvert peut encore demander une version recente : on en garde quelques-unes.
        try (Stream<Path> fichiers = Files.list(ici.resolve("swf"))) {
            for (Path fichier : (Iterable<Path>) fichiers.filter(f -> fabrication(nous, f) > 0 && fabrication(nous, f) <= numero - GARDES)::iterator)
                Files.deleteIfExists(fichier);
        }
    }

    private static final Pattern A_NOUS = Pattern.compile("(?:dialog|npc)_fr_([0-9]{6,9})\\.swf"),
            CARTES = Pattern.compile("maps_fr_([0-9]{6,9})\\.swf");

    private static int fabrication(Pattern nous, Path fichier) {
        Matcher nom = nous.matcher(fichier.getFileName().toString());
        return nom.matches() ? Integer.parseInt(nom.group(1)) % PAS : 0;
    }

    private static int version(String liste, String genre) {
        Matcher version = Pattern.compile("(?<![a-z])" + genre + ",fr,([0-9]{1,9})").matcher(liste);
        if (!version.find()) throw new IllegalStateException(genre + " absent de versions_fr.txt");
        return Integer.parseInt(version.group(1));
    }

    private static void designer(Path ici, Map<String, Integer> versions) throws IOException {
        Path fichier = ici.resolve("versions_fr.txt");
        String avant = Files.readString(fichier, StandardCharsets.ISO_8859_1), apres = avant;
        for (Map.Entry<String, Integer> version : versions.entrySet())
            apres = apres.replaceAll("(?<![a-z])" + version.getKey() + ",fr,[0-9]+", version.getKey() + ",fr," + version.getValue());
        if (!apres.equals(avant)) remplacer(fichier, apres.getBytes(StandardCharsets.ISO_8859_1));
    }

    static void remplacer(Path fichier, byte[] contenu) throws IOException {
        Path neuf = fichier.resolveSibling(fichier.getFileName() + ".tmp");
        Files.write(neuf, contenu);
        for (int essai = 1; ; essai++) {
            try {
                Files.move(neuf, fichier, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return;
            } catch (IOException e) { // sous Windows, refuse pendant que web.jar lit le fichier
                if (essai == 10) throw e;
                try {
                    Thread.sleep(50);
                } catch (InterruptedException arret) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }

    // ---------- format SWF ----------

    private static Fichier origine(Path ici, String genre) throws IOException {
        int version = version(Files.readString(ici.resolve("versions_fr.txt"), StandardCharsets.ISO_8859_1), genre);
        if (version >= PAS) version /= PAS;
        byte[] swf = Files.readAllBytes(ici.resolve("swf").resolve(genre + "_fr_" + version + ".swf"));
        if (swf.length < 20 || swf[1] != 'W' || swf[2] != 'S' || swf[0] != 'C' && swf[0] != 'F') throw new IOException(genre + " : format inconnu");
        byte[] corps = swf[0] == 'F' ? Arrays.copyOfRange(swf, 8, swf.length)
                : new InflaterInputStream(new ByteArrayInputStream(swf, 8, swf.length - 8)).readAllBytes();
        return new Fichier(genre, version, corps, swf[0], swf[3]);
    }

    private static int premiereBalise(byte[] corps) {
        return (((corps[0] & 0xFF) >> 3) * 4 + 5 + 7) / 8 + 4;
    }

    /** Ecrit l'original suivi de nos instructions, juste avant la fin de son unique image. */
    private static int fabriquer(Path ici, Fichier base, int numero, byte[] code) throws IOException {
        int version = base.version * PAS + numero, p = premiereBalise(base.corps), image = -1;
        while (p + 2 <= base.corps.length) {
            int entete = court(base.corps, p), longueur = entete & 63, suite = p + 2;
            if (longueur == 63) {
                longueur = entier(base.corps, suite);
                suite += 4;
            }
            if (entete >> 6 == 1) image = p;
            if (entete >> 6 == 0) break;
            p = suite + longueur;
        }
        if (image < 0) throw new IOException(base.genre + " : structure inattendue");
        ByteArrayOutputStream actions = new ByteArrayOutputStream(), corps = new ByteArrayOutputStream(), swf = new ByteArrayOutputStream();
        pousser(actions, "VERSION");
        pousser(actions, version);
        actions.write(0x1D);
        actions.write(code);
        actions.write(0);
        corps.write(base.corps, 0, image);
        corps.write(12 << 6 & 0xFF | 63);
        corps.write(12 << 6 >> 8);
        entier(corps, actions.size());
        corps.write(actions.toByteArray());
        corps.write(base.corps, image, base.corps.length - image);
        swf.write(base.signature);
        swf.write('W');
        swf.write('S');
        swf.write(base.format);
        entier(swf, corps.size() + 8);
        if (base.signature == 'F') swf.write(corps.toByteArray());
        else try (DeflaterOutputStream sortie = new DeflaterOutputStream(swf)) {
            sortie.write(corps.toByteArray());
        }
        remplacer(ici.resolve("swf").resolve(base.genre + "_fr_" + version + ".swf"), swf.toByteArray());
        return version;
    }

    private static void ligne(ByteArrayOutputStream code, String table, int id, String texte) {
        pousser(code, "D");
        code.write(0x1C); // valeur de la variable
        pousser(code, table);
        code.write(0x4E); // membre
        pousser(code, id);
        pousser(code, texte);
        code.write(0x4F); // affecter
    }

    /** Debut de « N.d[pnj].champ = ... ». */
    private static void membre(ByteArrayOutputStream code, int pnj, String champ) {
        pousser(code, "N");
        code.write(0x1C);
        pousser(code, "d");
        code.write(0x4E);
        pousser(code, pnj);
        code.write(0x4E);
        pousser(code, champ);
    }

    static void pousser(ByteArrayOutputStream code, String texte) {
        byte[] octets = texte.getBytes(StandardCharsets.UTF_8);
        code.write(0x96);
        code.write(octets.length + 2);
        code.write(octets.length + 2 >> 8);
        code.write(0);
        code.writeBytes(octets);
        code.write(0);
    }

    static void pousser(ByteArrayOutputStream code, int nombre) {
        code.write(0x96);
        code.write(5);
        code.write(0);
        code.write(7);
        entier(code, nombre);
    }

    private static int court(byte[] b, int i) {
        return b[i] & 0xFF | (b[i + 1] & 0xFF) << 8;
    }

    private static int entier(byte[] b, int i) {
        return court(b, i) | court(b, i + 2) << 16;
    }

    static void entier(ByteArrayOutputStream sortie, int n) {
        for (int i = 0; i < 4; i++) sortie.write(n >> 8 * i);
    }

    private interface Recu {
        void lire(int id, Object valeur);
    }

    private static final Object INCONNU = new Object();

    /** Rejoue les affectations « X.table[id] = valeur » d'un fichier de langue ; les autres instructions sont ignorees. */
    private static void objets(byte[] corps, String table, Recu recu) throws IOException {
        for (int p = premiereBalise(corps); p + 2 <= corps.length; ) {
            int entete = court(corps, p), longueur = entete & 63;
            p += 2;
            if (longueur == 63) {
                longueur = entier(corps, p);
                p += 4;
            }
            if (entete == 0) return;
            if (entete >> 6 == 12) instructions(corps, p, p + longueur, table, recu);
            p += longueur;
        }
    }

    private static void instructions(byte[] b, int i, int fin, String table, Recu recu) throws IOException {
        String[] mots = {};
        ArrayDeque<Object> pile = new ArrayDeque<>();
        while (i < fin) {
            int code = b[i++] & 0xFF, taille = 0;
            if (code >= 0x80) {
                taille = court(b, i);
                i += 2;
            }
            int suite = i + taille;
            switch (code) {
                case 0x88: {
                    mots = new String[court(b, i)];
                    int p = i + 2;
                    for (int n = 0; n < mots.length; n++) {
                        int debut = p;
                        while (b[p] != 0) p++;
                        mots[n] = new String(b, debut, p++ - debut, StandardCharsets.UTF_8);
                    }
                    break;
                }
                case 0x96:
                    for (int p = i; p < suite; ) {
                        switch (b[p++]) {
                            case 0: {
                                int debut = p;
                                while (b[p] != 0) p++;
                                pile.push(new String(b, debut, p++ - debut, StandardCharsets.UTF_8));
                                break;
                            }
                            case 1: pile.push(INCONNU); p += 4; break;
                            case 2: case 3: pile.push(INCONNU); break;
                            case 4: pile.push(INCONNU); p++; break;
                            case 5: pile.push(b[p++] != 0); break;
                            case 6: pile.push(INCONNU); p += 8; break;
                            case 7: pile.push(entier(b, p)); p += 4; break;
                            case 8: pile.push(mots[b[p++] & 0xFF]); break;
                            case 9: pile.push(mots[court(b, p)]); p += 2; break;
                            default: throw new IOException("instruction inconnue");
                        }
                    }
                    break;
                case 0x4E: { // X.table : on garde le nom de la table a la place de l'objet
                    Object membre = pile.poll();
                    pile.poll();
                    if (membre != null) pile.push(membre);
                    break;
                }
                case 0x42: { // tableau
                    List<Object> liste = new ArrayList<>();
                    for (int n = (Integer) pile.pop(); n > 0; n--) liste.add(pile.pop());
                    pile.push(liste);
                    break;
                }
                case 0x43: { // objet
                    Map<Object, Object> objet = new HashMap<>();
                    for (int n = (Integer) pile.pop(); n > 0; n--) {
                        Object valeur = pile.pop();
                        objet.put(pile.pop(), valeur);
                    }
                    pile.push(objet);
                    break;
                }
                case 0x4F: {
                    Object valeur = pile.poll(), id = pile.poll(), cible = pile.poll();
                    if (table.equals(cible) && id instanceof Integer) recu.lire((Integer) id, valeur);
                    break;
                }
                case 0x1C: break; // le nom de la variable reste sur la pile
                default: pile.clear();
            }
            i = suite;
        }
    }
}
