import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.stream.*;
import java.util.zip.*;

/**
 * Prepare les cartes et les textes du jeu a partir du depot public telecharge par lancer.ps1.
 * Usage : java -jar preparer.jar <dossier web du depot> <dossier web de l'installation>
 * Les textes « lang » version 1162 deviennent 1164 : l'adresse du site officiel y est remplacee par ce PC (127.0.0.1, port 450).
 */
public class Preparer {
    static final String[] LANGUES = {"fr", "en", "de", "es", "it", "nl", "pt"};
    static final int CARTES = 9460;
    /** Empreinte de chaque fichier retouche, une fois decompresse. */
    static final Map<String, String> ATTENDU = Map.of("fr", "f6cd5a75796b9cf41fe4a44397b2c9f557916c68823de6633929eeddd2c51d0a", "en", "7b32bf0a867c8cae72cc1ef1bb951c06350a6bdec63656d1a9113a38ffe88111", "de", "b1698e5d8923bbc7f0ed19719f22714797624f6d45718977aa2bb38f6d7bb5e0", "es", "d7ff91f99dcda9f4314341019fd6b9772d3b7b108590c29a32ec590e6bd9c44c", "it", "32dbe98a6b876e7a9503d742c47bf9cd444a02967bbd77ba68703af587f72aaf", "nl", "663fac36c32852650cac94ebf9ae1366cd2aa42ce10bcc13753b77d071de92ca", "pt", "81ca8094b971503ad29036d304fafd60f722b2ee10d768b276aa1f41a1136b23");
    static final String CARTES_EMPREINTE = "fc08016d0c53a098ae51f3c5c3474f808cd1c73536c514b914cf7eecee18dffc";

    public static void main(String[] a) throws Exception {
        Path source = Path.of(a[0]), web = Path.of(a[1]);
        langues(source.resolve("public/lang"), web.resolve("lang"));
        cartes(source.resolve("dofus/resources/app/retroclient/data/maps"), web.resolve("maps.zip"));
        System.out.println("Cartes et textes prets.");
    }

