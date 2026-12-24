'use strict';
/* Mode MJ et onglet PNJ du menu Admin. Utilise les fonctions de menu.js et modules.js. */
DESSINS.pnj = 'M12 2a4.500 4.500 0 1 0 .1 0zM4 22q0-10 8-10t8 10z';
const PHRASE = {fermer: 'Au revoir.', dire: "Dis-m'en plus.", teleporter: 'Emmène-moi.', soigner: 'Soigne-moi.', boutique: 'Montre-moi ce que tu vends.', banque: 'Ouvre ma banque.', donner: 'Donne-moi ça.'};
const GESTE = {fermer: 'Ferme la discussion', dire: 'Il dit autre chose', teleporter: 'Il téléporte', soigner: 'Il soigne', boutique: 'Il ouvre sa boutique', banque: 'Il ouvre la banque', donner: 'Il donne un objet'};
let pnjVue = 'liste', pnjFiche = null, pnjVu = '', pnjCarte = 0, pnjLecture = false, pnjAttente, pnjRecherche = 0, pnjSuite = null;

const serre = texte => texte.replace(/« /g, '«\u00a0').replace(/ (»|\?|:)/g, '\u00a0$1');
new MutationObserver(() => document.body.classList.toggle('pnj-ouvert', !$('p-pnj').hidden)).observe($('p-pnj'), {attributes: true, attributeFilter: ['hidden']});

const partout = () => document.querySelector('[name=n-portee]:checked').value === 'partout';
const lirePnj = (page, reste = '') => appel(`/api/${page}?perso=${perso.id}${reste}`);

function vuePnj(vue) {
  pnjVue = vue;
  for (const v of ['liste', 'ajout', 'fiche']) $('n-vue-' + v).hidden = v !== vue;
  accordPnj();
  document.querySelector('main').scrollTop = 0;
  if (vue === 'liste') { pnjFiche = null; pnjVu = ''; montrerListePnj(); }
}

/* Appele a chaque lecture de l'etat (menu.js) */
window.montrerMj = () => {
  if (!perso || !admin) return;
  $('n-mj-actif').checked = perso.console;
  ecrire('n-mj-nom', `Mode MJ de ${perso.nom}`);
  if ($('p-pnj').hidden) return;
  // Autre carte ou autre personnage : la fiche ouverte n'a plus de sens.
  if (pnjVue !== 'liste' && pnjCarte && perso.id + '-' + perso.carte !== pnjCarte) vuePnj('liste');
  else if (pnjVue === 'liste') montrerListePnj();
};
$('n-mj-actif').addEventListener('change', e => surPerso('/api/mj', {actif: e.currentTarget.checked}, e.currentTarget));
$('t-pnj').addEventListener('click', () => perso && pnjVue === 'liste' && montrerListePnj());

/* Envoi : une reponse 428 est une question ; « Continuer » renvoie la meme demande, confirmee. */
async function agirPnj(chemin, corps, bouton, ensuite) {
  if (!perso) return message('Aucun personnage connecté.', true);
  accordPnj();
  if (bouton) bouton.disabled = true;
  let fait = false;
  try {
    message(serre((await appel(chemin, {perso: perso.id, ...corps})).message));
    fait = true;
  } catch (e) {
    if (e.code === 428) accordPnj(e.message, () => agirPnj(chemin, {...corps, confirme: true}, bouton, ensuite));
    else message(serre(e.message), true);
  } finally {
    if (bouton) bouton.disabled = false;
  }
  if (fait) {
    pnjVu = '';
    if (ensuite) await ensuite();
    else if (pnjVue === 'fiche') await ouvrirPnj(pnjFiche.modele);
    else await montrerListePnj();
  }
  return fait;
}
function accordPnj(question = '', suite = null) {
  pnjSuite = suite;
  ecrire('n-question', serre(question));
  $('n-accord').hidden = !suite;
  if (suite) $('n-non').focus();
}
$('n-oui').addEventListener('click', () => pnjSuite?.());
$('n-non').addEventListener('click', () => { accordPnj(); if (pnjVue === 'fiche') ouvrirPnj(pnjFiche.modele, true); });

