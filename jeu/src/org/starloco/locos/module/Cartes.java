package org.starloco.locos.module;

import org.starloco.locos.area.SubArea;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Main;
import org.starloco.locos.script.DataScriptVM;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/**
 * Nos propres cartes, decrites en texte dans resources/module/cartes (voir docs/cartes.txt) : seulement des numeros de
 * dessins que le client possede deja, et leur place. Au demarrage, chaque description devient une carte du serveur, un
 * fichier web/cartes/&lt;numero&gt;_&lt;date&gt;.swf servi au client par web.jar, et une ligne (position, nom) dans ses textes.
 * Aucun fichier d'origine n'est modifie. Une carte incomplete ou en conflit est ecartee : personne ne peut y aller.
 */
public final class Cartes {
    /** Region « Amakna » : continent principal, donc dans la liste de ses zaaps. */
    static final int REGION = 0;
    private static final int LARGEUR = 15, HAUTEUR = 17, CASES = LARGEUR * HAUTEUR + (LARGEUR - 1) * (HAUTEUR - 1);
    private static final int PREMIERE = 20000, DERNIERE = 29999, ZAAP = 7000;
    /** Ni defi, ni agression, ni percepteur, ni prisme. */
    private static final int REGLES = 0x1 | 0x2 | 0x100 | 0x200;
    private static final String CODE = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_";

    /** Numero de carte -> case d'arrivee du zaap. */
    private static volatile Map<Integer, Integer> cartes = Map.of();

    private static final class Case {
        int sol, dessous, dessus, rotationSol, rotation;
        boolean miroirSol, miroirDessous, miroirDessus, bloquee, zaap, chemin;

        /** Dix caracteres, comme dans les cartes du client. */
        String code() {
            int[] c = new int[10];
            c[0] = 32 | (bloquee ? 0 : 1) | sol >> 6 & 0x18 | dessous >> 11 & 4 | dessus >> 12 & 2;
            c[1] = rotationSol << 4 | 7; // hauteur normale
            c[2] = (zaap ? 1 : bloquee ? 0 : 4) << 3 | sol >> 6 & 7;
            c[3] = sol & 63;
            c[4] = 1 << 2 | (miroirSol ? 2 : 0) | dessous >> 12 & 1; // terrain plat
            c[5] = dessous >> 6 & 63;
            c[6] = dessous & 63;
            c[7] = rotation << 4 | (miroirDessous ? 8 : 0) | (miroirDessus ? 4 : 0) | (zaap ? 2 : 0) | dessus >> 12 & 1;
            c[8] = dessus >> 6 & 63;
            c[9] = dessus & 63;
            StringBuilder texte = new StringBuilder();
            for (int n : c) texte.append(CODE.charAt(n));
            return texte.toString();
        }
    }

    private static final class Carte {
        int numero, zone, x, y, fond, ambiance, musique, arrivee = -1;
        String nom;
        final Case[] cases = new Case[CASES];
    }

    private Cartes() {
    }

    public static boolean contient(int carte) {
        return cartes.containsKey(carte);
    }

    /** Cartes dont le zaap est connu de tous les personnages. */
    public static Set<Integer> zaaps() {
        return cartes.keySet();
    }

