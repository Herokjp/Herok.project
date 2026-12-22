-- Groupes fixes et fins de combat repris de la base d'origine (tables mobgroups_fix et endfight_action)
-- pour des salles de donjons existants restees vides ou sans issue. Grades : ceux dont le niveau est dans la fourchette de la base.
local mapInfos = {}

-- Donjon des Larves (entree libre depuis 6684 : on restait bloque dans la 1re salle)
mapInfos[6691] = {groupCell = 253, group = {
    {414, {1, 2, 3, 4, 5}},
    {31, {1, 2, 3, 4, 5}},
    {31, {1, 2, 3, 4, 5}},
    {34, {1, 2, 3, 4, 5}},
    {34, {1, 2, 3, 4, 5}},
    {46, {1, 2, 3, 4, 5}},
    {46, {1, 2, 3, 4, 5}},
}, winDest = {6693, 366}}
mapInfos[6693] = {groupCell = 212, group = {
    {412, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
    {46, {1, 2, 3, 4, 5}},
    {46, {1, 2, 3, 4, 5}},
    {34, {1, 2, 3, 4, 5}},
    {34, {1, 2, 3, 4, 5}},
}, winDest = {6710, 366}}
mapInfos[6710] = {groupCell = 198, group = {
    {413, {1, 2, 3, 4, 5}},
    {414, {1, 2, 3, 4, 5}},
    {414, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
    {46, {1, 2, 3, 4, 5}},
    {34, {1, 2, 3, 4, 5}},
    {31, {1, 2, 3, 4, 5}},
}, winDest = {6721, 366}}
mapInfos[6721] = {groupCell = 183, group = {
    {414, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
    {46, {1, 2, 3, 4, 5}},
    {46, {1, 2, 3, 4, 5}},
    {46, {1, 2, 3, 4, 5}},
    {46, {1, 2, 3, 4, 5}},
}, winDest = {6903, 380}}
mapInfos[6903] = {groupCell = 183, group = {
    {413, {1, 2, 3, 4, 5}},
    {414, {1, 2, 3, 4, 5}},
    {414, {1, 2, 3, 4, 5}},
    {414, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
}, winDest = {6723, 441}}
mapInfos[6723] = {groupCell = 183, group = {
    {413, {1, 2, 3, 4, 5}},
    {413, {1, 2, 3, 4, 5}},
    {414, {1, 2, 3, 4, 5}},
    {414, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
    {46, {1, 2, 3, 4, 5}},
    {46, {1, 2, 3, 4, 5}},
}, winDest = {6811, 366}}
mapInfos[6811] = {groupCell = 253, group = {
    {413, {1, 2, 3, 4, 5}},
    {413, {1, 2, 3, 4, 5}},
    {414, {1, 2, 3, 4, 5}},
    {414, {1, 2, 3, 4, 5}},
    {414, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
}, winDest = {8203, 380}}
mapInfos[8203] = {groupCell = 253, group = {
    {457, {1, 2, 3, 4, 5}},
    {414, {1, 2, 3, 4, 5}},
    {413, {1, 2, 3, 4, 5}},
    {411, {1, 2, 3, 4, 5}},
    {412, {1, 2, 3, 4, 5}},
}, winDest = {6684, 155}}

-- Donjon des Kitsounes (entree par Zamawa : aucune salle n'avait de monstres)
mapInfos[8303] = {groupCell = 267, group = {
    {523, {5}},
    {530, {4}},
    {530, {4}},
}, winDest = {8304, 359}}
mapInfos[8304] = {groupCell = 221, group = {
    {523, {5}},
    {523, {5}},
    {530, {4}},
    {530, {4}},
    {531, {3}},
    {531, {3}},
}, winDest = {8310, 395}}
mapInfos[8306] = {groupCell = 181, group = {
    {523, {5}},
    {531, {3}},
    {530, {4}},
    {532, {4}},
}, winDest = {8313, 394}}
mapInfos[8311] = {groupCell = 311, group = {
    {523, {5}},
    {531, {3}},
    {530, {4}},
    {532, {4}},
}, winDest = {8313, 394}}
mapInfos[8310] = {groupCell = 268, group = {
    {523, {5}},
    {531, {3}},
    {530, {4}},
    {532, {4}},
}, winDest = {8313, 394}}
mapInfos[8313] = {groupCell = 183, group = {
    {523, {2}},
    {523, {2}},
    {530, {2}},
    {532, {4}},
    {531, {3}},
    {531, {3}},
}, winDest = {8305, 380}}
mapInfos[8305] = {groupCell = 237, group = {
    {523, {1}},
    {523, {1}},
    {530, {1}},
    {530, {1}},
    {532, {1}},
    {532, {1}},
    {531, {1}},
    {531, {1}},
}, winDest = {8314, 403}}
mapInfos[8314] = {groupCell = 269, group = {
    {568, {1, 2, 3, 4, 5}},
    {523, {2}},
    {531, {5}},
    {530, {2}},
    {532, {1}},
}, winDest = {8317, 403}}

-- Labyrinthe du Dark Vlad : salle du boss vide
mapInfos[325] = {groupCell = 184, group = {
    {107, {1, 2, 3, 4, 5}},
    {291, {1, 2, 3, 4, 5}},
    {291, {1, 2, 3, 4, 5}},
    {54, {1, 2, 3, 4, 5}},
    {54, {1, 2, 3, 4, 5}},
    {110, {1, 2, 3, 4, 5}},
    {110, {1, 2, 3, 4, 5}},
}, winDest = {625, 332}}

-- Moon : salle du boss vide (la recompense est sur 1842)
mapInfos[1836] = {groupCell = 268, group = {
    {226, {1, 2, 3, 4, 5}},
}, winDest = {1842, 268}}

-- Firefoux : Touchparak (sa salle 8279 etait vide, la porte 86 est infranchissable)
mapInfos[8279] = {groupCell = 314, group = {
    {582, {1, 2, 3, 4, 5}},
}, winDest = {8338, 88}}

-- Firefoux : Peki Peki (Dikaprio fait entrer en 8349 ; la salle etait vide). Victoire : salle de sortie, devant Peki Peki (PNJ).
mapInfos[8349] = {groupCell = 183, group = {
    {605, {1, 2, 3, 4, 5}},
}, winDest = {8357, 268}}

for k, v in pairs(mapInfos) do
    local map = MAPS[k]
    if map then
        map.onFightEnd[PVMFightType] = fightEndTeleportWinnerPlayer(v.winDest[1], v.winDest[2])
        map.staticGroups = {{v.groupCell, v.group}}
    end
end