/* Liste de la carte */
const phrasePnj = p => [...p.notes, ...(p.roles.length ? ['sert à : ' + p.roles.join(', ')] : [])].join(' ; ');
async function montrerListePnj() {
  if (pnjLecture || !perso?.mj) return;
  pnjLecture = true;
  try {
    const l = await lirePnj('pnj'), vu = perso.id + JSON.stringify(l);
    pnjCarte = perso.id + '-' + l.carte;
    if (vu === pnjVu) return;
    pnjVu = vu;
    vider($('n-ici'), ...l.presents.map(p => avecImage(vignette('pnj', p.modele, 'pnj'), ligne(p.nom, phrasePnj(p) || 'comme à l\'origine', 'Modifier', () => ouvrirPnj(p.modele)))));
    $('n-vide').hidden = l.presents.length > 0;
    $('n-retires-bloc').hidden = !l.retires.length;
    vider($('n-retires'), ...l.retires.map(p => avecImage(vignette('pnj', p.modele, 'pnj'), ligne(p.nom, '', 'Remettre',
      b => agirPnj('/api/pnj-place', {pnj: p.modele, geste: 'remettre'}, b)))));
    $('n-changes-bloc').hidden = !l.changes.length;
    ecrire('n-changes-titre', `Tous mes changements (${l.changes.length})`);
    const genres = {nom: 'nom', place: 'place', vente: 'boutique', dit: 'dialogue'};
    vider($('n-changes'), ...l.changes.map(c => ligne(c.nom, `${c.lieu} : ${c.genres.map(g => genres[g]).join(', ')}`, 'Annuler',
      b => agirPnj('/api/pnj-annuler', {carte: c.carte, pnj: c.modele}, b), 'second')));
  } catch (e) {
    message(e.message, true);
  } finally {
    pnjLecture = false;
  }
}
$('n-tout').addEventListener('click', e => agirPnj('/api/pnj-annuler', {tout: true}, e.currentTarget));
for (const b of document.querySelectorAll('.n-retour')) b.addEventListener('click', () => vuePnj('liste'));

/* Ajout */
async function chercherPnj() {
  const numero = ++pnjRecherche;
  try {
    const r = await lirePnj('pnj-cherche', '&q=' + encodeURIComponent($('n-q').value));
    if (numero !== pnjRecherche) return;
    ecrire('n-trouves', !r.total ? 'Aucun PNJ ne correspond.' : `${nombre.format(r.total)} PNJ` + (r.total > r.pnj.length ? `, les ${r.pnj.length} premiers. Précise le nom pour voir les autres.` : ''));
    vider($('n-resultats'), ...r.pnj.map(p => {
      const detail = [`n° ${p.modele}`, ...(p.vend ? [`vend ${p.vend} objet${p.vend > 1 ? 's' : ''}`] : []), ...p.roles].join(', ');
      const li = avecImage(vignette('pnj', p.modele, 'pnj'), ligne(p.nom, p.ici ? detail + ', déjà sur cette carte' : detail, 'Poser',
        b => agirPnj('/api/pnj-poser', {pnj: p.modele}, b, () => vuePnj('liste'))));
      li.querySelector('button').disabled = p.ici;
      return li;
    }));
  } catch (e) {
    if (numero === pnjRecherche) message(e.message, true);
  }
}
$('n-ajouter').addEventListener('click', () => { vuePnj('ajout'); $('n-q').focus(); chercherPnj(); });
$('n-q').addEventListener('input', () => { clearTimeout(pnjAttente); pnjAttente = setTimeout(chercherPnj, 200); });

/* Recherche d'un objet : un champ, cinq resultats au plus */
function chercheur(titre, texte, action) {
  const bloc = noeud('div', undefined, {className: 'n-chercheur'}), etiquette = noeud('label', titre), liste = noeud('ul', undefined, {className: 'liste'});
  const champ = noeud('input', undefined, {type: 'search', maxLength: 60, autocomplete: 'off', placeholder: 'gelano, bois de frêne, 2469…'});
  let attente, numero = 0;
  champ.addEventListener('keydown', e => { if (e.key === 'Enter') e.preventDefault(); });
  champ.addEventListener('input', () => {
    clearTimeout(attente);
    attente = setTimeout(async () => {
      const moi = ++numero;
      if (!champ.value.trim()) return vider(liste);
      try {
        const r = await appel('/api/objets?' + new URLSearchParams({perso: perso?.id || 0, q: champ.value}));
        if (moi !== numero) return;
        vider(liste, ...(r.objets.length ? r.objets.slice(0, 5).map(o => avecImage(vignette('objet', o.id, o.genre),
          ligne(o.nom, `${o.type}, niveau ${o.niveau}`, texte, b => action(o, b)))) : [noeud('li', 'Aucun objet ne correspond.')]));
      } catch (e) {
        message(e.message, true);
      }
    }, 200);
  });
  etiquette.append(champ);
  bloc.append(etiquette, liste);
  return bloc;
}

