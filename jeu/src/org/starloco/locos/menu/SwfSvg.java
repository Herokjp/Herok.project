package org.starloco.locos.menu;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Une image fixe d'un fichier SWF, en SVG sans script : formes, degrades, images, masques, teintes, filtres courants.
 * Pas d'animation : chaque calque est pris a sa premiere image (ou a une suivante si elle est vide).
 * Un fichier abime leve une exception ; les tailles, les niveaux et le nombre de dessins sont bornes.
 */
final class SwfSvg {
    private static final int MAX_FICHIER = 32 << 20, MAX_SVG = 6 << 20, MAX_NIVEAUX = 30, MAX_DESSINS = 20000, MAX_PIXELS = 1 << 22;
    private static final double[] NEUTRE = {1, 0, 0, 1, 0, 0}, BLANC = {1, 1, 1, 1, 0, 0, 0, 0};
    private static final int[] ESSAIS = {1, 2, 5, 12, 25};

    /** Lecture octet par octet ou bit par bit. */
    private static final class Lecteur {
        final byte[] d;
        final int fin;
        int p, bit;

        Lecteur(byte[] d, int p, int fin) {
            if (p < 0 || fin < p || fin > d.length) throw new IllegalArgumentException("bloc trop long");
            this.d = d;
            this.p = p;
            this.fin = fin;
        }

        int u8() {
            bit = 0;
            if (p >= fin) throw new IllegalArgumentException("fin de bloc");
            return d[p++] & 255;
        }

        int u16() { return u8() | u8() << 8; }
        int s16() { return (short) u16(); }
        int s32() { return u16() | u16() << 16; }

        int bits(int n) {
            int v = 0;
            for (; n > 0; n--) {
                if (p >= fin) throw new IllegalArgumentException("fin de bloc");
                v = v << 1 | (d[p] >> 7 - bit & 1);
                if (++bit == 8) { bit = 0; p++; }
            }
            return v;
        }

        int sb(int n) { return n == 0 ? 0 : bits(n) << 32 - n >> 32 - n; }
        void aligner() { if (bit > 0) { bit = 0; p++; } }
        void rect() { aligner(); int n = bits(5); for (int i = 0; i < 4; i++) sb(n); aligner(); }

        String texte() {
            int debut = p;
            while (u8() != 0) ;
            return new String(d, debut, p - debut - 1, StandardCharsets.UTF_8);
        }

        double[] matrice() {
            aligner();
            double[] m = NEUTRE.clone();
            if (bits(1) == 1) { int n = bits(5); m[0] = sb(n) / 65536.0; m[3] = sb(n) / 65536.0; }
            if (bits(1) == 1) { int n = bits(5); m[1] = sb(n) / 65536.0; m[2] = sb(n) / 65536.0; }
            int n = bits(5);
            m[4] = sb(n);
            m[5] = sb(n);
            aligner();
            return m;
        }

        double[] teinte(boolean alpha) {
            aligner();
            double[] c = BLANC.clone();
            boolean ajoute = bits(1) == 1, multiplie = bits(1) == 1;
            int n = bits(4), combien = alpha ? 4 : 3;
            if (multiplie) for (int i = 0; i < combien; i++) c[i] = sb(n) / 256.0;
            if (ajoute) for (int i = 0; i < combien; i++) c[4 + i] = sb(n);
            aligner();
            return c;
        }

        int[] couleur(boolean alpha) { return new int[]{u8(), u8(), u8(), alpha ? u8() : 255}; }
    }

    private record Bloc(int type, int debut, int fin) {}
    private record Aplat(int genre, int[] couleur, double[] matrice, int[] ratios, int[][] couleurs, int reglage, double foyer, int image) {}
    private record Trait(int epaisseur, int[] couleur, Aplat aplat, int bouts, int joints, double pointe) {}
    /** Un trace : un aplat, ou un trait ; en coordonnees du dessin. */
    private record Trace(Aplat aplat, Trait trait, String d, double[] points) {}

    private static final class Pose {
        int id, masque, melange;
        double[] m = NEUTRE, c = BLANC;
        String nom;
        List<Object[]> filtres = List.of();
    }

    private final byte[] d;
    private final Map<Integer, Bloc> dessins = new HashMap<>();
    private final Map<Integer, List<Trace>> formes = new HashMap<>();
    private final Map<Integer, String> images = new HashMap<>();
    private final Map<String, Integer> exports = new HashMap<>();
    private final int[] couleurs;
    private int debut, tables = -1, image = 1, ids, nombre;
    private StringBuilder defs, corps;
    private double x0, y0, x1, y1, taille;
    private double[] cadreMasque;

    private SwfSvg(byte[] fichier, int[] couleurs) throws IOException {
        if (fichier.length < 12 || fichier.length > MAX_FICHIER || fichier[1] != 'W' || fichier[2] != 'S' || fichier[0] != 'F' && fichier[0] != 'C')
            throw new IOException("ce n'est pas un SWF lisible");
        ByteArrayInputStream reste = new ByteArrayInputStream(fichier, 8, fichier.length - 8);
        this.d = fichier[0] == 'C' ? new InflaterInputStream(reste).readNBytes(MAX_FICHIER) : reste.readAllBytes();
        this.couleurs = couleurs;
        Lecteur l = new Lecteur(d, 0, d.length);
        l.rect();
        l.p += 4;
        debut = l.p;
        for (Bloc b : blocs(debut, d.length)) {
            switch (b.type) {
                case 2, 22, 32, 83, 46, 84, 39, 34, 6, 21, 35, 90, 20, 36 -> dessins.putIfAbsent(new Lecteur(d, b.debut, b.fin).u16(), b);
                case 8 -> { tables = b.debut; images.put(-1, new String(d, b.debut, b.fin - b.debut, StandardCharsets.ISO_8859_1)); }
                case 56 -> {
                    Lecteur e = new Lecteur(d, b.debut, b.fin);
                    for (int n = e.u16(); n > 0; n--) { int id = e.u16(); exports.put(e.texte().toLowerCase(Locale.ROOT), id); }
                }
                default -> { }
            }
        }
    }

