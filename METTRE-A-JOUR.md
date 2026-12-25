# Mettre à jour le jeu (notice pour une IA)

Lis d'abord `AGENTS.md`. Le joueur n'est pas développeur : dis-lui ce que tu vas faire, en français et en peu de mots, et fais les commandes toi-même si tu as accès à son PC.

Deux cas :
- **A.** Le jeu est déjà installé sur un PC et le dépôt a changé : installer la nouvelle version sans perdre les personnages.
- **B.** Tu as changé le code : publier ta version sur GitHub.

Pour une première installation, il n'y a rien à mettre à jour : suis `README.md`.

---

## A. Mettre à jour un PC où le jeu est déjà installé

### Le piège à connaître

**Ne lance jamais `JOUER.bat` depuis un nouveau dossier téléchargé si une installation existe déjà.** Ce dossier n'a pas `base.ok` : le lanceur croirait à une première installation et créerait une base vide. Le joueur croirait ses personnages perdus (ils seraient toujours dans l'ancienne base).

Il faut copier les nouveaux fichiers **par-dessus l'ancien dossier d'installation**, celui qui contient `base.ok`.

### Ce qui est propre au PC : ne jamais supprimer ni remplacer

| Fichier | Rôle |
|---|---|
| `base.ok` | chemin de la base des personnages |
| `modules.ok` | nombre de scripts SQL de modules déjà passés |
| `game\game.config.properties`, `login\login.config.properties` | mots de passe de la base et réglages du joueur |
| `game\animations.properties` | réglage des animations |
| `web\maps.zip`, `web\lang\` | cartes et textes préparés sur ce PC |
| `%LOCALAPPDATA%\Dofus141-local\` | base des personnages (`base-…`) et client du jeu |

Aucun n'est dans le dépôt. N'affiche pas et n'envoie nulle part le contenu des deux `*.config.properties`.

### Étapes

1. **Récupérer la version** dans un dossier à part : page GitHub > **Code** > **Download ZIP**, ou `git pull` dans une copie du dépôt qui n'est pas celle où l'on joue.
   Si le joueur joue directement dans le dossier `installation\` d'un clone git : fais les étapes 2 et 3, puis `git pull` à la place de l'étape 4, puis les étapes 6 et 7.
2. **Tout fermer**, par le joueur : le jeu, les fenêtres Java, puis la fenêtre `mariadbd`. Si une fenêtre Java reste ouverte, le serveur continue avec l'ancienne version. Ne tue pas ces programmes de force : une coupure peut abîmer la base.
3. **Sauvegarder** l'installation et la base (script ci-dessous). Sans sauvegarde réussie, on s'arrête.
4. **Copier** le contenu de `installation\` du dépôt par-dessus l'ancienne installation, sans rien effacer.
5. **Vérifier** que `game\game-modules.jar` est identique à celui du dépôt (SHA-256).
6. **Contrôler les réglages** : une mise à jour ne modifie pas `game.config.properties`. Compare les **noms** des clés avec `game\game.config.modele` et ajoute à la main celles qui manquent. Exemple : sans la ligne `system.server.game.mj.comptes test`, plus personne n'a la couronne (menu Admin).
7. **Relancer** `JOUER.bat` depuis l'ancien dossier. S'il y a de nouveaux scripts SQL, il sauvegarde la base et les passe tout seul. Ne les passe pas à la main et ne modifie pas `modules.ok`.

### Script PowerShell (étapes 2 à 6)

Change seulement les deux premières lignes.

```powershell
$neuf   = 'C:\chemin\du\depot\installation'            # la nouvelle version
$ancien = 'C:\chemin\de\l-installation-existante'      # le dossier qui contient base.ok
$ErrorActionPreference = 'Stop'