/* Fiche */
async function ouvrirPnj(modele, garder = false) {
  try {
    pnjFiche = await lirePnj('pnj-fiche', '&pnj=' + modele);
  } catch (e) {
    message(e.message, true);
    return vuePnj('liste');
  }
  if (pnjVue !== 'fiche') {
    vuePnj('fiche');
    document.querySelector('[name=n-portee][value=ici]').checked = true;
  }
  montrerFichePnj(garder);
}
function montrerFichePnj(garder = false) {
  const p = pnjFiche, large = partout();
  vider($('n-image'), vignette('pnj', p.modele, 'pnj'));
  ecrire('n-nom', p.nom);
  ecrire('n-roles', phrasePnj(p) || 'Comme à l\'origine');
  document.querySelector('[data-geste=remettre]').hidden = !p.place || !p.origine;
  if (!garder) $('n-nouveau').value = p.nom;
  $('n-nom-origine').hidden = !p.nomOrigine;
  ecrire('n-nom-info', p.nomOrigine ? serre(`À l'origine : ${p.nomOrigine}.${p.nomVu ? '' : ' Ferme et rouvre le jeu pour voir le nouveau nom.'}`) : '');

  const cle = large ? 'partout' : 'ici', autre = large ? 'ici' : 'partout';
  const vendre = (corps, b) => agirPnj('/api/pnj-vente', {pnj: p.modele, partout: large, ...corps}, b);
  ecrire('n-vend-info', !p.ventes.length && !p.enleves.length ? 'Il ne vend rien.'
    : p.ventes.length && !p.acheter ? '« Acheter » n\'apparaît sur ce PNJ qu\'après avoir relancé le jeu. Une réponse « Il ouvre sa boutique » marche aussi.' : '');
  vider($('n-ventes'), ...p.ventes.map(v => {
    const li = noeud('li'), bloc = noeud('div', v.nom), prix = noeud('input', undefined, {type: 'number', className: 'n-prix', min: 1, max: 1000000000, value: v.prix, inputMode: 'numeric'});
    bloc.append(noeud('small', [v.monnaie, ...(v.monnaie === 'kamas' ? [`se revend ${nombre.format(v.revente)}`] : []), ...(v[autre] ? [large ? 'réglé à part ici' : 'changé partout'] : [])].join(', ')));
    prix.setAttribute('aria-label', 'Prix de ' + v.nom);
    prix.addEventListener('keydown', e => { if (e.key === 'Enter') prix.blur(); });
    prix.addEventListener('change', () => prix.value === '' ? (prix.value = v.prix) : vendre({geste: 'prix', objet: v.id, prix: Number(prix.value)}, prix));
    const defaire = v[cle], b = noeud('button', defaire && !v.ajoute ? 'Origine' : 'Retirer', {type: 'button', className: 'second'});
    b.setAttribute('aria-label', `${b.textContent} : ${v.nom}`);
    b.addEventListener('click', () => vendre({geste: defaire ? 'origine' : 'retirer', objet: v.id}, b));
    li.append(vignette('objet', v.id, v.genre), bloc, prix, b);
    return li;
  }), ...p.enleves.map(v => {
    const li = avecImage(vignette('objet', v.id, v.genre), ligne(v.nom, v.ici ? 'retiré ici' : 'retiré partout', 'Remettre',
      b => vendre({geste: 'origine', objet: v.id, partout: !v.ici}, b), 'second'));
    li.className = 'n-enleve';
    return li;
  }));
  if (!$('n-objet').firstChild) $('n-objet').append(chercheur('Ajouter un objet à sa boutique', 'Vendre', async (o, b) => {
    if (await agirPnj('/api/pnj-vente', {pnj: pnjFiche.modele, partout: partout(), geste: 'ajouter', objet: o.id}, b)) vider($('n-objet').querySelector('ul'));
  }));
  $('n-ventes-origine').hidden = ![...p.ventes, ...p.enleves].some(v => v[cle]);

  if (garder) return;
  const dit = large ? p.ditPartout : p.ditIci;
  ecrire('n-dit-info', dit ? (p.parler ? '' : '« Parler » n\'apparaît sur ce PNJ qu\'après avoir relancé le jeu.')
    : !large && p.ditPartout ? 'Il dit ici le dialogue changé partout.' : large && p.ditIci ? 'Partout, il dit son dialogue d\'origine. Ici, il a le sien.' : 'Il dit son dialogue d\'origine.');
  $('n-ecrire').parentNode.hidden = !!dit;
  $('n-dit').hidden = !dit;
  $('n-dit-origine').textContent = dit ? 'Dialogue d\'origine' : 'Annuler';
  $('n-phrase').value = dit ? dit.texte : '';
  vider($('n-reponses'), ...(dit ? dit.reponses.map(ligneReponse) : []));
  compterReponses();
}
for (const b of document.querySelectorAll('[data-geste]')) b.addEventListener('click', () =>
  agirPnj('/api/pnj-place', {pnj: pnjFiche.modele, geste: b.dataset.geste}, b, b.dataset.geste === 'retirer' ? () => vuePnj('liste') : () => ouvrirPnj(pnjFiche.modele, true)));
