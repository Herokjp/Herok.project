'use strict';
/* Admin > Objets : modifier un objet (modele ou exemplaire). Utilise les fonctions de menu.js, modules.js et encyclo.js. */
const modif = {vue: 'recherche', fiche: null, portee: 'tous', brouillon: {}, joueur: 0, suite: null, lecture: 0, retour: 'recherche'};
const lireObjets = (page, reste = '') => appel(`/api/objets-${page}?perso=${perso ? perso.id : 0}${reste}`);
const espacer = texte => texte.replace(/« /g, '«\u00a0').replace(/ (»|\?|:|%)/g, '\u00a0$1');
const boutonM = (texte, action, classe = '') => {
  const b = noeud('button', texte, {type: 'button', className: classe});
  b.addEventListener('click', () => action(b));
  return b;
};

/* Page : la recherche deja la devient une vue parmi quatre */
{
  const section = $('p-objets'), vues = {recherche: noeud('div'), sac: noeud('div'), changes: noeud('div'), fiche: noeud('form', undefined, {autocomplete: 'off', noValidate: true})};
  vues.recherche.append(...section.childNodes);
  for (const [nom, vue] of Object.entries(vues)) { vue.id = 'm-' + nom; vue.hidden = nom !== 'recherche'; section.append(vue); }
  const acces = noeud('div', undefined, {className: 'boutons', id: 'm-acces', hidden: true});
  acces.append(boutonM('Modifier un de mes objets', () => vueObjets('sac')), boutonM('Objets modifiés', () => vueObjets('changes'), 'second'));
  vues.recherche.prepend(acces);
  const accord = noeud('div', undefined, {id: 'm-accord', hidden: true});
  accord.setAttribute('role', 'alertdialog');
  accord.setAttribute('aria-labelledby', 'm-question');
  accord.append(noeud('p', '', {id: 'm-question'}), boutonM('Continuer', () => modif.suite?.()), ' ', boutonM('Annuler', () => accordObjet(), 'second'));
  accord.lastChild.id = 'm-non';
  section.append(accord);
}
new MutationObserver(() => document.body.classList.toggle('objet-ouvert', !$('p-objets').hidden && modif.vue !== 'recherche')).observe($('p-objets'), {attributes: true, subtree: true, attributeFilter: ['hidden']});

function vueObjets(vue) {
  modif.vue = vue;
  accordObjet();
  for (const v of ['recherche', 'sac', 'changes', 'fiche']) $('m-' + v).hidden = v !== vue;
  document.querySelector('main').scrollTop = 0;
  if (vue === 'sac') montrerSac();
  if (vue === 'changes') montrerChanges();
}
const barreRetour = (...reste) => {
  const barre = noeud('div', undefined, {className: 'e-barre'});
  barre.append(boutonM('Retour', () => vueObjets(modif.vue === 'fiche' ? modif.retour : 'recherche')), ...reste);
  return barre;
};

/* Boutons « Modifier » : lignes de la recherche (menu.js) et fiche de l'encyclopedie (encyclo.js) */
window.boutonModifier = (id, nom) => {
  if (!catalogue?.modules.objets) return '';
  const b = boutonM('Modifier', () => {
    ouvrir($('t-objets'));
    ouvrirObjet({id}, 'recherche');
  }, 'second');
  b.setAttribute('aria-label', 'Modifier : ' + nom);
  return b;
};

/* Envoi : une reponse 428 est une question ; « Continuer » renvoie la meme demande, confirmee. */
async function agirObjet(chemin, corps, bouton, ensuite) {
  if (!perso) return message('Aucun personnage connecté.', true);
  accordObjet();
  if (bouton) bouton.disabled = true;
  let fait = false;
  try {
    message(espacer((await appel('/api/objets-' + chemin, {perso: perso.id, ...corps})).message));
    fait = true;
  } catch (e) {
    if (e.code === 428) accordObjet(e.message, () => agirObjet(chemin, {...corps, confirme: true}, bouton, ensuite));
    else message(espacer(e.message), true);
  } finally {
    if (bouton) bouton.disabled = false;
  }
  if (!fait) return;
  // Niveaux, pods et effets ont pu changer : la recherche et l'encyclopedie sont relues.
  chercherObjets();
  donnees = null;
  signature = '';
  if (encyclo.pile.length) { encyclo.pile = []; $('e-vue-fiche').hidden = true; $('e-vue-liste').hidden = false; }
  actualiser();
  await ensuite();
}
function accordObjet(question = '', suite = null) {
  modif.suite = suite;
  ecrire('m-question', espacer(question));
  $('m-accord').hidden = !suite;
  if (suite) $('m-non').focus();
}