    /** L'image principale du fichier, ou la premiere des poses demandees qui existe. Null : rien a dessiner. */
    static byte[] convertir(byte[] fichier, int[] couleurs, String... poses) throws IOException {
        SwfSvg swf = new SwfSvg(fichier, couleurs);
        List<Integer> departs = new ArrayList<>();
        for (String pose : poses) if (swf.exports.containsKey(pose.toLowerCase(Locale.ROOT))) departs.add(swf.exports.get(pose.toLowerCase(Locale.ROOT)));
        departs.add(null);
        for (Integer depart : departs) {
            String mieux = null;
            double aire = 0;
            boolean plat = false;
            for (int image : ESSAIS) {
                String svg = swf.dessiner(depart, image);
                double ici = (swf.x1 - swf.x0) * (swf.y1 - swf.y0);
                // Un monstre qui sort de terre n'est qu'un trait au sol au debut : prendre une image bien plus remplie.
                if (svg != null && mieux == null) plat = swf.x1 - swf.x0 > 1.8 * (swf.y1 - swf.y0);
                if (svg != null && (mieux == null || ici > 4 * aire)) { mieux = svg; aire = ici; }
                if (mieux != null && (depart == null || !plat)) break;
            }
            if (mieux != null) return mieux.getBytes(StandardCharsets.UTF_8);
        }
        return null;
    }

    private String dessiner(Integer depart, int image) throws IOException {
        this.image = image;
        // Deux passages : l'epaisseur minimale des traits depend de la taille du dessin.
        for (int passage = 0; passage < 2; passage++) {
            taille = passage == 0 ? 0 : Math.max(x1 - x0, y1 - y0);
            defs = new StringBuilder();
            corps = new StringBuilder();
            x0 = y0 = Double.MAX_VALUE;
            x1 = y1 = -Double.MAX_VALUE;
            ids = nombre = 0;
            cadreMasque = null;
            if (depart == null) film(debut, d.length, NEUTRE, BLANC, 0, null);
            else poser(depart, NEUTRE, BLANC, 0, null);
            if (!(x1 - x0 > 1) || !(y1 - y0 > 1)) return null;
        }
        double marge = Math.max(x1 - x0, y1 - y0) / 50;
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"" + n(x0 - marge) + " " + n(y0 - marge) + " " + n(x1 - x0 + 2 * marge) + " "
                + n(y1 - y0 + 2 * marge) + "\"><defs>" + defs + "</defs>" + corps + "</svg>";
    }

    private List<Bloc> blocs(int p, int fin) {
        List<Bloc> liste = new ArrayList<>();
        while (p + 2 <= fin) {
            Lecteur l = new Lecteur(d, p, fin);
            int tete = l.u16(), longueur = tete & 63;
            if (longueur == 63) longueur = l.s32();
            if (longueur < 0 || longueur > fin - l.p) throw new IllegalArgumentException("bloc trop long");
            if (tete >> 6 == 0) break;
            liste.add(new Bloc(tete >> 6, l.p, l.p + longueur));
            p = l.p + longueur;
        }
        return liste;
    }

    // region Calques

    /** Dessine l'image voulue d'une suite d'images ; masque : ou ranger les traces qui decoupent, au lieu de dessiner. */
    private void film(int p, int fin, double[] m, double[] c, int niveau, StringBuilder masque) throws IOException {
        TreeMap<Integer, Pose> poses = new TreeMap<>();
        Map<String, Integer> zones = new HashMap<>();
        int vues = 0;
        for (Bloc b : blocs(p, fin)) {
            Lecteur l = new Lecteur(d, b.debut, b.fin);
            if (b.type == 1 && ++vues >= image) break;
            if (b.type == 28) poses.remove(l.u16());
            if (b.type == 5) { l.u16(); poses.remove(l.u16()); }
            if (b.type == 12 && couleurs != null) zones(l, zones);
            if (b.type == 4 || b.type == 26 || b.type == 70) placer(b.type, l, poses);
        }
        Deque<Object[]> masques = new ArrayDeque<>();
        for (Map.Entry<Integer, Pose> entree : poses.entrySet()) {
            Pose pose = entree.getValue();
            while (!masques.isEmpty() && (int) masques.peek()[0] < entree.getKey()) fermer(masques);
            double[] matrice = produit(m, pose.m);
            if (pose.masque > 0) {
                if (masque != null) continue;
                StringBuilder trace = new StringBuilder();
                double[] avant = {x0, y0, x1, y1}, cadre = cadreMasque;
                x0 = y0 = Double.MAX_VALUE;
                x1 = y1 = -Double.MAX_VALUE;
                poser(pose.id, matrice, BLANC, niveau + 1, trace);
                double[] ici = {x0, y0, x1, y1};
                x0 = avant[0]; y0 = avant[1]; x1 = avant[2]; y1 = avant[3];
                masques.push(new Object[]{pose.masque, cadre});
                cadreMasque = ici;
                defs.append("<clipPath id=\"i").append(++ids).append("\">").append(trace).append("</clipPath>");
                corps.append("<g clip-path=\"url(#i").append(ids).append(")\">");
                continue;
            }
            double[] teinte = pose.c;
            Integer zone = pose.nom == null || couleurs == null ? null : zones.get(pose.nom);
            if (zone != null && zone > 0 && zone <= couleurs.length && couleurs[zone - 1] >= 0) {
                int rvb = couleurs[zone - 1];
                teinte = new double[]{0, 0, 0, pose.c[3], rvb >> 16 & 255, rvb >> 8 & 255, rvb & 255, pose.c[7]};
            }
            boolean groupe = masque == null && (pose.melange > 0 || !pose.filtres.isEmpty());
            if (groupe) ouvrir(pose);
            poser(pose.id, matrice, teinter(c, teinte), niveau + 1, masque);
            if (groupe) corps.append("</g>");
        }
        while (!masques.isEmpty()) fermer(masques);
    }

