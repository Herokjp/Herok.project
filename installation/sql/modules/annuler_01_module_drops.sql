-- Annule 01_module_drops.sql : le serveur reprend la table drops d'origine, jamais modifiee.
SET NAMES utf8mb4;
USE starloco_game;
DROP TABLE IF EXISTS module_drops_nouveau;
DROP TABLE IF EXISTS module_drops;
SELECT 'Butin d''origine retabli' AS resultat;
