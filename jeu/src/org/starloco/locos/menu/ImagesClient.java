package org.starloco.locos.menu;

import org.starloco.locos.entity.monster.Monster;
import org.starloco.locos.entity.npc.NpcTemplate;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Main;
import org.starloco.locos.object.ObjectTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Images des objets et des monstres, lues a la demande dans le client installe sur ce PC et converties en SVG.
 * Aucune image du jeu n'est livree avec le serveur : gfx.txt ne contient que des numeros (objet, [type,] dessin).
 * Le chemin d'un fichier est fait seulement de nombres connus du serveur, jamais d'un texte de la demande.
 */
public final class ImagesClient {
    private static final int MAX_CACHE = 24 << 20, MAX_FICHIER = 16 << 20;
    private static final byte[] RIEN = {};
    private static final ImagesClient SHARED = new ImagesClient();

    /** Objet -> {type ou 0 (celui du serveur), dessin}. */
    private final Map<Integer, int[]> dessins = new HashMap<>();
    private final LinkedHashMap<String, byte[]> cache = new LinkedHashMap<>(256, .75f, true);
    private int occupe;
    private volatile Path clips;
    private long prochaine;

    private ImagesClient() {
        try (InputStream in = ImagesClient.class.getResourceAsStream("/menu/gfx.txt")) {
            if (in != null) new String(in.readAllBytes(), StandardCharsets.US_ASCII).lines().forEach(ligne -> {
                int[] n = Arrays.stream(ligne.split(" ")).mapToInt(Integer::parseInt).toArray();
                dessins.put(n[0], n.length > 2 ? new int[]{n[1], n[2]} : new int[]{0, n[1]});
            });
        } catch (IOException | RuntimeException e) {
            Main.logger.warn("Images du menu : gfx.txt illisible", e);
        }
    }

    static ImagesClient get() {
        return SHARED;
    }

    /** Dossier « clips » du client de ce PC, ou nul. */
    public static Path dossier() {
        return SHARED.disponible() ? SHARED.clips : null;
    }

    /** Vrai si le client est trouve ; sinon la page garde ses pictogrammes. */
    synchronized boolean disponible() {
        if (clips != null) return true;
        long maintenant = System.currentTimeMillis();
        if (maintenant < prochaine) return false;
        prochaine = maintenant + 10000;
        String choisi = System.getProperty("menu.client"), local = System.getenv("LOCALAPPDATA");
        try {
            clips = Stream.of(choisi == null || choisi.isBlank() ? null : Path.of(choisi),
                            local == null || local.isBlank() ? null : Path.of(local, "Dofus141-local", "client"))
                    .filter(dossier -> dossier != null)
                    .flatMap(dossier -> Stream.of(dossier.resolve("resources/app/retroclient/clips"), dossier.resolve("clips"), dossier))
                    .filter(dossier -> Files.isDirectory(dossier.resolve("items")) && Files.isDirectory(dossier.resolve("sprites")))
                    .findFirst().orElse(null);
        } catch (InvalidPathException e) {
            Main.logger.warn("Images du menu : dossier du client illisible (" + e.getMessage() + ")");
        }
        if (clips != null) Main.logger.info("Images du menu lues dans " + clips);
        return clips != null;
    }

    /** SVG d'un objet ou d'un monstre ; nul s'il n'y en a pas. */
    byte[] svg(boolean monstre, int id) {
        if (!disponible()) return null;
        if (!monstre) {
            ObjectTemplate objet = World.world.getObjTemplate(id);
            int[] dessin = dessins.get(id);
            return objet == null || dessin == null ? null : lire("items/" + (dessin[0] > 0 ? dessin[0] : objet.getType()) + "/" + dessin[1] + ".swf", null);
        }
        Monster modele = World.world.getMonstre(id);
        return modele == null ? null : lire("sprites/" + modele.getGfxId() + ".swf", couleurs(modele.getColors()));
    }

    /** PNJ debout, avec ses couleurs, ou nul. Ses accessoires ne sont pas dessines. */
    byte[] pnj(int id) {
        NpcTemplate modele = disponible() ? World.world.getNPCTemplate(id) : null;
        if (modele == null || modele.getGfxId() < 1) return null;
        int[] couleurs = {modele.getColor1(), modele.getColor2(), modele.getColor3()};
        return lire("sprites/" + modele.getGfxId() + ".swf", Arrays.stream(couleurs).allMatch(c -> c < 0) ? null : couleurs);
    }

    /** Embleme d'une classe, ou nul. */
    byte[] classe(int classe) {
        return classe < 1 || classe > 12 || !disponible() ? null : lire("artworks/symbols/" + classe + ".swf", null);
    }

    /** Personnage debout, avec ses trois couleurs (-1 : celle du dessin), ou nul. */
    byte[] perso(int classe, int sexe, int[] couleurs) {
        return classe < 1 || classe > 12 || !disponible() ? null : lire("sprites/" + classe + sexe + ".swf", couleurs);
    }

    /** « ff8c00,-1,ff8c00 » : une couleur par zone, -1 pour celle du dessin. */
    private static int[] couleurs(String texte) {
        if (texte == null || !texte.matches("(-1|[0-9a-fA-F]{1,6})(,(-1|[0-9a-fA-F]{1,6})){0,5}")) return null;
        int[] couleurs = Arrays.stream(texte.split(",")).mapToInt(c -> c.equals("-1") ? -1 : Integer.parseInt(c, 16)).toArray();
        return Arrays.stream(couleurs).allMatch(c -> c < 0) ? null : couleurs;
    }

    private byte[] lire(String chemin, int[] couleurs) {
        String cle = chemin + Arrays.toString(couleurs);
        synchronized (cache) {
            byte[] connu = cache.get(cle);
            if (connu != null) return connu == RIEN ? null : connu;
        }
        byte[] svg = null;
        Path fichier = clips.resolve(chemin);
        try {
            if (Files.isRegularFile(fichier) && Files.size(fichier) <= MAX_FICHIER)
                svg = SwfSvg.convertir(Files.readAllBytes(fichier), couleurs, "staticR", "staticS", "staticL", "staticF");
        } catch (IOException | RuntimeException | StackOverflowError | LinkageError e) {
            Main.logger.warn("Images du menu : " + chemin + " illisible (" + e + ")");
        }
        synchronized (cache) {
            byte[] ancien = cache.put(cle, svg == null ? RIEN : svg);
            occupe += (svg == null ? 0 : svg.length) - (ancien == null ? 0 : ancien.length);
            for (var i = cache.values().iterator(); occupe > MAX_CACHE && i.hasNext(); ) {
                occupe -= i.next().length;
                i.remove();
            }
        }
        return svg;
    }
}