    private void fermer(Deque<Object[]> masques) {
        cadreMasque = (double[]) masques.pop()[1];
        corps.append("</g>");
    }

    private void placer(int type, Lecteur l, TreeMap<Integer, Pose> poses) {
        if (type == 4) {
            Pose pose = new Pose();
            pose.id = l.u16();
            int rang = l.u16();
            pose.m = l.matrice();
            if (l.p < l.fin) pose.c = l.teinte(false);
            poses.put(rang, pose);
            return;
        }
        int f = l.u8(), g = type == 70 ? l.u8() : 0, rang = l.u16();
        if ((g & 8) != 0) l.texte();
        Pose avant = poses.get(rang), pose = new Pose();
        if ((f & 1) != 0 && avant != null) {
            pose.id = avant.id; pose.m = avant.m; pose.c = avant.c; pose.nom = avant.nom;
            pose.masque = avant.masque; pose.melange = avant.melange; pose.filtres = avant.filtres;
        }
        if ((f & 2) != 0) pose.id = l.u16();
        if ((f & 4) != 0) pose.m = l.matrice();
        if ((f & 8) != 0) pose.c = l.teinte(true);
        if ((f & 16) != 0) l.u16();
        if ((f & 32) != 0) pose.nom = l.texte();
        if ((f & 64) != 0) pose.masque = l.u16();
        if ((g & 1) != 0) pose.filtres = filtres(l);
        if ((g & 2) != 0) pose.melange = l.u8();
        if ((g & 32) != 0 && l.u8() == 0) poses.remove(rang);
        else poses.put(rang, pose);
    }

    /** Couleurs d'un personnage : le calque appelle applyColor(calque nomme, zone). */
    private static void zones(Lecteur l, Map<String, Integer> zones) {
        List<Object> pile = new ArrayList<>();
        String[] mots = {};
        while (l.p < l.fin) {
            int code = l.u8();
            if (code < 128) {
                if (code == 0x52 && pile.size() > 4 && "applyColor".equals(pile.get(pile.size() - 1)) && pile.get(pile.size() - 4) instanceof String nom
                        && pile.get(pile.size() - 5) instanceof Integer zone) zones.put(nom, zone);
                if (code == 0x52) pile.clear();
                continue;
            }
            int longueur = l.u16();
            Lecteur a = new Lecteur(l.d, l.p, Math.min(l.fin, l.p + longueur));
            l.p = a.fin;
            if (code == 0x88) {
                mots = new String[a.u16()];
                for (int i = 0; i < mots.length; i++) mots[i] = a.texte();
            } else if (code == 0x96) while (a.p < a.fin) switch (a.u8()) {
                case 0 -> pile.add(a.texte());
                case 1 -> { a.p += 4; pile.add(0.0); }
                case 4, 5 -> { a.p++; pile.add(0.0); }
                case 6 -> { a.p += 8; pile.add(0.0); }
                case 7 -> pile.add(a.s32());
                case 8 -> pile.add(mots[a.u8()]);
                case 9 -> pile.add(mots[a.u16()]);
                default -> pile.add(0.0);
            }
        }
    }

    private void poser(int id, double[] m, double[] c, int niveau, StringBuilder masque) throws IOException {
        Bloc b = dessins.get(id);
        if (b == null) return;
        if (niveau > MAX_NIVEAUX || ++nombre > MAX_DESSINS || corps.length() + defs.length() > MAX_SVG) throw new IOException("dessin trop grand");
        switch (b.type) {
            case 39 -> film(b.debut + 4, b.fin, m, c, niveau, masque);
            case 34 -> { // bouton : son etat de repos
                Lecteur l = new Lecteur(d, b.debut + 5, b.fin);
                for (int f = l.u8(); f != 0; f = l.u8()) {
                    int dessin = l.u16();
                    l.u16();
                    double[] matrice = l.matrice(), teinte = l.teinte(true);
                    if ((f & 16) != 0) filtres(l);
                    if ((f & 32) != 0) l.u8();
                    if ((f & 1) != 0) poser(dessin, produit(m, matrice), teinter(c, teinte), niveau + 1, masque);
                }
            }
            case 2, 22, 32, 83, 46, 84 -> tracer(id, b, m, c, masque);
            default -> { }
        }
    }

    // endregion

    // region Formes

