package org.starloco.locos.menu;

import org.starloco.locos.fight.spells.Spell;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.ObjectTemplate;

import java.util.*;
import java.util.stream.Collectors;

/** Effets et conditions d'un modele d'objet, en francais. Ce qui n'est pas connu ici n'est pas affiche, sauf une mention. */
public final class Effets {
    private static final Map<Integer, String> STATS = new HashMap<>(), DEGATS = new HashMap<>(), TEXTES = new HashMap<>(), SORTS = new HashMap<>();

    static {
        // « # » : valeur ; signe compris.
        lire(STATS, "78 +# PM;101 -# PA;110 +# points de vie;111 +# PA;112 +# dommages;115 +# coups critiques;116 -# portée;117 +# portée;"
                + "118 +# Force;119 +# Agilité;120 +# PA;121 +# dommages;122 +# échecs critiques;123 +# Chance;124 +# Sagesse;125 +# Vitalité;"
                + "126 +# Intelligence;127 -# PM;128 +# PM;138 +# % de dommages;139 +# énergie;142 +# dommages physiques;145 -# dommages;"
                + "152 -# Chance;153 -# Vitalité;154 -# Agilité;155 -# Intelligence;156 -# Sagesse;157 -# Force;158 +# pods;159 -# pods;"
                + "160 +# % d'esquive des pertes de PA;161 +# % d'esquive des pertes de PM;162 -# % d'esquive des pertes de PA;"
                + "163 -# % d'esquive des pertes de PM;168 -# PA;169 -# PM;171 -# coups critiques;174 +# initiative;175 -# initiative;"
                + "176 +# prospection;177 -# prospection;178 +# soins;179 -# soins;182 +# invocations;183 +# réduction magique;184 +# réduction physique;"
                + "186 -# % de dommages;187 -# invocations;210 +# % résistance terre;211 +# % résistance eau;212 +# % résistance air;"
                + "213 +# % résistance feu;214 +# % résistance neutre;215 -# % résistance terre;216 -# % résistance eau;217 -# % résistance air;"
                + "218 -# % résistance feu;219 -# % résistance neutre;220 renvoie # dommages;225 +# dommages aux pièges;"
                + "226 +# % de dommages aux pièges;240 +# résistance feu;241 +# résistance neutre;242 +# résistance terre;243 +# résistance eau;"
                + "244 +# résistance air;245 -# résistance feu;246 -# résistance neutre;247 -# résistance terre;248 -# résistance eau;"
                + "249 -# résistance air;250 +# % résistance terre (joueurs);251 +# % résistance eau (joueurs);252 +# % résistance air (joueurs);"
                + "253 +# % résistance feu (joueurs);254 +# % résistance neutre (joueurs);255 -# % résistance terre (joueurs);"
                + "256 -# % résistance eau (joueurs);257 -# % résistance air (joueurs);258 -# % résistance feu (joueurs);"
                + "259 -# % résistance neutre (joueurs);260 +# résistance terre (joueurs);261 +# résistance eau (joueurs);"
                + "262 +# résistance air (joueurs);263 +# résistance feu (joueurs);264 +# résistance neutre (joueurs);"
                + "605 +# points d'expérience;606 +# Sagesse pour toujours;607 +# Force pour toujours;608 +# Chance pour toujours;"
                + "609 +# Agilité pour toujours;610 +# Vitalité pour toujours;611 +# Intelligence pour toujours;613 +# points de sorts;"
                + "612 +# points de caractéristiques;614 +# points d'expérience de métier;812 Résistance : # combats;811 Dure # combats");
        lire(DEGATS, "81 # points de vie rendus;91 # volés à la cible (eau);92 # volés à la cible (terre);93 # volés à la cible (air);"
                + "94 # volés à la cible (feu);95 # volés à la cible (neutre);96 # dommages eau;97 # dommages terre;98 # dommages air;"
                + "99 # dommages feu;100 # dommages neutre;108 # points de vie rendus");
        lire(TEXTES, "600 Ramène au dernier zaap sauvegardé;601 Téléporte;603 Apprend un métier;604 Apprend un sort;615 Fait oublier un métier;"
                + "616 Fait oublier un niveau de sort;700 Change l'élément d'attaque de l'arme;710 Retire aussi une spécialité;724 Donne un titre;"
                + "795 Arme de chasse;983 Ne s'échange pas tout de suite;149 Change l'apparence");
        lire(SORTS, "281 +# portée;282 portée modifiable;283 +# dommages;284 +# soins;285 coûte # PA de moins;286 relance réduite de # tours;"
                + "287 +# % de coups critiques;288 plus besoin de lancer en ligne;289 plus besoin de ligne de vue;290 +# lancers par tour;"
                + "291 +# lancers par cible;292 relance fixée à # tours;293 +# dommages de base;294 -# portée");
    }

