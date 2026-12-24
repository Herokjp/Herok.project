'use strict';
// --- Blocage reseau : ce client ne peut joindre que ce PC (127.0.0.1, localhost, ::1) ---
// Execute avant le jeu, puis dans chaque page (setPreloads). Le chargeur d'origine est tout en bas.
;(function () {
  const estLocal = h => {
    h = String(h).toLowerCase().replace(/^\[|\]$/g, '')
    return h === 'localhost' || h === '::1' || /^(::ffff:)?127\.\d{1,3}\.\d{1,3}\.\d{1,3}$/.test(h)
  }
  let fs, path, net
  try { fs = require('fs'); path = require('path'); net = require('net') } catch (e) { return } // page en bac a sable : pas de Node

  // Journal : hote et port seulement, sans doublon, 200 lignes au plus. A cote du dossier "client".
  const journal = path.join(__dirname, '..', '..', '..', 'hotes-refuses.txt')
  const dejaVu = new Set()
  function noter (hote, port) {
    const l = (String(hote).replace(/[^\w.:\[\]-]/g, '?').slice(0, 200) || '?') + (port ? ' port ' + port : '')
    if (dejaVu.has(l) || dejaVu.size >= 200) return
    try {
      try { fs.readFileSync(journal, 'utf8').split('\r\n').forEach(x => x && dejaVu.add(x)) } catch (e) {}
      if (dejaVu.has(l) || dejaVu.size >= 200) return
      dejaVu.add(l)
      fs.appendFileSync(journal, l + '\r\n')
    } catch (e) {}
  }
  function refus (appel, code, hote, port) {
    noter(hote, port)
    const e = new Error(`${appel} ${code} ${hote}${port ? ':' + port : ''}`)
    return Object.assign(e, { errno: code, code, syscall: appel, hostname: hote, address: hote, port, blocageLocal: true })
  }

  // Une erreur de blocage que personne n'ecoute ne doit pas ouvrir de fenetre d'erreur ni arreter le jeu.
  const emettre = process.emit
  process.emit = function (ev, e) {
    if (ev === 'uncaughtException' && e && e.blocageLocal) return true
    return emettre.apply(this, arguments)
  }

  // net, et donc aussi tls, http, https, http2 et ws, qui passent tous par Socket.connect
  const connect = net.Socket.prototype.connect
  net.Socket.prototype.connect = function (...args) {
    const a = Array.isArray(args[0]) ? args[0] : args
    let hote, port, tube
    if (a[0] && typeof a[0] === 'object') { hote = a[0].host; port = a[0].port; tube = a[0].path }
    else if (typeof a[0] === 'string' && !(Number(a[0]) >= 0)) tube = a[0]
    else { port = a[0]; if (typeof a[1] === 'string') hote = a[1] }
    let ok
    if (tube) {
      hote = String(tube)
      ok = process.platform !== 'win32' || /^[\\/]{2}[.?][\\/]pipe[\\/]/i.test(hote) // jamais \\autre-pc\pipe
    } else ok = !hote || estLocal(hote)
    if (ok) return connect.apply(this, args)
    const e = refus('connect', 'ECONNREFUSED', hote, tube ? 0 : port)
    this.connecting = true
    process.nextTick(() => { this.connecting = false; this.destroy(e) })
    return this
  }

  // dns : seuls ce PC et les adresses deja numeriques (aucune requete) passent
  const dns = require('dns')
  const nomOk = h => !h || estLocal(h) || net.isIP(String(h))
  const lookup = dns.lookup
  dns.lookup = function (h, o, cb) {
    if (nomOk(h)) return lookup.apply(this, arguments)
    cb = typeof o === 'function' ? o : cb
    const e = refus('getaddrinfo', 'ENOTFOUND', h)
    process.nextTick(() => cb && cb(e))
    return {}
  }
  const plookup = dns.promises.lookup
  dns.promises.lookup = function (h) {
    return nomOk(h) ? plookup.apply(this, arguments) : Promise.reject(refus('getaddrinfo', 'ENOTFOUND', h))
  }
  const cibles = [[dns, 0], [dns.Resolver.prototype, 0], [dns.promises, 1], [dns.promises.Resolver.prototype, 1]]
  for (const [obj, promesse] of cibles) {
    for (const n of Object.getOwnPropertyNames(obj)) {
      if (!/^(resolve|reverse$)/.test(n) || typeof obj[n] !== 'function') continue
      obj[n] = function (h, ...r) {
        const e = refus('query', 'ECONNREFUSED', h)
        if (promesse) return Promise.reject(e)
        const cb = r.pop()
        process.nextTick(() => typeof cb === 'function' && cb(e))
        return {}
      }
    }
  }

  // UDP
  const udp = require('dgram').Socket.prototype
  const envoi = udp.send
  const refusUdp = (s, hote, port, cb) => {
    const e = refus('send', 'ENETUNREACH', hote, port)
    process.nextTick(() => { if (typeof cb === 'function') cb(e); else if (s.listenerCount('error')) s.emit('error', e) })
  }
  udp.send = function (...a) {
    const cb = typeof a[a.length - 1] === 'function' ? a[a.length - 1] : undefined
    // send(msg, [debut, longueur,] port, [adresse]) : l'adresse est la seule chaine apres le message qui n'est pas un nombre
    const i = a.findIndex((x, n) => n > 0 && typeof x === 'string' && !(Number(x) >= 0))
    if (i < 0 || estLocal(a[i])) return envoi.apply(this, a)
    refusUdp(this, a[i], a[i - 1], cb)
  }
  const lier = udp.connect
  udp.connect = function (port, hote, cb) {
    if (typeof hote !== 'string' || !hote || estLocal(hote)) return lier.apply(this, arguments)
    refusUdp(this, hote, port, cb)
  }

  // Le blocage ci-dessus voit les vrais noms ; sans ces variables ils seraient caches derriere le proxy mort du lanceur.
  for (const v of Object.keys(process.env)) if (/^https?_proxy$/i.test(v)) delete process.env[v]

  if (process.type !== 'browser') return

  // --- Chromium (pages, Flash, services internes) ---
  const { app } = require('electron')
  app.commandLine.appendSwitch('host-resolver-rules', 'MAP * ~NOTFOUND , EXCLUDE 127.0.0.1 , EXCLUDE localhost , EXCLUDE ::1')
  app.commandLine.appendSwitch('proxy-server', '127.0.0.1:9')
  app.commandLine.appendSwitch('proxy-bypass-list', '127.0.0.1;localhost;[::1]')

  const interdite = adr => {
    let u
    try { u = new URL(adr) } catch (e) { return false }
    if (!/^(https?|wss?|ftp):$/.test(u.protocol) || estLocal(u.hostname)) return false
    noter(u.hostname, u.port || { 'http:': 80, 'ws:': 80, 'ftp:': 21 }[u.protocol] || 443)
    return true
  }
  // Un seul ecouteur est possible par session : si le jeu pose le sien, il est appele apres le notre.
  const motif = f => new RegExp('^' + (f === '<all_urls>' ? '' : f.replace(/[.+?^${}()|[\]\\]/g, '\\$&').replace(/^\*:/, '\\w+:').replace(/\*/g, '.*') + '$'))
  function proteger (ses) {
    const wr = ses.webRequest
    const poser = wr.onBeforeRequest
    let filtre = null; let suite = null
    poser.call(wr, (d, rep) => {
      if (interdite(d.url)) return rep({ cancel: true })
      if (suite && (!filtre || filtre.some(r => r.test(d.url)))) return suite(d, rep)
      rep({})
    })
    wr.onBeforeRequest = (f, l) => {
      if (typeof f === 'function' || f === null) { l = f; f = null }
      filtre = f && f.urls && f.urls.length ? f.urls.map(motif) : null
      suite = l || null
    }
    const precharge = ses.setPreloads
    ses.setPreloads = l => precharge.call(ses, [__filename].concat(l || []))
    precharge.call(ses, [__filename].concat(ses.getPreloads()))
  }
  app.on('session-created', proteger)
  // WebRTC (UDP direct) n'est pas vu par webRequest
  app.on('web-contents-created', (ev, c) => c.setWebRTCIPHandlingPolicy('disable_non_proxied_udp'))
})()