    private void tracer(int id, Bloc b, double[] m, double[] c, StringBuilder masque) throws IOException {
        List<Trace> traces = formes.get(id);
        if (traces == null) formes.put(id, traces = forme(b));
        double echelle = Math.sqrt(Math.abs(m[0] * m[3] - m[1] * m[2]));
        String place = " transform=\"matrix(" + n(m[0]) + " " + n(m[1]) + " " + n(m[2]) + " " + n(m[3]) + " " + n(m[4]) + " " + n(m[5]) + ")\"";
        StringBuilder sortie = new StringBuilder();
        for (Trace t : traces) {
            if (masque != null) {
                if (t.aplat == null) continue;
                cadrer(t.points, m, 0);
                masque.append("<path clip-rule=\"evenodd\"").append(place).append(" d=\"").append(t.d).append("\"/>");
                continue;
            }
            Aplat aplat = t.aplat != null ? t.aplat : t.trait.aplat;
            String couleur = aplat != null ? peinture(aplat, c) : couleur(t.trait.couleur, c, "stroke");
            if (couleur == null) continue;
            if (t.trait == null) {
                cadrer(t.points, m, 0);
                sortie.append("<path fill-rule=\"evenodd\" ").append(couleur);
            } else {
                // Flash ne trace jamais plus fin qu'un pixel : ici, un centieme du dessin.
                double large = Math.max(t.trait.epaisseur, echelle > 0 ? taille / 100 / echelle : 0);
                cadrer(t.points, m, large * echelle / 2);
                sortie.append("<path fill=\"none\" ").append(aplat != null ? couleur.replace("fill", "stroke") : couleur).append(" stroke-width=\"").append(n(large))
                        .append("\" stroke-linecap=\"").append(new String[]{"round", "butt", "square", "round"}[t.trait.bouts])
                        .append("\" stroke-linejoin=\"").append(new String[]{"round", "bevel", "miter", "round"}[t.trait.joints]).append('"');
                if (t.trait.joints == 2) sortie.append(" stroke-miterlimit=\"").append(n(Math.max(1, t.trait.pointe))).append('"');
            }
            sortie.append(" d=\"").append(t.d).append("\"/>");
        }
        if (!sortie.isEmpty()) corps.append("<g").append(place).append('>').append(sortie).append("</g>");
    }

    private void cadrer(double[] points, double[] m, double marge) {
        double[] k = cadreMasque;
        double ax = Double.MAX_VALUE, ay = ax, bx = -ax, by = -ax;
        for (int i = 0; i < points.length; i += 2) {
            double x = points[i] * m[0] + points[i + 1] * m[2] + m[4], y = points[i] * m[1] + points[i + 1] * m[3] + m[5];
            ax = Math.min(ax, x); bx = Math.max(bx, x); ay = Math.min(ay, y); by = Math.max(by, y);
        }
        ax -= marge; ay -= marge; bx += marge; by += marge;
        if (k != null) { ax = Math.max(ax, k[0]); ay = Math.max(ay, k[1]); bx = Math.min(bx, k[2]); by = Math.min(by, k[3]); }
        if (ax > bx || ay > by) return;
        x0 = Math.min(x0, ax); y0 = Math.min(y0, ay); x1 = Math.max(x1, bx); y1 = Math.max(y1, by);
    }

    /** Un cote de forme : depart, controle, arrivee. */
    private record Cote(int x0, int y0, int cx, int cy, int x1, int y1, boolean courbe) {
        Cote inverse() { return new Cote(x1, y1, cx, cy, x0, y0, courbe); }
    }

    private List<Trace> forme(Bloc b) {
        Lecteur l = new Lecteur(d, b.debut + 2, b.fin);
        boolean morph = b.type == 46 || b.type == 84;
        int version = switch (b.type) { case 2 -> 1; case 22 -> 2; case 32, 46 -> 3; default -> 4; };
        l.rect();
        if (morph) l.rect();
        if (version == 4) {
            l.rect();
            if (morph) l.rect();
            l.u8();
        }
        if (morph) l.s32(); // une forme qui se transforme : son point de depart
        List<Trace> traces = new ArrayList<>();
        List<Aplat> aplats = aplats(l, version, morph);
        List<Trait> traits = traits(l, version, morph);
        int bitsAplat = l.bits(4), bitsTrait = l.bits(4), x = 0, y = 0, gauche = 0, droite = 0, trait = 0;
        Map<Integer, List<Cote>> pleins = new TreeMap<>(), lignes = new TreeMap<>();
        while (true) {
            if (l.bits(1) == 0) {
                int f = l.bits(5);
                if (f == 0) break;
                if ((f & 1) != 0) { int n = l.bits(5); x = l.sb(n); y = l.sb(n); }
                if ((f & 2) != 0) gauche = l.bits(bitsAplat);
                if ((f & 4) != 0) droite = l.bits(bitsAplat);
                if ((f & 8) != 0) trait = l.bits(bitsTrait);
                if ((f & 16) != 0) {
                    vider(traces, aplats, traits, pleins, lignes);
                    aplats = aplats(l, version, false);
                    traits = traits(l, version, false);
                    bitsAplat = l.bits(4);
                    bitsTrait = l.bits(4);
                }
                continue;
            }
            boolean droit = l.bits(1) == 1;
            int n = l.bits(4) + 2, cx = x, cy = y, nx, ny;
            if (droit) {
                boolean deux = l.bits(1) == 1, vertical = !deux && l.bits(1) == 1;
                nx = x + (deux || !vertical ? l.sb(n) : 0);
                ny = y + (deux || vertical ? l.sb(n) : 0);
            } else {
                cx = x + l.sb(n); cy = y + l.sb(n);
                nx = cx + l.sb(n); ny = cy + l.sb(n);
            }
            Cote cote = new Cote(x, y, cx, cy, nx, ny, !droit);
            if (gauche != droite) {
                if (droite > 0) pleins.computeIfAbsent(droite, k -> new ArrayList<>()).add(cote);
                if (gauche > 0) pleins.computeIfAbsent(gauche, k -> new ArrayList<>()).add(cote.inverse());
            }
            if (trait > 0) lignes.computeIfAbsent(trait, k -> new ArrayList<>()).add(cote);
            x = nx;
            y = ny;
        }
        vider(traces, aplats, traits, pleins, lignes);
        return traces;
    }

