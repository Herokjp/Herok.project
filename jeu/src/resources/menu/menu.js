'use strict';
const $ = id => document.getElementById(id);
const nombre = new Intl.NumberFormat('fr-FR');
const jeton = document.querySelector('meta[name=jeton]').content;
const TAUX = {xp: 'Expérience', drop: 'Butin', kamas: 'Kamas', job: 'Métiers', fm: 'Forgemagie', honor: 'Honneur'};
let catalogue = null, etat = null, perso = null, groupe = '', tauxTouches = false, minuterie, admin = false;

function normal(texte) {
  return texte.toLowerCase().replace(/œ/g, 'oe').normalize('NFD').replace(/\p{M}/gu, '').replace(/[^a-z0-9]+/g, ' ').trim();
}

// Tout texte venu du serveur passe par textContent, jamais par du HTML.
function noeud(balise, texte, attributs = {}) {
  const n = document.createElement(balise);
  if (texte !== undefined) n.textContent = texte;
  Object.assign(n, attributs);
  return n;
}
const vider = (cible, ...enfants) => cible.replaceChildren(...enfants);
const ecrire = (id, texte) => { if ($(id).textContent !== texte) $(id).textContent = texte; };

function message(texte, erreur = false) {
  const m = $('message');
  clearTimeout(minuterie);
  m.className = erreur ? 'erreur' : '';
  m.textContent = texte;
  minuterie = setTimeout(() => { m.textContent = ''; }, erreur ? 9000 : 5000);
}

async function appel(chemin, corps) {
  const options = {headers: {'X-Menu-Jeton': jeton}, cache: 'no-store'};
  if (corps) {
    options.method = 'POST';
    options.headers['Content-Type'] = 'application/json';
    options.body = JSON.stringify(corps);
  }
  let reponse, contenu;
  try {
    reponse = await fetch(chemin, options);
    contenu = await reponse.json();
  } catch (e) {
    throw new Error('Le serveur de jeu ne répond pas. Vérifie qu\'il est lancé.');
  }
  if (!reponse.ok) throw Object.assign(new Error(contenu.message), {code: reponse.status});
  return contenu;
}

async function agir(chemin, corps, bouton) {
  if (bouton) bouton.disabled = true;
  try {
    const texte = (await appel(chemin, corps)).message;
    // Une fusion ratee est acceptee par le serveur, mais s'affiche en rouge.
    message(texte, chemin === '/api/fusion' && texte.startsWith('Fusion ratée'));
    // Dans la fenetre du jeu, laisser voir le coffre qui s'ouvre, le personnage qui part ou les cases de départ.
    if (corps.action === 'coffre' || corps.action === 'placer' || (chemin === '/api/autopilote' && texte.startsWith('Autopilote vers '))) fermerMenu();
    return true;
  } catch (e) {
    message(e.message, true);
    return false;
  } finally {
    if (bouton) bouton.disabled = false;
    actualiser();
  }
}

function surPerso(chemin, corps, bouton) {
  if (!perso) return message('Aucun personnage connecté. Entre en jeu avec ton personnage, puis recommence.', true);
  return agir(chemin, {perso: perso.id, ...corps}, bouton);
}

/* Dans la fenetre du jeu : preloader.js ouvre /?jeu=1 dans un panneau, appelle menuOuvert et menuFerme, et le ferme quand l'adresse finit par #fermer */
const enJeu = new URLSearchParams(location.search).has('jeu');
let ouvert = true, titreJeu = '';
document.documentElement.classList.toggle('jeu', enJeu);
$('fermer').hidden = !enJeu;
function fermerMenu() {
  if (!enJeu) return;
  location.hash = 'fermer';
  history.replaceState(null, '', '/?jeu=1');
}
$('fermer').addEventListener('click', fermerMenu);
window.menuFerme = () => { ouvert = false; };
window.menuOuvert = (titre, menu) => {
  ouvert = true;
  $('menus').hidden = !!menu; // un preloader.js d'avant les menus separes n'en nomme aucun : la page garde alors sa propre rangee
  if (menu) montrerMenu(menu);
  $('message').textContent = '';
  menuTitre(titre);
};
// Le personnage de la fenetre a pu changer : appele aussi menu ferme, pour montrer ou cacher le bouton Admin.
let manques = 0;
window.menuTitre = titre => {
  titreJeu = titre;
  manques = 0;
  Promise.resolve(enCours).then(actualiser);
};

