'use strict';
/* Pages des modules : forgemagie et apparats. Utilise les fonctions de menu.js. */
let vuForge = '', vuApparat = '', enLecture = false;

async function lireModules() {
  if (!catalogue || !ouvert || document.hidden || enLecture) return;
  for (const [onglet, module] of [['t-forge', 'forge'], ['t-apparat', 'apparat']]) $(onglet).hidden = !catalogue.modules[module];
  const forge = !$('p-forge').hidden, apparat = !$('p-apparat').hidden;
  if (!forge && !apparat) return;
  enLecture = true;
  try {
    if (!perso) {
      ecrire('f-etat', 'Aucun personnage connecté.');
      ecrire('a-mimi', 'Aucun personnage connecté.');
      $('f-objet').hidden = true;
      vider($('a-cases'));
      vider($('f-histo'));
      vuForge = vuApparat = '';
    } else if (forge) montrerForge(await appel('/api/forge?perso=' + perso.id));
    else montrerApparat(await appel('/api/apparats?perso=' + perso.id));
  } catch (e) {
    ecrire(forge ? 'f-etat' : 'a-mimi', e.message);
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
    ecrire('f-nom', `${o.nom} (niveau ${o.niveau})`);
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
      li.querySelector('button').disabled = !!r.refus || f.enCours;
      return li;
    }) : [noeud('li', 'Aucune rune, ni sur toi ni en banque.')]));
  }
  vider($('f-histo'), ...(f.historique.length ? f.historique.map(h => {
    const li = noeud('li'), bloc = noeud('div', `${h.resultat} : ${h.rune} sur ${h.objet}`);
    bloc.append(noeud('small', `${new Date(h.quand).toLocaleTimeString('fr-FR')}, ${h.effets || 'aucun changement'}. Reliquat ${h.reliquat}. Chances : ${h.chance[0]} % / ${h.chance[1]} %.`));
    li.append(bloc);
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
    bloc.append(noeud('h2', c.nom), noeud('p', !c.objet ? 'Rien de porté.' : c.apparence ? `${c.objet}, avec l'apparence de ${c.apparence}` : c.objet));
    if (c.apparence) {
      const b = noeud('button', 'Retirer l\'apparence', {type: 'button', className: 'second'});
      b.addEventListener('click', () => surPerso('/api/apparat-retirer', {case: c.case}, b).then(lireModules));
      bloc.append(b);
    } else if (c.choix.length) {
      const form = noeud('form', undefined, {className: 'ligne'}), etiquette = noeud('label', 'Apparence à prendre'), choix = noeud('select');
      etiquette.className = 'grand';
      choix.append(...c.choix.map(o => noeud('option', `${o.nom} (n° ${o.guid})`, {value: o.guid})));
      etiquette.append(choix);
      const b = noeud('button', 'Appliquer');
      form.append(etiquette, b);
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

for (const id of ['t-forge', 't-apparat']) $(id).addEventListener('click', lireModules);
$('perso').addEventListener('change', lireModules);
setInterval(lireModules, 1000);