    private static void vider(List<Trace> traces, List<Aplat> aplats, List<Trait> traits, Map<Integer, List<Cote>> pleins, Map<Integer, List<Cote>> lignes) {
        pleins.forEach((i, cotes) -> { if (i <= aplats.size()) traces.add(trace(aplats.get(i - 1), null, boucler(cotes))); });
        lignes.forEach((i, cotes) -> { if (i <= traits.size()) traces.add(trace(null, traits.get(i - 1), cotes)); });
        pleins.clear();
        lignes.clear();
    }

    /** Remet bout a bout les cotes d'un aplat. */
    private static List<Cote> boucler(List<Cote> cotes) {
        Map<Long, ArrayDeque<Integer>> departs = new HashMap<>();
        for (int i = 0; i < cotes.size(); i++) departs.computeIfAbsent(cle(cotes.get(i).x0, cotes.get(i).y0), k -> new ArrayDeque<>()).add(i);
        boolean[] pris = new boolean[cotes.size()];
        List<Cote> suite = new ArrayList<>();
        for (int i = 0; i < pris.length; i++) for (Integer j = i; j != null && !pris[j]; ) {
            Cote cote = cotes.get(j);
            pris[j] = true;
            suite.add(cote);
            ArrayDeque<Integer> file = departs.get(cle(cote.x1, cote.y1));
            while (file != null && !file.isEmpty() && pris[file.peek()]) file.poll();
            j = file == null ? null : file.poll();
        }
        return suite;
    }

    private static long cle(int x, int y) { return (long) x << 32 | y & 0xffffffffL; }

    private static Trace trace(Aplat aplat, Trait trait, List<Cote> cotes) {
        StringBuilder s = new StringBuilder();
        double[] points = new double[cotes.size() * 8];
        int k = 0, x = 0, y = 0, dx = 0, dy = 0;
        boolean ouvert = false;
        for (Cote c : cotes) {
            if (!ouvert || c.x0 != x || c.y0 != y) {
                s.append('M').append(c.x0).append(' ').append(c.y0);
                dx = c.x0;
                dy = c.y0;
                ouvert = true;
            }
            if (c.courbe) s.append('q').append(c.cx - c.x0).append(' ').append(c.cy - c.y0).append(' ').append(c.x1 - c.x0).append(' ').append(c.y1 - c.y0);
            else s.append('l').append(c.x1 - c.x0).append(' ').append(c.y1 - c.y0);
            x = c.x1;
            y = c.y1;
            if (x == dx && y == dy) { s.append('z'); ouvert = false; }
            // Points du bord pour le cadre : une courbe est echantillonnee.
            for (double t : new double[]{0, .33, .67, 1}) {
                points[k++] = c.courbe ? (1 - t) * (1 - t) * c.x0 + 2 * t * (1 - t) * c.cx + t * t * c.x1 : c.x0 + t * (c.x1 - c.x0);
                points[k++] = c.courbe ? (1 - t) * (1 - t) * c.y0 + 2 * t * (1 - t) * c.cy + t * t * c.y1 : c.y0 + t * (c.y1 - c.y0);
            }
        }
        return new Trace(aplat, trait, s.toString(), points);
    }

    private static List<Aplat> aplats(Lecteur l, int version, boolean morph) {
        l.aligner();
        int n = l.u8();
        if (n == 255 && version > 1) n = l.u16();
        List<Aplat> liste = new ArrayList<>();
        for (; n > 0; n--) liste.add(aplat(l, version, morph));
        return liste;
    }

    private static Aplat aplat(Lecteur l, int version, boolean morph) {
        boolean alpha = version > 2;
        int genre = l.u8();
        if (genre == 0) {
            int[] couleur = l.couleur(alpha);
            if (morph) l.couleur(true);
            return new Aplat(0, couleur, null, null, null, 0, 0, 0);
        }
        if (genre >= 0x40 && genre <= 0x43) {
            int image = l.u16();
            double[] m = l.matrice();
            if (morph) l.matrice();
            return new Aplat(genre, null, m, null, null, 0, 0, image);
        }
        if (genre != 0x10 && genre != 0x12 && genre != 0x13) throw new IllegalArgumentException("aplat inconnu " + genre);
        double[] m = l.matrice();
        if (morph) l.matrice();
        int reglage = l.u8(), n = reglage & 15;
        int[] ratios = new int[n];
        int[][] couleurs = new int[n][];
        for (int i = 0; i < n; i++) {
            ratios[i] = l.u8();
            couleurs[i] = l.couleur(alpha);
            if (morph) { l.u8(); l.couleur(true); }
        }
        double foyer = genre == 0x13 ? l.s16() / 256.0 : 0;
        if (morph && genre == 0x13) l.s16();
        return new Aplat(genre, null, m, ratios, couleurs, reglage >> 4, foyer, 0);
    }