/* Sac et equipement */
const detailObjet = o => [`Niveau ${o.niveau}`, ...(o.quantite > 1 ? [`${nombre.format(o.quantite)} exemplaires`] : []), ...(o.porte ? ['porté'] : []), ...(o.change ? ['déjà modifié'] : [])].join(', ');
async function montrerSac() {
  const vue = $('m-sac'), numero = ++modif.lecture;
  modif.joueur = perso?.id;
  const q = noeud('input', undefined, {type: 'search', maxLength: 60, autocomplete: 'off', placeholder: 'Chercher dans mes objets'}), liste = noeud('ul', undefined, {className: 'liste'}), vide = noeud('p', '', {className: 'discret'});
  q.setAttribute('aria-label', 'Chercher dans mes objets');
  try {
    const {objets} = await lireObjets('sac');
    if (numero !== modif.lecture) return;
    const filtrerSac = () => {
      const mots = normal(q.value).split(' '), choix = objets.filter(o => mots.every(m => normal(o.nom).includes(m)));
      vider(liste, ...choix.slice(0, 200).map(o => {
        const li = avecImage(vignette('objet', o.modele, o.genre), ligne(o.nom + ' ', detailObjet(o), 'Modifier', () => ouvrirObjet({guid: o.guid}, 'sac')));
        if (o.tier > 1) li.querySelector('small').before(etiquetteTier(o.tier));
        return li;
      }));
      vide.textContent = !objets.length ? 'Aucun équipement sur ce personnage.' : !choix.length ? 'Aucun objet ne correspond.' : choix.length > 200 ? 'Les 200 premiers sont montrés. Précise le nom.' : '';
    };
    q.addEventListener('input', filtrerSac);
    vider(vue, barreRetour(q), liste, vide);
    filtrerSac();
  } catch (e) {
    vider(vue, barreRetour());
    message(e.message, true);
  }
}

/* Objets modifies */
async function montrerChanges() {
  const vue = $('m-changes');
  try {
    const l = await lireObjets('changes'), refaire = caseExemplaires('Remettre aussi les exemplaires déjà créés');
    const annuler = (genre, id) => b => agirObjet('annuler', {genre, id, ...(genre === 'modele' ? {exemplaires: refaire.firstChild.checked} : {})}, b, montrerChanges);
    const plusModifier = (li, quoi) => { li.lastChild.before(boutonM('Modifier', () => ouvrirObjet(quoi, 'changes'), 'second')); return li; };
    const parties = [barreRetour()];
    if (!l.modeles.length && !l.exemplaires.length) parties.push(noeud('p', 'Aucun objet modifié. Cherche un objet, puis « Modifier ».'));
    if (l.modeles.length) parties.push(noeud('h2', 'Tous les exemplaires'), listeM(l.modeles.map(o => plusModifier(avecImage(vignette('objet', o.modele, o.genre), ligne(o.nom, `${o.type}, niveau ${o.niveau}`, 'Annuler', annuler('modele', o.modele), 'second')), {id: o.modele}))));
    if (l.exemplaires.length) parties.push(noeud('h2', 'Un seul exemplaire'), listeM(l.exemplaires.map(o => avecImage(vignette('objet', o.modele, o.genre), ligne(o.nom, o.lieu, 'Annuler', annuler('exemplaire', o.guid), 'second')))));
    if (l.modeles.length || l.exemplaires.length) {
      const fin = noeud('div', undefined, {className: 'boutons'});
      fin.append(boutonM('Tout annuler', b => agirObjet('annuler', {tout: true, exemplaires: refaire.firstChild.checked}, b, montrerChanges), 'second'));
      if (l.modeles.length) parties.push(refaire, noeud('p', 'Sans cette case, les exemplaires déjà créés gardent leurs stats. Avec elle, leurs jets, runes et exos sont perdus ; le tier reste.'));
      parties.push(fin);
    }
    vider(vue, ...parties);
  } catch (e) {
    vider(vue, barreRetour());
    message(e.message, true);
  }
}
const listeM = lignes => { const ul = noeud('ul', undefined, {className: 'liste'}); ul.append(...lignes); return ul; };
function caseExemplaires(texte, action) {
  const l = noeud('label', undefined, {className: 'case'}), c = noeud('input', undefined, {type: 'checkbox'});
  if (action) c.addEventListener('change', () => action(c.checked));
  l.append(c, ' ' + texte);
  return l;
}

