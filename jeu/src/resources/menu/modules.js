'use strict';
/* Pages des modules : forgemagie, apparats, fusion d'equipements. Utilise les fonctions de menu.js. */
let vuForge = '', vuApparat = '', enLecture = false;

async function lireModules() {
  if (!catalogue || !ouvert || document.hidden || enLecture) return;
  for (const [onglet, module] of [['t-forge', 'forge'], ['t-apparat', 'apparat'], ['t-fusion', 'tiers']]) $(onglet).hidden = !catalogue.modules[module];
  const forge = !$('p-forge').hidden, apparat = !$('p-apparat').hidden, fusion = !$('p-fusion').hidden;
  if (!forge && !apparat && !fusion) return;
  enLecture = true;
  try {
    if (!perso) {
      ecrire('f-etat', 'Aucun personnage connecté.');
      ecrire('a-mimi', 'Aucun personnage connecté.');
      $('f-objet').hidden = true;
      vider($('a-cases'));
      vider($('f-histo'));
      montrerFusion({objets: [], necessaire: 3});
      vuForge = vuApparat = '';
    } else if (forge) montrerForge(await appel('/api/forge?perso=' + perso.id));
    else if (fusion) montrerFusion(await appel('/api/fusions?perso=' + perso.id));
    else montrerApparat(await appel('/api/apparats?perso=' + perso.id));
  } catch (e) {
    ecrire(forge ? 'f-etat' : fusion ? 'u-info' : 'a-mimi', e.message);
  } finally {
    enLecture = false;
  }
}

// On ne redessine que ce qui a change, pour ne pas deplacer un bouton sous la souris.
function montrerForge(f) {
  const vu = perso.id + JSON.stringify(f);
  if (vu === vuForge) return;
  vuForge = vu;
  ecrire('f-etat', !f.atelier ? 'En jeu, ouvre un atelier de forgemagie et pose l\'objet : il apparaîtra ici.'
    : !f.objet ? 'Pose l\'objet dans l\'atelier.' : f.enCours ? 'Fusion en cours…' : '');
  $('f-objet').hidden = !f.objet;
  if (f.objet) {
    const o = f.objet;
    vider($('f-nom'), vignette('objet', o.modele, o.type), noeud('span', `${o.nom} (niveau ${o.niveau})`));
    ecrire('f-poids', `Poids ${nombre.format(o.poids)} sur ${nombre.format(o.poidsMax)} au maximum. Reliquat : ${o.reliquat}.`);
    vider($('f-lignes'), ...o.lignes.map(l => {
      const tr = noeud('tr');
      tr.className = l.exo || l.actuel > l.max ? 'au-dessus' : '';
      for (const v of [l.exo ? `${l.nom} (exo)` : l.nom, l.exo ? '' : l.min, l.exo ? '' : l.max, l.actuel, nombre.format(l.poids)]) tr.append(noeud('td', v));
      return tr;
    }));
    vider($('f-runes'), ...(f.runes.length ? f.runes.map(r => {
      const chance = r.refus || (r.chance ? `succès ${r.chance[0]} %, neutre ${r.chance[1]} %` : 'chances du serveur, affichées après l\'essai');
      const li = ligne(`${r.nom} (${r.effet})`, `${r.sac} dans le sac, ${r.banque} en banque. ${chance}`, 'Fusionner',
        b => surPerso('/api/forge-rune', {rune: r.id}, b).then(lireModules));
      li.prepend(vignette('objet', r.id, 78));
      li.querySelector('button').disabled = !!r.refus || f.enCours;
      return li;
    }) : [noeud('li', 'Aucune rune, ni sur toi ni en banque.')]));
  }
  vider($('f-histo'), ...(f.historique.length ? f.historique.map(h => {
    const li = noeud('li'), bloc = noeud('div', `${h.resultat} : ${h.rune} sur ${h.objet}`);
    bloc.append(noeud('small', `${new Date(h.quand).toLocaleTimeString('fr-FR')}, ${h.effets || 'aucun changement'}. Reliquat ${h.reliquat}. Chances : ${h.chance[0]} % / ${h.chance[1]} %.`));
    li.append(vignette('objet', h.modele, h.type), bloc);
    return li;
  }) : [noeud('li', 'Aucun essai depuis le démarrage du serveur.')]));
}