let enCours = null;
const actualiser = () => (enCours ??= lireEtat().finally(() => { enCours = null; }));
async function lireEtat() {
  try {
    if (!catalogue) preparer(await appel('/api/catalogue'));
    etat = await appel('/api/etat');
  } catch (e) {
    if (e.code === 401 && !dejaRecharge()) return location.reload();
    avis(e.message);
    return;
  }
  const choix = $('perso'), ancien = Number(choix.value), avant = perso?.nom;
  // Dans le jeu, le menu est celui du personnage nomme dans le titre de sa fenetre, pas celui d'une autre fenetre.
  const nom = titreJeu.split(/[^\p{L}\p{N}-]+/u)[0];
  const mien = etat.persos.find(p => p.nom === nom) || etat.persos.find(p => p.equipe.includes(nom));
  if (mien) etat.persos = [mien];
  const ids = etat.persos.map(p => p.id + p.nom + p.niveau).join();
  if (choix.dataset.ids !== ids) {
    choix.dataset.ids = ids;
    vider(choix, ...(etat.persos.length
      ? etat.persos.map(p => noeud('option', `${p.nom}, ${p.classe} niveau ${p.niveau}`, {value: p.id}))
      : [noeud('option', 'Aucun personnage connecté', {value: ''})]));
    // Apres « Jouer », la fenetre est a un autre heros : prendre celui de la meme equipe.
    const suite = etat.persos.find(p => p.id === ancien) || etat.persos.find(p => p.equipe.includes(avant));
    if (suite) choix.value = suite.id;
    choix.disabled = !etat.persos.length;
    document.body.classList.toggle('seul', etat.persos.length < 2);
  }
  montrerPerso();
  // Personnage introuvable (il entre en jeu, ou la fenetre passe d'un heros a l'autre) : relire avant de conclure.
  if (!enJeu) montrerAdmin(!!perso?.mj);
  else if (mien) { manques = 0; montrerAdmin(mien.mj); }
  else if (titreJeu) {
    if (++manques > 1) montrerAdmin(false);
    if (manques < 6) setTimeout(actualiser, 1500);
  }
  montrerTaux();
  montrerDonjons();
  montrerHeros();
  window.montrerMj?.(); // pnj.js
}

// Un seul rechargement automatique quand le jeton a change (serveur redemarre), pour ne jamais boucler.
function dejaRecharge() {
  try {
    const dernier = Number(sessionStorage.getItem('recharge') || 0);
    sessionStorage.setItem('recharge', Date.now());
    return Date.now() - dernier < 20000;
  } catch (e) {
    return true;
  }
}

/* Menu Admin et actions .mj-seul de l'encyclopedie. Le serveur refuse de toute facon ces demandes a un compte joueur. */
function montrerAdmin(oui) {
  admin = oui;
  document.body.classList.toggle('mj', oui);
  for (const o of onglets) if (o.dataset.menu === 'admin') o.hidden = !oui || (o.id === 't-pnj' && !catalogue.modules.pnj);
  if (oui && !objetsVus) chercherObjets();
}

function avis(texte) {
  $('avis').hidden = !texte;
  ecrire('avis', texte || '');
}

