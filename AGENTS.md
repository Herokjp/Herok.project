# Notice pour une IA qui reprend le projet

Le joueur est seul, sur son PC Windows, en local. Il parle français, n'est pas développeur et veut des réponses courtes et concrètes.

**Installer une nouvelle version sur un PC, ou publier un changement : suis [METTRE-A-JOUR.md](METTRE-A-JOUR.md).**

## Plan du dépôt

| Dossier | Contenu |
|---|---|
| `installation/` | Dossier prêt à jouer : `JOUER.bat` → `lancer.ps1`, jars compilés, SQL, scripts Lua |
| `jeu/` | Serveur de jeu (Java 21, Gradle). `bash build.sh` → `build/libs/game.jar`, à copier dans `installation/game/game-modules.jar` |
| `login/` | Serveur de connexion → `installation/login/login.jar` |
| `web/` | `Web.java` (sert cartes et textes au client → `web.jar`) et `Preparer.java` (les fabrique à l'installation → `preparer.jar`) |
| `docs/` | Notice de chaque module |
| `tests/` | Faux client et essais. Les chemins `/home/claude/env-*` sont ceux de l'ancienne machine : à adapter |

## Où est quoi dans `jeu/src/org/starloco/locos`

- `module/Modules.java` : une clé `system.server.game.module.<nom>` par module, actif par défaut. Coupé, le jeu doit être comme avant.
- `module/Tiers.java`, `ButinTiers.java` : Tier I à V. Butin : II 5 %, III 0,05 %. Fusion de 3 identiques : I→II 100 %, II→III 25 % (`SUCCESS`), un échec garde le meilleur. Réglage voulu par le joueur : II rare, III vraiment très rare.
- `module/FenetreFusion.java` + `resources/menu/fusion.js` et `fusion.css` : onglet Fusion (trois exemplaires au choix, aperçu calculé par `Tiers`, animation). Essais : `tests/fusion/lance.sh`.
- `module/Familles.java` + `resources/module/familles.txt` : quel équipement tombe sur quelle famille de monstres (voir `docs/tiers.txt`).
- `module/Aura.java` et `scripts/aura` : dans le vrai client, case en dégradé (II bleu, III or ; I sans marque) et nom coloré avec le chiffre sur la fiche. Petit SWF à nous, ajouté dans `clips/extra`. Le joueur ne veut ni cadre, ni lueur, ni chiffre sur l'image.
- `module/Heros.java` : plusieurs personnages derrière une seule fenêtre.
- `module/Pnj.java`, `TextesClient.java`, `menu/MenuPnj.java` : console MJ et onglet PNJ (voir docs/pnj.txt). Textes et noms de PNJ ajoutés au client par une copie complétée des fichiers de langue (vus après réouverture du jeu) ; table `module_pnj`.
- `module/Objets.java`, `menu/MenuObjets.java` : objets modifiés depuis Admin > Objets (voir docs/objets.txt). Table `module_objets`, posée par-dessus `item_template` après le calcul des listes de butin.
- `module/Mj.java` : qui est MJ (clé `system.server.game.mj.comptes`, compte du meneur de la fenêtre). Toute route `/api/*` absente de `MenuActions.JOUEUR` est réservée aux MJ (voir docs/admin.txt).
- `module/Donjons.java` + `resources/module/donjons.txt` : donjons courts, 4 salles boss compris (voir docs/donjons-courts.txt).
- `module/Cartes.java` + `resources/module/cartes/` : nos propres cartes, une description en texte chacune (Brindeval, 20001, [18,-16]). Numéros 20000 à 29999, zones 900 à 999. Écrit `web/cartes/*.swf`, servi par `web.jar`, et complète `maps_fr` (voir docs/cartes.txt).
- `module/DutyFree.java` : Duty Free fermé par défaut, voulu par le joueur (voir docs/dutyfree.txt).
- `menu/` et `resources/menu/` : page des menus, `http://127.0.0.1:8097/`. `ImagesClient` + `SwfSvg` lisent les images dans le client du PC.
- `fight/Fight.java` : butin de fin de combat. La Chance compte dans la prospection.

## Ports

450 et 666 connexion, 5555 jeu, 8097 menus, 8098 cartes et textes, 3311 base MariaDB privée.

## Client

Client officiel 1.41.9, non recompilé. Seul `resources/app/preloader.js` change : notre `installation/preloader-ajout.js` (blocage Internet, puis boutons des menus) + le chargeur d'origine, assemblés par `lancer.ps1`. Après une modification, il faut mettre la nouvelle empreinte SHA-1 du fichier assemblé dans `$sceauBlocage` et l'ancienne dans `$sceauxAnciens`.

## Règles

- **Ne jamais perdre ni dupliquer d'objets, de kamas ou d'XP.** Transferts atomiques, testés avec coupure et redémarrage.
- Sauvegarder la base et l'ancien jar avant toute installation ; jeu fermé. Une table existante n'est jamais vidée. Une nouvelle table a son script SQL et son annulation, dans `installation/sql/modules`, et son nom dans `$modSql` de `lancer.ps1`.
- Ne pas affaiblir le blocage Internet ; tout écoute sur 127.0.0.1.
- Ne jamais mettre dans le dépôt : `*.config.properties` (mots de passe), la base, `web/cartes` (fabriqué), les fichiers du client d'Ankama (`.gitignore` les écarte).
- `.gitattributes` garde les fichiers à l'octet près : `lancer.ps1` reste en CRLF et ASCII.
- Vérifier l'affichage sur le vrai PC du joueur (il est d'accord) plutôt qu'avec Ruffle. Combats de test : animations coupées (`.anim`).
- Équilibrer pour un taux serveur x1 à x3 ; le x10 du joueur sert à ses tests.

## État au 24/12/2026

Installé chez le joueur : tout ce dépôt. Vus sous Windows : les boutons des menus et la page Héros. À confirmer : le dégradé des Tiers, le placement des héros, une équipe de 8.

Défaut connu : pendant le tour des monstres, la vie, les PA et les PM affichés peuvent être ceux d'un autre héros.

Abandonné : version navigateur et mobile. Idées non commencées : boss du jour, donjon infini, vente rapide, équipements rapides, succès, coffres surprise.