const renommer = (corps, b) => agirPnj('/api/pnj-nom', {pnj: pnjFiche.modele, ...corps}, b, async () => { // garde un dialogue en cours d'écriture
  await ouvrirPnj(pnjFiche.modele, true);
  if (pnjFiche) $('n-nouveau').value = pnjFiche.nom;
});
$('n-renommer').addEventListener('submit', e => { e.preventDefault(); renommer({nom: $('n-nouveau').value}, e.submitter); });
$('n-nom-origine').addEventListener('click', e => renommer({origine: true}, e.currentTarget));
for (const r of document.querySelectorAll('[name=n-portee]')) r.addEventListener('change', () => { accordPnj(); montrerFichePnj(); });
$('n-ventes-origine').addEventListener('click', e => agirPnj('/api/pnj-vente', {pnj: pnjFiche.modele, partout: partout(), geste: 'toutorigine'}, e.currentTarget));

/* Dialogue */
function ligneReponse(r = {texte: PHRASE.fermer, action: 'fermer', connu: true}) {
  const bloc = noeud('div', undefined, {className: 'n-reponse'}), suite = noeud('div', undefined, {className: 'n-suite'});
  const texte = noeud('input', undefined, {type: 'text', maxLength: 90, required: true, value: r.texte, spellcheck: true}), action = noeud('select');
  texte.setAttribute('list', 'n-phrases');
  texte.setAttribute('aria-label', 'Réponse du joueur');
  action.setAttribute('aria-label', 'Ce que fait le PNJ');
  action.append(...Object.entries(GESTE).map(([cle, nom]) => noeud('option', nom, {value: cle})));
  action.value = r.action;
  const enlever = noeud('button', 'Enlever', {type: 'button', className: 'second'});
  enlever.addEventListener('click', () => { bloc.remove(); compterReponses(); $('n-reponse').focus(); });
  const attente = r.connu === false ? [noeud('p', serre('Ce texte s\'affichera après avoir relancé le jeu. D\'ici là : « Continuer ».'), {className: 'n-attente'})] : [];
  let don = r.action === 'donner' ? {id: r.a, nom: r.nom} : null;
  const montrer = () => {
    const parties = [...attente];
    if (action.value === 'dire') {
      const phrase = noeud('textarea', undefined, {maxLength: 500, rows: 2, required: true, value: r.phrase || ''}), l = noeud('label', 'Il dit alors');
      l.append(phrase);
      parties.push(l);
    } else if (action.value === 'teleporter') {
      const lieu = noeud('select'), l = noeud('label', 'Où');
      if (r.action === 'teleporter') lieu.append(noeud('option', `${r.nom}, carte ${r.a}`, {value: `${r.a},${r.b}`}));
      lieu.append(noeud('option', 'Là où je suis maintenant', {value: 'ici'}));
      for (const [groupe, nom] of [['ville', 'Villes'], ['zaap', 'Zaaps'], ['donjon', 'Donjons']]) {
        const g = noeud('optgroup', undefined, {label: nom});
        g.append(...catalogue.lieux.filter(x => x.groupe === groupe).map(x => noeud('option', x.nom, {value: 'lieu:' + x.cle})));
        lieu.append(g);
      }
      l.append(lieu);
      parties.push(l);
    } else if (action.value === 'donner') {
      if (don) {
        const ligneDon = noeud('div', undefined, {className: 'n-don'}), quantite = noeud('input', undefined, {type: 'number', min: 1, max: 100, value: r.action === 'donner' ? r.b : 1, required: true});
        const autre = noeud('button', 'Changer', {type: 'button', className: 'second'});
        quantite.setAttribute('aria-label', 'Quantité');
        autre.addEventListener('click', () => { don = null; montrer(); suite.querySelector('input').focus(); });
        ligneDon.append(noeud('b', don.nom), quantite, autre);
        parties.push(ligneDon);
      } else parties.push(chercheur('Objet donné, à chaque fois', 'Choisir', o => { don = o; montrer(); suite.querySelector('.n-don input').focus(); }));
    }
    vider(suite, ...parties);
  };
  action.addEventListener('change', () => {
    if (!texte.value.trim() || Object.values(PHRASE).includes(texte.value)) texte.value = PHRASE[action.value];
    montrer();
  });
  bloc.append(texte, enlever, action, suite);
  bloc.donnees = () => {
    const d = {texte: texte.value, action: action.value};
    if (d.action === 'dire') d.phrase = suite.querySelector('textarea').value;
    if (d.action === 'donner') {
      if (!don) throw new Error(`Choisis l'objet donné par « ${d.texte} ».`);
      d.a = don.id;
      d.b = Number(suite.querySelector('.n-don input').value);
    }
    if (d.action === 'teleporter') {
      const v = suite.querySelector('select').value;
      if (v.startsWith('lieu:')) d.lieu = v.slice(5);
      else [d.a, d.b] = v === 'ici' ? [perso.carte, perso.cellule] : v.split(',').map(Number);
    }
    return d;
  };
  montrer();
  return bloc;
}
function compterReponses() {
  $('n-reponse').disabled = $('n-reponses').children.length >= 6;
}
$('n-ecrire').addEventListener('click', () => {
  $('n-ecrire').parentNode.hidden = true;
  $('n-dit').hidden = false;
  vider($('n-reponses'), ligneReponse());
  compterReponses();
  $('n-phrase').focus();
});
$('n-reponse').addEventListener('click', () => {
  const prises = [...$('n-reponses').children].map(b => b.querySelector('input').value);
  const action = Object.keys(PHRASE).find(a => !prises.includes(PHRASE[a])) || 'fermer';
  const bloc = ligneReponse({texte: PHRASE[action], action});
  $('n-reponses').append(bloc);
  compterReponses();
  bloc.querySelector('input').focus();
});
$('n-reponses').addEventListener('input', e => {
  if (e.target.getAttribute('list') !== 'n-phrases' || !perso) return;
  clearTimeout(pnjAttente);
  const texte = e.target.value;
  pnjAttente = setTimeout(async () => {
    try {
      const {phrases} = await lirePnj('pnj-phrases', '&q=' + encodeURIComponent(texte));
      vider($('n-phrases'), ...phrases.map(p => noeud('option', undefined, {value: p})));
    } catch (erreur) { /* simple aide a la saisie */ }
  }, 200);
});
$('n-dit').addEventListener('submit', async e => {
  e.preventDefault();
  await actualiser(); // « la ou je suis maintenant » : la case a pu changer depuis la derniere lecture
  if (!perso) return;
  try {
    agirPnj('/api/pnj-dit', {pnj: pnjFiche.modele, partout: partout(), texte: $('n-phrase').value, reponses: [...$('n-reponses').children].map(b => b.donnees())}, $('n-enregistrer'));
  } catch (erreur) {
    message(erreur.message, true);
  }
});
$('n-dit-origine').addEventListener('click', e => {
  if (!(partout() ? pnjFiche.ditPartout : pnjFiche.ditIci)) return montrerFichePnj();
  agirPnj('/api/pnj-dit', {pnj: pnjFiche.modele, partout: partout(), origine: true}, e.currentTarget);
});