# Bons dossiers ?
if (-not (Test-Path -LiteralPath "$neuf\game\game-modules.jar")) { throw "Pas une nouvelle version : $neuf" }
if (-not (Test-Path -LiteralPath "$ancien\base.ok")) { throw "Pas une installation existante (base.ok absent) : $ancien" }
if ((Resolve-Path -LiteralPath $neuf).Path -eq (Resolve-Path -LiteralPath $ancien).Path) { throw "Les deux dossiers sont les memes." }

# Tout est ferme ?
$ouverts = @(450, 666, 5555, 8097, 8098, 3311 | Where-Object { Get-NetTCPConnection -LocalPort $_ -State Listen -ErrorAction SilentlyContinue })
if ($ouverts.Count) { throw "Encore ouvert (ports $($ouverts -join ', ')) : ferme le jeu, les fenetres Java, puis mariadbd." }

# Sauvegarde : installation + base des personnages
$base = ([IO.File]::ReadAllText("$ancien\base.ok")).Trim()
if (-not (Test-Path -LiteralPath $base)) { throw "Base introuvable : $base" }
$sauve = Join-Path $env:LOCALAPPDATA ('Dofus141-local\sauvegarde-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
robocopy $ancien "$sauve\installation" /E /XD avant-modules _a_supprimer /NFL /NDL /NP
if ($LASTEXITCODE -ge 8) { throw "Sauvegarde de l'installation incomplete." }
robocopy $base "$sauve\base" /E /NFL /NDL /NP
if ($LASTEXITCODE -ge 8) { throw "Sauvegarde de la base incomplete." }
$a = Get-ChildItem -LiteralPath $base -Recurse -File -Force | Measure-Object Length -Sum
$b = Get-ChildItem -LiteralPath "$sauve\base" -Recurse -File -Force | Measure-Object Length -Sum
if ($a.Count -ne $b.Count -or $a.Sum -ne $b.Sum) { throw "Sauvegarde de la base differente de l'original." }

# Copie par-dessus, sans rien effacer (pas de /MIR ni de /PURGE)
robocopy $neuf $ancien /E /IS /IT /XF *.config.properties base.ok modules.ok animations.properties /NFL /NDL /NP
if ($LASTEXITCODE -ge 8) { throw "Copie incomplete. Remets la sauvegarde : $sauve" }

# Controle
$h = 'game\game-modules.jar', 'login\login.jar', 'web\web.jar', 'lancer.ps1' | Where-Object { (Get-FileHash -LiteralPath "$neuf\$_").Hash -ne (Get-FileHash -LiteralPath "$ancien\$_").Hash }
if ($h) { throw "Fichiers differents apres la copie : $($h -join ', ')" }

# Reglages manquants (noms seulement, sans les valeurs)
function Cles($f) { Get-Content -LiteralPath $f | Where-Object { $_ -match '^[a-z]' } | ForEach-Object { ($_ -split '[ \t=:]+')[0] } }
$la = Cles "$ancien\game\game.config.properties"
Cles "$ancien\game\game.config.modele" | Where-Object { $la -notcontains $_ } | ForEach-Object { "Reglage a ajouter dans game.config.properties : $_" }
"Mise a jour posee. Sauvegarde : $sauve"
```

Ne remplace jamais `game.config.properties` par le modèle : il contient des `@@…@@` à la place des mots de passe.

### Vérifier avec le joueur

- Le jeu s'ouvre, le compte et les personnages sont là, avec leurs objets et leurs kamas.
- Les boutons des menus sont à côté de la chaise, F9 ouvre l'Atelier. La couronne n'apparaît que pour un compte MJ.
- La nouveauté annoncée fonctionne (notice du module dans `docs/`).
- Certains textes, comme le nom d'un PNJ, ne changent qu'après avoir fermé et rouvert la fenêtre du jeu.

### Si ça ne marche pas

- **Le lanceur s'arrête avec un message jaune** : il dit quoi faire. Ne contourne pas ses contrôles d'empreinte : ils protègent le blocage Internet du client.
- **« preloader.js … ni l'original ni la version bloquée »** : `lancer.ps1` et `preloader-ajout.js` ne viennent pas de la même version. Recopie les deux depuis le dépôt.
- **Les personnages ont disparu** : le jeu a été lancé depuis le mauvais dossier. Ferme tout et relance depuis celui dont `base.ok` montre l'ancienne base. Ne supprime aucun dossier `base-…`.
- **Revenir en arrière** : tout fermer, puis recopier `sauvegarde-…\installation` par-dessus l'installation. Ne remets la base sauvegardée que si elle est abîmée, avec l'accord du joueur : tout ce qu'il a joué depuis serait perdu. Garde alors l'ancienne base sous un autre nom.

---

## B. Publier une modification sur GitHub

1. `git pull` d'abord : le joueur ou un ami a pu changer quelque chose.
2. Travaille dans une branche. Respecte les **Règles** de `AGENTS.md`, surtout : ne jamais perdre ni dupliquer un objet.
3. Recompile et recopie le résultat. **Un code changé sans son jar n'arrive pas chez le joueur**, car `JOUER.bat` lance le jar :

   | Code changé | Commande | Jar à remplacer |
   |---|---|---|
   | `jeu/` | `cd jeu && bash build.sh` (Java 21) | `build/libs/game.jar` → `installation/game/game-modules.jar` |
   | `login/` | voir `login/` | `installation/login/login.jar` |
   | `web/` | voir `web/` | `installation/web/web.jar`, `installation/web/preparer.jar` |

   Deux branches qui changent le jar entrent toujours en conflit : fusionne le code, recompile, puis remplace le jar.
4. **Nouvelle table SQL** : un script numéroté et son annulation dans `installation/sql/modules/`, et son nom **à la fin** de `$modSql` dans `lancer.ps1`. Ne modifie jamais un script déjà publié : les PC à jour ne le repasseraient pas.
5. **`installation/preloader-ajout.js` modifié** : nouvelle empreinte dans `$sceauBlocage`, l'ancienne dans `$sceauxAnciens` (`lancer.ps1`). Ne touche pas à la partie blocage Internet, au début du fichier.
6. **Nouveau réglage** : ajoute-le à `game.config.modele` et donne-lui dans le code une valeur par défaut, car les installations existantes n'auront pas la ligne.
7. Teste : démarrage sans erreur, la nouveauté, et un redémarrage. Dis clairement au joueur ce que tu n'as pas testé.
8. Mets à jour la notice dans `docs/` et `AGENTS.md`, puis ajoute une ligne en haut de la liste ci-dessous.
9. Avant de pousser, `git status` : aucun `*.config.properties`, aucune base, aucun fichier du client d'Ankama. Pas de `git push --force`.

---

## Dernières versions

À installer : tout le dossier `installation\`, comme en A. « À faire en plus » ne concerne que les installations plus anciennes que la ligne.

| Date | Nouveautés | À faire en plus |
|---|---|---|
| 25/12/2026 | Nouvelle carte Brindeval [18,-16], avec son zaap | rien (`game-modules.jar` et `web.jar` vont ensemble) ; le nom se voit après avoir rouvert le jeu |
| 24/12/2026 | Tiers plus forts : II +20 %, III +50 % (objets déjà obtenus inchangés) | rien |
| 24/12/2026 | Les Poutch ne lâchent plus rien | rien |
| 24/12/2026 | Nouvelle fenêtre de fusion : choix des objets, aperçu, animation | rien |
| 24/12/2026 | Duty Free fermé | rien |
| 24/12/2026 | Changer le nom d'un PNJ | rien |
| 24/12/2026 | Donjons à 4 salles, modifier un objet | rien (les tables se créent seules) |
| 24/12/2026 | Menu Admin réservé aux MJ, onglet PNJ, butin par famille de monstres | ajouter `system.server.game.mj.comptes test` dans `game\game.config.properties` |