/* Fiche */
async function ouvrirObjet(quoi, retour) {
  if (!perso) return message('Aucun personnage connecté.', true);
  try {
    const f = await lireObjets('fiche', quoi.guid ? '&guid=' + quoi.guid : '&id=' + quoi.id);
    const copie = effets => effets.map(e => [...e]);
    Object.assign(modif, {fiche: f, retour, joueur: perso.id, portee: quoi.guid && !quoi.tous ? 'un' : 'tous', brouillon: {
      tous: {effets: copie(f.effets), niveau: f.niveau, pods: f.pods, prix: f.prix, arme: f.arme && [...f.arme], sansConditions: f.sansConditions, exemplaires: false, parfait: false},
      un: {effets: copie(f.effetsExemplaire || [])},
    }});
  } catch (e) {
    return message(e.message, true);
  }
  vueObjets('fiche');
  montrerFicheObjet();
}
const genreEffet = id => modif.fiche.genres.find(g => g.id === id);
const deArme = g => /l'arme$/.test(g.groupe);
function champM(titre, valeur, min, max, action) {
  const l = noeud('label', titre), i = noeud('input', undefined, {type: 'number', min, max, value: valeur, inputMode: 'numeric'});
  i.addEventListener('input', () => { action(i.value === '' ? null : Number(i.value)); apercu(); });
  l.append(i);
  return l;
}
function ligneEffet(b, e, seul) {
  const g = genreEffet(e[0]), li = noeud('li', undefined, {className: 'm-effet'}), unique = seul && !deArme(g);
  const valeur = (rang, nom) => {
    const i = noeud('input', undefined, {type: 'number', min: 1, max: g.max, value: e[rang], inputMode: 'numeric'});
    i.setAttribute('aria-label', `${g.nom}, ${nom}`);
    i.addEventListener('input', () => { e[rang] = i.value === '' ? null : Number(i.value); if (unique) e[2] = e[1]; apercu(); });
    return i;
  };
  const enlever = boutonM('×', () => { b.effets.splice(b.effets.indexOf(e), 1); montrerFicheObjet(true); $('m-ajout').focus(); }, 'second m-x');
  enlever.setAttribute('aria-label', 'Enlever : ' + g.nom);
  enlever.title = 'Enlever';
  li.append(noeud('span', g.nom), ...(unique ? [valeur(1, 'valeur')] : [valeur(1, 'minimum'), noeud('i', 'à'), valeur(2, 'maximum')]), enlever);
  return li;
}