function montrerPerso() {
  perso = etat.persos.find(p => p.id === Number($('perso').value)) || null;
  ecrire('a-etat', perso?.auto || '');
  $('a-stop').hidden = !perso?.auto;
  $('resume').hidden = !perso;
  $('p-anim').hidden = !perso || perso.sansSorts === undefined;
  if (!$('p-anim').hidden) {
    $('p-anim-sorts').checked = perso.sansSorts;
    $('p-anim-morts').checked = perso.sansMorts;
  }
  if (!perso) {
    avis('Connecte-toi au jeu avec un personnage : il apparaîtra ici tout seul.');
    for (const id of ['p-xp', 'p-capital', 'p-sorts', 'p-reserve']) ecrire(id, '');
    $('p-barre').value = 0;
    vider($('p-metiers'));
    vider($('e-metiers'));
    delete $('p-metiers').dataset.vu;
    return;
  }
  avis(perso.occupe && `${perso.nom} ${perso.occupe}`);
  ecrire('r-kamas', nombre.format(perso.kamas));
  ecrire('r-energie', nombre.format(perso.energie));
  $('b-energie').value = perso.energie;
  ecrire('r-lieu', `${perso.zone} [${perso.x},${perso.y}]`);
  ecrire('p-capital', `(${nombre.format(perso.capital)} en réserve)`);
  ecrire('p-sorts', `(${nombre.format(perso.pointsSorts)} en réserve)`);
  ecrire('p-reserve', `En réserve : ${nombre.format(perso.capital)} points de caractéristiques, ${nombre.format(perso.pointsSorts)} points de sorts.`);
  const max = perso.niveau >= catalogue.niveauMax;
  ecrire('p-xp', max ? `Niveau ${perso.niveau}, le maximum.`
    : `Niveau ${perso.niveau}. Encore ${nombre.format(perso.xpFin - perso.xp)} points d'expérience avant le suivant.`);
  $('p-barre').value = max ? 1 : (perso.xp - perso.xpDebut) / Math.max(1, perso.xpFin - perso.xpDebut);
  if (perso.vie === undefined) return;
  ecrire('r-vie', `${nombre.format(perso.vie)} / ${nombre.format(perso.vieMax)}`);
  ecrire('r-pods', `${nombre.format(perso.pods)} / ${nombre.format(perso.podsMax)}`);
  $('b-pods').max = Math.max(1, perso.podsMax);
  $('b-pods').value = perso.pods;
  const vu = perso.id + JSON.stringify(perso.metiers);
  if ($('p-metiers').dataset.vu !== vu) {
    $('p-metiers').dataset.vu = vu;
    const appris = catalogue.metiers.filter(m => perso.metiers[m.id]);
    $('e-sans-metier').hidden = appris.length > 0;
    vider($('e-metiers'), ...appris.map(m => { const li = noeud('li', m.nom); li.append(noeud('b', `niveau ${perso.metiers[m.id]}`)); return li; }));
    vider($('p-metiers'), ...appris.map(m => ligne(m.nom, `Niveau ${perso.metiers[m.id]}`,
      'Oublier', b => confirm(`Oublier le métier ${m.nom} ? Son niveau sera perdu.`) && surPerso('/api/metier-oublier', {id: m.id}, b), 'second')));
  }
}

function ligne(titre, detail, texte, action, classe = '') {
  const li = noeud('li'), bloc = noeud('div', titre), bouton = noeud('button', texte, {type: 'button', className: classe});
  bloc.append(noeud('small', detail));
  bouton.setAttribute('aria-label', `${texte} : ${titre}`);
  bouton.addEventListener('click', () => action(bouton));
  li.append(bloc, bouton);
  return li;
}

const avecImage = (image, li) => { li.prepend(image); return li; };
const avecModifier = (o, li) => { li.lastChild.before(window.boutonModifier?.(o.id, o.nom) || ''); return li; }; // objets.js

