'use strict';
/* Creer un personnage depuis l'onglet Heros. Le serveur verifie tout ; ici, seulement le formulaire. */
(() => {
const CLASSES = [['Féca', 'Protège l\'équipe avec ses armures et ses glyphes.'], ['Osamodas', 'Invoque des créatures et les renforce.'],
  ['Enutrof', 'Trouve plus de butin et ralentit les ennemis.'], ['Sram', 'Se rend invisible et pose des pièges.'],
  ['Xélor', 'Retire des PA et se téléporte.'], ['Écaflip', 'Tape fort, au corps à corps, avec une part de chance.'],
  ['Éniripsa', 'Soigne l\'équipe.'], ['Iop', 'Fonce au contact et fait de gros dégâts.'], ['Crâ', 'Tire de très loin.'],
  ['Sadida', 'Invoque des poupées et empoisonne.'], ['Sacrieur', 'Encaisse les coups et en tire sa force.'], ['Pandawa', 'Porte et lance alliés et ennemis.']];
const PALETTE = {ffffff: 'blanc', c8c8c8: 'gris clair', '7d7d7d': 'gris', '2b2b2b': 'noir', f6d3ae: 'peau claire', d9a066: 'peau mate', '8a5a33': 'brun', '4e2f1b': 'brun foncé',
  fff08a: 'blond', ffd21f: 'jaune', ff9a1f: 'orange', d9541e: 'roux', e02b2b: 'rouge', '8e1414': 'bordeaux', ff8fc0: 'rose', d02fa0: 'magenta',
  b07ae8: 'lilas', '6a2fb0': 'violet', '7fc8ff': 'bleu clair', '2f7fe0': 'bleu', '1c3a8a': 'bleu nuit', '35c0b0': 'turquoise', '7ed050': 'vert clair', '2a7a2f': 'vert'};
const couleurs = [null, null, null]; // null : la couleur d'origine de la classe
let creationEnCours = false;

const choisi = nom => Number($('c-form').elements[nom].value);
const image = (src, secours) => {
  const img = noeud('img', undefined, {alt: '', src});
  img.addEventListener('error', secours);
  return img;
};

CLASSES.forEach(([nom], i) => {
  const l = noeud('label'), carte = noeud('span', nom);
  l.append(noeud('input', undefined, {type: 'radio', name: 'classe', value: i + 1, checked: i === 7}), carte);
  $('c-classes').append(l);
});
couleurs.forEach((_, i) => {
  const l = noeud('label'), s = noeud('span', `Teinte ${i + 1}`);
  s.prepend(noeud('i'));
  l.append(noeud('input', undefined, {type: 'radio', name: 'zone', value: i, checked: !i}), s);
  $('c-zones').append(l);
});
for (const [hex, nom] of [...Object.entries(PALETTE), [null, 'Couleur d\'origine']]) {
  const b = noeud('button', hex ? undefined : nom, {type: 'button', title: nom, className: hex ? '' : 'c-origine second'});
  b.setAttribute('aria-label', nom);
  if (hex) b.style.background = '#' + hex;
  b.dataset.couleur = hex || '';
  b.addEventListener('click', () => { couleurs[choisi('zone')] = hex; apercu(); });
  $('c-palette').append(b);
}

function silhouette() { // sans les images du client
  const ns = 'http://www.w3.org/2000/svg', svg = document.createElementNS(ns, 'svg');
  svg.setAttribute('viewBox', '0 0 40 64');
  const traits = ['M20 2a10 10 0 1 0 .1 0zM10 8q10-9 20 0l-2-7H12z', 'M9 24h22l3 20h-6v-6H12v6H6z', 'M12 39h16v22h-6V46h-4v15h-6z'];
  traits.forEach((d, i) => {
    const p = document.createElementNS(ns, 'path');
    p.setAttribute('d', d);
    p.style.fill = '#' + (couleurs[i] || ['d9a066', 'b4ac8d', '7d7d7d'][i]);
    svg.append(p);
  });
  return svg;
}

let apercuVu = '';
function apercu() {
  const classe = choisi('classe'), sexe = choisi('sexe'), zone = choisi('zone'), [nom, role] = CLASSES[classe - 1];
  ecrire('c-role', `${nom} : ${role.charAt(0).toLowerCase()}${role.slice(1)}`);
  $('c-zones').querySelectorAll('i').forEach((i, n) => { i.style.background = couleurs[n] ? '#' + couleurs[n] : ''; });
  for (const b of $('c-palette').children) b.setAttribute('aria-pressed', b.dataset.couleur === (couleurs[zone] || ''));
  const src = `/img/perso/${classe}-${sexe}-${couleurs.map(c => c || 'x').join('-')}.svg`;
  if (src === apercuVu) return;
  apercuVu = src;
  $('c-apercu').setAttribute('aria-label', `Aperçu : ${nom}, ${sexe ? 'femme' : 'homme'}`);
  vider($('c-apercu'), catalogue?.images ? image(src, () => { if (src === apercuVu) vider($('c-apercu'), silhouette()); }) : silhouette());
}
$('c-form').addEventListener('change', apercu);

window.montrerPlaces = h => {
  const plein = h.comptePris >= h.compteMax;
  $('c-ouvrir').disabled = !perso || plein;
  ecrire('c-places', !perso ? '' : plein ? `Compte plein : ${h.comptePris} personnages, le maximum. Libère une place depuis l'écran de choix du jeu.`
    : `${h.comptePris} personnage${h.comptePris > 1 ? 's' : ''} sur ${h.compteMax} sur le compte de ${perso.nom}`);
};

function montrerCreation(oui) {
  $('h-listes').hidden = oui;
  $('c-form').hidden = !oui;
  document.querySelector('main').scrollTop = 0;
  if (!oui) return $('c-ouvrir').focus();
  if (catalogue?.images && !$('c-classes').querySelector('img'))
    $('c-classes').querySelectorAll('span').forEach((s, i) => { const img = image(`/img/classe/${i + 1}.svg`, () => img.remove()); s.prepend(img); });
  apercu();
  $('c-nom').focus();
}
$('c-ouvrir').addEventListener('click', () => montrerCreation(true));
$('c-retour').addEventListener('click', () => montrerCreation(false));
$('c-hasard').addEventListener('click', async () => {
  try {
    $('c-nom').value = (await appel('/api/heros-nom')).nom;
  } catch (e) {
    message(e.message, true);
  }
});

$('c-form').addEventListener('submit', async e => {
  e.preventDefault();
  if (creationEnCours) return; // double clic
  if (!perso) return message('Aucun personnage connecté. Entre en jeu avec ton personnage, puis recommence.', true);
  creationEnCours = $('c-creer').disabled = true;
  const corps = {perso: perso.id, nom: $('c-nom').value, classe: choisi('classe'), sexe: choisi('sexe'), appeler: $('c-appeler').checked};
  couleurs.forEach((c, i) => { corps['couleur' + (i + 1)] = c ? parseInt(c, 16) : -1; });
  try {
    const texte = (await appel('/api/heros-creer', corps)).message;
    $('c-nom').value = '';
    montrerCreation(false);
    message(texte, texte.includes('pas appelé'));
  } catch (erreur) {
    message(erreur.message, true);
    $('c-nom').focus();
  } finally {
    creationEnCours = $('c-creer').disabled = false;
    actualiser();
  }
});

delete $('h-equipe').dataset.vu; // si la premiere lecture est arrivee avant ce fichier
})();