    private static List<Trait> traits(Lecteur l, int version, boolean morph) {
        int n = l.u8();
        if (n == 255 && version > 1) n = l.u16();
        List<Trait> liste = new ArrayList<>();
        for (; n > 0; n--) {
            int epaisseur = l.u16(), f = 0, g = 0;
            double pointe = 3;
            if (morph) l.u16();
            if (version == 4) {
                f = l.u8();
                g = l.u8();
                if ((f >> 4 & 3) == 2) pointe = l.u16() / 256.0;
                if ((f & 8) != 0) {
                    liste.add(new Trait(epaisseur, null, aplat(l, version, morph), f >> 6, f >> 4 & 3, pointe));
                    continue;
                }
            }
            int[] couleur = l.couleur(version > 2);
            if (morph) l.couleur(true);
            liste.add(new Trait(epaisseur, couleur, null, f >> 6, f >> 4 & 3, pointe));
        }
        return liste;
    }

    // endregion

    // region Couleurs, images, filtres

    private static double[] produit(double[] a, double[] b) {
        return new double[]{a[0] * b[0] + a[2] * b[1], a[1] * b[0] + a[3] * b[1], a[0] * b[2] + a[2] * b[3], a[1] * b[2] + a[3] * b[3],
                a[0] * b[4] + a[2] * b[5] + a[4], a[1] * b[4] + a[3] * b[5] + a[5]};
    }

    private static double[] teinter(double[] a, double[] b) {
        double[] c = new double[8];
        for (int i = 0; i < 4; i++) { c[i] = a[i] * b[i]; c[i + 4] = a[i] * b[i + 4] + a[i + 4]; }
        return c;
    }

    /** Nul si la couleur est transparente. */
    private static String couleur(int[] rvba, double[] c, String nom) {
        int[] v = new int[4];
        for (int i = 0; i < 4; i++) v[i] = (int) Math.round(Math.max(0, Math.min(255, rvba[i] * c[i] + c[i + 4])));
        if (v[3] == 0) return null;
        return nom + String.format("=\"#%02x%02x%02x\"", v[0], v[1], v[2]) + (v[3] < 255 ? " " + (nom.equals("stop-color") ? "stop" : nom) + "-opacity=\"" + n(v[3] / 255.0) + "\"" : "");
    }

    private String peinture(Aplat a, double[] c) throws IOException {
        if (a.genre == 0) return couleur(a.couleur, c, "fill");
        String place = "matrix(" + n(a.matrice[0]) + " " + n(a.matrice[1]) + " " + n(a.matrice[2]) + " " + n(a.matrice[3]) + " " + n(a.matrice[4]) + " " + n(a.matrice[5]) + ")";
        if (a.genre >= 0x40) {
            String image = image(a.image);
            if (image == null) return null;
            int id = ++ids;
            String filtre = "";
            if (!Arrays.equals(c, BLANC)) {
                filtre = " filter=\"url(#i" + ++ids + ")\"";
                defs.append("<filter id=\"i").append(ids).append("\" x=\"0\" y=\"0\" width=\"1\" height=\"1\" color-interpolation-filters=\"sRGB\"><feColorMatrix values=\"");
                for (int i = 0; i < 4; i++) for (int j = 0; j < 5; j++) defs.append(j == i ? n(c[i]) : j == 4 ? n(c[4 + i] / 255) : "0").append(' ');
                defs.append("\"/></filter>");
            }
            String[] mots = image.split(" ", 3);
            defs.append("<pattern id=\"i").append(id).append("\" patternUnits=\"userSpaceOnUse\" width=\"").append(mots[0]).append("\" height=\"").append(mots[1])
                    .append("\" patternTransform=\"").append(place).append("\"><image width=\"").append(mots[0]).append("\" height=\"").append(mots[1]).append('"')
                    .append(filtre).append(" href=\"").append(mots[2]).append("\"/></pattern>");
            return "fill=\"url(#i" + id + ")\"";
        }
        String genre = a.genre == 0x10 ? "linearGradient" : "radialGradient";
        StringBuilder arrets = new StringBuilder();
        boolean visible = false;
        for (int i = 0; i < a.ratios.length; i++) {
            String couleur = couleur(a.couleurs[i], c, "stop-color");
            visible |= couleur != null;
            arrets.append("<stop offset=\"").append(n(a.ratios[i] / 255.0)).append("\" ").append(couleur != null ? couleur
                    : couleur(new int[]{a.couleurs[i][0], a.couleurs[i][1], a.couleurs[i][2], 255}, new double[]{c[0], c[1], c[2], 1, c[4], c[5], c[6], 0}, "stop-color") + " stop-opacity=\"0\"").append("/>");
        }
        if (!visible) return null;
        defs.append('<').append(genre).append(" id=\"i").append(++ids).append("\" gradientUnits=\"userSpaceOnUse\" ")
                .append(a.genre == 0x10 ? "x1=\"-16384\" x2=\"16384\"" : "cx=\"0\" cy=\"0\" r=\"16384\"" + (a.foyer != 0 ? " fx=\"" + n(a.foyer * 16384) + "\" fy=\"0\"" : ""))
                .append(" gradientTransform=\"").append(place).append('"')
                .append((a.reglage >> 2) == 1 ? " spreadMethod=\"reflect\"" : (a.reglage >> 2) == 2 ? " spreadMethod=\"repeat\"" : "")
                .append((a.reglage & 3) == 1 ? " color-interpolation=\"linearRGB\"" : "").append('>').append(arrets).append("</").append(genre).append('>');
        return "fill=\"url(#i" + ids + ")\"";
    }