    static void langues(Path de, Path vers) throws Exception {
        Files.createDirectories(vers.resolve("swf"));
        try (Stream<Path> s = Files.walk(de)) {
            for (Path p : (Iterable<Path>) s.filter(Files::isRegularFile)::iterator) {
                String nom = de.relativize(p).toString().replace('\\', '/');
                if (nom.matches("swf/lang_.._1162\\.swf") || nom.matches("versions_..\\.txt")) continue;
                Files.copy(p, vers.resolve(nom), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        for (String l : LANGUES) {
            byte[] swf = Files.readAllBytes(de.resolve("swf/lang_" + l + "_1162.swf"));
            byte[] corps = retoucher(new InflaterInputStream(new ByteArrayInputStream(swf, 8, swf.length - 8)).readAllBytes());
            if (!empreinte(corps).equals(ATTENDU.get(l))) throw new IOException("lang_" + l + " : resultat inattendu");
            ByteArrayOutputStream sortie = new ByteArrayOutputStream();
            sortie.write(swf, 0, 4);
            sortie.write(entier(corps.length + 8));
            try (DeflaterOutputStream d = new DeflaterOutputStream(sortie, new Deflater(9))) { d.write(corps); }
            Files.write(vers.resolve("swf/lang_" + l + "_1164.swf"), sortie.toByteArray());
            // En dernier : lancer.ps1 regarde ce fichier pour savoir si tout est la.
            String v = Files.readString(de.resolve("versions_" + l + ".txt"), StandardCharsets.ISO_8859_1), w = v.replace("lang," + l + ",1162", "lang," + l + ",1164");
            if (v.equals(w)) throw new IOException("versions_" + l + " : version 1162 introuvable");
            Files.writeString(vers.resolve("versions_" + l + ".txt"), w, StandardCharsets.ISO_8859_1);
        }
    }

    static byte[] retoucher(byte[] b) throws IOException {
        byte[] site = "dofusretro-co-production.ankama-games.com\0".getBytes(StandardCharsets.US_ASCII), ici = "127.0.0.1\0".getBytes(StandardCharsets.US_ASCII);
        int i = chercher(b, site, 0), ecart = site.length - ici.length;
        if (i < 0 || chercher(b, site, i + 1) >= 0) throw new IOException("adresse du site introuvable");
        // Balise SWF « DoAction » (12) contenant l'adresse, puis l'instruction ConstantPool (0x88) : leurs longueurs changent aussi.
        int p = ((b[0] & 0xFF) >> 3) * 4 + 5; // cadre
        p = (p + 7) / 8 + 4;
        int debut = -1;
        while (p + 2 <= b.length) {
            int code = (b[p] & 0xFF) | (b[p + 1] & 0xFF) << 8, longueur = code & 63, corps = p + 2;
            if (longueur == 63) { longueur = lire(b, corps); corps += 4; }
            if (i >= corps && i < corps + longueur) {
                if ((code & 63) != 63 || code >> 6 != 12 || (b[corps] & 0xFF) != 0x88) throw new IOException("structure inattendue");
                debut = corps;
                break;
            }
            p = corps + longueur;
        }
        if (debut < 0) throw new IOException("balise introuvable");
        int pool = ((b[debut + 1] & 0xFF) | (b[debut + 2] & 0xFF) << 8) - ecart, balise = lire(b, debut - 4) - ecart;
        byte[] r = new byte[b.length - ecart];
        System.arraycopy(b, 0, r, 0, i);
        System.arraycopy(ici, 0, r, i, ici.length);
        System.arraycopy(b, i + site.length, r, i + ici.length, b.length - i - site.length);
        System.arraycopy(entier(balise), 0, r, debut - 4, 4);
        r[debut + 1] = (byte) pool;
        r[debut + 2] = (byte) (pool >> 8);
        remplacer(r, deux(5555, 443), deux(450, 450));
        remplacer(r, deux(443, 5555), deux(450, 450));
        int v = chercher(r, nombre(1162), 0);
        if (v < 0) throw new IOException("version introuvable");
        System.arraycopy(nombre(1164), 0, r, v, 5);
        return r;
    }

    static void cartes(Path de, Path zip) throws Exception {
        List<Path> fichiers;
        try (Stream<Path> s = Files.list(de)) { fichiers = s.filter(p -> p.toString().endsWith(".swf")).sorted(Comparator.comparing(p -> p.getFileName().toString())).collect(Collectors.toList()); }
        if (fichiers.size() != CARTES) throw new IOException(fichiers.size() + " cartes au lieu de " + CARTES);
        Path neuf = zip.resolveSibling("maps.zip.tmp");
        MessageDigest tout = MessageDigest.getInstance("SHA-256");
        try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(neuf)))) {
            for (Path p : fichiers) {
                byte[] d = Files.readAllBytes(p);
                String nom = p.getFileName().toString();
                tout.update((nom + ' ' + empreinte(d) + '\n').getBytes(StandardCharsets.US_ASCII));
                z.putNextEntry(new ZipEntry(nom));
                z.write(d);
                z.closeEntry();
            }
        }
        if (!hexa(tout.digest()).equals(CARTES_EMPREINTE)) { Files.delete(neuf); throw new IOException("cartes : empreinte inattendue"); }
        Files.move(neuf, zip, StandardCopyOption.REPLACE_EXISTING);
    }

    static int chercher(byte[] b, byte[] m, int de) {
        suite:
        for (int i = de; i <= b.length - m.length; i++) {
            for (int k = 0; k < m.length; k++) if (b[i + k] != m[k]) continue suite;
            return i;
        }
        return -1;
    }

    static void remplacer(byte[] b, byte[] m, byte[] par) {
        for (int i = chercher(b, m, 0); i >= 0; i = chercher(b, m, i + m.length)) System.arraycopy(par, 0, b, i, par.length);
    }

    static int lire(byte[] b, int i) { return (b[i] & 0xFF) | (b[i + 1] & 0xFF) << 8 | (b[i + 2] & 0xFF) << 16 | (b[i + 3] & 0xFF) << 24; }
    static byte[] entier(int n) { return new byte[]{(byte) n, (byte) (n >> 8), (byte) (n >> 16), (byte) (n >> 24)}; }
    static byte[] nombre(int n) { byte[] e = entier(n); return new byte[]{7, e[0], e[1], e[2], e[3]}; }
    static byte[] deux(int x, int y) { byte[] r = Arrays.copyOf(nombre(x), 10); System.arraycopy(nombre(y), 0, r, 5, 5); return r; }
    static String empreinte(byte[] d) throws Exception { return hexa(MessageDigest.getInstance("SHA-256").digest(d)); }
    static String hexa(byte[] d) { return HexFormat.of().formatHex(d); }
}