/* Preparation unique des listes */
function preparer(donnees) {
  catalogue = donnees;
  const familles = {};
  for (const t of catalogue.types) (familles[t.famille] ??= []).push(t);
  for (const nom of ['Équipement', 'Armes et outils', 'Consommables', 'Ressources', 'Divers']) {
    if (!familles[nom]) continue;
    const g = noeud('optgroup', undefined, {label: nom});
    g.append(...familles[nom].sort((a, b) => a.nom.localeCompare(b.nom, 'fr')).map(t => noeud('option', t.nom, {value: t.id})));
    $('o-type').append(g);
  }
  $('o-qte').max = catalogue.quantiteMax;
  $('p-niveau').max = $('p-niveau').value = catalogue.niveauMax;
  $('p-metier-niveau').max = $('p-metier-niveau').value = catalogue.metierMax;
  for (const [mage, nom] of [[false, 'Métiers'], [true, 'Forgemagie']]) {
    const g = noeud('optgroup', undefined, {label: nom});
    g.append(...catalogue.metiers.filter(m => m.mage === mage).sort((a, b) => a.nom.localeCompare(b.nom, 'fr')).map(m => noeud('option', m.nom, {value: m.id})));
    $('p-metier').append(g);
  }
  $('p-sort').append(...catalogue.sorts.sort((a, b) => a.nom.localeCompare(b.nom, 'fr')).map(s => noeud('option', s.nom, {value: s.id})));
  for (const [cle, nom] of Object.entries(TAUX)) {
    const l = noeud('label', nom), i = noeud('input', undefined, {type: 'number', min: 1, max: catalogue.tauxMax, required: true, id: 's-' + cle});
    i.addEventListener('input', () => { tauxTouches = true; });
    l.append(i);
    $('s-taux').append(l);
  }
  for (const [onglet, module] of [['t-forge', 'forge'], ['t-apparat', 'apparat'], ['t-fusion', 'tiers'], ['t-auto', 'auto']]) $(onglet).hidden = !catalogue.modules[module];
  suivreMenus();
  montrerLieux();
  montrerDestinations();
}

/* Heros et coffre partage */
async function montrerHeros() {
  if ($('p-heros').hidden && $('h-equipe').dataset.vu) return; // une premiere lecture dit si le coffre et les heros existent
  let h;
  try {
    h = await appel('/api/heros?perso=' + (perso ? perso.id : 0));
  } catch (e) {
    return;
  }
  const vu = JSON.stringify(h);
  if ($('h-equipe').dataset.vu === vu) return;
  $('h-equipe').dataset.vu = vu;
  const faire = (action, nom) => b => surPerso('/api/heros-action', {action, nom}, b);
  vider($('h-equipe'), ...h.equipe.map(p => {
    if (p.joue) {
      const li = noeud('li'), bloc = noeud('div', p.nom);
      bloc.append(noeud('small', `Niveau ${p.niveau}, ` + (h.placement ? 'clique sur sa case dans le jeu' : 'dans ta fenêtre du jeu')));
      li.append(bloc);
      return li;
    }
    const li = ligne(p.nom, `Niveau ${p.niveau}` + (p.passe ? ', passe ses tours' : ''), ...(h.placement ? ['Placer', faire('placer', p.nom)] : ['Jouer', faire('jouer', p.nom)]));
    if (h.placement) return li;
    for (const [texte, action] of [[p.passe ? 'Rejouer' : 'Passer', 'passer'], ['Retirer', 'deconnecter']]) {
      const aide = action === 'passer' ? (p.passe ? 'Jouer de nouveau ses tours en combat' : 'Passer ses tours en combat') : 'Déconnecter ce personnage';
      const b = noeud('button', texte, {type: 'button', className: 'second', title: aide});
      b.setAttribute('aria-label', `${aide} : ${p.nom}`);
      b.addEventListener('click', () => faire(action, p.nom)(b));
      li.append(b);
    }
    return li;
  }));
  vider($('h-autres'), ...h.autres.map(p => ligne(p.nom, `Niveau ${p.niveau}`, 'Connecter', faire('connecter', p.nom))));
  $('h-vide').hidden = h.autres.length > 0;
  window.montrerPlaces?.(h); // creation.js
  $('t-heros').hidden = !h.heros;
  $('h-coffre').hidden = !h.coffre;
}

