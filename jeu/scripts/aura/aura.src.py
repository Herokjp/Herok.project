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
EFFETS = "\x1e\x09\x0b"     # Item : effets tels que recus
API = "\x16\x04\x04"
RESEAU = "\x19\x06\x16"
CONSTANTES = "\x16\x1e\x1b"
VERSION = 1
DOSSIER = "\x17\x0e\x1d"    # « clips/extra/ »


def outils(moi):
    A = {}
    A.teintes = [0, 0xA8642A, 0x1E8FFF, 0xFFB400, 0xB44DFF, 0xFF3B2F]
    A.claires = [0, 0xE0A878, 0xBFE3FF, 0xFFF3B0, 0xEBCBFF, 0xFFD9A0]
    A.romains = ["", "I", "II", "III", "IV", "V"]

    def cadre(m, d, ep, couleur, alpha):
        m.lineStyle(ep, couleur, alpha)
        m.moveTo(d, d)
        m.lineTo(100 - d, d)
        m.lineTo(100 - d, 100 - d)
        m.lineTo(d, 100 - d)
        m.lineTo(d, d)
        m.lineStyle(undefined)
    A.cadre = cadre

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

    def trait(m, x, y, x2, y2):
        m.moveTo(x, y)
        m.lineTo(x2, y2)
    A.trait = trait

    # Chiffre romain trace au trait : aucune police a trouver, lisible sans la couleur
    def chiffre(m, tier):
        l = [0, 20, 30, 40, 44, 30][tier]
        c = A.teintes[tier]
        m.lineStyle(3, c, 100)
        m.beginFill(0x1E1810, 92)
        m.moveTo(3, 66)
        m.lineTo(3 + l, 66)
        m.lineTo(3 + l, 97)
        m.lineTo(3, 97)
        m.lineTo(3, 66)
        m.endFill()
        m.lineStyle(5, A.claires[tier] if tier == 1 else 0xFFFFFF, 100)
        if tier < 4:
            i = 0
            while i < tier:
                A.trait(m, 13 + i * 10, 73, 13 + i * 10, 90)
                i += 1
        else:
            x = 11
            if tier == 4:
                A.trait(m, 12, 73, 12, 90)
                x = 21
            A.trait(m, x, 73, x + 7, 90)
            A.trait(m, x + 7, 90, x + 14, 73)
        m.lineStyle(undefined)
    A.chiffre = chiffre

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

    # Derriere l'image de l'objet
    def fond(m, tier):
        if tier < 2:
            return
        c = A.teintes[tier]
        g = m.createEmptyMovieClip("lueur", 1)
        g._x = 50
        g._y = 50
        if tier == 2:
            A.lueur(g, 62, 48, c, 85)
            return
        m.beginFill(c, 45)
        m.moveTo(2, 2)
        m.lineTo(98, 2)
        m.lineTo(98, 98)
        m.lineTo(2, 98)
        m.lineTo(2, 2)
        m.endFill()
        A.lueur(g, 66, 48, A.claires[tier], 100)
        t = m.createEmptyMovieClip("rayons", 2)
        t._x = 50
        t._y = 50
        A.rayons(t, 6 + tier, 50, 0.16, 0xFFFFFF, 95)
        m.debut = getTimer()

        def tourne():
            s = (getTimer() - this.debut) / 1000
            this.rayons._rotation = s * 24
            this.lueur._alpha = 75 + 25 * Math.sin(s * 3)
        m.onEnterFrame = tourne
    A.fond = fond

    # Devant l'image : cadre et chiffre
    def devant(m, tier):
        c = A.teintes[tier]
        if tier == 1:
            A.cadre(m, 2, 3, c, 60)
        if tier == 2:
            A.cadre(m, 3, 6, c, 100)
        if tier > 2:
            A.cadre(m, 3, 7, c, 100)
            A.cadre(m, 8, 2, A.claires[tier], 100)
            e = m.createEmptyMovieClip("etoile", 1)
            A.etoile(e, 15)
            m.debut = getTimer()

            def brille():
                s = (getTimer() - this.debut) / 1300
                k = Math.floor(s)
                f = s - k
                this.etoile._x = [84, 20, 78, 50][k % 4]
                this.etoile._y = [18, 22, 74, 12][k % 4]
                this.etoile._rotation = f * 90
                this.etoile._xscale = 100 * Math.sin(f * Math.PI)
                this.etoile._yscale = this.etoile._xscale
            m.onEnterFrame = brille
        A.chiffre(m.createEmptyMovieClip("chiffre", 2), tier)
    A.devant = devant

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


def habiller(ou, dedans, profondeur, tier, x, y, l, h):
    """Pose, change ou retire l'aura ; dedans = clip qui contient l'image, ou passer derriere elle."""
    if ou._mcAura.tier == tier and tier > 0:
        A = _global.auraTiers
    else:
        dedans._mcAuraFond.removeMovieClip()
        ou._mcAura.removeMovieClip()
        if not tier > 0:
            return
        A = _global.auraTiers
        A.fond(dedans.createEmptyMovieClip("_mcAuraFond", 15 if dedans == ou else 0 - 50), tier)
        m = ou.createEmptyMovieClip("_mcAura", profondeur)
        m.tier = tier
        A.devant(m, tier)
    m = ou._mcAura
    f = dedans._mcAuraFond
    m._x = x
    m._y = y
    f._x = x if dedans == ou else x - dedans._x
    f._y = y if dedans == ou else y - dedans._y
    m._xscale = l
    f._xscale = l
    m._yscale = h
    f._yscale = h
    # Petite case (ligne de butin) : le client en coupe le bas, le chiffre est plus gros et remonte
    petit = l < 30
    m.chiffre._xscale = 115 if petit else 100
    m.chiffre._yscale = m.chiffre._xscale
    m.chiffre._x = 0 - 2 if petit else 0
    m.chiffre._y = 0 - 27 if petit else 0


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
        habiller(this, this, 40, t, 0, 0, this[LARGEUR], this[HAUTEUR])

    def retailler():
        taille.call(this)
        if this.auraVu > 0:
            habiller(this, this, 40, this.auraVu, 0, 0, this[LARGEUR], this[HAUTEUR])
    c.addProperty(CONTENU, c[LIRE], poser)
    c.size = retailler
    c.auraTiers = True
    if typeof(v[MONTRER]) == "function":
        montrer = v[MONTRER]

        def fiche(o):
            montrer.call(this, o)
            i = this._ldrIcon
            c = Math.min(i[LARGEUR], i[HAUTEUR])
            habiller(this, i, 9000, lire(o), i._x + (i[LARGEUR] - c) / 2, i._y + (i[HAUTEUR] - c) / 2, c, c)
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