// --- Menus dans le jeu : des boutons et la touche F9 ouvrent http://127.0.0.1:8097/ par-dessus le jeu ---
// Tout est facultatif : si quelque chose echoue ici, le jeu se lance comme avant.
if (process.type === 'browser') try {
  const { app, BrowserView, BrowserWindow, session } = require('electron')
  const ADRESSE = 'http://127.0.0.1:8097/'
  const TOUCHE = 'F9'
  const LARGEUR = 340 // en unites du jeu
  const essai = f => (...a) => { try { return f(...a) } catch (e) {} }
  const estJeu = u => /^file:.*\/retroclient\/D1ElectronLauncher\.html([?#]|$)/i.test(u)
  const page = html => 'data:text/html;charset=utf-8,' + encodeURIComponent('<!DOCTYPE html><meta charset="utf-8">' + html)
  // Les menus, dans l'ordre des boutons. La page dit lesquels existent (modules actifs) ; sans reponse, seul le coffre reste.
  const MENUS = {
    outils: ['Coffre et personnage', '<path class="b" d="M4.6 6V4.6Q4.6 2.2 7 2.2h6q2.4 0 2.4 2.4V6z" fill="#9b6a26"/><path class="b" d="M4.6 6h10.8v5.6H4.6z" fill="#865c21"/><path d="M8.8 5h2.4v3H8.8z" fill="#ff6600"/>',
      '<path d="M6.4 3.8h7.2M6 9.6h2.2m3.6 0H14" stroke="#c79a55"/>'],
    encyclo: ['Encyclop\u00e9die', '<path d="M3.4 3.2h13.2v8.4H3.4z" fill="#2f6d8c"/><path class="p" d="M10 3.6Q7.400 1.700 4.400 2.500v7.700q3-.8 5.600 1 2.600-1.800 5.600-1V2.500Q12.600 1.700 10 3.600z" fill="#fff6d8"/>',
      '<path d="M10 3.800v7M5.700 4.600q1.700-.2 3 .5M5.700 6.700q1.700-.2 3 .5M14.300 4.600q-1.700-.2-3 .5M14.300 6.700q-1.700-.2-3 .5" stroke="#8a7a55"/>'],
    atelier: ['Atelier', '<path class="b" d="M9 6.400l2.200 1.300-3.300 5-2.200-1.400z" fill="#9b6a26"/><path class="m" d="M5.200 4.600L7.400 1.300l7 2.900 1.400 2.700-1.500 2.300-3-.9z" fill="#8d979c"/>',
      '<path d="M7.700 2.700l5.900 2.500" stroke="#dfe6e8"/>'],
    voyage: ['Voyage', '<circle class="b" cx="10" cy="7" r="5.200" fill="#c98a1d"/><circle cx="10" cy="7" r="3.700" fill="#fff6d8"/><path d="M10 7.900L8.800 6.700 12.500 4.300 11.200 7.900z" fill="#e02a10" stroke-width=".3"/><path d="M8.800 6.100L11.200 7.300 7.500 9.700z" fill="#4a2f0c" stroke-width=".3"/>', ''],
    heros: ['H\u00e9ros', '<path class="b" d="M9.600 11.800q0-4 3.200-4t3.200 4z" fill="#c4501a"/><circle cx="12.800" cy="5.400" r="2.200" fill="#f0c08c"/><path class="b" d="M3.600 12.200q0-4.600 3.700-4.600t3.700 4.600z" fill="#3f7f3a"/><circle cx="7.300" cy="4.900" r="2.500" fill="#f0c08c"/>', ''],
    admin: ['Admin (compte MJ)', '<path class="b" d="M4.4 9.200L3 3.700 6.900 5.900 10 1.800 13.100 5.900 17 3.700 15.600 9.200z" fill="#f2b51d"/><path d="M4.400 9.200h11.200v2.700H4.400z" fill="#b3261a"/>',
      '<path d="M6.300 10.550h.1m3.550 0h.1m3.550 0h.1" stroke="#fff3c4" stroke-width="1.300" stroke-linecap="round"/>']
  }
  const PAS = 22.1 // d'une languette a la suivante, comme celles du jeu
  // Suite de la rangee " + , bouche, chaise ", dessinee en unites du jeu
  const BOUTON = page(`<title>Menu</title><style>html,body{margin:0;height:100%;overflow:hidden;background:transparent}body{display:flex}
    a{flex:none;width:calc(2000vw / var(--l));margin-right:calc(210vw / var(--l));outline:0}a[hidden]{display:none}svg{display:block;width:100%;height:100%}path,circle,g{pointer-events:none}
    a:hover .b{fill:#d39a4a}a:hover .p{fill:#fff}a:hover .m{fill:#b4bec2}.f{pointer-events:auto;fill:#fff}.actif .f{fill:#ff8a3c}</style>` +
    Object.entries(MENUS).map(([m, [nom, dessin, traits]]) => `<a id="${m}" href="${ADRESSE}#ouvrir-${m}" title="${nom}" aria-label="${nom}" draggable="false" hidden><svg viewBox="0 0 20 14" preserveAspectRatio="none">
    <path class="f" d="M0 0h20v8.6Q20 14 14.6 14H5.4Q0 14 0 8.6z"/><g stroke="#4a2f0c" stroke-width=".8" stroke-linejoin="round">${dessin}</g><g stroke-width=".6" fill="none">${traits}</g></svg></a>`).join(''))
  const PANNE = page(`<title>Menu</title><style>html{background:linear-gradient(transparent,transparent)}body{margin:0;height:100vh;box-sizing:border-box;overflow:hidden;border:3px solid #fff;border-radius:13px;background:#d5cfaa;color:#514a3c;font:10px/1.5 Verdana,Tahoma,"DejaVu Sans",sans-serif}
    h1{margin:0 0 14px;padding:0 5px;background:#514a3c;color:#fff;font-size:11px;line-height:22px}div{padding:0 12px}
    a{display:inline-block;margin:10px 6px 0 0;padding:1px 10px 2px;border:1px solid #4e4028;border-radius:9px;background:#ff6100;box-shadow:inset 0 2px 0 -1px #eca272;color:#fff;font-weight:bold;text-decoration:none}</style>
    <h1>Menu du serveur</h1><div>
    <b>Le menu ne r\u00e9pond pas.</b><br>Le serveur de jeu est peut-\u00eatre encore en train de d\u00e9marrer.<br>
    <a href="${ADRESSE}?jeu=1">R\u00e9essayer</a><a href="${ADRESSE}#fermer">Fermer</a></div>`)
  const jeux = new Map() // fenetre du jeu -> son menu

  // Journal boutons-menus.txt, a cote de hotes-refuses.txt : pourquoi les boutons sont montres ou caches. 200 dernieres lignes, aucun nom.
  const carnet = require('path').join(__dirname, '..', '..', '..', 'boutons-menus.txt')
  let lignes = null; let derniere = ''
  const noter = essai(quoi => {
    if (quoi === derniere) return
    derniere = quoi
    const fs = require('fs')
    if (!lignes) { lignes = []; essai(() => { lignes = fs.readFileSync(carnet, 'utf8').split('\r\n').filter(Boolean) })() }
    const l = new Date().toLocaleString('sv') + ' ' + quoi
    lignes.push(l)
    if (lignes.length <= 200) fs.appendFileSync(carnet, l + '\r\n')
    else { lignes = lignes.slice(-150); fs.writeFileSync(carnet, lignes.join('\r\n') + '\r\n') }
  })
  noter('--- lancement')

  // Session a part, en memoire. Le blocage Internet ci-dessus s'y applique (session-created) ; ici on ne garde que l'adresse du menu.
  // Une par fenetre : Chromium partage l'agrandissement d'une meme adresse dans une session.
  let numero = 0
  const maSession = () => {
    const ses = session.fromPartition('menu-du-serveur-' + ++numero)
    ses.webRequest.onBeforeRequest((d, rep) => rep({ cancel: !/^(data|devtools):/.test(d.url) && !d.url.startsWith(ADRESSE) }))
    ses.setPermissionRequestHandler((c, p, rep) => rep(false))
    ses.setPermissionCheckHandler(() => false)
    ses.on('will-download', e => e.preventDefault())
    return ses
  }

  function vue (surLien) {
    const v = new BrowserView({ webPreferences: { session: maSession(), nodeIntegration: false, contextIsolation: true, sandbox: true, enableRemoteModule: false, plugins: false, webviewTag: false, devTools: false, spellcheck: false } })
    const c = v.webContents
    for (const ev of ['will-navigate', 'new-window']) c.removeAllListeners(ev) // sinon le jeu ouvre nos liens dans le navigateur
    c.on('new-window', e => e.preventDefault())
    const aller = (e, u) => { if (!u.startsWith(ADRESSE) || u.includes('#')) { e.preventDefault(); surLien(u) } }
    c.on('will-navigate', aller)
    c.on('will-redirect', (e, u) => { if (!u.startsWith(ADRESSE)) e.preventDefault() })
    return v
  }

  function installer (win) {
    if (jeux.has(win)) return
    const jeu = { ouvert: false, pret: false, zone: null, menus: ['outils'], menu: 'outils' }
    const c = win.webContents
    const vivant = () => !win.isDestroyed() && !c.isDestroyed()

    const largeur = () => PAS * (jeu.menus.length - 1) + 20
    // Place du jeu dans la fenetre (742 x 556 agrandi et centre ; le grand ecran ajoute la discussion a cote)
    const placer = essai(() => {
      if (!vivant()) return
      const [W, H] = win.getContentSize()
      const z = jeu.zone || { x: 0, y: 0, w: W, h: H }
      const k = Math.min(z.w / 742, z.h / 556)
      const g = z.x + (z.w - 742 * k) / 2; const h = z.y + (z.h - 556 * k) / 2
      const cale = (x, y, x2, y2) => { x = Math.round(g + x * k); y = Math.round(h + y * k); return { x, y, width: Math.round(g + x2 * k) - x, height: Math.round(h + y2 * k) - y } }
      jeu.cale = cale
      if (jeu.barre) {
        const r = cale(jeu.barre.x, jeu.barre.y, jeu.barre.x + largeur(), jeu.barre.y + 13.5)
        const y = Math.ceil(h + jeu.barre.y * k - 0.05) // jamais au-dessus du blanc de la barre
        jeu.bouton.setBounds({ x: r.x, y, width: r.width, height: r.height + r.y - y })
      }
      if (!jeu.panneau) return
      // Comme l'inventaire : sous la languette, et juste au-dessus du bandeau du bas
      const p = cale(731 - LARGEUR, 18, 731, 428)
      const e = Math.max(1, Math.min(2.5, k))
      const l = Math.min(W, Math.round(LARGEUR * e))
      p.x = Math.max(0, p.x + p.width - l); p.width = l
      jeu.panneau.setBounds(p)
      const pc = jeu.panneau.webContents
      if (Math.abs(pc.getZoomFactor() - e) > 0.005) pc.setZoomFactor(e)
    })
    // La rangee monte quand le joueur agrandit la discussion, et n'existe pas a la connexion : on la cherche a l'image
    // (une bande de 40 unites de large, une fois par seconde) grace au " + " orange ou a la bouche rouge.
    // Une fois trouvee, elle garde sa derniere place : une image illisible ne cache jamais les boutons pendant le jeu.
    const enJeu = () => / - Dofus Retro/.test(win.getTitle())
    const attachee = () => win.getBrowserViews().includes(jeu.bouton)
    const montrer = (barre, raison) => {
      const avant = jeu.barre
      jeu.barre = barre
      if (!barre) { if (avant) win.removeBrowserView(jeu.bouton) } else {
        if (!avant) { win.addBrowserView(jeu.bouton); if (jeu.ouvert) win.addBrowserView(jeu.panneau); setTimeout(jeu.preparer, 1500) }
        if (!avant || avant.x !== barre.x || avant.y !== barre.y) placer()
        jeu.place = barre
      }
      if (barre ? !avant || avant.x !== barre.x || Math.abs(avant.y - barre.y) > 1 : avant) noter(barre ? `montres en ${barre.x} ${Math.round(barre.y)} (${raison})` : `caches (${raison})`)
    }
    // Remet la vue des boutons si elle manque, est endormie ou est passee derriere le jeu
    let soins = 0
    const veiller = essai(async devant => {
      if (!jeu.barre || !vivant() || !win.isVisible() || win.isMinimized()) return
      if (!attachee()) { noter('vue des boutons detachee : remise'); win.addBrowserView(jeu.bouton) }
      if (devant && win.setTopBrowserView) win.setTopBrowserView(jeu.bouton)
      placer()
      const e = await marquer()
      if (devant) jeu.bouton.webContents.invalidate()
      if (!e || !vivant() || !jeu.barre) return
      if (!e.hidden || jeu.cachee !== false) soins = 0
      else if (++soins < 4) { // la page du jeu est visible, pas les boutons : les rattacher
        noter('boutons endormis : vue rattachee')
        win.removeBrowserView(jeu.bouton); win.addBrowserView(jeu.bouton); placer()
      }
      if (devant) { const b = jeu.bouton.getBounds(); noter(`panneau ${jeu.ouvert ? 'ouvert' : 'ferme'} : ${e.n} boutons, ${b.x} ${b.y} ${b.width}x${b.height}, fenetre ${win.getContentSize().join('x')}`) }
    })
    let occupe = false; let rates = 0; let perdues = 0; let titreVu = ''
    // Une capture peut ne jamais revenir (fenetre recouverte ou masquee) : ne pas l'attendre plus de 3 s
    const capturer = r => {
      let fin
      return Promise.race([c.capturePage(r), new Promise((resolve, reject) => { fin = setTimeout(() => { perdues++; noter('capture sans reponse'); reject(new Error('delai')) }, 3000) })]).finally(() => clearTimeout(fin))
    }
    const manquer = () => {
      rates++
      if (jeu.barre) {
        if (rates === 2) noter(`barre illisible, en jeu : ${enJeu()}`)
        // Vraiment sorti du jeu : le titre n'est plus celui d'un personnage, ni celui que la barre avait
        if (rates >= 2 && !enJeu() && win.getTitle() !== titreVu) montrer(null, 'plus de personnage')
      } else if (rates > 15 && enJeu()) montrer(jeu.place || { x: 63.7, y: 432.1 }, 'place habituelle')
    }
    const reperer = async () => {
      if (occupe || jeu.cachee || !vivant() || !jeu.cale || !win.isVisible() || win.isMinimized()) return
      occupe = true
      try {
        const lire = async (x, y, x2, y2) => {
          const r = jeu.cale(x, y, x2, y2)
          const im = await capturer(r); perdues = 0; const { width: w, height: h } = im.getSize(); const b = im.toBitmap()
          if (!w || !h) throw new Error('image vide')
          const ex = w / (x2 - x); const ey = h / (y2 - y)
          return { h, ey, px: (ux, l) => { const i = (Math.min(h - 1, Math.max(0, l)) * w + Math.min(w - 1, Math.floor((ux - x) * ex))) * 4; return [b[i + 2], b[i + 1], b[i]] } }
        }
        const blanc = p => p[0] > 235 && p[1] > 235 && p[2] > 235
        const orange = p => p[0] > 225 && p[1] > 70 && p[1] < 135 && p[2] < 60
        const rouge = p => p[0] > 200 && p[1] < 80 && p[2] < 60
        const s = await lire(0, 0, 40, 450)
        let haut = -1
        for (let l = s.h - 1; l >= 0 && haut < 0; l--) {
          const d = u => l + Math.round(u * s.ey)
          if ([5.2, 6.5, 8, 9.5].every(x => orange(s.px(x, l))) && blanc(s.px(2.6, l)) && blanc(s.px(13.4, l)) && blanc(s.px(5.2, d(-2.5))) && blanc(s.px(5.2, d(2.5)))) haut = l / s.ey - 6.6
          else if (rouge(s.px(28.5, l)) && blanc(s.px(22, l)) && blanc(s.px(36.5, l)) && [-1, -2, -3, -4].some(u => blanc(s.px(28.5, d(u)))) && [-5, -6, -7, -8, -9].some(u => rouge(s.px(28.5, d(u)))) && blanc(s.px(28.5, d(-11)))) haut = l / s.ey - 10.6
        }
        // Selon l'affichage, le " + " est remplace par une etoile : la bouche rouge entre ses deux bords blancs suffit
        for (let l = s.h - 1; l >= 0 && haut < 0; l--) {
          if (![22.5, 37.5].every(x => [0, 2, 4, 6, 8].every(u => blanc(s.px(x, l + Math.round(u * s.ey)))))) continue
          let n = 0
          for (let x = 24; x < 36; x++) for (let u = 1; u < 13; u++) if (rouge(s.px(x, l + Math.round(u * s.ey)))) n++
          if (n >= 8) haut = l / s.ey + 3
        }
        if (haut >= 0) {
          let l = Math.round((haut + 3) * s.ey) // bord haut exact du blanc
          while (l > 0 && blanc(s.px(2.6, l - 1))) l--
          const y = l / s.ey
          const t = await lire(40, y, 64, y + 14)
          const vide = [44, 48, 52, 58.5].every(x => { const q = t.px(x, Math.round(8.5 * t.ey)); return Math.abs(q[0] - 140) < 25 && Math.abs(q[1] - 131) < 25 && Math.abs(q[2] - 104) < 25 }) // en combat, la chaise disparait : prendre sa place
          rates = 0; titreVu = win.getTitle()
          montrer({ x: vide ? 41.6 : 63.7, y }, vide ? 'combat' : 'carte')
        } else manquer()
      } catch (e) { essai(manquer)() } finally { occupe = false }
    }
    const mesurer = () => {
      placer(); veiller()
      if (!vivant()) return
      essai(nommer)()
      c.executeJavaScript("(function(){var e=document.getElementById('flashContainer');if(!e)return null;var r=e.getBoundingClientRect();return{x:r.left,y:r.top,w:r.width,h:r.height,cachee:document.hidden}})()")
        .then(r => {
          const f = c.getZoomFactor()
          jeu.cachee = r ? r.cachee : undefined
          jeu.zone = r && r.w > 100 && r.h > 100 ? { x: r.x * f, y: r.y * f, w: r.w * f, h: r.h * f } : null
          placer()
        }).catch(() => {})
    }
    const dire = code => jeu.panneau.webContents.executeJavaScript(code).catch(() => {})

    jeu.fermer = essai(() => {
      if (!jeu.ouvert || !vivant()) return
      jeu.ouvert = false
      if (jeu.pret) dire('window.menuFerme&&menuFerme()')
      win.removeBrowserView(jeu.panneau)
      c.focus() // le clavier revient au jeu
      veiller(true); setTimeout(veiller, 400, true)
    })
    // Coin opaque : la transparence n'est pas prise en charge, la page prend des coins presque droits
    const verifier = () => jeu.ouvert && jeu.panneau.webContents.capturePage({ x: 0, y: 0, width: 1, height: 1 })
      .then(i => { const b = i.toBitmap(); if (b.length > 3 && b[3] > 40) dire("document.documentElement.classList.add('plein')") }).catch(() => {})
    // Autre personnage dans la fenetre, meme menu ferme : la page relit s'il est MJ et annonce ses menus
    const nommer = () => {
      const t = win.getTitle()
      if (!jeu.pret || t === jeu.nomme) return
      jeu.nomme = t
      dire(`window.menuTitre&&menuTitre(${JSON.stringify(t)})`)
    }
    const accueillir = () => dire(`window.menuOuvert&&menuOuvert(${JSON.stringify(win.getTitle())},'${jeu.menu}')`)
    // Boutons presents et bouton du menu ouvert
    const marquer = () => jeu.bouton.webContents.executeJavaScript(`document.body.style.setProperty('--l',${largeur()});for(const a of document.links){a.hidden=!${JSON.stringify(jeu.menus)}.includes(a.id);a.className=a.id==='${jeu.ouvert ? jeu.menu : ''}'?'actif':''}({hidden:document.hidden,n:[...document.links].filter(a=>!a.hidden).length})`).catch(() => {})
    const recevoir = essai(u => { // la page annonce ses menus : #menus-outils,encyclo...
      const liste = u.split('#menus-')[1].split(',')
      jeu.menus = Object.keys(MENUS).filter(m => liste.includes(m))
      if (!jeu.menus.length) jeu.menus = ['outils']
      if (!jeu.menus.includes(jeu.menu)) jeu.menu = jeu.menus[0]
      placer(); marquer()
      if (!jeu.ouvert) dire('window.menuFerme&&menuFerme()') // chargee d'avance : elle attend sans rien demander au serveur
    })
    // Le panneau est charge une fois, peu apres l'arrivee en jeu : ouvrir ou changer de menu est alors immediat
    jeu.preparer = essai(() => {
      if (jeu.panneau || !vivant()) return
      jeu.panneau = vue(u => { if (u.endsWith('#fermer')) jeu.fermer() })
      const p = jeu.panneau.webContents
      jeu.panneau.setBackgroundColor('#00000000')
      p.on('did-navigate-in-page', (e, u) => { if (u.endsWith('#fermer')) jeu.fermer(); else if (u.includes('#menus-')) recevoir(u) })
      p.on('did-fail-load', (e, code, texte, u, principal) => { if (principal && code !== -3) { jeu.pret = false; p.loadURL(PANNE).catch(() => {}) } })
      p.on('did-finish-load', essai(() => { jeu.pret = p.getURL().startsWith(ADRESSE); jeu.nomme = null; nommer(); placer(); if (jeu.pret && jeu.ouvert) { accueillir(); setTimeout(verifier, 300) } }))
      p.on('render-process-gone', () => { jeu.pret = false; jeu.fermer() })
      p.loadURL(ADRESSE + '?jeu=1').catch(() => {})
    })
    jeu.ouvrir = essai(menu => {
      if (!vivant()) return
      if (jeu.menus.includes(menu)) jeu.menu = menu
      const neuf = !jeu.panneau
      jeu.preparer()
      if (jeu.pret) accueillir() // avant de montrer le panneau, pour ne pas voir passer le menu d'avant
      if (!jeu.ouvert) {
        jeu.ouvert = true
        win.addBrowserView(jeu.panneau)
        mesurer()
        if (jeu.pret) setTimeout(verifier, 300); else if (!neuf) jeu.panneau.webContents.loadURL(ADRESSE + '?jeu=1').catch(() => {})
      }
      marquer()
      veiller(true)
      jeu.panneau.webContents.focus()
    })
    jeu.basculer = menu => jeu.ouvert && (!menu || menu === jeu.menu) ? jeu.fermer() : jeu.ouvrir(menu)

    jeu.bouton = vue(u => { const m = u.split('#ouvrir-')[1]; if (MENUS[m]) { jeu.basculer(m); if (!jeu.ouvert && vivant()) c.focus() } })
    jeu.bouton.webContents.on('did-finish-load', essai(() => { jeu.bouton.setBackgroundColor('#00000000'); marquer() })) // la transparence se perd si la page est relancee
    let relances = 0
    jeu.bouton.webContents.on('render-process-gone', essai((e, d) => {
      noter('page des boutons arretee : ' + (d && d.reason))
      if (++relances <= 20) setTimeout(essai(() => { if (vivant()) jeu.bouton.webContents.loadURL(BOUTON).catch(() => {}) }), 1000)
    }))
    jeu.bouton.setBackgroundColor('#00000000')
    jeu.bouton.webContents.loadURL(BOUTON).catch(() => {})
    jeux.set(win, jeu)
    mesurer()
    for (const ev of ['resize', 'maximize', 'unmaximize', 'restore', 'show', 'enter-full-screen', 'leave-full-screen', 'enter-html-full-screen', 'leave-html-full-screen']) win.on(ev, mesurer)
    const horloge = setInterval(() => { if (vivant() && win.isVisible() && !win.isMinimized()) mesurer() }, 2000)
    let tour = 0
    const guet = setInterval(() => { if (++tour % (perdues > 2 ? 15 : jeu.barre ? 4 : 1) === 0) reperer() }, 1000) // moins souvent une fois le bouton place : la lecture d'image a un cout
    win.on('closed', () => {
      clearInterval(horloge); clearInterval(guet)
      jeux.delete(win)
      for (const v of [jeu.bouton, jeu.panneau]) essai(() => v && v.webContents && v.webContents.destroy())()
    })
  }

  app.on('web-contents-created', essai((ev, c) => {
    c.on('dom-ready', essai(() => {
      if (c.getType() !== 'window' || !estJeu(c.getURL())) return
      const win = BrowserWindow.fromWebContents(c)
      if (win) installer(win)
    }))
    c.on('before-input-event', essai((e, i) => {
      if (i.type !== 'keyDown' || i.isAutoRepeat || i.control || i.alt || i.meta || i.shift || (i.key !== TOUCHE && i.key !== 'Escape')) return
      const hote = c.hostWebContents || c
      for (const [win, jeu] of jeux) {
        if (win.isDestroyed() || (win.webContents !== hote && jeu.bouton.webContents !== c && (!jeu.panneau || jeu.panneau.webContents !== c))) continue
        if (i.key === 'Escape' && !jeu.ouvert) return
        e.preventDefault()
        if (i.key === TOUCHE) jeu.basculer(); else jeu.fermer()
        return
      }
    }))
  }))
} catch (e) {}

// --- Chargeur d'origine, inchange (jamais dans une page) ---
if (process.type !== 'renderer') {