    /** Apres les cartes d'origine, avant le premier personnage. */
    public static void demarrer() {
        Map<Integer, Carte> lues = new TreeMap<>();
        if (Modules.CARTES) try {
            for (String fichier : lire("liste.txt").split("\\R")) {
                if (fichier.isBlank() || fichier.startsWith("#")) continue;
                try {
                    Carte carte = decrire(lire(fichier.trim()));
                    if (lues.containsKey(carte.numero)) throw new IllegalArgumentException("numéro déjà pris");
                    if (lues.values().stream().anyMatch(autre -> autre.x == carte.x && autre.y == carte.y))
                        throw new IllegalArgumentException("position déjà occupée");
                    lues.put(carte.numero, carte);
                } catch (IOException | RuntimeException e) {
                    Main.logger.error("Cartes : " + fichier + " écartée, " + e.getMessage());
                }
            }
        } catch (IOException e) {
            Main.logger.error("Cartes : liste illisible", e);
        }
        Map<Integer, String> zones = new TreeMap<>();
        Map<Integer, int[]> places = new TreeMap<>();
        Map<Integer, Integer> pretes = new LinkedHashMap<>();
        try {
            // Le fichier du client d'abord : sans lui, le joueur arriverait sur un ecran vide.
            Map<Integer, String> dates = fichiers(lues.values());
            for (Carte carte : lues.values()) {
                if (World.world.getSubArea(carte.zone) == null)
                    World.world.addSubArea(new SubArea(carte.zone, carte.nom, REGION, ""));
                DataScriptVM.getInstance().runCustomized(String.format("local c = MapDef(%d, '%s', '', '%s', %d, %d, %d, %d, %d)%n"
                                + "c.capabilities = %d c.zaapCell = %d%n"
                                + "c.mobGroupsCount = 0 c.mobGroupsMinSize = 0 c.mobGroupsMaxSize = 0%nRegisterMapDef(c)",
                        carte.numero, dates.get(carte.numero), donnees(carte), LARGEUR, HAUTEUR, carte.x, carte.y, carte.zone,
                        REGLES, carte.arrivee), Map.of());
                if (World.world.getMapData(carte.numero).isEmpty()) continue; // raison deja dans le journal
                zones.put(carte.zone, carte.nom);
                places.put(carte.numero, new int[]{carte.x, carte.y, carte.zone});
                pretes.put(carte.numero, carte.arrivee);
            }
            cartes = Collections.unmodifiableMap(pretes);
        } catch (IOException | RuntimeException e) {
            Main.logger.error("Cartes : ajout impossible", e);
        }
        try {
            TextesClient.cartes(places, zones);
        } catch (IOException | RuntimeException e) { // la carte marche quand meme, sans nom ni position
            Main.logger.error("Cartes : noms et positions non ajoutés aux textes du client", e);
        }
    }

