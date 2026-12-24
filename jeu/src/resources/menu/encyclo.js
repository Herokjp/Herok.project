'use strict';
/* Encyclopedie : liste de tous les objets et monstres, fiches, butin. Utilise les fonctions de menu.js et modules.js. */

// Dessins faits pour ce menu, pour les types que la fusion ne connait pas.
const FORMES = {
  potion: 'M9 2h6v2h-1v5l5 9q1 4-3 4H8q-4 0-3-4l5-9V4H9zM9 14l-2 4q0 2 2 2h6q2 0 2-2l-2-4z',
  parchemin: 'M5 3h12q3 0 3 3v2h-3v11q0 2-2 2H4q-2 0-2-2v-2h3zM8 7v1.500h6V7zm0 4v1.500h6V11z',
  patte: 'M12 11q5 2 5 6 0 4-5 3-5 1-5-3 0-4 5-6zM6 8a2 2.500 0 1 0 .1 0zM18 8a2 2.500 0 1 0 .1 0zM10 3a2 2.500 0 1 0 .1 0zM15 3a2 2.500 0 1 0 .1 0z',
  oeuf: 'M12 2q7 8 7 13t-7 7q-7-2-7-7t7-13zM8 14l2.500-2 2 2 2-2 1.500 1.300V16l-1.500-1.300-2 2-2-2L8 16.500z',
  bois: 'M3 8L17 3l4 5v6L7 21l-4-5zM6 10l2 3v5l9-4V9z',
  minerai: 'M8 4h8l5 7-5 9H8l-5-9zM9.500 6L6 11h5zM14 6l4 5h-5zM8 13l3 5v-5z',
  gemme: 'M7 4h10l5 6-10 11L2 10zM8 6l-3 4h4zM16 6l3 4h-4zM11 6l-1 4h4l-1-4z',
  feuille: 'M20 3q1 14-8 16-4 1-6-1l-3 4-1.500-1.500L5 16Q3 5 20 3zM16 7q-7 3-9 9 6-3 9-9z',
  cereale: 'M11 22V12Q6 12 6 7q5 0 5 4V8Q8 5 12 1q4 4 1 7v3q0-4 5-4 0 5-5 5v2q0-3 5-3 0 5-5 5v5z',
  poisson: 'M2 12q6-8 13-3l6-4-1.500 7L21 19l-6-4q-7 5-13-3zM6.500 10.500v2h2v-2z',
  viande: 'M14 3q7 1 7 8-1 6-8 6-2 0-3-1l-4 4q1 2-1 2t-2-2q-2 0-2-2t2-1l4-4q-1-9 7-10z',
  pain: 'M3 10q0-5 9-5t9 5q0 2-2 3v7H5v-7q-2-1-2-3zM8 8l1.500 3H11L9.500 8zM13 8l1.500 3H16L14.500 8z',
  plume: 'M21 2Q8 3 6 14l-4 7 1.500 1L8 16Q20 15 21 2zM17 6l-8 8q1-6 8-8z',
  os: 'M4 8q-3-3 0-5 2-1 3 1l1 3 8 8 3 1q2 1 1 3-2 3-5 0-1-1-1-2L6 9Q5 9 4 8z',
  tissu: 'M4 4l5-2 3 2 3-2 5 2-1 5 1 5-1 6-5 2-3-2-3 2-4-2 1-6-2-5zM8 7v2h8V7zm0 5v2h8v-2z',
  oeil: 'M1 12q11-15 22 0-11 15-22 0zM12 7a5 5 0 1 0 .1 0zM12 10a2 2 0 1 1-.1 0z',
  aile: 'M3 4q16-3 19 4-3 2-6 2 2 2 4 2-2 3-6 2 1 2 3 3-6 5-11-1Q3 11 3 4z',
  cle: 'M7 7a5 5 0 1 0 4.600 7H14v3h3v-3h2v3h3v-6H11.600A5 5 0 0 0 7 7zm0 3a2 2 0 1 1-.1 0z',
  outil: 'M3 5q9-5 18 0l-1 3q-3-2-6-2v16h-3V6Q8 6 4 8z',
  rune: 'M6 2h12l3 6-2 14H5L3 8zM11 6v12h2v-5l4 2v-2l-4-2V9l4 2V9l-4-3z',
  fruit: 'M12 7q3-2 6 0 4 4 1 10-2 5-5 5l-2-1-2 1q-3 0-5-5-3-6 1-10 3-2 6 0zM12 6q0-4 4-4 0 4-4 4z',
  poudre: 'M4 20q8-18 16 0zM12 3l1 3 3 1-3 1-1 3-1-3-3-1 3-1z',
  cadeau: 'M3 8h5Q5 4 8 3q3 0 4 4 1-4 4-4 3 1 0 5h5v4h-1v9H4v-9H3zM11 10v9h2v-9z',
  document: 'M5 2h9l5 5v15H5zM8 9v1.500h8V9zm0 4v1.500h8V13zm0 4v1.500h5V17z',
  sac: 'M8 2h8l-2 4q7 5 6 12 0 4-8 4t-8-4Q3 11 10 6z',
  monstre: 'M4 9L2 2l6 4q4-2 8 0l6-4-2 7q3 11-8 13Q1 20 4 9zM7 11v3h3zM17 11l-3 3h3zM8 17l2 2 2-1.500 2 1.500 2-2z',
  boss: 'M2 5l5 5 5-8 5 8 5-5-2 14H4zM5 20h14v2H5z',
  archi: 'M12 1l3 7 8 .500-6 5.500 2 8-7-4.500L5 22l2-8L1 8.500 9 8z',
};
Object.entries({
  potion: '12 26 43 44 45 60 70 71 86 110 116 37 79', parchemin: '13 73 75 76 87 119 120 121 122 123', patte: '18 66 77 90 97 103', oeuf: '23 72 105', bois: '38 95 96 98',
  minerai: '39 40 51', gemme: '50 88 83 85 115', feuille: '35 36 68 108', cereale: '34 52 58', poisson: '41 49 62', viande: '63 64 69 107 111', pain: '33 28',
  plume: '53', os: '47', tissu: '54 55 56 57 59 61 65 106', oeil: '109', aile: '104', cle: '84', outil: '20 21 22 114', rune: '78', fruit: '46 42', poudre: '48 74',
  cadeau: '89', document: '25 24 80 27 14', sac: '15 100 94 93 99 112 113 126', monstre: '32',
}).forEach(([forme, types]) => types.split(' ').forEach(t => { DESSINS[t] ??= FORMES[forme]; }));
DESSINS.m0 = FORMES.monstre; DESSINS.m1 = FORMES.archi; DESSINS.m2 = FORMES.boss;
DESSINS[21] = FORMES.outil;