/* Objets */
let recherche = 0, objetsVus = 0, attente;
async function chercherObjets(suite = false) {
  if (!perso) return;
  const numero = ++recherche;
  const p = new URLSearchParams({perso: perso.id, q: $('o-q').value, type: $('o-type').value, min: $('o-min').value, max: $('o-max').value, debut: suite ? objetsVus : 0});
  try {
    const r = await appel('/api/objets?' + p);
    if (numero !== recherche) return;
    const lignes = r.objets.map(o => avecModifier(o, avecImage(vignette('objet', o.id, o.genre), ligne(o.nom, `${o.type}, niveau ${o.niveau}, ${o.pods} pod${o.pods > 1 ? 's' : ''}, n° ${o.id}`, 'Donner', b => {
      const quantite = Number($('o-qte').value);
      surPerso('/api/objet', {id: o.id, quantite, parfait: $('o-parfait').checked}, b);
    }))));
    if (suite) $('o-liste').append(...lignes); else vider($('o-liste'), ...lignes);
    objetsVus = (suite ? objetsVus : 0) + lignes.length;
    ecrire('o-total', r.total ? `${nombre.format(r.total)} objet${r.total > 1 ? 's' : ''}` : 'Aucun objet ne correspond. Essaie un autre mot ou enlève un filtre.');
    $('o-plus').hidden = objetsVus >= r.total;
  } catch (e) {
    if (numero === recherche) message(e.message, true);
  }
}
$('f-objets').addEventListener('input', () => { clearTimeout(attente); attente = setTimeout(chercherObjets, 200); });
$('f-objets').addEventListener('submit', e => { e.preventDefault(); chercherObjets(); });
$('o-plus').addEventListener('click', () => chercherObjets(true));
for (const b of document.querySelectorAll('[data-qte]')) b.addEventListener('click', () => { $('o-qte').value = b.dataset.qte; });

/* Personnage */
for (const f of document.querySelectorAll('form[data-action]')) f.addEventListener('submit', e => {
  e.preventDefault();
  surPerso(f.dataset.action, {[f.dataset.champ]: Number(f.querySelector('input').value)}, e.submitter);
});
for (const b of document.querySelectorAll('[data-direct]')) b.addEventListener('click', () => surPerso(b.dataset.direct, {}, b));
$('f-kamas').addEventListener('submit', e => {
  e.preventDefault();
  surPerso('/api/kamas', {montant: Number($('p-kamas').value) * Number(e.submitter?.value || 1)}, e.submitter);
});
$('f-sort').addEventListener('submit', e => { e.preventDefault(); surPerso('/api/sort', {id: Number($('p-sort').value)}, e.submitter); });
$('f-metier').addEventListener('submit', e => {
  e.preventDefault();
  surPerso('/api/metier', {id: Number($('p-metier').value), niveau: Number($('p-metier-niveau').value)}, e.submitter);
});
$('perso').addEventListener('change', () => { montrerPerso(); if (!enJeu) montrerAdmin(!!perso?.mj); montrerHeros(); });
$('t-heros').addEventListener('click', () => setTimeout(montrerHeros));
$('h-coffre').addEventListener('click', e => surPerso('/api/heros-action', {action: 'coffre', nom: ''}, e.currentTarget));
for (const c of [$('p-anim-sorts'), $('p-anim-morts')]) c.addEventListener('change', () =>
  surPerso('/api/animations', {sorts: $('p-anim-sorts').checked, morts: $('p-anim-morts').checked}, c));

