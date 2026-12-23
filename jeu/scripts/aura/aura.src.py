"""
Aura des equipements Tier dans le client 1.41.9. Compile par compiler.py, charge par le paquet GX (deja connu du client).
Fournies par Java : mode (0 = installer, 2..5 = moment de surprise), modeles (« modele,modele » : equipements de tier I).
Tout est dessine ici. Si un nom du client manque, rien ne s'installe et le jeu reste comme avant.
"""
# Noms brouilles du client 1.41.9
ANK = "\x16\x03\x1c"        # ank
CONTROLES = "\x17\x01\x06"  # controls
GRAPHIQUES = "\x18\x03\x10" # graphics
CONTENU = "\x17\x01\x04"    # Container.contentData, puis son lecteur et son ecrivain
LIRE = "\x1e\x16\x13"
ECRIRE = "\x11\x06"
LARGEUR = "\x1d"            # __width, __height
HAUTEUR = "\x0e\x06"
MONTRER = "\x1a\x1e\x01"    # ItemViewer : affiche un objet
TITRE = "\x1c\x1b\x0f"      # ItemViewer : libelle du nom
EFFETS = "\x1e\x09\x0b"     # Item : effets tels que recus
API = "\x16\x04\x04"
RESEAU = "\x19\x06\x16"
CONSTANTES = "\x16\x1e\x1b"
VERSION = 1
DOSSIER = "\x17\x0e\x1d"    # « clips/extra/ »