function montrerApparat(a) {
  const vu = perso.id + JSON.stringify(a);
  if (vu === vuApparat) return;
  vuApparat = vu;
  ecrire('a-mimi', `Mimibiotes dans le sac : ${a.mimibiotes}`);
  vider($('a-cases'), ...a.cases.map(c => {
    const bloc = noeud('div');
    const porte = noeud('div', undefined, {className: 'porte'});
    if (c.objet) porte.append(vignette('objet', c.modele, c.type));
    if (c.apparence) porte.append(vignette('objet', c.apparenceModele, c.type));
    porte.append(noeud('p', !c.objet ? 'Rien de porté.' : c.apparence ? `${c.objet}, avec l'apparence de ${c.apparence}` : c.objet));
    bloc.append(noeud('h2', c.nom), porte);
    if (c.apparence) {
      const b = noeud('button', 'Retirer l\'apparence', {type: 'button', className: 'second'});
      b.addEventListener('click', () => surPerso('/api/apparat-retirer', {case: c.case}, b).then(lireModules));
      bloc.append(b);
    } else if (c.choix.length) {
      const form = noeud('form', undefined, {className: 'ligne'}), etiquette = noeud('label', 'Apparence à prendre'), choix = noeud('select');
      etiquette.className = 'grand';
      choix.append(...c.choix.map(o => noeud('option', `${o.nom} (n° ${o.guid})`, {value: o.guid})));
      etiquette.append(choix);
      const b = noeud('button', 'Appliquer'), apercu = noeud('span', undefined, {className: 'apercu'});
      const montrer = () => vider(apercu, vignette('objet', c.choix.find(o => o.guid === Number(choix.value)).modele, c.type));
      choix.addEventListener('change', montrer);
      montrer();
      form.append(apercu, etiquette, b);
      form.addEventListener('submit', e => {
        e.preventDefault();
        if (confirm(`L'objet choisi et un Mimibiote sont absorbés par ${c.objet}. Continuer ?`))
          surPerso('/api/apparat', {case: c.case, source: Number(choix.value)}, b).then(lireModules);
      });
      bloc.append(form);
    } else if (c.objet) bloc.append(noeud('p', 'Aucun objet compatible dans le sac.', {className: 'discret'}));
    return bloc;
  }));
}