    /** « largeur hauteur data:... » ; nul si le fichier ne contient pas cette image. */
    private String image(int id) throws IOException {
        if (images.containsKey(id)) return images.get(id);
        Bloc b = dessins.get(id);
        String texte = null;
        if (b != null && (b.type == 20 || b.type == 36)) {
            Lecteur l = new Lecteur(d, b.debut + 2, b.fin);
            int format = l.u8(), large = l.u16(), haut = l.u16(), couleurs = format == 3 ? l.u8() + 1 : 0, o = b.type == 36 ? 4 : 3;
            verifier(large, haut);
            byte[] z = new InflaterInputStream(new ByteArrayInputStream(d, l.p, b.fin - l.p)).readNBytes(large * haut * 4 + haut * 4 + 2048);
            int[] pixels = new int[large * haut];
            int pas = format == 3 ? large + 3 & ~3 : format == 4 ? large * 2 + 3 & ~3 : large * 4;
            for (int y = 0; y < haut; y++) for (int x = 0; x < large; x++) {
                int p = couleurs * o + y * pas, i = y * large + x;
                if (format == 3) {
                    p = (z[p + x] & 255) * o;
                    pixels[i] = (o == 4 ? z[p + 3] << 24 : 0xff000000) | (z[p] & 255) << 16 | (z[p + 1] & 255) << 8 | z[p + 2] & 255;
                } else if (format == 4) {
                    int v = (z[p + 2 * x] & 255) << 8 | z[p + 2 * x + 1] & 255;
                    pixels[i] = 0xff000000 | (v >> 10 & 31) * 255 / 31 << 16 | (v >> 5 & 31) * 255 / 31 << 8 | (v & 31) * 255 / 31;
                } else pixels[i] = (o == 4 ? z[p + 4 * x] << 24 : 0xff000000) | (z[p + 4 * x + 1] & 255) << 16 | (z[p + 4 * x + 2] & 255) << 8 | z[p + 4 * x + 3] & 255;
            }
            texte = png(pixels, large, haut, o == 4);
        } else if (b != null && (b.type == 6 || b.type == 21 || b.type == 35 || b.type == 90)) {
            Lecteur l = new Lecteur(d, b.debut + 2, b.fin);
            int alpha = b.type == 35 || b.type == 90 ? l.s32() : 0;
            if (b.type == 90) l.u16();
            if (alpha < 0 || alpha > b.fin - l.p) throw new IllegalArgumentException("image abimée");
            int finJpeg = b.type == 35 || b.type == 90 ? l.p + alpha : b.fin;
            String jpeg = new String(d, l.p, finJpeg - l.p, StandardCharsets.ISO_8859_1);
            if (b.type == 6 && tables >= 0) jpeg = images.get(-1) + jpeg;
            // Vieux fichiers : une fin et un debut d'image de trop au milieu.
            if (!jpeg.startsWith("\u0089PNG") && !jpeg.startsWith("GIF")) jpeg = "\u00ff\u00d8" + jpeg.replace("\u00ff\u00d9\u00ff\u00d8", "").replaceFirst("^(\u00ff\u00d8)+", "");
            BufferedImage lue = ImageIO.read(new ByteArrayInputStream(jpeg.getBytes(StandardCharsets.ISO_8859_1)));
            if (lue == null) throw new IOException("image illisible");
            int large = lue.getWidth(), haut = lue.getHeight();
            verifier(large, haut);
            int[] pixels = lue.getRGB(0, 0, large, haut, null, 0, large);
            byte[] voile = finJpeg < b.fin ? new InflaterInputStream(new ByteArrayInputStream(d, finJpeg, b.fin - finJpeg)).readNBytes(large * haut) : new byte[0];
            boolean transparent = voile.length == large * haut;
            if (transparent) for (int i = 0; i < pixels.length; i++) pixels[i] = pixels[i] & 0xffffff | voile[i] << 24;
            texte = png(pixels, large, haut, transparent);
        }
        images.put(id, texte);
        return texte;
    }

    private static void verifier(int large, int haut) {
        if (large < 1 || haut < 1 || (long) large * haut > MAX_PIXELS) throw new IllegalArgumentException("image trop grande");
    }

