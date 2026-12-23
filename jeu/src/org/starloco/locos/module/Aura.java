package org.starloco.locos.module;

import org.starloco.locos.client.Player;
import org.starloco.locos.game.GameClient;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Main;
import org.starloco.locos.menu.ImagesClient;
import org.starloco.locos.object.ObjectTemplate;
import org.starloco.locos.util.TimerWaiter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Aura des equipements Tier dans le vrai client : fond colore, cadre et chiffre romain sur chaque case d'objet, et un
 * moment de surprise pour un tier III ou plus. Rien n'est change dans les objets ni dans la base.
 *
 * Le dessin est un petit fichier Flash a nous (scripts/aura), ajoute dans clips/extra du client : aucun fichier du jeu
 * n'est modifie. Le paquet GX, deja connu du client, le lui fait charger ; il repond « BZ1 » quand il est en place. Tant
 * qu'il n'a pas repondu, le client recoit exactement les memes paquets qu'avant.
 */
public final class Aura {
    /** A partir de ce tier, l'objet a droit a la surprise. */
    static final int SURPRISE = 3;
    private static final int ESSAIS = 5;
    private static boolean pose, echec;

    /** Ce que l'on sait du client d'un joueur ; une connexion = un etat. */
    public static final class Etat {
        private volatile boolean pret;
        private volatile int essais, surprise;
    }

    private Aura() {
    }

    // ---------- Fichiers du client ----------

    private static String nom(int mode) {
        return "aura" + (mode == 0 ? "" : mode);
    }

    /** Pose les fichiers (ou les retire si le module est coupe). Faux si le client de ce PC est introuvable. */
    public static synchronized boolean preparer() {
        if (pose || echec) return pose;
        Path clips = ImagesClient.dossier();
        if (clips == null) return false;
        try {
            Path extra = clips.resolve("extra");
            boolean actif = Modules.TIERS && Modules.AURA;
            for (int mode = 0; mode <= 5; mode++) {
                if (mode > 0 && mode < SURPRISE) continue;
                Path fichier = extra.resolve(nom(mode) + ".swf");
                if (!actif) {
                    Files.deleteIfExists(fichier);
                    continue;
                }
                byte[] swf = swf(mode);
                if (Files.isRegularFile(fichier) && Arrays.equals(Files.readAllBytes(fichier), swf)) continue;
                Files.createDirectories(extra);
                Path neuf = extra.resolve(nom(mode) + ".tmp");
                Files.write(neuf, swf);
                Files.move(neuf, fichier, StandardCopyOption.REPLACE_EXISTING);
            }
            pose = true;
            return true;
        } catch (IOException | RuntimeException e) {
            echec = true; // un seul avertissement : sans ces fichiers, le jeu reste comme avant
            Main.logger.warn("Aura des tiers : fichiers non poses dans le client (" + e + ")");
            return false;
        }
    }

    private static byte[] swf(int mode) throws IOException {
        byte[] code;
        try (InputStream in = Aura.class.getResourceAsStream("/aura/aura.bin")) {
            if (in == null) throw new IOException("aura.bin absent");
            code = in.readAllBytes();
        }
        String modeles = Modules.AURA_TIER1 ? World.world.getObjTemplates().stream().filter(Tiers::eligible).map(ObjectTemplate::getId).sorted()
                .map(String::valueOf).collect(Collectors.joining(",")) : "";
        ByteArrayOutputStream corps = new ByteArrayOutputStream();
        corps.write(new byte[]{0x08, 0}); // cadre vide (RECT de 1 bit : 0 0 0 0)
        corps.write(new byte[]{0, 20, 1, 0}); // 20 images par seconde, une image
        ByteArrayOutputStream variables = new ByteArrayOutputStream();
        variable(variables, "mode", mode);
        variable(variables, "modeles", modeles);
        variables.write(0);
        balise(corps, 12, variables.toByteArray());
        balise(corps, 12, code);
        corps.write(new byte[]{0x40, 0, 0, 0}); // ShowFrame, End
        ByteArrayOutputStream swf = new ByteArrayOutputStream();
        swf.write(new byte[]{'F', 'W', 'S', 8});
        entier(swf, corps.size() + 8, 4);
        corps.writeTo(swf);
        return swf.toByteArray();
    }

