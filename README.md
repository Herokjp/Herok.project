#  Retro 1.41.9 en local

Serveur pour jouer seul sur son PC, avec des modules ajoutés : menus dans le jeu, encyclopédie des drops, équipements Tier I à V et fusion, mode héros, autopilote, coffre partagé, forgemagie…

## Installer sur un PC (Windows 10 ou 11)

1. Sur la page du dépôt : bouton vert **Code**, puis **Download ZIP**. Décompresse-le dans un dossier normal, pas dans OneDrive.
2. Ouvre le dossier `installation` et double-clique sur **`JOUER.bat`**.
3. Réponds `o` si on te propose d'installer Git, Java 21 ou MariaDB.

La première fois, compte 10 à 30 minutes : le lanceur télécharge le client (environ 600 Mo), les cartes et les textes, contrôle les fichiers, puis crée la base. Ensuite, `JOUER.bat` lance directement le jeu.

- **Compte :** `test` / `test`
- **Place :** environ 3 Go
- **Arrêter :** ferme le jeu, les fenêtres Java, puis la fenêtre mariadbd.
- **Taux d'XP, de drop, etc. :** `installation/game/game.config.properties` (créé au premier lancement), lignes `rate.`, puis relance le serveur.

## Mettre à jour

Ne lance pas une nouvelle version depuis un autre dossier : tes personnages n'y seraient pas. Demande à une IA de suivre **`METTRE-A-JOUR.md`**, tout y est.

## Tes personnages

Ils ne sont **pas** dans ce dépôt : une nouvelle installation part de zéro. Ils sont sur chaque PC, dans `%LOCALAPPDATA%\Dofus141-local\base-…`.

## Commandes en jeu

F9 ou les boutons à côté de la chaise ouvrent les menus. La couronne (donner des objets, téléportation…) est réservée aux comptes MJ, voir `docs/admin.txt`. Dans la discussion : `.heros`, `.fusion`, `.auto`, `.anim`… Chaque module a sa notice dans `docs/`.

## Internet

Le client ne peut joindre que ce PC. Seule la première installation télécharge des fichiers.

## Travailler avec une IA

Donne-lui l'accès au dépôt et demande-lui de lire **`AGENTS.md`**.

## Droits

Dépôt privé. Dofus appartient à Ankama. Aucun fichier du client n'est stocké ici : le lanceur les récupère depuis un dépôt public tiers. Le serveur vient de StarLoco.