    /** Pixels ARGB, couleurs deja multipliees par l'alpha si « premultiplie ». */
    private static String png(int[] pixels, int large, int haut, boolean premultiplie) throws IOException {
        byte[] brut = new byte[haut * (large * 4 + 1)];
        for (int y = 0, k = 0, i = 0; y < haut; y++) {
            k++;
            for (int x = 0; x < large; x++, i++) {
                int a = pixels[i] >>> 24;
                for (int d = 16; d >= 0; d -= 8) {
                    int v = pixels[i] >> d & 255;
                    brut[k++] = (byte) (premultiplie && a > 0 ? Math.min(255, v * 255 / a) : v);
                }
                brut[k++] = (byte) a;
            }
        }
        ByteArrayOutputStream z = new ByteArrayOutputStream(), sortie = new ByteArrayOutputStream();
        try (DeflaterOutputStream flux = new DeflaterOutputStream(z)) { flux.write(brut); }
        sortie.writeBytes(new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10});
        morceau(sortie, "IHDR", java.nio.ByteBuffer.allocate(13).putInt(large).putInt(haut).put(new byte[]{8, 6, 0, 0, 0}).array());
        morceau(sortie, "IDAT", z.toByteArray());
        morceau(sortie, "IEND", new byte[0]);
        return large + " " + haut + " data:image/png;base64," + Base64.getEncoder().encodeToString(sortie.toByteArray());
    }

    private static void morceau(ByteArrayOutputStream sortie, String nom, byte[] contenu) {
        byte[] type = nom.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(type);
        crc.update(contenu);
        sortie.writeBytes(java.nio.ByteBuffer.allocate(4).putInt(contenu.length).array());
        sortie.writeBytes(type);
        sortie.writeBytes(contenu);
        sortie.writeBytes(java.nio.ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }

    /** Genre, puis valeurs : 1 flou, 0 ombre, 2 halo, 6 matrice de couleurs. Les autres sont lus et laisses de cote. */
    private static List<Object[]> filtres(Lecteur l) {
        List<Object[]> liste = new ArrayList<>();
        for (int n = l.u8(); n > 0; n--) {
            int genre = l.u8();
            if (genre == 1) { double x = l.s32() / 65536.0, y = l.s32() / 65536.0; l.u8(); liste.add(new Object[]{1, x, y}); }
            else if (genre == 0 || genre == 2) {
                int[] couleur = l.couleur(true);
                double x = l.s32() / 65536.0, y = l.s32() / 65536.0, angle = 0, distance = 0;
                if (genre == 0) { angle = l.s32() / 65536.0; distance = l.s32() / 65536.0; }
                double force = l.s16() / 256.0;
                int f = l.u8();
                liste.add(new Object[]{genre, x, y, couleur, distance * Math.cos(angle), distance * Math.sin(angle), force, f});
            } else if (genre == 6) {
                StringBuilder valeurs = new StringBuilder();
                for (int i = 0; i < 20; i++) valeurs.append(n(Float.intBitsToFloat(l.s32()) / (i % 5 == 4 ? 255 : 1))).append(' ');
                liste.add(new Object[]{6, valeurs.toString()});
            } else if (genre == 3) l.p += 27;
            else if (genre == 4 || genre == 7) { int k = l.u8(); l.p += k * 5 + 19; }
            else throw new IllegalArgumentException("filtre inconnu " + genre);
        }
        return liste;
    }

    private static final String[] MELANGES = {"", "", "", "multiply", "screen", "lighten", "darken", "difference", "plus-lighter", "", "", "", "", "overlay", "hard-light"};

    private void ouvrir(Pose pose) {
        corps.append("<g");
        String melange = pose.melange < MELANGES.length ? MELANGES[pose.melange] : "";
        if (!melange.isEmpty()) corps.append(" style=\"mix-blend-mode:").append(melange).append('"');
        if (!pose.filtres.isEmpty()) {
            corps.append(" filter=\"url(#i").append(++ids).append(")\"");
            defs.append("<filter id=\"i").append(ids).append("\" x=\"-.4\" y=\"-.4\" width=\"1.8\" height=\"1.8\" color-interpolation-filters=\"sRGB\">");
            String source = "SourceGraphic";
            int k = 0;
            for (Object[] f : pose.filtres) {
                String sortie = "r" + ++k;
                if ((int) f[0] == 6) defs.append("<feColorMatrix in=\"").append(source).append("\" values=\"").append(f[1]).append("\" result=\"").append(sortie).append("\"/>");
                else {
                    String flou = "stdDeviation=\"" + n((double) f[1] * 20 / 3) + " " + n((double) f[2] * 20 / 3) + "\"";
                    if ((int) f[0] == 1) defs.append("<feGaussianBlur in=\"").append(source).append("\" ").append(flou).append(" result=\"").append(sortie).append("\"/>");
                    else {
                        int[] c = (int[]) f[3];
                        boolean dedans = ((int) f[7] & 128) != 0, seul = ((int) f[7] & 64) != 0;
                        defs.append("<feGaussianBlur in=\"").append(source).append("\" ").append(flou).append("/><feOffset dx=\"").append(n((double) f[4] * 20)).append("\" dy=\"").append(n((double) f[5] * 20))
                                .append("\"/><feColorMatrix values=\"0 0 0 0 ").append(n(c[0] / 255.0)).append(" 0 0 0 0 ").append(n(c[1] / 255.0)).append(" 0 0 0 0 ").append(n(c[2] / 255.0))
                                .append(dedans ? " 0 0 0 " + n(-(double) f[6] * c[3] / 255) + " " + n((double) f[6] * c[3] / 255) : " 0 0 0 " + n((double) f[6] * c[3] / 255) + " 0").append("\" result=\"h\"/>");
                        if (dedans) defs.append("<feComposite in=\"h\" in2=\"").append(source).append("\" operator=\"").append(seul ? "in" : "atop").append("\" result=\"").append(sortie).append("\"/>");
                        else defs.append("<feComposite in=\"").append(source).append("\" in2=\"h\" operator=\"").append(seul ? "out" : "over").append("\" result=\"").append(sortie).append("\"/>");
                    }
                }
                source = sortie;
            }
            defs.append("</filter>");
        }
        corps.append('>');
    }

    /** Nombre court, sans exposant. */
    private static String n(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "0";
        if (v == Math.rint(v) && Math.abs(v) < 1e9) return Long.toString((long) v);
        double a = Math.abs(v), k = a >= 100 ? 10 : a >= 1 ? 1e3 : 1e6;
        String s = new java.math.BigDecimal(Math.rint(v * k) / k).setScale(6, java.math.RoundingMode.HALF_EVEN).stripTrailingZeros().toPlainString();
        return s;
    }

    // endregion
}
