-- Coffre partagé : une nouvelle table, aucune table existante n'est modifiée.
-- À lancer sur la base des comptes et personnages (starloco_login). Peut être relancé sans risque : le contenu reste.
USE `starloco_login`;
CREATE TABLE IF NOT EXISTS `module_coffre` (
  `id` INT NOT NULL,
  `kamas` BIGINT NOT NULL DEFAULT 0,
  `objets` MEDIUMTEXT NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT IGNORE INTO `module_coffre` (`id`, `kamas`, `objets`) VALUES (1, 0, '');