function montrerFicheObjet(garder = false) {
  const f = modif.fiche, seul = modif.portee === 'un', b = modif.brouillon[modif.portee], vue = $('m-fiche'), cadre = document.querySelector('main'), place = cadre.scrollTop;
  const parties = [barreRetour()], carte = noeud('div', undefined, {className: 'e-carte'}), bloc = noeud('div');
  bloc.append(noeud('strong', f.nom), noeud('span', `${singulier(f.type)}, niveau ${f.niveau}, n° ${f.modele}`));
  if (f.modeleChange) bloc.append(noeud('span', 'Modifié pour tous les exemplaires'));
  if (f.change) bloc.append(noeud('span', 'Cet exemplaire est modifié'));
  if (f.tier > 1) bloc.append(etiquetteTier(f.tier));
  carte.append(vignette('objet', f.modele, f.genre), bloc);
  parties.push(carte);

  if (f.guid) {
    const portees = noeud('div', undefined, {className: 'c-choix', id: 'm-portee'});
    portees.setAttribute('role', 'radiogroup');
    portees.setAttribute('aria-label', 'Ce qui change');
    for (const [cle, texte] of [['un', 'Seulement celui-ci'], ['tous', 'Tous les exemplaires']]) {
      const l = noeud('label'), r = noeud('input', undefined, {type: 'radio', name: 'm-portee', value: cle, checked: modif.portee === cle});
      r.addEventListener('change', () => { modif.portee = cle; accordObjet(); montrerFicheObjet(); document.querySelector('[name=m-portee]:checked').focus(); });
      l.append(r, noeud('span', texte));
      portees.append(l);
    }
    parties.push(portees);
  }
  parties.push(noeud('p', seul ? 'Seul cet exemplaire change.' + (f.quantite > 1 ? ` Il sortira de sa pile de ${nombre.format(f.quantite)}.` : '') + (f.tier > 1 ? ' Écris les valeurs finales, bonus de tier compris.' : '')
    : f.refus ? 'Vaut pour tous les exemplaires, tout de suite.' : 'Les prochains exemplaires donnés, achetés, fabriqués ou lâchés auront ces stats.' + (f.guid ? '' : ' Pour n\'en changer qu\'un, passe par « Modifier un de mes objets ».')));

  parties.push(noeud('h2', 'Effets'));
  if (f.refus) parties.push(noeud('p', f.refus));
  else {
    const ul = noeud('ul', undefined, {className: 'm-effets'});
    ul.append(...b.effets.map(e => ligneEffet(b, e, seul)));
    if (!b.effets.length) parties.push(noeud('p', 'Aucun effet pour l\'instant.'));
    parties.push(ul);
    const choix = noeud('select', undefined, {id: 'm-ajout'}), groupes = new Map();
    choix.setAttribute('aria-label', 'Effet à ajouter');
    for (const g of f.genres) {
      if (!g.propose || (deArme(g) && !f.arme) || (!deArme(g) && b.effets.some(e => e[0] === g.id))) continue;
      if (!groupes.has(g.groupe)) groupes.set(g.groupe, noeud('optgroup', undefined, {label: g.groupe}));
      groupes.get(g.groupe).append(noeud('option', g.nom, {value: g.id}));
    }
    choix.append(...groupes.values());
    const ajout = noeud('div', undefined, {className: 'm-ajout'});
    ajout.append(choix, boutonM('Ajouter', () => {
      if (!choix.value) return;
      b.effets.push([Number(choix.value), 1, 1]);
      montrerFicheObjet(true);
      const i = $('m-fiche').querySelector('.m-effet:last-child input');
      i.focus();
      i.select();
    }));
    parties.push(ajout);
  }

  if (!seul) {
    const base = noeud('div', undefined, {className: 'm-champs'});
    base.append(champM('Niveau requis', b.niveau, 1, 200, v => { b.niveau = v; }), champM('Poids (pods)', b.pods, 0, 1000, v => { b.pods = v; }), champM('Prix (kamas)', b.prix, 0, 10000000, v => { b.prix = v; }));
    parties.push(noeud('h2', 'Niveau, poids, prix'), base, noeud('p', '', {id: 'm-revente'}));
    if (b.arme) {
      const arme = noeud('div', undefined, {className: 'm-champs'});
      for (const [rang, titre, min, max] of [[0, 'Coût en PA', 1, 20], [1, 'Portée min.', 0, 63], [2, 'Portée max.', 1, 63], [3, 'Critique : 1 sur', 0, 1000], [5, 'Bonus critique', 0, 1000], [4, 'Échec : 1 sur', 0, 1000]])
        arme.append(champM(titre, b.arme[rang], min, max, v => { b.arme[rang] = v; }));
      parties.push(noeud('h2', 'Arme'), arme, noeud('p', '0 : jamais de critique, ou jamais d\'échec. Le jeu ne laisse pas viser plus loin que la portée d\'origine.'));
    }
    if (f.conditions.length) {
      const sans = caseExemplaires('Enlever les conditions pour s\'équiper', v => { b.sansConditions = v; apercu(); });
      sans.firstChild.checked = b.sansConditions;
      parties.push(noeud('h2', 'Conditions'), noeud('p', f.conditions.join(', ')), sans);
    }
  }
  parties.push(noeud('h2', 'Résultat'), noeud('ul', undefined, {className: 'e-effets', id: 'm-apercu'}));

  const actions = noeud('div', undefined, {className: 'm-actions'});
  if (!seul && !f.refus) {
    const parfait = caseExemplaires('Avec des jets parfaits', v => { b.parfait = v; });
    parfait.firstChild.checked = b.parfait;
    parfait.hidden = !b.exemplaires;
    const deja = caseExemplaires('Changer aussi les exemplaires déjà là', v => { b.exemplaires = v; parfait.hidden = !v; });
    deja.firstChild.checked = b.exemplaires;
    parties.push(deja, parfait, noeud('p', 'Leurs jets, leurs runes et leurs exos actuels seront perdus ; leur tier reste. Sans cette case, ils gardent leurs stats.'));
  }
  actions.append(noeud('button', 'Enregistrer', {id: 'm-enregistrer'}));
  if (seul ? f.change : f.modeleChange) actions.append(boutonM(seul ? 'Remettre ses stats d\'avant' : 'Remettre l\'objet d\'origine', bouton =>
    agirObjet('annuler', seul ? {genre: 'exemplaire', id: f.guid} : {genre: 'modele', id: f.modele, exemplaires: b.exemplaires}, bouton, relireFiche), 'second'));
  parties.push(actions);
  vider(vue, ...parties);
  if (garder) cadre.scrollTop = place;
  apercu();
}