const FAMILLES = {
  objets: [['equip', 'Équipements'], ['armes', 'Armes'], ['ress', 'Ressources'], ['conso', 'Consommables'], ['fam', 'Familiers'], ['dofus', 'Dofus'], ['autres', 'Autres']],
  monstres: [['0', 'Normaux'], ['1', 'Archimonstres'], ['2', 'Boss']],
};
const TRIS = {
  objets: [['niveau', 'Niveau croissant'], ['-niveau', 'Niveau décroissant'], ['nom', 'Nom de A à Z'], ['taux', 'Meilleur taux de drop']],
  monstres: [['niveau', 'Niveau croissant'], ['-niveau', 'Niveau décroissant'], ['nom', 'Nom de A à Z']],
};
const encyclo = {mode: 'objets', famille: '', type: 0, tri: {objets: 'niveau', monstres: 'niveau'}, drop: {objets: false, monstres: true}, pile: [], position: 0};
let donnees = null, typesParId = {}, meilleurs = {}, trouves = [], hauts = [0], largeur = 0, signature = '', demandeFiche = 0;
const principal = document.querySelector('main');

/* Textes */
function pourcent(p) {
  if (p > 0 && p < 0.0001) return 'moins de 0,0001 %';
  return (p >= 99.95 ? '100' : p.toLocaleString('fr-FR', {maximumSignificantDigits: p >= 1 ? 3 : 2})) + ' %';
}
function unSur(p) {
  if (p >= 95) return 'à chaque fois';
  const n = 100 / p;
  return '1 sur ' + (n < 9.95 ? n.toLocaleString('fr-FR', {maximumFractionDigits: 1}) : nombre.format(n > 1000 ? Number(n.toPrecision(3)) : Math.round(n)));
}
const entre = (a, b) => a === b ? String(a) : `${a} à ${b}`;
const EXCEPTIONS = {Os: 'Os', Dofus: 'Dofus', Bois: 'Bois', Faux: 'Faux', Yeux: 'Oeil', Anneaux: 'Anneau', Cadeaux: 'Cadeau', Marteaux: 'Marteau', Bottes: 'Bottes', Dagues: 'Dagues'};
function singulier(nom) {
  let fini = false;
  return nom.split(' ').map(mot => {
    fini = fini || /^(de|d'.*|du|à|en|\(.*)$/.test(mot);
    return fini ? mot : EXCEPTIONS[mot] || mot.replace(/s(,?)$/, '$1');
  }).join(' ');
}
const pluriel = (n, mot) => `${nombre.format(n)} ${mot}${n > 1 ? 's' : ''}`;

/* Liste */
function famille(type) {
  if (type === 18 || type === 72) return 'fam';
  if (type === 23) return 'dofus';
  return {'Équipement': 'equip', 'Armes et outils': 'armes', 'Ressources': 'ress', 'Consommables': 'conso'}[type === 97 ? '' : typesParId[type].famille] || 'autres';
}

async function chargerEncyclo() {
  if (donnees) return true;
  try {
    const brut = await appel('/api/encyclo');
    for (const t of brut.types) typesParId[t.id] = {...t, nom: singulier(t.nom), pluriel: t.nom};
    const compare = new Intl.Collator('fr').compare;
    const preparerListe = liste => liste.sort((a, b) => compare(a.nom, b.nom)).map((o, rang) => Object.assign(o, {rang, cherche: normal(o.nom)}));
    donnees = {
      objets: preparerListe(brut.objets.map(([id, nom, type, niveau, drop, etheree]) => ({id, nom, type, niveau, haut: niveau, drop, etheree: etheree && famille(type) === 'armes', famille: famille(type), detail: `${typesParId[type].nom}, niveau ${niveau}`}))),
      monstres: preparerListe(brut.monstres.map(([id, nom, sorte, niveau, haut, present]) => ({id, nom, type: 'm' + sorte, niveau, haut, drop: present, famille: String(sorte),
        detail: (sorte ? ['', 'Archimonstre, n', 'Boss, n'][sorte] : 'N') + `iveau ${entre(niveau, haut)}`}))),
    };
    return true;
  } catch (e) {
    ecrire('e-total', e.message);
    return false;
  }
}

function boutonFiltre(texte, actif, action) {
  const b = noeud('button', texte, {type: 'button'});
  b.setAttribute('aria-pressed', actif);
  b.addEventListener('click', action);
  return b;
}

function montrerFiltres() {
  const {mode} = encyclo;
  $('e-objets').setAttribute('aria-pressed', mode === 'objets');
  $('e-monstres').setAttribute('aria-pressed', mode === 'monstres');
  $('e-q').placeholder = mode === 'objets' ? 'Chercher un objet' : 'Chercher un monstre';
  ecrire('e-drop-texte', mode === 'objets' ? 'Qui se drop' : 'Sur les cartes');
  $('e-drop').checked = encyclo.drop[mode];
  vider($('e-tri'), ...TRIS[mode].map(([cle, nom]) => noeud('option', nom, {value: cle})));
  $('e-tri').value = encyclo.tri[mode];
  const choisirFamille = (f, t = 0) => { encyclo.famille = f; encyclo.type = t; montrerFiltres(); filtrer(); };
  vider($('e-familles'), ...[['', 'Tous'], ...FAMILLES[mode]].map(([cle, nom]) => boutonFiltre(nom, encyclo.famille === cle, () => choisirFamille(cle))));
  const presents = new Set(mode === 'objets' && encyclo.famille ? donnees.objets.filter(o => o.famille === encyclo.famille && !o.etheree).map(o => o.type) : []);
  const ordre = [16, 17, 81, 1, 9, 10, 11, 82, 6, 5, 7, 8, 19, 4, 3, 2];
  const place = t => (ordre.indexOf(t) + 1) || 99;
  const types = [...presents].sort((a, b) => place(a) - place(b) || typesParId[a].pluriel.localeCompare(typesParId[b].pluriel, 'fr'));
  const puces = types.length < 2 ? [] : types.map(t => boutonFiltre(typesParId[t].pluriel, encyclo.type === t, () => choisirFamille(encyclo.famille, encyclo.type === t ? 0 : t)));
  if (encyclo.famille === 'armes') puces.push(boutonFiltre('Armes éthérées', encyclo.type === -1, () => choisirFamille('armes', encyclo.type === -1 ? 0 : -1)));
  // Beaucoup de types (ressources...) : un menu deroulant reste plus court qu'un mur de boutons.
  if (types.length > 16) {
    const s = noeud('select');
    s.setAttribute('aria-label', 'Type');
    s.append(noeud('option', 'Tous les types', {value: 0}), ...types.map(t => noeud('option', typesParId[t].pluriel, {value: t})));
    s.value = encyclo.type;
    s.addEventListener('change', () => { encyclo.type = Number(s.value); filtrer(); });
    vider($('e-types'), s);
    if (encyclo.famille === 'armes') $('e-types').append(puces.pop());
  } else vider($('e-types'), ...puces);
  $('e-types').hidden = !puces.length;
}

// Une faute de frappe : distance d'edition, arretee des qu'elle depasse la limite.
function proche(a, b, limite) {
  if (Math.abs(a.length - b.length) > limite) return false;
  let ligneAvant = Array.from({length: b.length + 1}, (_, i) => i), avantAvant = null;
  for (let i = 1; i <= a.length; i++) {
    const ligneIci = [i];
    let mieux = i;
    for (let j = 1; j <= b.length; j++) {
      let v = Math.min(ligneAvant[j] + 1, ligneIci[j - 1] + 1, ligneAvant[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
      if (avantAvant && a[i - 1] === b[j - 2] && a[i - 2] === b[j - 1]) v = Math.min(v, avantAvant[j - 2] + 1);
      ligneIci[j] = v;
      mieux = Math.min(mieux, v);
    }
    if (mieux > limite) return false;
    avantAvant = ligneAvant;
    ligneAvant = ligneIci;
  }
  return ligneAvant[b.length] <= limite;
}

function filtrer(garder = false) {
  if (!donnees) return;
  const {mode} = encyclo, texte = normal($('e-q').value), mots = texte.split(' ').filter(Boolean);
  const min = Number($('e-min').value) || 0, max = $('e-max').value === '' ? Infinity : Number($('e-max').value);
  const type = encyclo.type, objets = mode === 'objets';
  let etherees = 0;
  const base = donnees[mode].filter(o => {
    if (encyclo.famille && o.famille !== encyclo.famille || type > 0 && o.type !== type || type === -1 && !o.etheree) return false;
    if (o.haut < min || o.niveau > max || encyclo.drop[mode] && !o.drop) return false;
    if (o.etheree && type !== -1 && !texte) { etherees++; return false; }
    return true;
  });
  let resultat = mots.length ? base.filter(o => mots.every(m => o.cherche.includes(m)) || String(o.id) === texte) : base, approche = false;
  if (!resultat.length && mots.length) {
    const memo = new Map();
    const voisins = mot => {
      if (!memo.has(mot)) memo.set(mot, new Map());
      return memo.get(mot);
    };
    resultat = base.filter(o => mots.every(m => o.cherche.split(' ').some(autre => {
      const vus = voisins(m);
      if (!vus.has(autre)) vus.set(autre, m.length < 4 ? autre.startsWith(m) : autre.includes(m) || proche(m, autre, m.length > 6 ? 2 : 1) || autre.length > m.length && proche(m, autre.slice(0, m.length), 1));
      return vus.get(autre);
    })));
    approche = resultat.length > 0;
  }
  const debut = o => !texte ? 0 : String(o.id) === texte || o.cherche === texte ? 0 : o.cherche.startsWith(texte) ? 1 : 2;
  const tri = {
    'niveau': (a, b) => a.niveau - b.niveau || a.rang - b.rang, '-niveau': (a, b) => b.haut - a.haut || a.rang - b.rang, 'nom': (a, b) => a.rang - b.rang,
    'taux': (a, b) => (meilleurs[b.id] || 0) - (meilleurs[a.id] || 0) || a.rang - b.rang,
  }[encyclo.tri[mode]];
  if (texte) for (const o of resultat) o.place = debut(o);
  // Monstres introuvables sur les cartes : toujours en bas.
  // Sans recherche ni famille, les objets de quete et autres curiosites passent apres le reste.
  const divers = objets && !texte && !encyclo.famille && encyclo.tri.objets.includes('niveau');
  trouves = resultat.sort((a, b) => (objets ? divers ? (a.famille === 'autres') - (b.famille === 'autres') : 0 : b.drop - a.drop) || (texte ? a.place - b.place : 0) || tri(a, b));
  ecrire('e-total', !trouves.length ? 'Rien ne correspond. Essaie un autre mot ou enlève un filtre.'
    : (approche ? 'Aucun nom exact. Noms proches : ' : '') + pluriel(trouves.length, objets ? 'objet' : 'monstre')
      + (etherees && encyclo.famille === 'armes' ? ` et ${nombre.format(etherees)} éthérées` : ''));
  mesurerRangs();
  if (!garder && principal.scrollTop > $('e-rangs').offsetTop - 40) principal.scrollTop = Math.max(0, $('e-rangs').offsetTop - 40);
  dessinerRangs(true);
}

/* Defilement : seules les lignes visibles existent dans la page. La hauteur de chacune est calculee d'avance. */
const pinceau = document.createElement('canvas').getContext('2d'), largeurs = new Map();
function lignesDe(texte, police, place) {
  let lignes = 1, x = 0;
  for (const mot of texte.split(' ')) {
    const cle = police + mot;
    let l = largeurs.get(cle);
    if (l === undefined) {
      if (pinceau.font !== police) pinceau.font = police;
      largeurs.set(cle, l = pinceau.measureText(mot + ' ').width);
    }
    if (x && x + l > place) { lignes++; x = 0; }
    x += l;
  }
  return lignes;
}
// En grille, un rang porte plusieurs cases : hauts donne la hauteur de chaque rang, colonnes le nombre de cases.
let grille = false, colonnes = 1;
try { grille = localStorage.getItem('encyclo-grille') === '1'; } catch (e) { /* reglage perdu a la fermeture */ }
const rangDe = i => Math.floor(i / colonnes);
function mesurerRangs() {
  largeur = $('e-rangs').clientWidth;
  const monstres = encyclo.mode === 'monstres', cote = monstres ? 56 : 46;
  colonnes = grille ? Math.max(1, Math.floor((largeur + 2) / (cote + 2))) : 1;
  const place = Math.max(60, largeur - (monstres ? 104 : 98)), police = getComputedStyle(document.body).fontFamily;
  const n = Math.ceil(trouves.length / colonnes);
  hauts = new Array(n + 1);
  hauts[0] = 0;
  for (let i = 0; i < n; i++)
    hauts[i + 1] = hauts[i] + (grille ? cote + 2 : Math.max(monstres ? 36 : 30, 4 + 13 * lignesDe(trouves[i].nom, '10px ' + police, place) + 12 * lignesDe(trouves[i].detail, '9px ' + police, place)));
  $('e-rangs').style.height = hauts[n] + 'px';
  $('e-rangs').classList.toggle('grille-objets', grille);
}
function indiceA(y) {
  let a = 0, b = hauts.length - 1;
  while (a < b) { const m = (a + b) >> 1; if (hauts[m + 1] <= y) a = m + 1; else b = m; }
  return a;
}
const rangs = new Map();

// Pendant un defilement rapide, les cases passent vides ; leurs images arrivent quelques-unes par image d'ecran des que ca ralentit.
const attendues = new Set();
let dernierHaut = 0, chargement = 0;
function imageListe(genre, o) {
  const cadre = noeud('span', undefined, {className: 'vignette ' + genre});
  attendues.add(cadre);
  cadre.remplir = () => cadre.replaceWith(vignette(genre, o.id, o.type));
  chargement ||= requestAnimationFrame(chargerImages);
  return cadre;
}
function chargerImages() {
  const vite = Math.abs(principal.scrollTop - dernierHaut) > 25;
  dernierHaut = principal.scrollTop;
  let place = vite ? 0 : 8;
  for (const cadre of place ? [...attendues] : []) {
    if (!cadre.isConnected) { attendues.delete(cadre); continue; }
    attendues.delete(cadre);
    cadre.remplir();
    if (!--place) break;
  }
  if (attendues.size > 400) for (const cadre of attendues) if (!cadre.isConnected) attendues.delete(cadre);
  chargement = attendues.size ? requestAnimationFrame(chargerImages) : 0;
}
function caseGrille(o, objets) {
  const b = noeud('button', undefined, {type: 'button', className: 'e-case'}), taux = objets && o.drop && meilleurs[o.id];
  b.setAttribute('aria-label', `${o.nom}, ${o.detail}` + (taux ? ', ' + pourcent(taux) : ''));
  b.append(imageListe(objets ? 'objet' : 'monstre', o));
  if (taux) b.append(noeud('small', pourcent(taux).replace('moins de ', '< ')));
  else if (!objets) b.append(noeud('small', entre(o.niveau, o.haut).replace(' à ', '-')));
  b.addEventListener('click', () => ouvrirFiche(objets ? 'objet' : 'monstre', o.id));
  return b;
}
function dessinerRangs(tout = false) {
  if ($('p-encyclo').hidden || $('e-vue-liste').hidden || !donnees) return;
  const liste = $('e-rangs'), haut = principal.scrollTop - liste.offsetTop, avance = grille ? 2 : 4;
  const de = Math.max(0, indiceA(haut) - avance) * colonnes, a = Math.min(trouves.length, (indiceA(haut + principal.clientHeight) + avance + 1) * colonnes);
  if (tout) $('e-bulle').hidden = true;
  for (const [i, li] of rangs) if (tout || (i < de || i >= a) && !li.contains(document.activeElement)) { li.remove(); rangs.delete(i); }
  for (let i = de; i < a; i++) {
    if (rangs.has(i)) continue;
    const o = trouves[i], li = noeud('li'), rang = rangDe(i), objets = encyclo.mode === 'objets';
    li.style.top = hauts[rang] + 'px';
    li.style.height = hauts[rang + 1] - hauts[rang] - (grille ? 2 : 0) + 'px';
    let b;
    if (grille) {
      const pas = (largeur + 2) / colonnes;
      li.style.left = pas * (i % colonnes) + 'px';
      li.style.width = pas - 2 + 'px';
      b = caseGrille(o, objets);
    } else {
      li.className = i % 2 ? 'pair' : '';
      let droite = null;
      if (objets && o.drop) {
        droite = noeud('span', 'se drop', {className: 'e-repere'});
        if (meilleurs[o.id]) droite.append(noeud('b', pourcent(meilleurs[o.id])));
      }
      b = rangCliquable(imageListe(objets ? 'objet' : 'monstre', o), o.nom, [o.detail + (objets || o.drop ? '' : ', introuvable')], droite, () => ouvrirFiche(objets ? 'objet' : 'monstre', o.id));
    }
    if (!objets && !o.drop) b.classList.add('absent');
    b.dataset.i = i;
    li.append(b);
    liste.append(li);
    rangs.set(i, li);
  }
}

/* Grille : nom, niveau et taux de la case survolee */
function montrerBulle(e) {
  const b = e.target.closest?.('.e-case'), bulle = $('e-bulle');
  if (!b) { bulle.hidden = true; return; }
  const o = trouves[b.dataset.i], li = b.parentNode, liste = $('e-rangs'), taux = encyclo.mode === 'objets' && o.drop;
  vider(bulle, noeud('b', o.nom), noeud('span', o.detail + (encyclo.mode === 'objets' || o.drop ? '' : ', introuvable')));
  if (taux) bulle.append(noeud('span', meilleurs[o.id] ? `Meilleur taux : ${pourcent(meilleurs[o.id])} (${unSur(meilleurs[o.id])})` : 'Se drop'));
  bulle.hidden = false;
  bulle.style.left = Math.max(0, Math.min(liste.clientWidth - bulle.offsetWidth, li.offsetLeft + li.offsetWidth / 2 - bulle.offsetWidth / 2)) + liste.offsetLeft + 'px';
  const dessous = liste.offsetTop + li.offsetTop + li.offsetHeight + 3;
  bulle.style.top = (dessous + bulle.offsetHeight > principal.scrollTop + principal.clientHeight ? dessous - li.offsetHeight - bulle.offsetHeight - 6 : dessous) + 'px';
}
$('e-rangs').addEventListener('mouseover', montrerBulle);
$('e-rangs').addEventListener('mouseleave', () => { $('e-bulle').hidden = true; });
$('e-rangs').addEventListener('focusin', montrerBulle);
$('e-rangs').addEventListener('focusout', () => { $('e-bulle').hidden = true; });
function presenter(enGrille) {
  if (donnees && grille !== enGrille) {
    // Garder sous les yeux le premier objet visible.
    const loin = principal.scrollTop > $('e-rangs').offsetTop, premier = indiceA(principal.scrollTop - $('e-rangs').offsetTop) * colonnes;
    grille = enGrille;
    mesurerRangs();
    if (loin) principal.scrollTop = $('e-rangs').offsetTop + hauts[rangDe(premier)];
    dessinerRangs(true);
  }
  grille = enGrille;
  $('e-en-liste').setAttribute('aria-pressed', !grille);
  $('e-en-grille').setAttribute('aria-pressed', grille);
  try { localStorage.setItem('encyclo-grille', grille ? '1' : '0'); } catch (e) { /* reglage perdu a la fermeture */ }
}
$('e-en-liste').addEventListener('click', () => presenter(false));
$('e-en-grille').addEventListener('click', () => presenter(true));
presenter(grille);
principal.addEventListener('scroll', () => dessinerRangs(), {passive: true});
window.addEventListener('resize', () => { if (donnees && $('e-rangs').clientWidth && $('e-rangs').clientWidth !== largeur) { mesurerRangs(); dessinerRangs(true); } });

function allerAuRang(i) {
  if (!trouves.length) return;
  i = Math.max(0, Math.min(trouves.length - 1, i));
  const haut = $('e-rangs').offsetTop + hauts[rangDe(i)], bas = $('e-rangs').offsetTop + hauts[rangDe(i) + 1], barre = document.querySelector('.e-recherche').offsetHeight;
  if (haut - barre < principal.scrollTop) principal.scrollTop = haut - barre;
  else if (bas > principal.scrollTop + principal.clientHeight) principal.scrollTop = bas - principal.clientHeight;
  dessinerRangs();
  rangs.get(i)?.querySelector('button').focus({preventScroll: true});
  dessinerRangs();
}
$('e-rangs').addEventListener('keydown', e => {
  const i = Number(e.target.dataset.i), page = colonnes * Math.max(1, Math.floor(principal.clientHeight / (grille ? 50 : 34)) - 1);
  const vers = {ArrowDown: i + colonnes, ArrowUp: i - colonnes, ...(grille && !e.altKey ? {ArrowRight: i + 1, ArrowLeft: i - 1} : {}), PageDown: i + page, PageUp: i - page, Home: 0, End: trouves.length - 1}[e.key];
  if (vers === undefined) return;
  e.preventDefault();
  if (vers < 0 && e.key === 'ArrowUp') { principal.scrollTop = 0; $('e-q').focus(); } else allerAuRang(vers);
});
$('e-q').addEventListener('keydown', e => {
  if (e.key === 'ArrowDown') { e.preventDefault(); allerAuRang(0); }
  if (e.key === 'Enter' && trouves.length) trouves.length === 1 ? ouvrirFiche(encyclo.mode === 'objets' ? 'objet' : 'monstre', trouves[0].id) : allerAuRang(0);
});

/* Morceaux communs aux fiches */
function rangCliquable(image, nom, details, droite, action) {
  const b = noeud('button', undefined, {type: 'button', className: 'e-rang'}), bloc = noeud('span', undefined, {className: 'e-nom'});
  bloc.append(noeud('b', nom), ...details.filter(Boolean).map(d => typeof d === 'string' ? noeud('small', d) : d));
  b.append(image, bloc);
  if (droite) b.append(droite);
  b.addEventListener('click', action);
  return b;
}
function listeDe(elements, combien = 20) {
  const ul = noeud('ul', undefined, {className: 'e-suite'});
  const ajouter = morceau => ul.append(...morceau.map(x => { const li = noeud('li'); li.append(x); return li; }));
  ajouter(elements.slice(0, combien));
  if (elements.length <= combien) return ul;
  const f = document.createDocumentFragment(), plus = noeud('button', `Afficher les ${nombre.format(elements.length - combien)} autres`, {type: 'button', className: 'second'});
  plus.addEventListener('click', () => { ajouter(elements.slice(combien)); ul.children[combien].querySelector('button')?.focus({preventScroll: true}); plus.remove(); });
  f.append(ul, plus);
  return f;
}
const versObjet = (o, details, droite) => rangCliquable(vignette('objet', o.id, o.type), o.nom, details || [`${singulier(o.genre)}, niveau ${o.niveau}`], droite, () => ouvrirFiche('objet', o.id));

function caseTaux(g) {
  const s = noeud('span', undefined, {className: 'e-taux'});
  s.append(noeud('b', pourcent(g.taux)), noeud('small', unSur(g.taux)));
  return s;
}
/** Lignes sous le nom : d'ou vient le taux. */
function originesTaux(g) {
  const base = g.base[1] > 0 ? `taux de base ${g.base[0] === g.base[1] ? pourcent(g.base[1]) : `${pourcent(g.base[0])} à ${pourcent(g.base[1])}`}` : '';
  const lignes = [];
  if (g.butin && g.equipement) lignes.push(`Butin ${pourcent(g.butin)} (${base}) et tirage d'équipement ${pourcent(g.equipement)}`);
  else if (g.equipement) lignes.push('Tirage d\'équipement');
  else if (base) lignes.push(base[0].toUpperCase() + base.slice(1));
  if (g.max > g.min * 1.02) lignes.push(`De ${pourcent(g.min)} à ${pourcent(g.max)} selon le niveau du monstre`);
  if (g.condition) lignes.push(noeud('small', g.condition, {className: 'e-condition'}));
  return lignes;
}
const SORTES = ['', 'Archimonstre', 'Boss'];
function versMonstre(m, details, droite) {
  const zones = !m.present ? 'Introuvable sur les cartes' : m.zones.join(', ') + (m.autresZones ? ` et ${m.autresZones} autre${m.autresZones > 1 ? 's zones' : ' zone'}` : '');
  const b = rangCliquable(vignette('monstre', m.id, 'm' + m.sorte), m.nom, [(m.sorte ? SORTES[m.sorte] + ', n' : 'N') + `iveau ${entre(...m.niveaux)}` + (m.rare ? ', rare' : ''), zones, ...(details || [])], droite, () => ouvrirFiche('monstre', m.id));
  if (!m.present) b.classList.add('absent');
  return b;
}
function carteTitre(image, nom, lignes) {
  const carte = noeud('div', undefined, {className: 'e-carte'}), bloc = noeud('div');
  bloc.append(noeud('strong', nom), ...lignes.filter(Boolean).map(l => noeud('span', l)));
  carte.append(image, bloc);
  return carte;
}
function explication(c, equipement) {
  const d = noeud('details', undefined, {className: 'e-calcul'}), fois = x => '× ' + x.toLocaleString('fr-FR', {maximumFractionDigits: 2});
  d.append(noeud('summary', `Prospection ${c.prospection}, butin ${fois(c.serveur)} : voir le calcul`),
    noeud('p', `C'est la chance d'en avoir au moins un par monstre tué${c.nom ? ', pour ' + c.nom : ''}.`),
    noeud('p', `Compris : la prospection (${fois(Math.max(1, c.prospection / 100))}), le taux de butin du serveur (${fois(c.serveur)}), le bonus fixe du serveur (× 1,01)`
      + (c.conquete > 1 ? ` et ton bonus de conquête (${fois(c.conquete)})` : '') + '.'),
    noeud('p', 'Pas compris : les étoiles du groupe et les défis réussis. Ils augmentent encore le butin.'),
    noeud('p', '10 points de Chance ajoutent 1 de prospection. Les archimonstres, rares, sont classés après les autres.'));
  if (equipement) d.append(noeud('p', 'Le tirage d\'équipement est à part : une seule chance par monstre pour toute l\'équipe, sans le taux du serveur. La prospection moyenne de l\'équipe compte (500 double la chance) et les étoiles aussi (jusqu\'à x2,5). Plus l\'objet est haut niveau, plus il est rare.'));
  d.append(noeud('p', 'Avec plusieurs héros, chacun tente sa chance pour le butin.'));
  if (!c.nom) d.append(noeud('p', 'Aucun personnage connecté : calcul fait avec une prospection de 100.'));
  return d;
}
const titre = texte => noeud('h2', texte);
function boutonLieu(texte, chemin, corps, classe = '') {
  const b = noeud('button', texte, {type: 'button', className: classe});
  b.addEventListener('click', () => surPerso(chemin, corps, b));
  return b;
}

/* Fiche objet */
function dessinerObjet(o) {
  const morceaux = [carteTitre(vignette('objet', o.id, o.type), o.nom, [`${singulier(o.genre)}, niveau ${o.niveau}, ${pluriel(o.pods, 'pod')}`])];
  if (o.refus) morceaux.push(noeud('p', o.refus));
  else {
    const don = noeud('form', undefined, {className: 'e-don mj-seul'}), l = noeud('label', 'Quantité '), q = noeud('input', undefined, {type: 'number', min: 1, max: catalogue?.quantiteMax || 10000, value: 1, required: true});
    l.append(q);
    don.append(noeud('button', 'Me le donner'), l, window.boutonModifier?.(o.id, o.nom) || '');
    don.addEventListener('submit', e => { e.preventDefault(); surPerso('/api/objet', {id: o.id, quantite: Number(q.value), parfait: $('o-parfait').checked}, e.submitter); });
    morceaux.push(don);
  }

  morceaux.push(titre('Où le drop : chance par monstre tué'));
  const presents = o.drops.filter(d => d.present), absents = o.drops.filter(d => !d.present);
  if (presents.length || o.partout) morceaux.push(explication(o.calcul, o.drops.some(d => d.equipement)));
  if (o.tiers && (presents.length || o.partout)) {
    const rangee = noeud('div', undefined, {className: 'e-tiers'});
    rangee.append(noeud('span', 'Quand il tombe :'), ...o.tiers.map((p, i) => {
      const bloc = noeud('span', undefined, {className: 'e-tier'});
      bloc.append(vignette('objet', o.id, o.type), etiquetteTier(i + 1), noeud('b', pourcent(p)));
      return bloc;
    }));
    morceaux.push(rangee);
  }
  if (o.partout) {
    const li = noeud('div', undefined, {className: 'e-rang e-fixe'}), bloc = noeud('span', undefined, {className: 'e-nom'});
    bloc.append(noeud('b', 'Tous les monstres'), ...originesTaux(o.partout).map(d => typeof d === 'string' ? noeud('small', d) : d));
    li.append(avecImage(icone('m0'), noeud('span', undefined, {className: 'vignette monstre dessin'})), bloc, caseTaux(o.partout));
    morceaux.push(li);
  }
  if (o.etheree) morceaux.push(noeud('p', `N'importe quel groupe d'au moins 2 monstres, si ton personnage est niveau ${entre(o.etheree.min, o.etheree.max)} : ${pourcent(o.etheree.taux)} par combat (${unSur(o.etheree.taux)}).`));
  if (presents.length) morceaux.push(listeDe(presents.map(d => versMonstre(d, originesTaux(d), caseTaux(d)))));
  else if (!o.partout && !o.etheree) morceaux.push(noeud('p', absents.length ? 'Aucun monstre présent sur les cartes ne le lâche.' : 'Aucun monstre ne le lâche.'));
  if (absents.length) {
    const d = noeud('details', undefined, {className: 'e-absents'});
    d.append(noeud('summary', `Introuvables sur les cartes : ${pluriel(absents.length, 'monstre')}`), listeDe(absents.map(x => versMonstre(x, originesTaux(x), caseTaux(x)))));
    morceaux.push(d);
  }
  if (o.recolte) morceaux.push(titre('Récolte'), noeud('p', `Se récolte avec le métier ${o.recolte.metier}, dès le niveau ${o.recolte.niveau}.`));

  if (o.effets.length) {
    const ul = noeud('ul', undefined, {className: 'e-effets'});
    ul.append(...o.effets.map(([texte, sorte]) => noeud('li', texte, {className: sorte})));
    morceaux.push(titre('Effets'), ul);
  }
  if (o.conditions.length) {
    const ul = noeud('ul', undefined, {className: 'e-effets'});
    ul.append(...o.conditions.map(c => noeud('li', c)));
    morceaux.push(titre('Conditions pour s\'en servir'), ul);
  }
  if (o.recette) {
    const {metier, niveau, objets} = o.recette;
    morceaux.push(titre('Recette'), noeud('p', metier && metier !== 'Tout le monde' ? `Métier ${metier}, dès le niveau ${niveau}` : 'Sans métier précis'),
      listeDe(objets.map(i => versObjet(i, null, noeud('span', '× ' + nombre.format(i.quantite), {className: 'e-quantite'})))));
  }
  if (o.panoplie) {
    morceaux.push(titre(o.panoplie.nom || 'Panoplie'), listeDe(o.panoplie.objets.filter(x => x.id !== o.id).map(x => versObjet(x))));
    if (o.panoplie.bonus.length) {
      const d = noeud('details', undefined, {className: 'e-calcul'});
      d.append(noeud('summary', 'Bonus de la panoplie'), ...o.panoplie.bonus.map(([n, texte]) => noeud('p', `${n} objets : ${texte}`)));
      morceaux.push(d);
    }
  }
  if (o.vendeurs.length) morceaux.push(titre('Vendu par'), listeDe(o.vendeurs.map(v => {
    const li = noeud('div', undefined, {className: 'e-lieu'}), bloc = noeud('div'), b = noeud('div', undefined, {className: 'boutons'});
    bloc.append(noeud('b', v.nom), noeud('small', `${nombre.format(v.prix)} ${v.monnaie === 'kamas' || v.monnaie === 'points' ? v.monnaie : '× ' + v.monnaie}, ${v.zone} [${v.x},${v.y}]`));
    b.append(boutonLieu('À pied', '/api/autopilote', {carte: v.carte}), boutonLieu('Téléporter', '/api/teleport', {carte: v.carte}, 'second mj-seul'));
    li.append(bloc, b);
    return li;
  }), 6));
  if (o.usages.length) morceaux.push(titre(`Sert à fabriquer (${nombre.format(o.usages.length)})`),
    listeDe(o.usages.map(u => versObjet(u, null, noeud('span', '× ' + nombre.format(u.quantite), {className: 'e-quantite'}))), 12));
  return morceaux;
}

/* Fiche monstre */
function dessinerMonstre(m) {
  const vie = m.grades.map(g => g[1]);
  const morceaux = [carteTitre(vignette('monstre', m.id, 'm' + m.sorte), m.nom, [(m.sorte ? SORTES[m.sorte] + ', n' : 'N') + `iveau ${entre(...m.niveaux)}`,
    vie.length ? `${entre(nombre.format(Math.min(...vie)), nombre.format(Math.max(...vie)))} points de vie` : ''])];
  if (m.autre) morceaux.push(noeud('p', m.sorte === 1 ? 'Sa version normale :' : 'Son archimonstre :'), versMonstre(m.autre));

  morceaux.push(titre('Où le trouver'));
  if (m.rare) morceaux.push(noeud('p', m.sorte === 1 ? 'Rare : un seul à la fois, il prend parfois la place d\'un monstre normal.' : 'Rare : il n\'apparaît que de temps en temps.'));
  if (!m.lieux.length) morceaux.push(noeud('p', 'Introuvable sur les cartes. Il peut venir d\'une quête ou d\'une invocation.'));
  else morceaux.push(listeDe(m.lieux.map(l => {
    const li = noeud('div', undefined, {className: 'e-lieu'}), bloc = noeud('div'), b = noeud('div', undefined, {className: 'boutons'});
    bloc.append(noeud('b', l.nom), noeud('small', (l.fixe ? 'Groupe fixe, ' : '') + `${pluriel(l.cartes, 'carte')}, ` + (l.entree ? `entrée : ${l.entree.nom.replace(/ : .*/, '')}` : `par exemple [${l.x},${l.y}]`)));
    b.append(boutonLieu('À pied', '/api/autopilote', l.entree ? {lieu: l.entree.cle} : {carte: l.carte}), boutonLieu('Téléporter', '/api/teleport', l.entree ? {lieu: l.entree.cle} : {carte: l.carte}, 'second mj-seul'));
    li.append(bloc, b);
    return li;
  }), 5));

  morceaux.push(titre('Son butin : chance par monstre tué'));
  if (m.butin.length) morceaux.push(explication(m.calcul, !!m.tirage));
  if (m.tirage) morceaux.push(noeud('p', `${pourcent(m.tirage)} de chance de lâcher un équipement de sa liste.`));
  if (m.butin.length) morceaux.push(listeDe(m.butin.map(g => versObjet(g, [`${singulier(g.genre)}, niveau ${g.niveau}`, ...originesTaux(g)], caseTaux(g))), 40));
  else morceaux.push(noeud('p', 'Rien de particulier.'));
  if (m.partout.length) {
    const d = noeud('details', undefined, {className: 'e-absents'});
    d.append(noeud('summary', `Aussi sur tous les monstres (${m.partout.length})`), listeDe(m.partout.map(g => versObjet(g, [`${singulier(g.genre)}, niveau ${g.niveau}`, ...originesTaux(g)], caseTaux(g)))));
    morceaux.push(d);
  }
  if (m.grades.length > 1) {
    const t = noeud('table', undefined, {className: 'jets'}), tete = noeud('tr'), corps = noeud('tbody'), h = noeud('thead');
    tete.append(...['Niveau', 'Vie', 'PA', 'PM', 'Expérience'].map(x => noeud('th', x)));
    h.append(tete);
    corps.append(...m.grades.map(g => { const tr = noeud('tr'); tr.append(...g.map(x => noeud('td', nombre.format(x)))); return tr; }));
    t.append(h, corps);
    morceaux.push(titre('Ses niveaux'), t);
  }
  return morceaux;
}

/* Navigation : une pile de fiches au-dessus de la liste */
async function montrerFiche(position = 0, rafraichir = false) {
  const vue = encyclo.pile[encyclo.pile.length - 1], numero = ++demandeFiche;
  try {
    const fiche = await appel(`/api/encyclo-${vue.genre}?id=${vue.id}&perso=${perso ? perso.id : 0}`);
    if (numero !== demandeFiche) return;
    $('e-vue-liste').hidden = true;
    $('e-vue-fiche').hidden = false;
    $('e-accueil').hidden = encyclo.pile.length < 2;
    const ouverts = rafraichir ? [...$('e-fiche').querySelectorAll('details')].map(d => d.open) : [];
    vider($('e-fiche'), ...(vue.genre === 'objet' ? dessinerObjet(fiche) : dessinerMonstre(fiche)));
    $('e-fiche').querySelectorAll('details').forEach((d, i) => { d.open = !!ouverts[i]; });
    principal.scrollTop = position;
    if (!rafraichir) $('e-retour').focus({preventScroll: true});
  } catch (e) {
    if (numero !== demandeFiche) return;
    if (!rafraichir) encyclo.pile.pop();
    message(e.message, true);
  }
}
function ouvrirFiche(genre, id) {
  const dessus = encyclo.pile[encyclo.pile.length - 1];
  if (dessus) dessus.position = principal.scrollTop;
  else { encyclo.position = principal.scrollTop; encyclo.dernier = Number(document.activeElement?.dataset?.i ?? -1); }
  encyclo.pile.push({genre, id, position: 0});
  montrerFiche();
}
function retourListe() {
  demandeFiche++;
  encyclo.pile = [];
  $('e-vue-fiche').hidden = true;
  $('e-vue-liste').hidden = false;
  principal.scrollTop = encyclo.position;
  dessinerRangs(true);
  rangs.get(encyclo.dernier)?.querySelector('button').focus({preventScroll: true});
}
function retourFiche() {
  if (!encyclo.pile.length) return false;
  encyclo.pile.pop();
  if (encyclo.pile.length) montrerFiche(encyclo.pile[encyclo.pile.length - 1].position); else retourListe();
  return true;
}
$('e-retour').addEventListener('click', retourFiche);
$('e-accueil').addEventListener('click', retourListe);
document.addEventListener('keydown', e => {
  if ($('p-encyclo').hidden) return;
  const saisie = e.target.matches('input, select');
  if (e.key === 'Escape' && encyclo.pile.length || e.key === 'Backspace' && !saisie && encyclo.pile.length || e.key === 'ArrowLeft' && e.altKey) {
    if (retourFiche()) e.preventDefault();
  }
});

/* Ouverture de l'onglet, et taux tenus a jour (personnage, equipement, taux du serveur) */
async function suivreTaux() {
  if ($('p-encyclo').hidden || !ouvert || document.hidden || !donnees || !etat) return;
  const vue = [perso?.id, perso?.prospection, etat.taux.drop].join();
  if (vue === signature) return;
  const premiere = !signature;
  signature = vue;
  try {
    meilleurs = (await appel('/api/encyclo-taux?perso=' + (perso ? perso.id : 0))).meilleurs;
    if (encyclo.tri.objets === 'taux') filtrer(true); else dessinerRangs(true);
    if (!premiere && encyclo.pile.length) montrerFiche(principal.scrollTop, true);
  } catch (e) {
    signature = '';
  }
}
async function ouvrirEncyclo() {
  document.body.classList.toggle('sobre', !$('p-encyclo').hidden);
  if ($('p-encyclo').hidden) return;
  const neuf = !donnees;
  if (!await chargerEncyclo()) return;
  if (neuf) { montrerFiltres(); filtrer(); } else if (!encyclo.pile.length) { principal.scrollTop = encyclo.position; dessinerRangs(true); } else principal.scrollTop = encyclo.pile[encyclo.pile.length - 1].position;
  suivreTaux();
}
new MutationObserver(ouvrirEncyclo).observe($('p-encyclo'), {attributes: true, attributeFilter: ['hidden']});
// Quitter l'onglet puis revenir ne perd pas la place : menu.js previent avant d'en changer.
document.addEventListener('onglet-quitte', () => {
  if ($('p-encyclo').hidden) return;
  if (encyclo.pile.length) encyclo.pile[encyclo.pile.length - 1].position = principal.scrollTop; else encyclo.position = principal.scrollTop;
});

for (const mode of ['objets', 'monstres']) $('e-' + mode).addEventListener('click', () => {
  if (!donnees || encyclo.mode === mode) return;
  Object.assign(encyclo, {mode, famille: '', type: 0});
  montrerFiltres();
  filtrer();
});
for (const id of ['e-q', 'e-min', 'e-max']) $(id).addEventListener('input', () => filtrer());
$('e-tri').addEventListener('change', () => { encyclo.tri[encyclo.mode] = $('e-tri').value; filtrer(); });
$('e-drop').addEventListener('change', () => { encyclo.drop[encyclo.mode] = $('e-drop').checked; filtrer(); });
setInterval(suivreTaux, 1000);