/* Fusion d'equipements */
const ROMAIN = ['', 'I', 'II', 'III', 'IV', 'V'];
// Petits dessins faits pour ce menu, un par famille d'objet (numeros de type du serveur).
const DESSINS = (() => {
  const d = {
    amulette: 'M5 3q0 9 7 11 7-2 7-11h-2q0 7-5 9-5-2-5-9zM12 14l3 3.5-3 3.5-3-3.5z',
    anneau: 'M12 8a6.500 6.500 0 1 0 .1 0zm0 2.500a4 4 0 1 1-.1 0zM9 3h6l1.500 2.500L12 9 7.500 5.500z',
    ceinture: 'M2 8h6v8H2zM16 8h6v8h-6zM8 6h8v12H8zm2.500 2.500v7h3v-7z',
    bottes: 'M7 3h7v10l6 3v5H7z',
    coiffe: 'M2 16q2-1 3-1Q5 5 12 5t7 10q1 0 3 1v3H2z',
    cape: 'M8 3h8l1 3q3 7 3 15-4-2-8-2t-8 2q0-8 3-15z',
    sac: 'M9 3h6v3h1q3 1 3 5v9H5v-9q0-4 3-5h1zm1.500 1.500V6h3V4.500zM8 13v4h8v-4z',
    bouclier: 'M12 2l8 3v6q0 7-8 11-8-4-8-11V5z',
    epee: 'M20 2l2 0 0 2L11 16l2 2-1.500 1.500-2.500-2.500-4 4-2-2 4-4-2.500-2.500L6 11l2 2z',
    baton: 'M4 21l-1.500-1.500L15 7q-1-4 3-5 4 0 4 3-1 4-5 4z',
    arc: 'M5 2q14 1 17 17l-2 1L5 4.500zM5 4l1.500-.5L21 19l-1 1zM3 20L14 9l1 1L5 21z',
    hache: 'M5 22l-2-1.500L13 7l-3-2q5-4 11-1 0 6-4 9l-2-3z',
    marteau: 'M4 22l-2-2 9-10-2-2 5-6 8 7-5 6-3-3z',
    pelle: 'M3 3l2-1 8 9 2-2q7 2 7 12-9 1-12-6l2-2z',
  };
  return {1: d.amulette, 2: d.arc, 3: d.baton, 4: d.baton, 5: d.epee, 6: d.epee, 7: d.marteau, 8: d.pelle, 9: d.anneau, 10: d.ceinture,
    11: d.bottes, 16: d.coiffe, 17: d.cape, 19: d.hache, 81: d.sac, 82: d.bouclier, 102: d.arc};
})();
let vuFusion = '', fusions = [], choix = '', accord = false, besoin = 3;
const cleFusion = o => o.modele + '-' + o.tier;

function icone(type) {
  const ns = 'http://www.w3.org/2000/svg', svg = document.createElementNS(ns, 'svg'), trace = document.createElementNS(ns, 'path');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('class', 'icone');
  svg.setAttribute('aria-hidden', 'true');
  trace.setAttribute('d', DESSINS[type] || 'M4 4h16v16H4z');
  trace.setAttribute('fill-rule', 'evenodd');
  svg.append(trace);
  return svg;
}
/* Images du jeu : le serveur les lit dans le client installe sur ce PC. Sans image, le pictogramme du type reste. */
const sansImage = new Set();
function vignette(genre, id, type, tier = 0) {
  const cadre = noeud('span', undefined, {className: 'vignette ' + genre + (tier ? ' aura aura-' + tier : '')}), adresse = `/img/${genre}/${id}.svg`;
  const repli = () => { cadre.classList.add('dessin'); vider(cadre, icone(type)); };
  if (!catalogue?.images || sansImage.has(adresse)) repli();
  else {
    const image = noeud('img', undefined, {alt: '', loading: 'lazy', decoding: 'async', draggable: false});
    image.addEventListener('error', () => { sansImage.add(adresse); repli(); });
    image.src = adresse;
    cadre.append(image);
  }
  return cadre;
}
const etiquetteTier = tier => noeud('span', 'Tier ' + ROMAIN[tier], {className: 'tier tier-' + tier});

function montrerFusion(f) {
  const vu = (perso ? perso.id + '-' + perso.kamas : '') + JSON.stringify(f);
  if (vu === vuFusion) return;
  vuFusion = vu;
  besoin = f.necessaire;
  fusions = [...f.objets].sort((a, b) => b.possible - a.possible || b.quantite - a.quantite);
  if (!fusions.some(o => cleFusion(o) === choix && o.quantite > 1)) choisir('', false);
  if (!choix) choix = fusions.filter(o => o.possible).map(cleFusion)[0] || '';
  const entree = o => {
    const manque = besoin - o.quantite;
    const li = ligne(o.nom + ' ', `Niveau ${o.niveau}, ${o.quantite} exemplaire${o.quantite > 1 ? 's' : ''}` + (o.confirmation ? ', porte des runes' : ''),
      o.possible ? 'Choisir' : 'Voir', () => choisir(cleFusion(o)), o.possible ? '' : 'second');
    li.dataset.cle = cleFusion(o);
    li.prepend(vignette('objet', o.modele, o.type, o.tier));
    li.querySelector('div').insertBefore(etiquetteTier(o.tier), li.querySelector('small'));
    if (manque > 0) li.querySelector('small').textContent += `, il en manque ${manque}`;
    return li;
  };
  const possibles = fusions.filter(o => o.possible), presque = fusions.filter(o => !o.possible && o.quantite === besoin - 1);
  vider($('u-possible'), ...possibles.map(entree));
  vider($('u-presque'), ...presque.map(entree));
  $('u-t-possible').hidden = !possibles.length;
  $('u-t-presque').hidden = !presque.length;
  const seuls = fusions.length - possibles.length - presque.length;
  ecrire('u-info', !perso ? 'Aucun personnage connecté.' : possibles.length ? ''
    : `Rien à fusionner pour le moment. Il faut ${besoin} fois le même équipement, au même tier, dans ton sac et non équipé.`
      + (seuls ? ` Tu as ${seuls} équipement${seuls > 1 ? 's' : ''} en un seul exemplaire.` : ''));
  montrerChoix();
}