const phraseEffet = ([id, min, max]) => {
  const t = genreEffet(id).texte;
  return t.replace('#', max > min ? `${nombre.format(min)} à ${t.startsWith('-') ? '-' : ''}${nombre.format(max)}` : nombre.format(min));
};
function apercu() {
  const f = modif.fiche, seul = modif.portee === 'un', b = modif.brouillon[modif.portee], cible = $('m-apercu'), lignes = [];
  const li = (texte, classe = '') => lignes.push(noeud('li', espacer(texte), {className: classe}));
  if (!seul) {
    li(`Niveau ${b.niveau ?? '?'}, ${nombre.format(b.pods ?? 0)} pods` + (f.conditions.length ? b.sansConditions ? ', sans condition' : ', conditions d\'origine' : ''));
    if (b.arme) {
      const [pa, min, max, cc, ec, bonus] = b.arme;
      li(`${pa ?? '?'} PA par coup, portée ${min === max ? max : `${min} à ${max}`}, ${cc > 1 ? `critique 1/${cc} (+${bonus})` : 'pas de critique'}, ${ec ? `échec 1/${ec}` : 'jamais d\'échec'}`, 'arme');
    }
    ecrire('m-revente', b.prix === null ? '' : `Il se revend ${nombre.format(Math.floor(b.prix / 10))} kamas.`);
  }
  for (const e of f.refus ? [] : b.effets) {
    const mauvais = e[1] === null || e[2] === null || e[1] < 1 || e[2] < e[1];
    li(mauvais ? genreEffet(e[0]).nom + ' : valeurs à corriger' : phraseEffet(e), mauvais || genreEffet(e[0]).groupe === 'Malus' ? 'malus' : deArme(genreEffet(e[0])) ? 'degats' : '');
  }
  for (const [texte] of f.autres) li(texte + (f.refus ? '' : ' (reste tel quel)'), 'autre');
  if (!lignes.length) li('Aucun effet');
  vider(cible, ...lignes);
}

const relireFiche = () => { const f = modif.fiche, tous = modif.portee === 'tous'; return ouvrirObjet(f.guid ? {guid: f.guid, tous} : {id: f.modele}, modif.retour); };
$('m-fiche').addEventListener('submit', e => {
  e.preventDefault();
  const f = modif.fiche, b = modif.brouillon[modif.portee];
  const vides = [...b.effets.flat(), ...(modif.portee === 'un' ? [] : [b.niveau, b.pods, b.prix, ...(b.arme || [])])];
  if (vides.includes(null)) return message('Il manque une valeur. Remplis chaque case, ou enlève l\'effet.', true);
  if (b.effets.some(x => x[2] < x[1])) return message('Un maximum est plus petit que son minimum.', true);
  if (modif.portee === 'un') agirObjet('exemplaire', {guid: f.guid, effets: b.effets}, $('m-enregistrer'), () => f.quantite > 1 ? vueObjets('sac') : relireFiche());
  else agirObjet('modele', {id: f.modele, ...b, arme: b.arme || null}, $('m-enregistrer'), relireFiche);
});

/* Appele a chaque lecture de l'etat (menu.js) : l'objet d'un autre personnage n'a plus de sens. */
{
  const avant = window.montrerMj;
  window.montrerMj = () => {
    avant?.();
    $('m-acces').hidden = !catalogue.modules.objets;
    if (modif.vue === 'recherche' || modif.vue === 'changes' || !perso || modif.joueur === perso.id) return;
    if (modif.vue === 'sac') montrerSac();
    else if (modif.fiche?.guid) vueObjets('sac');
  };
}
