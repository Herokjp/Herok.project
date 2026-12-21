-- Groupes et cases de la base d'origine (mobgroups_fix) : le fichier reprenait ceux du Goulet du Rasboul
local mapInfos = {
    [8950] = {groupCell = 168, group = {
        {747, {1}},
        {747, {1}},
        {748, {1}},
        {748, {1}},
        {748, {1}},
    }, winDest = {8952, 89}},
    [8952] = {groupCell = 286, group = {
        {747, {1}},
        {747, {1}},
        {748, {1}},
        {748, {1}},
        {753, {1}},
        {752, {1}},
    }, winDest = {8953, 117}},
    [8953] = {groupCell = 155, group = {
        {752, {1}},
        {747, {1}},
        {747, {1}},
        {753, {1}},
        {746, {5}},
        {746, {5}},
        {746, {5}},
    }, winDest = {8954, 117}},
    [8963] = {groupCell = 258, group = {
        {747, {1}},
        {747, {1}},
        {753, {1}},
        {754, {1}},
        {746, {5}},
        {746, {5}},
        {755, {1, 2, 3, 4, 5}},
        {755, {1, 2, 3, 4, 5}},
    }, winDest = {8964, 393}},
    [8964] = {groupCell = 126, group = {
        {747, {1}},
        {747, {1}},
        {747, {1}},
        {746, {5}},
        {746, {5}},
        {763, {4}},
        {763, {4}},
    }, winDest = {8965, 394}},
    [8965] = {groupCell = 197, group = {
        {671, {5}},
        {671, {5}},
        {671, {5}},
        {671, {5}},
        {671, {5}},
        {671, {5}},
        {671, {5}},
        {670, {1, 2, 3, 4, 5}},
    }, winDest = {9717, 394}},
}

for k, v in pairs(mapInfos) do
    local map = MAPS[k]
    if map then
        map.onFightEnd[PVMFightType] = fightEndTeleportWinnerPlayer(v.winDest[1], v.winDest[2])
        map.staticGroups = {
            {v.groupCell, v.group}
        }
    end
end