function choisir(cle, dessiner = true) {
  choix = cle;
  accord = false;
  if (!dessiner) return;
  montrerChoix();
  document.querySelector('main').scrollTop = 0;
}

function montrerChoix() {
  const o = fusions.find(x => cleFusion(x) === choix);
  for (let i = 1; i <= 3; i++) {
    const la = o && i <= Math.min(o.quantite, besoin);
    $('u-c' + i).className = 'case-objet' + (la ? '' : ' manque');
    vider($('u-c' + i), ...(la ? [vignette('objet', o.modele, o.type, o.tier), etiquetteTier(o.tier)] : []));
  }
  vider($('u-resultat'), ...(o ? [vignette('objet', o.modele, o.type, o.tier + 1), etiquetteTier(o.tier + 1)] : []));
  ecrire('u-nom', o ? o.nom : 'Choisis un équipement dans la liste');
  const trop = !!o && !!perso && perso.kamas < o.cout;
  ecrire('u-cout', !o ? '' : `Coût : ${nombre.format(o.cout)} kamas` + (trop ? `. Tu en as ${nombre.format(perso.kamas)}.` : ''));
  ecrire('u-chance', !o ? '' : `${o.chance} % de réussite.` + (o.chance < 100 ? ' Si ça rate, tu gardes ton meilleur exemplaire et tu perds les deux autres.' : ''));
  $('u-cout').className = trop ? 'trop' : '';
  if (!o || !o.possible || !o.confirmation || trop) accord = false;
  $('u-fusionner').disabled = !o || !o.possible || trop;
  $('u-action').hidden = accord;
  $('u-accord').hidden = !accord;
  for (const li of document.querySelectorAll('#p-fusion li')) li.classList.toggle('choisi', li.dataset.cle === choix);
}

async function fusionner(bouton, confirmation) {
  const o = fusions.find(x => cleFusion(x) === choix);
  if (!o) return;
  accord = false;
  const fait = await surPerso('/api/fusion', {modele: o.modele, tier: o.tier, confirmation}, bouton);
  vuFusion = '';
  await lireModules();
  if (fait && !$('message').classList.contains('erreur')) $('u-resultat').animate([{transform: 'scale(1.25)'}, {transform: 'none'}], 250);
}
$('u-fusionner').addEventListener('click', e => {
  const o = fusions.find(x => cleFusion(x) === choix);
  if (o?.confirmation) { accord = true; montrerChoix(); $('u-non').focus(); } else fusionner(e.currentTarget, '');
});
$('u-oui').addEventListener('click', e => fusionner(e.currentTarget, fusions.find(x => cleFusion(x) === choix)?.confirmation || ''));
$('u-non').addEventListener('click', () => { accord = false; montrerChoix(); });

for (const id of ['t-forge', 't-apparat', 't-fusion']) $(id).addEventListener('click', lireModules);
$('perso').addEventListener('change', lireModules);
setInterval(lireModules, 1000);
