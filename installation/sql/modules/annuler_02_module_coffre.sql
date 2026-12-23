-- Retire la table du coffre partagé, seulement si le coffre est VIDE (sinon rien ne change).
-- Vide-le d'abord en jeu (.coffre), puis arrête le serveur et lance ce fichier.
USE `starloco_login`;
SET @reste = (SELECT COUNT(*) FROM `module_coffre` WHERE `kamas` <> 0 OR `objets` <> '');
SET @ordre = IF(@reste = 0, 'DROP TABLE `module_coffre`',
  'SELECT ''Le coffre contient encore des objets ou des kamas : rien n''''a ete supprime.'' AS attention');
PREPARE annulation FROM @ordre;
EXECUTE annulation;
DEALLOCATE PREPARE annulation;