/* Teleportation */
function montrerLieux() {
  const mots = normal($('l-q').value).split(' ').filter(Boolean);
  const lieux = catalogue.lieux.filter(l => (!groupe || l.groupe === groupe) && mots.every(m => normal(l.nom).includes(m)));
  const genres = {ville: 'Ville', zaap: 'Zaap', donjon: 'Donjon'};
  vider($('l-liste'), ...lieux.map(l => ligne(l.nom, `${genres[l.groupe]}, [${l.x},${l.y}], carte ${l.carte}`, 'Y aller', b => surPerso('/api/teleport', {lieu: l.cle}, b))));
  $('l-liste').hidden = !lieux.length;
  $('l-vide').hidden = lieux.length > 0;
}
$('l-q').addEventListener('input', () => catalogue && montrerLieux());
for (const b of document.querySelectorAll('[data-groupe]')) b.addEventListener('click', () => {
  groupe = b.dataset.groupe;
  for (const autre of document.querySelectorAll('[data-groupe]')) autre.setAttribute('aria-pressed', autre === b);
  if (catalogue) montrerLieux();
});
function montrerDestinations() {
  const mots = normal($('a-q').value).split(/\s+/).filter(Boolean);
  const genres = {ville: 'Ville', zaap: 'Zaap', donjon: 'Donjon'};
  const lieux = catalogue.lieux.filter(l => mots.every(m => normal(l.nom).includes(m)));
  vider($('a-liste'), ...lieux.map(l => ligne(l.nom, `${genres[l.groupe]}, [${l.x},${l.y}]`, 'Y aller à pied', b => surPerso('/api/autopilote', {lieu: l.cle}, b))));
  $('a-liste').hidden = !lieux.length;
  $('a-vide').hidden = lieux.length > 0;
}
$('a-q').addEventListener('input', () => catalogue && montrerDestinations());
$('a-stop').addEventListener('click', e => surPerso('/api/autopilote', {stop: true}, e.currentTarget));
$('f-auto').addEventListener('submit', e => {
  e.preventDefault();
  surPerso('/api/autopilote', {x: Number($('a-x').value), y: Number($('a-y').value)}, e.submitter);
});
$('f-coord').addEventListener('submit', async e => {
  e.preventDefault();
  const x = Number($('l-x').value), y = Number($('l-y').value);
  try {
    const {cartes} = await appel(`/api/cartes?perso=${perso ? perso.id : 0}&x=${x}&y=${y}`);
    vider($('l-cartes'), ...cartes.map(c => ligne(c.zone, `[${x},${y}], carte ${c.carte}`, 'Y aller', b => surPerso('/api/teleport', {carte: c.carte}, b))));
    ecrire('l-cartes-info', !cartes.length ? `Aucune carte en [${x},${y}].`
      : cartes.length > 1 ? 'Plusieurs cartes ont ces coordonnées : extérieur, maisons, souterrains.' : '');
  } catch (erreur) {
    message(erreur.message, true);
  }
});
$('f-carte').addEventListener('submit', e => {
  e.preventDefault();
  const corps = {carte: Number($('l-carte').value)};
  if ($('l-cellule').value !== '') corps.cellule = Number($('l-cellule').value);
  surPerso('/api/teleport', corps, e.submitter);
});

/* Serveur */
$('s-zaaps').addEventListener('change', () => { tauxTouches = true; });
function montrerTaux() {
  if (!etat.taux) return; // aucun compte MJ en jeu
  if (!tauxTouches) {
    for (const cle in TAUX) if (document.activeElement !== $('s-' + cle)) $('s-' + cle).value = etat.taux[cle];
    $('s-zaaps').checked = etat.taux.zaaps;
  }
  ecrire('s-zaaps-info', 'Décocher n\'enlève pas les zaaps déjà débloqués.');
  const e = etat.enregistre;
  if (e.xp === undefined) return ecrire('s-etat', 'Le fichier de configuration n\'est pas lisible.');
  const ecarts = Object.keys(TAUX).filter(c => String(etat.taux[c]) !== String(e[c])).map(c => `${TAUX[c]} ${e[c]}`);
  if (etat.taux.zaaps !== e.zaaps) ecarts.push(`tous les zaaps : ${e.zaaps ? 'oui' : 'non'}`);
  ecrire('s-etat', ecarts.length ? `En ce moment, certains réglages sont temporaires. Au redémarrage, le serveur reprendra : ${ecarts.join(', ')}.`
    : 'Les réglages en cours sont ceux enregistrés.');
}
$('f-taux').addEventListener('submit', async e => {
  e.preventDefault();
  const corps = {zaaps: $('s-zaaps').checked, garder: e.submitter?.value === 'oui'};
  for (const cle in TAUX) corps[cle] = Number($('s-' + cle).value);
  if (await surPerso('/api/taux', corps, e.submitter)) tauxTouches = false;
});
let donjonsTouches = false;
$('f-donjons').addEventListener('input', () => { donjonsTouches = true; });
function montrerDonjons() {
  $('s-dutyfree').checked = etat.dutyfree;
  const d = etat.donjons;
  if (!d || donjonsTouches) return;
  $('s-donjons').checked = d.actif;
  Object.assign($('s-donjons-salles'), {min: d.min, max: d.max, value: d.salles});
}
$('f-donjons').addEventListener('submit', async e => {
  e.preventDefault();
  if (await surPerso('/api/donjons', {actif: $('s-donjons').checked, salles: Number($('s-donjons-salles').value)}, e.submitter)) donjonsTouches = false;
});
$('s-dutyfree').addEventListener('change', async e => {
  if (!await surPerso('/api/dutyfree', {ouvert: e.target.checked}, e.target)) e.target.checked = !!etat.dutyfree;
});
$('s-sauver').addEventListener('click', e => surPerso('/api/sauver', {}, e.currentTarget));

