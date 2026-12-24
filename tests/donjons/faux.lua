-- faux joueur : note ce que le script lui demande
MODE={tout=true}
local function item(id)
  return {hasTxtStat=function() return true end, consumeTxtStat=function() LOG.pris[#LOG.pris+1]='trousseau'; return true end, dateStatTS=function() return 0 end, id=function() return id end,guid=function() return 1 end,type=function() return 1 end}
end
local rep={
 name=function() return 'X' end, id=function() return 1 end, level=function() return 200 end, breed=function() return 8 end, gender=function() return 0 end,
 life=function() return 1000 end, maxLife=function() return 1000 end, energy=function() return 10000 end, isGhost=function() return false end,
 mapID=function(p) return p._m end, cell=function(p) return MODE.cell or p._c end, orientation=function() return MODE.ori or 1 end, map=function(p) return World:map(p._m) end,
 getItem=function(p,id,q) if MODE.tout then return item(id) end end,
 consumeItem=function(p,id,q) if MODE.tout then LOG.pris[#LOG.pris+1]=id end; return MODE.tout end,
 modKamas=function(p,q) return MODE.tout end, kamas=function() return MODE.tout and 10000000 or 0 end, addItem=function(p,id) LOG.donne[#LOG.donne+1]=id return true end,
 teleport=function(p,m,c) LOG.tp[#LOG.tp+1]={m,c}; p._m=m; p._c=c end,
 ask=function(p,q,a) LOG.ask=q; LOG.rep=a or {} end, endDialog=function() LOG.fin=true end,
 pods=function() return 0,1000 end, savedPosition=function() return 7411,311 end, faction=function() return 1 end,
 jobs=function() return {} end, jobLevel=function() return 0 end, spellLevel=function() return 0 end, baseStat=function() return 0 end,
 setCtxVal=function(p,k,v) p._ctx[k]=v return true end, getCtxVal=function(p,k) return p._ctx[k] end,
 forceFight=function(p,c,d) if type(c)=="table" then c=c[1] or -1 end LOG.combat[#LOG.combat+1]={c,d} end, account=function() return {id=function() return 1 end,friends=function() return {} end} end,
 _ongoingQuests=function() return {} end, ongoingQuests=function() return {} end, _questFinished=function() return MODE.quete or false end, _questAvailable=function() return true end, _questOngoing=function() return MODE.encours or false end,
 _completedObjectives=function() return {} end, _currentStep=function() return 0 end, hasEmote=function() return false end, gearAt=function() return nil end,
}
function RAZ() LOG={tp={},ask=nil,rep={},pris={},donne={},combat={}} end
RAZ()
function JOUEUR(m,c)
  return setmetatable({_m=m,_c=c,_ctx={}},{__index=function(t,k)
    if type(k)=='string' and k:sub(1,1)=='_' and not rep[k] and not METH[k] then return nil end
    if not METH[k] then error('METHODE INCONNUE '..tostring(k)) end
    return rep[k] or function() return nil end end})
end
local mapm={}
World=setmetatable({
 map=function(_,id) if mapm[id] then return mapm[id] end; local m=setmetatable({id=function() return id end, def=function() return MAPS[id] end,
    getAnimationState=function() return ANIM_ETAT end, setAnimationState=function(_,c,n) LOG.anim=LOG.anim or {}; LOG.anim[#LOG.anim+1]={id,c,n} end, mobGroups=function() return {} end, cellPlayers=function() return MODE.joueurs or {} end},{__index=function() return function() end end}); mapm[id]=m; return m end,
 delayForMs=function(_,ms,f) if MODE.delais then f() end end,
 datetime=function() return {day=21,month=12,year=2026,hour=22,min=0,sec=0} end, clock=function() return 1e12 end,
},{__index=function(_,k) return function() end end})
function PARLER(npc,m,chemin)
  RAZ(); local p=JOUEUR(m,1); local n=NPCS[npc]
  for i,a in ipairs(chemin) do LOG.ask=nil; LOG.rep={}; n:onTalk(p,a) end
  return LOG
end
function MARCHER(m,c) MODE={tout=true}; RAZ(); local p=JOUEUR(m,c); MAPS[m].onMovementEnd[c](MAPS[m],World:map(m),p); return LOG end
function GAGNER(m,t) MODE={tout=true}; RAZ(); local p=JOUEUR(m,1); MAPS[m].onFightEnd[t](p,true,{p},{}); return LOG end
function UTILISER(m,c,sk) MODE={tout=true}; RAZ(); local p=JOUEUR(m,c); local d=MAPS[m].onObjectUse[c]; if type(d)=='function' then d(p,sk or 0) else d:onUseSkill(p,c,sk or 0) end; return LOG end