    private static String lire(String nom) throws IOException {
        try (InputStream flux = Cartes.class.getResourceAsStream("/module/cartes/" + nom)) {
            if (flux == null) throw new IOException("fichier introuvable");
            return new String(flux.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    // region Description

    private static Carte decrire(String texte) {
        Carte carte = new Carte();
        for (int i = 0; i < CASES; i++) carte.cases[i] = new Case();
        int pierre = -1;
        for (String brute : texte.split("\\R")) {
            String ligne = brute.replaceFirst("#.*", "").trim();
            if (ligne.isEmpty()) continue;
            String[] mots = ligne.split("\\s+");
            try {
                switch (mots[0]) {
                    case "numero" -> carte.numero = Integer.parseInt(mots[1]);
                    case "nom" -> carte.nom = ligne.substring(3).trim();
                    case "zone" -> carte.zone = Integer.parseInt(mots[1]);
                    case "position" -> {
                        carte.x = Integer.parseInt(mots[1]);
                        carte.y = Integer.parseInt(mots[2]);
                    }
                    case "fond" -> carte.fond = Integer.parseInt(mots[1]);
                    case "ambiance" -> carte.ambiance = Integer.parseInt(mots[1]);
                    case "musique" -> carte.musique = Integer.parseInt(mots[1]);
                    case "zaap" -> {
                        pierre = Integer.parseInt(mots[1]);
                        carte.arrivee = Integer.parseInt(mots[2]);
                    }
                    case "bloque" -> {
                        for (int i = 1; i < mots.length; i++) la(carte, mots[i]).bloquee = true;
                    }
                    case "chemin" -> {
                        for (int i = 1; i < mots.length; i++) la(carte, mots[i]).chemin = true;
                    }
                    case "sol", "dessous", "dessus", "obstacle" -> dessin(carte, mots);
                    default -> throw new IllegalArgumentException("mot inconnu");
                }
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("ligne « " + ligne + " » : " + e.getMessage());
            }
        }
        if (carte.numero < PREMIERE || carte.numero > DERNIERE) throw new IllegalArgumentException("numéro hors de " + PREMIERE + "-" + DERNIERE);
        if (World.world.getMapData(carte.numero).isPresent()) throw new IllegalArgumentException("numéro déjà pris");
        if (carte.nom == null || !carte.nom.matches("[\\p{L}0-9 '-]{2,40}")) throw new IllegalArgumentException("nom absent ou refusé");
        SubArea zone = World.world.getSubArea(carte.zone);
        if (carte.zone < 900 || carte.zone > 999 || zone != null) throw new IllegalArgumentException("zone hors de 900-999 ou déjà prise");
        if (World.world.getMapsData().stream().anyMatch(autre -> autre.x == carte.x && autre.y == carte.y))
            throw new IllegalArgumentException("position déjà occupée");
        if (pierre < 0) throw new IllegalArgumentException("zaap absent");
        Case zaap = la(carte, "" + pierre), arrivee = la(carte, "" + carte.arrivee);
        if (arrivee.bloquee || arrivee == zaap) throw new IllegalArgumentException("arrivée du zaap bloquée");
        zaap.zaap = true;
        border(carte);
        zaap.dessus = ZAAP;
        return carte;
    }

    private static Case la(Carte carte, String mot) {
        int numero = Integer.parseInt(mot);
        if (numero < 0 || numero >= CASES) throw new IllegalArgumentException("case " + numero + " hors de la carte");
        return carte.cases[numero];
    }

    /** « sol 10 120 121 », « dessous 801/3 291 », « obstacle 44m 91 » : dessin[/quarts de tour][m comme miroir], puis les cases. */
    private static void dessin(Carte carte, String[] mots) {
        boolean miroir = mots[1].endsWith("m");
        String[] parties = (miroir ? mots[1].substring(0, mots[1].length() - 1) : mots[1]).split("/");
        int dessin = Integer.parseInt(parties[0]), rotation = parties.length > 1 ? Integer.parseInt(parties[1]) : 0;
        boolean sol = mots[0].equals("sol");
        if (dessin < 1 || dessin >= (sol ? 1 << 11 : 1 << 14) || rotation < 0 || rotation > 3) throw new IllegalArgumentException("dessin impossible");
        if (rotation > 0 && mots[0].matches("dessus|obstacle")) throw new IllegalArgumentException("ce dessin ne tourne pas");
        for (int i = 2; i < mots.length; i++) {
            Case ici = la(carte, mots[i]);
            switch (mots[0]) {
                case "sol" -> {
                    ici.sol = dessin;
                    ici.rotationSol = rotation;
                    ici.miroirSol = miroir;
                }
                case "dessous" -> {
                    ici.dessous = dessin;
                    ici.rotation = rotation;
                    ici.miroirDessous = miroir;
                }
                default -> {
                    ici.dessus = dessin;
                    ici.miroirDessus = miroir;
                    if (mots[0].equals("obstacle")) ici.bloquee = true;
                }
            }
        }
    }

    /**
     * Terre battue sur les cases du chemin, et herbe entamee tout autour : 801 touche le chemin d'un cote, 120 de deux
     * cotes voisins. Une case prise entre deux morceaux de chemin en fait partie.
     */
    private static void border(Carte carte) {
        for (boolean change = true; change; ) {
            change = false;
            for (int n = 0; n < CASES; n++) {
                int cotes = chemins(carte, n);
                if (!carte.cases[n].chemin && (Integer.bitCount(cotes) > 2 || cotes == 5 || cotes == 10)) change = carte.cases[n].chemin = true;
            }
        }
        for (int n = 0; n < CASES; n++) {
            Case ici = carte.cases[n];
            int cotes = chemins(carte, n), un = List.of(4, 8, 1, 2).indexOf(cotes), deux = List.of(6, 12, 9, 3).indexOf(cotes);
            if (ici.chemin) ici.sol = 10;
            else if (cotes > 0) {
                ici.dessous = un >= 0 ? 801 : 120;
                ici.rotation = un >= 0 ? un : deux;
            }
        }
    }

    /** Cotes de cette case qui touchent un chemin : 1 haut-droit, 2 bas-droit, 4 bas-gauche, 8 haut-gauche. */
    private static int chemins(Carte carte, int n) {
        int colonne = n % (2 * LARGEUR - 1), cotes = 0;
        int[] voisines = {colonne == LARGEUR - 1 ? -1 : n - LARGEUR + 1, colonne == LARGEUR - 1 ? -1 : n + LARGEUR,
                colonne == 0 ? -1 : n + LARGEUR - 1, colonne == 0 ? -1 : n - LARGEUR};
        for (int i = 0; i < 4; i++)
            if (voisines[i] >= 0 && voisines[i] < CASES && carte.cases[voisines[i]].chemin) cotes |= 1 << i;
        return cotes;
    }

    private static String donnees(Carte carte) {
        StringBuilder texte = new StringBuilder();
        for (Case une : carte.cases) texte.append(une.code());
        return texte.toString();
    }

    // endregion

    // region Fichier du client

    /** Ecrit nos fichiers, retire les anciens ; renvoie la date de chaque carte, qui change avec son contenu (cache du client). */
    private static Map<Integer, String> fichiers(Collection<Carte> lues) throws IOException {
        Path dossier = TextesClient.dossier().resolveSibling("cartes");
        Map<Integer, String> dates = new HashMap<>();
        Set<String> gardes = new HashSet<>();
        if (!lues.isEmpty()) Files.createDirectories(dossier);
        for (Carte carte : lues) {
            byte[] swf = swf(carte);
            CRC32 somme = new CRC32();
            somme.update(swf);
            String date = String.format("%010d", somme.getValue()), nom = carte.numero + "_" + date + ".swf";
            Path fichier = dossier.resolve(nom);
            if (!Files.isRegularFile(fichier) || !Arrays.equals(Files.readAllBytes(fichier), swf)) TextesClient.remplacer(fichier, swf);
            dates.put(carte.numero, date);
            gardes.add(nom);
        }
        if (Files.isDirectory(dossier)) try (Stream<Path> anciens = Files.list(dossier)) {
            for (Path ancien : (Iterable<Path>) anciens.filter(f -> f.getFileName().toString().matches("[0-9]+_[0-9]+\\.swf")
                    && !gardes.contains(f.getFileName().toString()))::iterator) Files.deleteIfExists(ancien);
        }
        return dates;
    }

    /** Un SWF sans dessin : une seule image, dont le code range la description dans les variables que lit le client. */
    private static byte[] swf(Carte carte) throws IOException {
        ByteArrayOutputStream code = new ByteArrayOutputStream(), corps = new ByteArrayOutputStream(), swf = new ByteArrayOutputStream();
        // System.security.allowDomain(_parent._url) : le client a le droit de lire ces variables.
        TextesClient.pousser(code, "_parent");
        code.write(0x1C);
        TextesClient.pousser(code, "_url");
        code.write(0x4E);
        TextesClient.pousser(code, 1);
        TextesClient.pousser(code, "System");
        code.write(0x1C);
        TextesClient.pousser(code, "security");
        code.write(0x4E);
        TextesClient.pousser(code, "allowDomain");
        code.write(0x52);
        code.write(0x17);
        variable(code, "id", carte.numero);
        variable(code, "width", LARGEUR);
        variable(code, "height", HAUTEUR);
        variable(code, "backgroundNum", carte.fond);
        variable(code, "ambianceId", carte.ambiance);
        variable(code, "musicId", carte.musique);
        variable(code, "capabilities", REGLES);
        for (String oui : List.of("bOutdoor", "canAggro", "canUseInventory", "canUseObject", "canChangeCharac")) variable(code, oui, 1);
        TextesClient.pousser(code, "mapData");
        TextesClient.pousser(code, donnees(carte));
        code.write(0x1D);
        code.write(0);

        corps.write(0); // cadre vide
        corps.write(0);
        corps.write(20); // images par seconde
        corps.write(1);
        corps.write(0);
        corps.write(12 << 6 & 0xFF | 63); // code
        corps.write(12 << 6 >> 8);
        TextesClient.entier(corps, code.size());
        corps.write(code.toByteArray());
        corps.write(1 << 6); // montrer l'image
        corps.write(0);
        corps.write(0); // fin
        corps.write(0);

        swf.writeBytes(new byte[]{'C', 'W', 'S', 6});
        TextesClient.entier(swf, corps.size() + 8);
        try (DeflaterOutputStream sortie = new DeflaterOutputStream(swf)) {
            sortie.write(corps.toByteArray());
        }
        return swf.toByteArray();
    }

    private static void variable(ByteArrayOutputStream code, String nom, int valeur) {
        TextesClient.pousser(code, nom);
        TextesClient.pousser(code, valeur);
        code.write(0x1D);
    }

    // endregion
}