/* Menus : un bouton du jeu chacun (preloader.js), avec ses onglets (data-menu dans index.html). Un onglet cache par son module disparait, un menu vide aussi. */
const MENUS = {outils: 'Personnage', encyclo: 'Encyclopédie', atelier: 'Atelier', voyage: 'Voyage', heros: 'Héros', admin: 'Admin'};
const dernier = {}; // dernier onglet ouvert de chaque menu
let menusVus = '';
const ongletsDe = menu => onglets.filter(o => o.dataset.menu === menu && !o.hidden);
const menusPresents = () => Object.keys(MENUS).filter(m => ongletsDe(m).length);
function montrerMenu(menu) {
  const voulu = ongletsDe(menu).length ? menu : menusPresents()[0], choix = ongletsDe(voulu);
  if (courant.dataset.menu === voulu && !courant.hidden) return habiller();
  ouvrir(choix.includes(dernier[voulu]) ? dernier[voulu] : choix[0]);
}
function habiller() {
  const menu = courant.dataset.menu;
  document.body.dataset.menu = menu;
  document.title = MENUS[menu];
  ecrire('titre', MENUS[menu]);
  for (const o of onglets) o.classList.toggle('ailleurs', o.dataset.menu !== menu);
  document.querySelector('nav').hidden = ongletsDe(menu).length < 2;
  for (const b of $('menus').children) {
    b.hidden = !ongletsDe(b.dataset.menu).length;
    b.setAttribute('aria-pressed', b.dataset.menu === menu);
  }
}
// Dit a preloader.js quels boutons montrer : l'adresse finit un instant par #menus-outils,encyclo...
function suivreMenus() {
  if (!catalogue) return;
  montrerMenu(courant.dataset.menu);
  const liste = menusPresents().join();
  if (liste === menusVus) return;
  menusVus = liste;
  if (!enJeu) return;
  location.hash = 'menus-' + liste;
  history.replaceState(null, '', '/?jeu=1');
}

/* Onglets */
const onglets = [...document.querySelectorAll('[role=tab]')];
const defilement = new Map(); // place de chaque onglet dans sa page
let courant = onglets[0];
function ouvrir(onglet) {
  const cadre = document.querySelector('main');
  if (onglet !== courant) {
    document.dispatchEvent(new Event('onglet-quitte')); // l'encyclopedie note sa place elle-meme
    defilement.set(courant, cadre.scrollTop);
  }
  courant = dernier[onglet.dataset.menu] = onglet;
  for (const o of onglets) {
    const actif = o === onglet;
    o.setAttribute('aria-selected', actif);
    o.tabIndex = actif ? 0 : -1;
    $(o.getAttribute('aria-controls')).hidden = !actif;
  }
  cadre.scrollTop = defilement.get(onglet) || 0;
  habiller();
}
onglets.forEach(o => {
  o.addEventListener('click', () => ouvrir(o));
  o.addEventListener('keydown', e => {
    const pas = {ArrowRight: 1, ArrowLeft: -1}[e.key];
    if (!pas) return;
    const voisins = ongletsDe(o.dataset.menu), suivant = voisins[(voisins.indexOf(o) + pas + voisins.length) % voisins.length];
    ouvrir(suivant);
    suivant.focus();
  });
});
for (const [menu, nom] of Object.entries(MENUS)) {
  const b = noeud('button', nom, {type: 'button'});
  b.dataset.menu = menu;
  b.addEventListener('click', () => montrerMenu(menu));
  $('menus').append(b);
}
habiller();
const guetteur = new MutationObserver(suivreMenus);
for (const o of onglets) guetteur.observe(o, {attributes: true, attributeFilter: ['hidden']});

actualiser();
setInterval(() => { if (ouvert && !document.hidden) actualiser(); }, 3000);
document.addEventListener('visibilitychange', () => { if (!document.hidden) actualiser(); });