    /** nom = valeur : deux « push » puis « SetVariable ». */
    private static void variable(ByteArrayOutputStream actions, String nom, Object valeur) throws IOException {
        for (Object v : new Object[]{nom, valeur}) {
            ByteArrayOutputStream donnee = new ByteArrayOutputStream();
            if (v instanceof Integer) {
                donnee.write(7);
                entier(donnee, (Integer) v, 4);
            } else {
                donnee.write(0);
                donnee.write(((String) v).getBytes(StandardCharsets.US_ASCII));
                donnee.write(0);
            }
            if (donnee.size() > 0xFFFF) throw new IOException("liste trop longue");
            actions.write(0x96);
            entier(actions, donnee.size(), 2);
            donnee.writeTo(actions);
        }
        actions.write(0x1D);
    }

    private static void balise(ByteArrayOutputStream sortie, int type, byte[] donnee) throws IOException {
        entier(sortie, type << 6 | 0x3F, 2);
        entier(sortie, donnee.length, 4);
        sortie.write(donnee);
    }

    private static void entier(ByteArrayOutputStream sortie, int valeur, int octets) {
        for (int i = 0; i < octets; i++) sortie.write(valeur >> 8 * i);
    }

    // ---------- Echanges avec le client ----------

    private static Etat etat(Player player) {
        GameClient client = player == null ? null : player.getGameClient();
        return client == null ? null : client.aura;
    }

    /** « BZ1 » : l'aura est en place chez ce client. */
    public static void pret(GameClient client) {
        client.aura.pret = true;
    }

    /** La carte est chargee : fait charger l'aura (quelques essais au plus), ou joue la surprise en attente. */
    public static void carteChargee(Player player) {
        Etat etat = etat(player);
        if (etat == null || !Modules.TIERS || !Modules.AURA || player.getFight() != null) return;
        if (etat.pret ? etat.surprise == 0 : etat.essais >= ESSAIS || !preparer()) return;
        // Le personnage doit etre dessine avant de recevoir un clip.
        TimerWaiter.addNext(() -> {
            if (etat != etat(player) || player.getFight() != null) return;
            int mode = 0;
            if (etat.pret) {
                mode = etat.surprise;
                etat.surprise = 0;
                if (mode == 0) return;
            } else etat.essais++;
            player.send("GX" + nom(mode) + "|" + player.getId());
        }, 1500);
    }

    /** Un tier III ou plus vient d'arriver : rayons autour du personnage, tout de suite ou sur la prochaine carte. */
    static void surprise(Player player, int tier) {
        Etat etat = etat(player);
        if (etat == null || !etat.pret || tier < SURPRISE) return;
        etat.surprise = Math.max(etat.surprise, tier);
        carteChargee(player);
    }

    // ---------- Butin de fin de combat ----------

    /** Marque interne ajoutee a « modele~quantite » : « !2:3!3:1 » = dont trois tiers II et un tier III. Jamais envoyee telle quelle. */
    static String marque(int[] parTier) {
        StringBuilder marque = new StringBuilder();
        for (int tier = 2; tier < parTier.length; tier++) if (parTier[tier] > 0) marque.append('!').append(tier).append(':').append(parTier[tier]);
        return marque.toString();
    }

    private static final Pattern BUTIN = Pattern.compile("(?<=;)[0-9~,!:]*![0-9~,!:]*(?=;)");

    /**
     * Le paquet GE tel que ce joueur peut le lire. Client pret : « modele~2.003 » = deux exemplaires de tier III, places
     * en tete car le client ne montre que les dix premiers objets. Sinon : le paquet d'origine, a l'octet.
     */
    public static String butin(Player player, String packet) {
        if (packet.indexOf('!') < 0) return packet;
        Etat etat = etat(player);
        if (etat == null || !etat.pret || !Modules.AURA) return BUTIN.matcher(packet).replaceAll(champ -> champ.group().replaceAll("![0-9:]+", ""));
        return BUTIN.matcher(packet).replaceAll(champ -> ranger(champ.group()));
    }

    static String ranger(String butin) {
        TreeMap<Integer, List<String>> parTier = new TreeMap<>(Comparator.reverseOrder());
        for (String ligne : butin.split(",")) {
            String[] parts = ligne.split("!"), objet = parts[0].split("~");
            int reste = Integer.parseInt(objet[1]);
            for (int i = 1; i < parts.length; i++) {
                String[] tier = parts[i].split(":");
                reste -= Integer.parseInt(tier[1]);
                parTier.computeIfAbsent(Integer.parseInt(tier[0]), t -> new ArrayList<>()).add(objet[0] + "~" + tier[1] + ".00" + tier[0]);
            }
            if (reste > 0 || parts.length == 1) parTier.computeIfAbsent(1, t -> new ArrayList<>()).add(objet[0] + "~" + reste);
        }
        return parTier.values().stream().flatMap(List::stream).collect(Collectors.joining(","));
    }
}
