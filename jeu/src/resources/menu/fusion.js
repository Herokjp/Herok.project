'use strict';
/* Onglet Fusion : le joueur choisit trois exemplaires. Stats, apercu et resultat viennent du serveur, rien n'est calcule ici.
   Le tout dans un bloc : les pages du menu partagent leurs noms. */
{
let sac = {objets: [], autres: [], necessaire: 3}, vuFusion = '', vuSac = '', persoFusion = 0;
let poses = [];             // numeros des exemplaires poses ; deux fois le meme : deux exemplaires d'une pile
let regarde = null;         // fiche montree dans « Objet »
let apercu = null;          // reponse du serveur pour les trois exemplaires poses
let obtenu = null;          // reponse de la derniere fusion, jusqu'au prochain choix
let vueApres = false, accord = false, occupe = false, repos = 0, tour = 0, tourFiche = 0, passer = null;

const nomTier = o => noeud('strong', o.nom, {className: 'nom-' + o.tier});
const teinte = tier => tier > 1 ? ` u-teintee teinte-${tier}` : '';
const groupeDe = id => sac.objets.find(g => g.exemplaires.some(e => e.id === id));
const exemplaire = id => groupeDe(id)?.exemplaires.find(e => e.id === id);
const combien = id => poses.filter(p => p === id).length;

function montrerFusion(f) {
  if (occupe) return;
  if (perso?.id !== persoFusion) {
    persoFusion = perso?.id;
    poses = [];
    regarde = apercu = obtenu = null;
    vueApres = accord = false;
  }
  const vu = (perso ? perso.id + '-' + perso.kamas : '') + JSON.stringify(f);
  if (vu === vuFusion) return;
  vuFusion = vu;
  sac = f;
  // Un exemplaire vendu, jete ou equipe entre-temps quitte sa place.
  const restent = [];
  for (const id of poses) if (restent.filter(p => p === id).length < (exemplaire(id)?.quantite || 0)) restent.push(id);
  if (restent.length < poses.length) message('Un objet choisi n\'est plus disponible dans ton sac : il a été retiré.', true);
  poses = restent;
  changer();
}

/* Choix */
function poser(id) {
  const e = exemplaire(id), n = combien(id);
  obtenu = null;
  if (n < e.quantite && poses.length < sac.necessaire) {
    poses.push(id);
    vueApres = poses.length === sac.necessaire;
  } else if (n) {
    poses.splice(poses.lastIndexOf(id), 1);
    vueApres = false;
  } else {
    message('Les trois places sont prises : enlève d\'abord un objet.', true);
    vueApres = false;
  }
  regarder(id);
  changer();
}
function enlever(place) {
  poses.splice(place, 1);
  vueApres = false;
  changer();
}
function remplir(groupe) {
  poses = [...groupe.auto];
  obtenu = null;
  vueApres = true;
  regarder(poses[0]);
  changer();
}
// Les trois places ont change : l'ancien apercu ne vaut plus rien.
function changer() {
  accord = false;
  apercu = null;
  const moi = ++tour;
  dessinerFusion();
  if (poses.length !== sac.necessaire || !perso) return;
  appel(`/api/fusion-apercu?perso=${perso.id}&exemplaires=${poses.join()}`).then(a => { if (moi === tour) apercu = a; }, e => { if (moi === tour) message(e.message, true); })
    .then(() => { if (moi === tour) dessinerFusion(); });
}
function regarder(id) {
  const moi = ++tourFiche;
  appel(`/api/fusion-objet?perso=${perso.id}&id=${id}`).then(o => { if (moi === tourFiche) { regarde = o; dessinerFusion(); } }, e => message(e.message, true));
}

/* Dessin */
const tableau = lignes => { const t = noeud('table'), b = noeud('tbody'); b.append(...lignes); t.append(b); return t; };
function rang(classe, ...cases) {
  const tr = noeud('tr', undefined, {className: classe});
  tr.append(...cases.map(c => c instanceof Node ? c : noeud('td', c)));
  return tr;
}
function ficheObjet(o, issue) {
  const stats = o.stats.map(s => rang(s.dessus ? 'dessus' : '', s.nom, noeud('td', s.valeur), s.min === undefined ? 'rune' : s.min === s.max ? 'fixe' : `(${s.min} à ${s.max})`));
  const titre = issue ? noeud('p', issue.reussi ? `Réussi ! Tier ${ROMAIN[o.tier]}, jet à ${o.jet} %` : `Raté. Gardé, jet à ${o.jet} %`, {className: issue.reussi ? 'fait' : 'rate'})
    : noeud('p', `Tier ${ROMAIN[o.tier]}, jet à ${o.jet} %` + (o.runes ? ', avec runes' : ''), {className: 'faible'});
  return [nomTier(o), titre, tableau(stats),
    ...o.degats.map(d => noeud('p', d, {className: 'faible'}))];
}
function ficheApres(a) {
  return [nomTier(a), noeud('p', `Tier ${ROMAIN[a.tier]}` + (a.chance < 100 ? ', si ça réussit' : ', réussite sûre'), {className: 'faible'}), tableau(a.stats.map(s => {
    const gain = s.apres - s.avant;
    return rang('', s.nom, gain ? `${s.avant} → ${s.apres}` : s.apres, noeud('td', gain ? `+${gain}` : '', {className: 'plus'}));
  }))];
}
function dessinerFusion() {
  if (occupe) return;
  const groupe = groupeDe(poses[0]), plein = poses.length === sac.necessaire, gardee = apercu ? poses.indexOf(apercu.exemplaires[0].id) : -1;
  for (let i = 0; i < 3; i++) {
    const place = $('u-c' + (i + 1)), id = poses[i], cle = id ? id + '-' + groupe.tier : '';
    if (place.dataset.cle !== cle) {
      place.dataset.cle = cle;
      if (id) {
        const b = noeud('button', undefined, {type: 'button', className: 'u-case' + teinte(groupe.tier), title: 'Voir ses stats'});
        b.setAttribute('aria-label', `Place ${i + 1} : ${groupe.nom}, voir ses stats`);
        b.append(vignette('objet', groupe.modele, groupe.type));
        b.addEventListener('click', () => { vueApres = false; regarder(id); dessinerFusion(); });
        const x = noeud('button', '×', {type: 'button', className: 'u-croix', title: 'Enlever'});
        x.setAttribute('aria-label', `Enlever l'objet de la place ${i + 1}`);
        x.addEventListener('click', () => enlever(i));
        vider(place, b, x, noeud('small'));
      } else vider(place, noeud('div', undefined, {className: 'u-case u-vide'}));
    }
    if (!id) continue;
    place.firstChild.classList.toggle('vu', !vueApres && regarde?.id === id);
    place.lastChild.className = i === gardee ? 'garde' : '';
    place.lastChild.textContent = !apercu ? exemplaire(id).jet + ' %' : i === gardee ? 'meilleur' : apercu.chance < 100 ? 'risqué' : 'utilisé';
  }
  document.querySelector('#u-cercle path').classList.toggle('pret', plein);
  const centre = $('u-centre'), fini = obtenu?.objet, montre = fini || apercu, cle = !montre ? '' : (fini ? 'fait' : 'futur') + montre.modele + '-' + montre.tier;
  if (centre.dataset.cle !== cle || !centre.firstChild) {
    centre.dataset.cle = cle;
    centre.className = montre ? 'pret' + teinte(montre.tier) : '';
    if (montre) { const v = vignette('objet', montre.modele, montre.type); if (!fini) v.classList.add('futur'); vider(centre, v); } else centre.textContent = '?';
  }
  centre.disabled = !montre;

  $('u-v-objet').setAttribute('aria-pressed', !vueApres);
  $('u-v-apres').setAttribute('aria-pressed', vueApres);
  let texte;
  if (fini && !vueApres) texte = ficheObjet(fini, obtenu);
  else if (vueApres) texte = apercu ? ficheApres(apercu) : [noeud('p', plein ? 'Calcul en cours…' : `Pose ${sac.necessaire - poses.length} objet${sac.necessaire - poses.length > 1 ? 's' : ''}${poses.length ? ' de plus' : ''} pour voir les stats après la fusion.`, {className: 'faible'})];
  else texte = regarde ? ficheObjet(regarde) : [noeud('p', 'Clique sur un objet de ton sac : il se pose ici et ses stats s\'affichent. Un second clic l\'enlève.', {className: 'faible'})];
  const cleFiche = JSON.stringify([vueApres, fini, vueApres ? apercu : regarde, poses.length]);
  if ($('u-fiche').dataset.cle !== cleFiche) {
    $('u-fiche').dataset.cle = cleFiche;
    vider($('u-fiche'), ...texte);
    $('u-fiche').scrollTop = 0;
  }

  const manque = groupe ? sac.necessaire - poses.length : 0;
  ecrire('u-chance', !perso ? 'Aucun personnage connecté.' : apercu ? (apercu.chance >= 100 ? `Réussite sûre : les trois objets deviennent un seul Tier ${ROMAIN[apercu.tier]}.`
    : `${apercu.chance} % de réussite. Si ça rate, tu gardes le meilleur (jet à ${apercu.exemplaires[0].jet} %) et tu perds les deux autres et les kamas.`)
    : manque ? `Encore ${manque} : ${groupe.quantite < sac.necessaire ? `il t'en manque ${sac.necessaire - groupe.quantite} dans ton sac.` : 'le même objet, au même Tier.'}`
    : fini ? 'Choisis d\'autres objets pour continuer.' : 'Il faut trois fois le même équipement, au même Tier.');
  const cout = (apercu || groupe)?.cout;
  ecrire('u-cout', cout === undefined ? '' : apercu?.empeche || `Coût : ${nombre.format(cout)} kamas`);
  $('u-cout').className = apercu?.empeche ? 'trop' : '';
  $('u-vider').hidden = !poses.length;
  $('u-fusionner').disabled = !apercu || !!apercu.empeche || Date.now() < repos;
  if (!apercu) accord = false;
  $('u-pied').hidden = accord;
  $('u-accord').hidden = !accord;
  dessinerSac(groupe);
}

function dessinerSac(groupe) {
  // Des qu'un objet est pose, on ne montre plus que cet objet-la ; ce qui ne va pas avec lui dit pourquoi.
  const filtre = groupe ? groupe.modele + '-' + groupe.tier : '', cle = filtre + vuFusion;
  if (cle !== vuSac) {
    vuSac = cle;
    const active = document.activeElement?.dataset?.ex;
    const groupes = sac.objets.filter(g => !groupe || g.modele === groupe.modele)
      .sort((a, b) => (b === groupe) - (a === groupe) || b.possible - a.possible || b.quantite - a.quantite);
    const autres = sac.autres.filter(o => !groupe || o.modele === groupe.modele);
    const blocs = groupes.map(g => {
      const refus = groupe && g !== groupe ? `Tier ${ROMAIN[g.tier]} : il faut trois objets du même Tier.` : '';
      const bloc = noeud('div', undefined, {className: 'u-groupe' + (refus ? ' u-non' : '')}), tete = noeud('header'), titre = noeud('div'), exs = noeud('div', undefined, {className: 'u-exs'});
      const manque = sac.necessaire - g.quantite;
      titre.append(noeud('b', g.nom + (g.tier > 1 ? ` (Tier ${ROMAIN[g.tier]})` : ''), {className: 'nom-' + g.tier}), noeud('small', refus ? ' ' + refus : ` niv. ${g.niveau}` + (manque > 0 ? `, il en manque ${manque}` : '')));
      tete.append(titre);
      if (g.possible && !refus) {
        const b = noeud('button', 'Remplir', {type: 'button', title: 'Pose le meilleur et les deux moins bons'});
        b.setAttribute('aria-label', 'Remplir tout seul : ' + g.nom);
        b.addEventListener('click', () => remplir(g));
        tete.append(b);
      }
      exs.append(...g.exemplaires.map(e => {
        const b = noeud('button', undefined, {type: 'button', className: 'u-ex' + (e.runes ? ' runes' : ''), title: `Jet à ${e.jet} %` + (e.runes ? ', avec runes' : '')}), image = noeud('span', undefined, {className: teinte(g.tier).trim()});
        b.dataset.ex = e.id;
        b.setAttribute('aria-label', `${g.nom}, jet à ${e.jet} %` + (e.quantite > 1 ? `, ${e.quantite} exemplaires` : ''));
        image.append(vignette('objet', g.modele, g.type));
        b.append(image, noeud('small', (e.quantite > 1 ? `x${e.quantite} ` : '') + e.jet + '%'));
        b.addEventListener('click', () => {
          if (!refus) return poser(e.id);
          message(refus, true);
          vueApres = false;
          regarder(e.id);
        });
        return b;
      }));
      bloc.append(tete, exs);
      return bloc;
    });
    if (autres.length) {
      const d = noeud('details', undefined, {open: !!groupe}), liste = noeud('ul', undefined, {className: 'liste'});
      liste.append(...autres.map(o => {
        const li = noeud('li'), bloc = noeud('div');
        bloc.append(noeud('b', o.nom + (o.tier > 1 ? ` (Tier ${ROMAIN[o.tier]})` : ''), {className: 'nom-' + o.tier}), noeud('small', o.raison));
        li.append(vignette('objet', o.modele, o.type), bloc);
        li.addEventListener('click', () => { vueApres = false; obtenu = null; regarder(o.id); });
        return li;
      }));
      d.append(noeud('summary', `Ne peuvent pas être posés (${autres.length})`), liste);
      blocs.push(d);
    }
    if (perso && !sac.objets.length) blocs.unshift(noeud('p', 'Aucun équipement à fusionner dans ton sac. Les monstres en lâchent.'));
    vider($('u-sac'), ...blocs);
    if ($('u-sac').dataset.filtre !== filtre) $('u-sac').scrollTop = 0;
    $('u-sac').dataset.filtre = filtre;
    if (active) document.querySelector(`[data-ex="${active}"]`)?.focus();
  }
  for (const b of document.querySelectorAll('.u-ex')) {
    const n = combien(Number(b.dataset.ex));
    b.classList.toggle('pose', n > 0);
    b.setAttribute('aria-pressed', n > 0);
  }
}

/* Fusion : le serveur decide et enregistre d'abord, l'animation ne fait que montrer sa reponse. */
async function fusionner(confirmation) {
  if (occupe || !apercu || !perso) return;
  occupe = true;
  $('u-fusionner').disabled = $('u-oui').disabled = $('u-non').disabled = $('u-vider').disabled = true;
  let reponse;
  try {
    reponse = await appel('/api/fusion', {perso: perso.id, exemplaires: poses, confirmation});
    repos = Date.now() + 1600; // le serveur refuse deux fusions du meme objet en 1,5 s
    $('u-accord').hidden = true;
    $('u-pied').hidden = false;
    await animer(reponse).catch(() => {}); // la fusion est faite, meme si le dessin echoue
    message(reponse.message.replace(/ Coût : .*/, ''), !reponse.reussi);
    poses = [];
    obtenu = reponse;
    vueApres = false;
    setTimeout(dessinerFusion, 1650);
  } catch (e) {
    message(e.message, true);
  }
  occupe = false;
  $('u-oui').disabled = $('u-non').disabled = $('u-vider').disabled = false;
  vuFusion = '';
  changer();
  lireModules();
  actualiser();
}

async function animer({reussi, objet}) {
  if (!ouvert || document.hidden || matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  const cercle = $('u-cercle'), centre = $('u-centre'), cible = centre.getBoundingClientRect(), jeu = [], ajoutes = [];
  const bouger = (n, images, delay, duration, easing = 'ease-out') => jeu.push(n.animate(images, {delay, duration, easing, fill: 'both'}));
  const ajouter = classe => { const n = noeud('i', undefined, {className: classe}); cercle.append(n); ajoutes.push(n); return n; };
  const zone = $('u-zone');
  zone.classList.add('u-anime');
  cercle.classList.add(!reussi ? 'u-gris' : objet.tier > 2 ? 'u-or' : 'u-bleu');
  $('u-chance').textContent = 'Fusion en cours…';
  for (let i = 1; i <= 3; i++) {
    const c = $('u-c' + i).firstChild, r = c.getBoundingClientRect(), echelle = c.offsetWidth ? r.width / c.offsetWidth : 1;
    const x = (cible.left + cible.width / 2 - r.left - r.width / 2) / echelle, y = (cible.top + cible.height / 2 - r.top - r.height / 2) / echelle;
    for (const n of [...$('u-c' + i).children].slice(1)) bouger(n, [{opacity: 1}, {opacity: 0}], 0, 120);
    bouger(c, [{transform: 'none', opacity: 1}, {transform: `translate(${-x * .16}px, ${-y * .16}px) scale(1.08)`, opacity: 1, offset: .3},
      {transform: `translate(${x}px, ${y}px) scale(.45)`, opacity: .9, offset: .97}, {transform: `translate(${x}px, ${y}px) scale(.3)`, opacity: 0}], 0, 620, 'ease-in');
  }
  // Le resultat prend la place de l'apercu au moment du choc.
  const neuf = vignette('objet', objet.modele, objet.type);
  bouger(centre.firstChild, [{opacity: 1}, {opacity: 0}], 0, 200);
  neuf.classList.add('u-neuf', 'teinte-' + objet.tier); // la couleur ne dit rien avant le choc
  centre.append(neuf);
  ajoutes.push(neuf);
  if (reussi) {
    bouger(ajouter('u-eclat'), [{transform: 'scale(.2)', opacity: 0}, {transform: 'scale(.9)', opacity: 1, offset: .25}, {transform: 'scale(1.5)', opacity: 0}], 560, 760);
    for (let i = 0; i < 14; i++) {
      const angle = i / 14 * 2 * Math.PI + .2, loin = i % 2 ? 72 : 52;
      bouger(ajouter('u-etincelle'), [{transform: 'none', opacity: 0}, {transform: 'none', opacity: 1, offset: .05}, {transform: `translate(${Math.cos(angle) * loin}px, ${Math.sin(angle) * loin}px) scale(.3)`, opacity: 0}], 620, 700);
    }
    bouger(neuf, [{transform: 'scale(.3)', opacity: 0}, {transform: 'scale(1.18)', opacity: 1, offset: .55}, {transform: 'none', opacity: 1}], 640, 640);
  } else {
    bouger(ajouter('u-eclat'), [{transform: 'scale(.4)', opacity: 0}, {transform: 'scale(.8)', opacity: .7, offset: .3}, {transform: 'scale(1)', opacity: 0}], 580, 620);
    bouger(centre, [0, -3, 3, -2, 1, 0].map(x => ({transform: `translateX(${x}px)`})), 620, 320, 'linear');
    bouger(neuf, [{opacity: 0, filter: 'grayscale(1)'}, {opacity: 1, filter: 'grayscale(1)', offset: .5}, {opacity: 1, filter: 'none'}], 700, 600);
  }
  passer = () => { for (const a of jeu) a.finish(); };
  // Fenetre fermee ou cachee : ne jamais attendre une animation que le navigateur a mise en pause.
  await Promise.race([Promise.all(jeu.map(a => a.finished)), new Promise(r => setTimeout(r, 2000))]);
  passer = null;
  for (const a of jeu) a.cancel();
  for (const n of ajoutes) n.remove();
  zone.classList.remove('u-anime');
  cercle.classList.remove('u-gris', 'u-or', 'u-bleu');
}
$('u-zone').addEventListener('click', () => passer?.());
const fermetureMenu = window.menuFerme;
window.menuFerme = () => { passer?.(); fermetureMenu(); };

$('u-v-objet').addEventListener('click', () => { vueApres = false; dessinerFusion(); });
$('u-v-apres').addEventListener('click', () => { vueApres = true; dessinerFusion(); });
$('u-centre').addEventListener('click', () => { vueApres = !obtenu; dessinerFusion(); });
$('u-vider').addEventListener('click', () => { poses = []; vueApres = false; changer(); });
$('u-fusionner').addEventListener('click', () => {
  if (!apercu?.confirmation) return fusionner('');
  const [garde, ...perdus] = apercu.exemplaires;
  ecrire('u-alerte', perdus.some(e => e.runes) ? `Attention : un objet qui sera utilisé porte des runes, elles seront perdues.${garde.runes ? ' Celles du meilleur sont gardées.' : ''}`
    : 'Le meilleur objet porte des runes : elles sont gardées. Les deux autres seront utilisés.');
  accord = true;
  dessinerFusion();
  $('u-non').focus();
});
$('u-oui').addEventListener('click', () => fusionner(apercu?.confirmation || ''));
$('u-non').addEventListener('click', () => { accord = false; dessinerFusion(); });
window.montrerFusion = montrerFusion; // appele par lireModules (modules.js)
}