    private Effets() {
    }

    private static void lire(Map<Integer, String> cible, String liste) {
        for (String entree : liste.split(";")) {
            int espace = entree.indexOf(' ');
            cible.put(Integer.valueOf(entree.substring(0, espace)), entree.substring(espace + 1));
        }
    }

    private static String valeur(int min, int max) {
        return max > min ? min + " à " + max : String.valueOf(min);
    }

    /** Une stat en clair, ou null si elle n'est pas connue. */
    static String stat(int effet, int min, int max) {
        String texte = STATS.get(effet);
        if (texte == null) return null;
        if (max <= min && min == 1) texte = texte.replace("coups critiques", "coup critique").replace("échecs critiques", "échec critique").replace("invocations", "invocation");
        return texte.replace("#", texte.startsWith("-") && max > min ? min + " à -" + max : valeur(min, max));
    }

    /** Lignes {texte, sorte} : sorte « degats », « bonus », « malus » ou « autre ». */
    static List<List<String>> lire(ObjectTemplate objet) {
        List<List<String>> lignes = new ArrayList<>();
        if (objet.getPACost() > 0) {
            String critique = objet.getTauxCC() > 0 ? ", coup critique 1/" + objet.getTauxCC() + (objet.getBonusCC() > 0 ? " (+" + objet.getBonusCC() + ")" : "") : "";
            String portee = objet.getPOmax() > 1 ? ", portée " + valeur(objet.getPOmin(), objet.getPOmax()) : "";
            lignes.add(List.of(objet.getPACost() + " PA par coup" + portee + critique + (objet.isTwoHanded() ? ", à deux mains" : ""), "arme"));
        }
        lignes.addAll(lire(objet.getStrTemplate()));
        return lignes;
    }

    /** Texte d'un effet du module Objets, « # » a la place de la valeur. */
    public static String gabarit(int effet) {
        return STATS.getOrDefault(effet, DEGATS.get(effet));
    }

    public static List<List<String>> lire(String stats) {
        List<List<String>> lignes = new ArrayList<>();
        boolean autre = false;
        for (String brut : stats.split(",")) {
            String[] mots = brut.split("#", -1);
            if (mots.length < 2) continue;
            int effet = hexa(mots[0]), min = hexa(mots[1]), max = mots.length > 2 ? hexa(mots[2]) : 0, trois = mots.length > 3 ? hexa(mots[3]) : 0;
            if (DEGATS.containsKey(effet)) lignes.add(List.of(DEGATS.get(effet).replace("#", valeur(min, max)), "degats"));
            else if (SORTS.containsKey(effet)) {
                Spell sort = World.world.getSort(min);
                lignes.add(List.of((sort == null ? "Sort n° " + min : MenuCatalog.clean(sort.getName())) + " : " + SORTS.get(effet).replace("#", String.valueOf(trois)).replace(" 1 tours", " 1 tour"), "bonus"));
            } else if (STATS.containsKey(effet)) {
                if (min == 0 && max == 0) min = trois;
                String texte = stat(effet, min, max);
                lignes.add(List.of(texte, effet == Constant.STATS_RESIST || effet == Constant.STATS_TURN ? "autre" : texte.startsWith("-") ? "malus" : "bonus"));
            } else if (TEXTES.containsKey(effet)) lignes.add(List.of(TEXTES.get(effet), "autre"));
            else autre |= effet > 0;
        }
        if (autre) lignes.add(List.of(lignes.isEmpty() ? "Effet spécial" : "Et un effet spécial", "autre"));
        return lignes;
    }