def outils(moi):
    A = {}
    A.teintes = [0, 0xA8642A, 0x1E8FFF, 0xFFA200, 0xB44DFF, 0xFF3B2F]
    A.claires = [0, 0xE0A878, 0xBFE3FF, 0xFFF3B0, 0xEBCBFF, 0xFFD9A0]
    A.noms = [0, 0, 0x6FC3FF, 0xFFE04A, 0xD9A0FF, 0xFF8A80]
    A.romains = ["", "I", "II", "III", "IV", "V"]

    def lueur(m, r, b, couleur, alpha):
        m.beginGradientFill("radial", [couleur, couleur, couleur], [alpha, alpha * 0.6, 0], [0, 130, 255], {"matrixType": "box", "x": 0 - r, "y": 0 - r, "w": r * 2, "h": r * 2, "r": 0})
        m.moveTo(0 - b, 0 - b)
        m.lineTo(r, 0 - b)
        m.lineTo(r, b)
        m.lineTo(0 - b, b)
        m.lineTo(0 - b, 0 - b)
        m.endFill()
    A.lueur = lueur

    def rayons(m, n, r, largeur, couleur, alpha):
        i = 0
        while i < n:
            a = i * 2 * Math.PI / n
            m.beginGradientFill("radial", [couleur, couleur], [alpha, 0], [40, 255], {"matrixType": "box", "x": 0 - r, "y": 0 - r, "w": r * 2, "h": r * 2, "r": 0})
            m.moveTo(0, 0)
            m.lineTo(Math.cos(a - largeur) * r, Math.sin(a - largeur) * r)
            m.lineTo(Math.cos(a + largeur) * r, Math.sin(a + largeur) * r)
            m.lineTo(0, 0)
            m.endFill()
            i += 1
    A.rayons = rayons

    def etoile(m, r):
        m.beginFill(0xFFFFFF, 100)
        m.moveTo(0, 0 - r)
        i = 1
        while i < 8:
            a = i * Math.PI / 4 - Math.PI / 2
            d = r if i % 2 == 0 else r / 4
            m.lineTo(Math.cos(a) * d, Math.sin(a) * d)
            i += 1
        m.endFill()
    A.etoile = etoile

    # Moment de surprise, par-dessus tout le jeu ; aucun bouton : les clics passent au travers
    def fete(tier, nom):
        if A.derniere != undefined and getTimer() - A.derniere < 15000:
            return
        A.derniere = getTimer()
        m = moi.createEmptyMovieClip("fete", 10)
        f = m.createEmptyMovieClip("rayons", 1)
        f._x = 371
        f._y = 150
        A.lueur(f, 330, 330, A.teintes[tier], 80)
        A.rayons(f, 16, 420, 0.09, A.claires[tier], 70)
        i = 0
        while i < 14:
            e = m.createEmptyMovieClip("e" + i, 20 + i)
            A.etoile(e, 8 + (i % 4) * 4)
            i += 1

        def texte(z, contenu, y, taille, couleur):
            m.createTextField("t" + z, z, 21, y, 700, taille * 2)
            t = m["t" + z]
            t.selectable = False
            t.text = contenu
            p = new(TextFormat)
            p.font = "_sans"
            p.size = taille
            p.bold = True
            p.align = "center"
            p.color = couleur
            t.setTextFormat(p)
            t.filters = [new(flash.filters.GlowFilter, 0x2A1A00, 1, 5, 5, 8, 2)]
        texte(50, "TIER " + A.romains[tier] + " !", 96, 58, A.claires[tier])
        texte(51, nom if nom != undefined else "", 176, 22, 0xFFFFFF)
        m.debut = getTimer()

        def anime():
            s = (getTimer() - this.debut) / 1000
            this.rayons._rotation = s * 12
            this._alpha = 100 * Math.min(1, Math.min(s * 4, (4.5 - s) * 1.2))
            i = 0
            while i < 14:
                e = this["e" + i]
                a = i * 0.9 + s * 0.5
                r = 60 + (s * 70 + i * 37) % 260
                e._x = 371 + Math.cos(a) * r * 1.25
                e._y = 150 + Math.sin(a) * r * 0.55
                e._rotation = s * 60
                e._alpha = 100 - r / 3.4
                i += 1
            if s > 4.5:
                this.removeMovieClip()
        m.onEnterFrame = anime
    A.fete = fete

    # Autour du personnage, derriere lui
    def personnage(m, tier):
        f = m.createEmptyMovieClip("rayons", 1)
        f._y = 0 - 30
        A.lueur(f, 75, 75, A.teintes[tier], 90)
        A.rayons(f, 12, 95, 0.12, A.claires[tier], 100)
        m.debut = getTimer()

        def anime():
            s = (getTimer() - this.debut) / 1000
            this.rayons._rotation = s * 30
            this.rayons._alpha = 100 * Math.min(1, Math.min(s * 3, 7 - s))
            if s > 7:
                this.rayons.removeMovieClip()
                this.onEnterFrame = undefined
        m.onEnterFrame = anime
    A.personnage = personnage
    return A


# Tier d'un objet montre par le client : effet 990 (« 3de#...#Tier II »), ou millieme de la quantite pour un butin
def lire(o):
    if o == undefined or typeof(o) != "object" or o.unicID == undefined:
        return 0
    q = o.Quantity
    if q != undefined and q > Math.floor(q):
        t = Math.round((q - Math.floor(q)) * 1000)
        o.Quantity = Math.floor(q)
        if t > 1 and t < 6:
            o.auraTier = t
            n = o.name
            o.auraNom = n

            def nom():
                return n + " (Tier " + _global.auraTiers.romains[t] + ")"
            o.addProperty("name", nom, NUL)
            if t > 2:
                _global.auraTiers.fete(t, n)
    if o.auraTier != undefined:
        return o.auraTier
    e = o[EFFETS]
    if e != undefined:
        i = ("," + e).indexOf(",3de#")
        if i >= 0:
            s = e.substring(i).split(",")[0].split("Tier ")[1]
            t = 2
            while t < 6:
                if s == _global.auraTiers.romains[t]:
                    return t
                t += 1
    return 1 if _global.auraTiers.tier1[o.unicID] else 0


