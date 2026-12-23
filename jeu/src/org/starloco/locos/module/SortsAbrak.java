package org.starloco.locos.module;

import java.util.HashMap;
import java.util.Map;

/**
 * Sorts de classe reequilibres comme Abrak : remplacement en memoire, au chargement, des textes de la table
 * « sorts » (jamais modifiee). Un niveau n'est remplace que si le texte en base est exactement celui d'origine :
 * un sort retouche a la main reste tel quel. Genere depuis abrak-contenu/sortie/sorts-classe(-annuler).sql.
 */
public final class SortsAbrak {
    /** cle = id * 10 + niveau ; valeur = { texte d'origine, texte Abrak } */
    private static final Map<Integer, String[]> NIVEAUX = new HashMap<>();

    private SortsAbrak() {
    }

    private static void put(int sort, int niveau, String origine, String abrak) {
        NIVEAUX.put(sort * 10 + niveau, new String[]{origine, abrak});
    }

    static {
        // Glyphe d'Aveuglement, niveau 1
        put(12, 1,
                "401;1505;1;3;3;0,-1, 3, 0, 4, 0, 100, true, false, true, false, 0, 1, 0, 0, Cc,-1,18; 19; 3; 1; 41, 54, false",
                "401;1505;1;3;1;0,-1, 3, 0, 4, 0, 100, true, false, true, false, 0, 1, 0, 0, Cc,-1,18; 19; 3; 1; 41, 54, false");
        // Corruption (59) laisse d'origine : en coup critique la version Abrak annulait « passe son tour » (duree 0).
        // Devouement, niveau 1
        put(89, 1,
                "111;1;-1;-1;2;0;0d0+1|101;2;-1;-1;0;0;0d0+2|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 6, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 5, XcPaPaPa,-1,18; 19; 3; 1; 41, 42, false",
                "111;1;-1;-1;2;0;0d0+1|101;2;-1;-1;1;0;0d0+2|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 6, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 5, XcPaPaPa,-1,18; 19; 3; 1; 41, 42, false");
        // Devouement, niveau 2
        put(89, 2,
                "111;1;-1;-1;2;0;0d0+1|101;2;-1;-1;0;0;0d0+2|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 5, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 4, XcPaPaPa,-1,18; 19; 3; 1; 41, 42, false",
                "111;1;-1;-1;2;0;0d0+1|101;2;-1;-1;1;0;0d0+2|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 5, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 4, XcPaPaPa,-1,18; 19; 3; 1; 41, 42, false");
        // Devouement, niveau 3
        put(89, 3,
                "111;1;2;-1;2;0;1d2+0|101;2;-1;-1;0;0;0d0+2|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 4, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 4, XcPaPaPa,-1,18; 19; 3; 1; 41, 42, false",
                "111;1;2;-1;2;0;1d2+0|101;2;-1;-1;1;0;0d0+2|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 4, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 4, XcPaPaPa,-1,18; 19; 3; 1; 41, 42, false");
        // Devouement, niveau 4
        put(89, 4,
                "111;1;2;-1;2;0;1d2+0|101;2;-1;-1;0;0;0d0+2|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 3, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 4, XcPaPaPa,-1,18; 19; 3; 1; 41, 42, false",
                "111;1;2;-1;2;0;1d2+0|101;2;-1;-1;1;0;0d0+2|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 3, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 4, XcPaPaPa,-1,18; 19; 3; 1; 41, 42, false");
        // Devouement, niveau 5
        put(89, 5,
                "111;2;-1;-1;2;0;0d0+2|101;3;-1;-1;0;0;0d0+3|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 2, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 3, XcPaPaPa,-1,18; 19; 3; 1; 41, 42, false",
                "111;2;-1;-1;2;0;0d0+2|101;3;-1;-1;1;0;0d0+3|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 2, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 3, XcPaPaPa,-1,18; 19; 3; 1; 41, 42, false");
        // Devouement, niveau 6
        put(89, 6,
                "111;2;-1;-1;2;0;0d0+2|101;2;-1;-1;0;0;0d0+2|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 2, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 3, XdPaPaPa,-1,18; 19; 3; 1; 41, 142, false",
                "111;2;-1;-1;2;0;0d0+2|101;2;-1;-1;1;0;0d0+2|666;-1;-1;-1;0;90|120;1;-1;-1;0;10;0d0+1,-1, 2, 0, 0, 0, 100, false, true, false, false, 0, 0, 0, 3, XdPaPaPa,-1,18; 19; 3; 1; 41, 142, false");
        // Roue de la Fortune, niveau 1
        put(106, 1,
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;2;0;0d0+200, 6, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 5, PaPaPa,-1,18; 19; 3; 1; 41, 36, false",
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;3;0;0d0+200, 6, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 5, PaPaPa,-1,18; 19; 3; 1; 41, 36, false");
        // Roue de la Fortune, niveau 2
        put(106, 2,
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;2;0;0d0+200, 5, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 5, PaPaPa,-1,18; 19; 3; 1; 41, 36, false",
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;3;0;0d0+200, 5, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 5, PaPaPa,-1,18; 19; 3; 1; 41, 36, false");
        // Roue de la Fortune, niveau 3
        put(106, 3,
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;2;0;0d0+200, 4, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 5, PaPaPa,-1,18; 19; 3; 1; 41, 36, false",
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;3;0;0d0+200, 4, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 5, PaPaPa,-1,18; 19; 3; 1; 41, 36, false");
        // Roue de la Fortune, niveau 4
        put(106, 4,
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;2;0;0d0+200, 3, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 5, PaPaPa,-1,18; 19; 3; 1; 41, 36, false",
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;3;0;0d0+200, 3, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 5, PaPaPa,-1,18; 19; 3; 1; 41, 36, false");
        // Roue de la Fortune, niveau 5
        put(106, 5,
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;2;0;0d0+200, 2, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 4, PaPaPa,-1,18; 19; 3; 1; 41, 36, false",
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;3;0;0d0+200, 2, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 5, PaPaPa,-1,18; 19; 3; 1; 41, 36, false");
        // Roue de la Fortune, niveau 6
        put(106, 6,
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;2;0;0d0+200, 2, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 4, PaPaPa,-1,18; 19; 3; 1; 41, 136, false",
                "138;100;-1;-1;2;0;0d0+100|89;1;5;-1;0;0;1d5+0,138;200;-1;-1;3;0;0d0+200, 2, 0, 1, 50, 100, false, false, false, false, 0, 0, 0, 4, PaPaPa,-1,18; 19; 3; 1; 41, 136, false");
        // Mot de Silence, niveau 1
        put(138, 1,
                "101;3;-1;-1;1;0;0d0+3,101;4;-1;-1;1;0;0d0+4, 6, 0, 1, 50, 100, false, true, false, false, 0, 0, 0, 3, CcCc,-1,18; 19; 3; 1; 41, 80, false",
                "101;3;-1;-1;0;0;0d0+3|101;3;-1;-1;1;0;0d0+3,101;4;-1;-1;0;0;0d0+4|101;4;-1;-1;1;0;0d0+4, 6, 0, 1, 50, 100, false, true, false, false, 0, 0, 0, 3, CcCcCcCc,-1,18; 19; 3; 1; 41, 80, false");
        // Mot de Silence, niveau 2
        put(138, 2,
                "101;3;-1;-1;1;0;0d0+3,101;4;-1;-1;1;0;0d0+4, 5, 0, 1, 50, 100, false, true, false, false, 0, 0, 0, 3, CcCc,-1,18; 19; 3; 1; 41, 80, false",
                "101;3;-1;-1;1;0;0d0+3|101;3;-1;-1;0;0;0d0+3,101;4;-1;-1;0;0;0d0+4|101;4;-1;-1;1;0;0d0+4, 5, 0, 1, 50, 100, false, true, false, false, 0, 0, 0, 3, CcCcCcCc,-1,18; 19; 3; 1; 41, 80, false");
        // Mot de Silence, niveau 3
        put(138, 3,
                "101;4;-1;-1;1;0;0d0+4,101;5;-1;-1;1;0;0d0+5, 5, 0, 1, 50, 100, false, true, false, false, 0, 0, 0, 3, CcCc,-1,18; 19; 3; 1; 41, 80, false",
                "101;4;-1;-1;1;0;0d0+4|101;4;-1;-1;0;0;0d0+4,101;5;-1;-1;0;0;0d0+5|101;5;-1;-1;1;0;0d0+5, 5, 0, 1, 50, 100, false, true, false, false, 0, 0, 0, 3, CcCcCcCc,-1,18; 19; 3; 1; 41, 80, false");
        // Mot de Silence, niveau 4
        put(138, 4,
                "101;4;-1;-1;1;0;0d0+4,101;5;-1;-1;1;0;0d0+5, 5, 0, 1, 50, 100, false, true, false, false, 0, 0, 0, 3, CdCd,-1,18; 19; 3; 1; 41, 80, false",
                "101;4;-1;-1;1;0;0d0+4|101;4;-1;-1;0;0;0d0+4,101;5;-1;-1;0;0;0d0+5|101;5;-1;-1;1;0;0d0+5, 5, 0, 1, 50, 100, false, true, false, false, 0, 0, 0, 3, CdCdCdCd,-1,18; 19; 3; 1; 41, 80, false");
        // Mot de Silence, niveau 5
        put(138, 5,
                "101;5;-1;-1;1;0;0d0+5,101;6;-1;-1;1;0;0d0+6, 4, 0, 1, 50, 100, false, true, false, false, 0, 0, 0, 3, CdCd,-1,18; 19; 3; 1; 41, 80, false",
                "101;5;-1;-1;1;0;0d0+5|101;5;-1;-1;0;0;0d0+5,101;6;-1;-1;0;0;0d0+6|101;6;-1;-1;1;0;0d0+6, 4, 0, 1, 50, 100, false, true, false, false, 0, 0, 0, 3, CdCdCdCd,-1,18; 19; 3; 1; 41, 80, false");
        // Mot de Silence, niveau 6
        put(138, 6,
                "101;5;-1;-1;1;0;0d0+5,101;6;-1;-1;1;0;0d0+6, 3, 0, 1, 45, 100, false, true, false, false, 0, 0, 0, 3, CeCe,-1,18; 19; 3; 1; 41, 180, false",
                "101;5;-1;-1;1;0;0d0+5|101;5;-1;-1;0;0;0d0+5,101;6;-1;-1;0;0;0d0+6|101;6;-1;-1;1;0;0d0+6, 3, 0, 1, 45, 100, false, true, false, false, 0, 0, 0, 3, CeCeCeCe,-1,18; 19; 3; 1; 41, 180, false");
        // Mot de Reconstitution (140) laisse d'origine : le client afficherait 4 PA pour un cout de 8.
        // Epee Divine, niveau 1
        put(145, 1,
                "98;5;14;-1;0;0;1d10+4|112;1;-1;-1;3;0;0d0+1,98;15;-1;-1;0;0;0d0+15|112;2;-1;-1;4;0;0d0+2, 5, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 6, false",
                "98;6;14;-1;0;0;1d9+5|112;1;-1;-1;3;0;0d0+1,98;16;-1;-1;0;0;0d0+16|112;2;-1;-1;3;0;0d0+2, 5, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 6, false");
        // Epee Divine, niveau 2
        put(145, 2,
                "98;6;15;-1;0;0;1d10+5|112;1;-1;-1;3;0;0d0+1,98;16;-1;-1;0;0;0d0+16|112;2;-1;-1;4;0;0d0+2, 5, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 6, false",
                "98;7;15;-1;0;0;1d9+6|112;1;-1;-1;3;0;0d0+1,98;17;-1;-1;0;0;0d0+17|112;2;-1;-1;3;0;0d0+2, 5, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 6, false");
        // Epee Divine, niveau 3
        put(145, 3,
                "98;7;16;-1;0;0;1d10+6|112;2;-1;-1;3;0;0d0+2,98;17;-1;-1;0;0;0d0+17|112;3;-1;-1;4;0;0d0+3, 5, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 6, false",
                "98;8;16;-1;0;0;1d9+7|112;2;-1;-1;3;0;0d0+2,98;18;-1;-1;0;0;0d0+18|112;3;-1;-1;3;0;0d0+3, 5, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 6, false");
        // Epee Divine, niveau 4
        put(145, 4,
                "98;8;17;-1;0;0;1d10+7|112;2;-1;-1;3;0;0d0+2,98;18;-1;-1;0;0;0d0+18|112;3;-1;-1;4;0;0d0+3, 5, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 6, false",
                "98;9;17;-1;0;0;1d9+8|112;2;-1;-1;3;0;0d0+2,98;19;-1;-1;0;0;0d0+19|112;3;-1;-1;3;0;0d0+3, 5, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 6, false");
        // Epee Divine, niveau 5
        put(145, 5,
                "98;9;18;-1;0;0;1d10+8|112;2;-1;-1;3;0;0d0+2,98;19;-1;-1;0;0;0d0+19|112;3;-1;-1;4;0;0d0+3, 4, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 6, false",
                "98;10;18;-1;0;0;1d9+9|112;2;-1;-1;3;0;0d0+2,98;20;-1;-1;0;0;0d0+20|112;3;-1;-1;3;0;0d0+3, 4, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 6, false");
        // Epee Divine, niveau 6
        put(145, 6,
                "98;11;20;-1;0;0;1d10+10|112;3;-1;-1;3;0;0d0+3,98;21;-1;-1;0;0;0d0+21|112;4;-1;-1;4;0;0d0+4, 3, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 106, false",
                "98;12;20;-1;0;0;1d9+11|112;3;-1;-1;3;0;0d0+3,98;22;-1;-1;0;0;0d0+22|112;4;-1;-1;3;0;0d0+4, 3, 0, 0, 40, 100, false, false, false, false, 0, 0, 0, 0, XbXbXb,-1,18; 19; 3; 1; 41, 106, false");
        // Fleche d'Immobilisation, niveau 1
        put(170, 1,
                "96;3;4;-1;0;0;1d2+2|77;1;-1;-1;0;0;0d0+1,96;4;5;-1;0;0;1d2+3|77;1;-1;-1;0;0;0d0+1, 2, 1, 5, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 26, false",
                "96;3;4;-1;0;0;1d2+2|77;1;-1;-1;1;0;0d0+1,96;4;5;-1;0;0;1d2+3|77;1;-1;-1;0;0;0d0+1, 2, 1, 5, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 26, false");
        // Fleche d'Immobilisation, niveau 2
        put(170, 2,
                "96;4;5;-1;0;0;1d2+3|77;1;-1;-1;0;0;0d0+1,96;5;6;-1;0;0;1d2+4|77;1;-1;-1;0;0;0d0+1, 2, 1, 6, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 26, false",
                "96;4;5;-1;0;0;1d2+3|77;1;-1;-1;1;0;0d0+1,96;5;6;-1;0;0;1d2+4|77;1;-1;-1;0;0;0d0+1, 2, 1, 6, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 26, false");
        // Fleche d'Immobilisation, niveau 3
        put(170, 3,
                "96;5;6;-1;0;0;1d2+4|77;1;-1;-1;0;0;0d0+1,96;6;7;-1;0;0;1d2+5|77;1;-1;-1;0;0;0d0+1, 2, 1, 7, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 26, false",
                "96;5;6;-1;0;0;1d2+4|77;1;-1;-1;1;0;0d0+1,96;6;7;-1;0;0;1d2+5|77;1;-1;-1;0;0;0d0+1, 2, 1, 7, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 26, false");
        // Fleche d'Immobilisation, niveau 4
        put(170, 4,
                "96;6;7;-1;0;0;1d2+5|77;1;-1;-1;0;0;0d0+1,96;9;10;-1;0;0;1d2+8|77;1;-1;-1;0;0;0d0+1, 2, 1, 8, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 26, false",
                "96;6;7;-1;0;0;1d2+5|77;1;-1;-1;1;0;0d0+1,96;9;10;-1;0;0;1d2+8|77;1;-1;-1;0;0;0d0+1, 2, 1, 8, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 26, false");
        // Fleche d'Immobilisation, niveau 5
        put(170, 5,
                "96;7;8;-1;0;0;1d2+6|77;1;-1;-1;0;0;0d0+1,96;10;11;-1;0;0;1d2+9|77;1;-1;-1;0;0;0d0+1, 2, 1, 9, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 26, false",
                "96;7;8;-1;0;0;1d2+6|77;1;-1;-1;1;0;0d0+1,96;10;11;-1;0;0;1d2+9|77;1;-1;-1;0;0;0d0+1, 2, 1, 9, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 26, false");
        // Fleche d'Immobilisation, niveau 6
        put(170, 6,
                "96;9;10;-1;0;0;1d2+8|77;1;-1;-1;0;0;0d0+1,96;12;13;-1;0;0;1d2+11|77;1;-1;-1;0;0;0d0+1, 2, 1, 10, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 126, false",
                "96;9;10;-1;0;0;1d2+8|77;1;-1;-1;1;0;0d0+1,96;12;13;-1;0;0;1d2+11|77;1;-1;-1;0;0;0d0+1, 2, 1, 10, 40, 100, false, true, false, true, 0, 0, 2, 0, PaPaPaPa,-1,18; 19; 3; 1; 41, 126, false");
        // Chatiment Vitalesque, niveau 1
        put(441, 1,
                "788;125;60;2;2;0|950;-1;-1;42;2;0,788;125;70;2;2;0|950;-1;-1;42;2;0, 3, 0, 0, 45, 100, false, false, false, false, 0, 0, 0, 6, PaPaPaPa,-1,18; 19; 3; 1; 41, 42, false",
                "788;125;60;2;2;0|950;-1;-1;42;2;0,788;125;70;2;2;0|950;-1;-1;42;2;0, 3, 0, 0, 45, 100, false, false, false, false, 0, 0, 0, 4, PaPaPaPa,-1,18; 19; 3; 1; 41, 42, false");
    }

    /** Texte du niveau a charger a la place de « base » (rendu tel quel si le module est coupe ou si le texte differe). */
    public static String niveau(int sort, int niveau, String base) {
        String[] v = Modules.SORTSABRAK ? NIVEAUX.get(sort * 10 + niveau) : null;
        if (v == null) return base;
        if (v[0].equals(base)) return v[1];
        System.out.println("[sortsabrak] sort " + sort + " niveau " + niveau + " different de l'origine : laisse tel quel");
        return base;
    }
}