    private static int hexa(String texte) {
        try {
            return texte.isEmpty() ? 0 : Integer.parseInt(texte, 16);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---------- Conditions ----------

    private static final Map<String, String> VALEURS = Map.ofEntries(Map.entry("CS", "Force"), Map.entry("CI", "Intelligence"), Map.entry("CA", "Agilité"),
            Map.entry("CV", "Vitalité"), Map.entry("CC", "Chance"), Map.entry("CW", "Sagesse"), Map.entry("CM", "PM"), Map.entry("CP", "PA"),
            Map.entry("Cs", "Force de base"), Map.entry("Ci", "Intelligence de base"), Map.entry("Ca", "Agilité de base"), Map.entry("Cv", "Vitalité de base"),
            Map.entry("Cc", "Chance de base"), Map.entry("Cw", "Sagesse de base"), Map.entry("PL", "Niveau"), Map.entry("PK", "Kamas"),
            Map.entry("PP", "Grade d'alignement"), Map.entry("Pa", "Niveau d'alignement"), Map.entry("PW", "Pods"));

    /** Une phrase par condition a remplir. */
    static List<String> conditions(String texte) {
        if (texte == null || texte.isBlank()) return List.of();
        List<String> lignes = new ArrayList<>();
        for (String groupe : texte.split("&(?![^(]*\\))")) {
            String ligne = Arrays.stream(groupe.replaceAll("[()]", "").split("\\|")).map(choix -> Arrays.stream(choix.split("&"))
                    .map(Effets::condition).filter(mot -> !mot.isEmpty()).distinct().collect(Collectors.joining(" et ")))
                    .filter(mot -> !mot.isEmpty()).distinct().collect(Collectors.joining(" ou "));
            if (!ligne.isEmpty() && !lignes.contains(ligne)) lignes.add(ligne);
        }
        return lignes;
    }

    private static String condition(String texte) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([A-Za-z]+)([<>=!~])(.*)").matcher(texte.trim());
        if (!m.matches()) return "";
        String cle = m.group(1), signe = m.group(2), valeur = m.group(3).trim();
        int nombre = valeur.matches("-?\\d{1,9}") ? Integer.parseInt(valeur) : Integer.MIN_VALUE;
        boolean non = signe.equals("!");
        if (VALEURS.containsKey(cle) && nombre != Integer.MIN_VALUE)
            return VALEURS.get(cle) + switch (signe) {
                case ">" -> " " + (nombre + 1L) + " ou plus";
                case "<" -> " " + (nombre - 1L) + " ou moins";
                case "!" -> " différent de " + nombre;
                default -> " " + nombre;
            };
        String[] mots = valeur.split(",");
        int premier = mots[0].matches("\\d{1,9}") ? Integer.parseInt(mots[0]) : -1;
        switch (cle) {
            case "PO": {
                ObjectTemplate objet = World.world.getObjTemplate(premier);
                String nom = objet == null ? "l'objet n° " + valeur : "« " + MenuCatalog.clean(objet.getName()) + " »";
                return (non ? "Ne pas avoir " : "Avoir ") + nom;
            }
            case "PJ":
            case "Pj": {
                String metier = Encyclopedie.metier(premier);
                int niveau = mots.length > 1 && mots[1].matches("\\d{1,3}") ? Integer.parseInt(mots[1]) + (signe.equals(">") ? 1 : 0) : 0;
                return metier.isEmpty() ? "" : "Métier " + metier + (niveau > 1 ? " niveau " + niveau : "");
            }
            case "Ps":
                return (non ? "Ne pas être " : "Être ") + switch (premier) {
                    case 1 -> "Bontarien";
                    case 2 -> "Brâkmarien";
                    case 3 -> "Mercenaire";
                    default -> "neutre";
                };
            case "PG":
                return "Classe " + (non ? "autre que " : "") + MenuActions.className(premier);
            case "PS":
                return premier == 1 ? "Personnage féminin" : "Personnage masculin";
            case "PB":
                return (non ? "Pas dans cette zone : " : "Dans la zone : ") + zone(premier);
            case "PN":
                return "Réservé à " + valeur;
            case "BI":
                return "Ne s'équipe pas";
            case "PX":
                return "Réservé aux maîtres du jeu";
            case "PR":
                return premier == 1 ? "Être marié" : "Ne pas être marié";
            case "PZ":
            case "Sc":
                return "";
            default:
                return "Une condition particulière (quête, alignement ou lieu)";
        }
    }

    private static String zone(int id) {
        return World.world.getSubArea(id) == null ? "n° " + id : MenuCatalog.clean(World.world.getSubArea(id).getName());
    }
}