def habiller(ou, tier, l, h):
    """Pose, change ou retire le fond en degrade de la case, derriere l'image de l'objet."""
    if ou._mcAuraFond.tier != tier:
        ou._mcAuraFond.removeMovieClip()
        if tier > 0:
            f = ou.createEmptyMovieClip("_mcAuraFond", 15)
            f.tier = tier
            c = _global.auraTiers.teintes[tier]
            f.beginGradientFill("linear", [c, c], [0, 40] if tier == 1 else ([6, 72] if tier == 2 else [16, 90]), [30, 255], {"matrixType": "box", "x": 0, "y": 0, "w": 100, "h": 100, "r": Math.PI / 2})
            f.moveTo(0, 0)
            f.lineTo(100, 0)
            f.lineTo(100, 100)
            f.lineTo(0, 100)
            f.lineTo(0, 0)
            f.endFill()
    if not tier > 0:
        return
    f = ou._mcAuraFond
    # Ligne de butin : petites cases, l'objet y est dessine en haut a gauche et le client coupe le bas
    d = 0 if l < 30 else 1
    f._x = d
    f._y = d
    f._xscale = l * 0.84 if l < 30 else l - 2
    f._yscale = h * 0.84 if l < 30 else h - 2


def nommer(vue, o, tier):
    """Fiche d'objet : le nom prend la couleur du tier et son chiffre ; rien sur l'image."""
    vue._mcAuraNom.removeMovieClip()
    titre = vue[TITRE]
    if tier < 2 or titre._tText == undefined:
        return
    A = _global.auraTiers
    titre.text = (o.name if o.auraNom == undefined else o.auraNom) + " " + A.romains[tier]
    m = vue.createEmptyMovieClip("_mcAuraNom", 9000)
    m.couleur = A.noms[tier]
    m.titre = titre

    def colorer():
        # Le client remet sa couleur quand il redessine le titre
        if this.titre._tText.textColor != this.couleur:
            this.titre._tText.textColor = this.couleur
    m.colorer = colorer
    m.onEnterFrame = colorer
    m.colorer()


def installer(moi):
    c = _global[ANK].gapi[CONTROLES].Container.prototype
    v = _global.dofus[GRAPHIQUES].gapi[CONTROLES].ItemViewer.prototype
    if typeof(c[ECRIRE]) != "function" or typeof(c[LIRE]) != "function":
        return False
    if c.auraTiers:
        return True
    A = outils(moi)
    A.tier1 = {}
    l = modeles.split(",")
    i = 0
    while i < l.length:
        A.tier1[l[i]] = True
        i += 1
    _global.auraTiers = A
    ecrire = c[ECRIRE]
    taille = c.size

    def poser(o):
        t = lire(o)
        this.auraVu = t
        ecrire.call(this, o)
        habiller(this, t, this[LARGEUR], this[HAUTEUR])

    def retailler():
        taille.call(this)
        if this.auraVu > 0:
            habiller(this, this.auraVu, this[LARGEUR], this[HAUTEUR])
    c.addProperty(CONTENU, c[LIRE], poser)
    c.size = retailler
    c.auraTiers = True
    if typeof(v[MONTRER]) == "function":
        montrer = v[MONTRER]

        def fiche(o):
            montrer.call(this, o)
            nommer(this, o, lire(o))
        v[MONTRER] = fiche
    return True


def lancer(moi):
    if _global[ANK].gapi[CONTROLES].Container.prototype.auraTiers:
        pret = True
    else:
        if moi._name != "auraTiersClip":
            # Le personnage perd ce clip a chaque carte : le code vit dans une copie a la racine
            r = _root.createEmptyMovieClip("auraTiersClip", _root.getNextHighestDepth())
            r.loadMovie(_global.dofus[CONSTANTES][DOSSIER] + "aura.swf")
            return
        pret = installer(moi)
    if pret:
        _global[API][RESEAU].send("BZ" + VERSION, False)
        if mode > 1:
            _global.auraTiers.personnage(moi, mode)
            _global.auraTiers.fete(mode, undefined)


lancer(this)
