"""Modelos 3D (voxel) de Desafío Extremo: armas, máscaras, piezas de jefes e iconos 2D.
Escribe en el paquete de recursos y genera vistas previas PNG."""
import json, os, math
from PIL import Image, ImageDraw

PACK = "/home/claude/pack/DesafioExtremo-Pack"
PREV = "/home/claude/pack/previews"
os.makedirs(PREV, exist_ok=True)

# ------------------------------------------------------------------ paleta compartida (16x16, celdas 2x2)
PAL = []
def col(hexs):
    if hexs not in PAL:
        PAL.append(hexs)
        assert len(PAL) <= 256, "paleta llena"
    return PAL.index(hexs)

def uv(c):
    i = col(c) if isinstance(c, str) else c
    x, y = i % 16, i // 16
    return [x + 0.25, y + 0.25, x + 0.75, y + 0.75]

class M:
    def __init__(self, nombre):
        self.nombre, self.els = nombre, []
    def box(self, x1, y1, z1, x2, y2, z2, c, rot=None):
        for v in (x1, y1, z1, x2, y2, z2):
            assert -16 <= v <= 32, (self.nombre, v)
        e = {"from": [min(x1, x2), min(y1, y2), min(z1, z2)], "to": [max(x1, x2), max(y1, y2), max(z1, z2)], "c": c}
        if rot: e["rotation"] = rot
        self.els.append(e)
        return self
    def json(self, rotz=None, display=None, parent=None):
        els = []
        for e in self.els:
            faces = {f: {"uv": uv(e["c"]), "texture": "#p"} for f in ("north", "south", "east", "west", "up", "down")}
            el = {"from": e["from"], "to": e["to"], "faces": faces}
            if "rotation" in e: el["rotation"] = e["rotation"]
            elif rotz is not None: el["rotation"] = {"angle": rotz, "axis": "z", "origin": [8, 8, 8]}
            els.append(el)
        j = {"textures": {"p": "desafio:item/paleta", "particle": "desafio:item/paleta"}, "elements": els}
        if parent: j["parent"] = parent
        if display: j["display"] = display
        return j

# ------------------------------------------------------------------ displays
def handheld(s=0.85, gui=0.55):
    return {
        "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4.0, 0.5], "scale": [s, s, s]},
        "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4.0, 0.5], "scale": [s, s, s]},
        "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68 * s / .85] * 3},
        "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68 * s / .85] * 3},
        "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [gui] * 3},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4] * 3},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [gui] * 3},
        "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
    }

def arco(gui=0.55):
    return {
        "thirdperson_righthand": {"rotation": [-80, 260, -40], "translation": [-1, -2, 2.5], "scale": [0.9] * 3},
        "thirdperson_lefthand": {"rotation": [-80, -280, 40], "translation": [-1, -2, 2.5], "scale": [0.9] * 3},
        "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68] * 3},
        "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68] * 3},
        "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [gui] * 3},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4] * 3},
        "fixed": {"rotation": [0, 180, 0], "scale": [gui] * 3},
    }

def objeto(gui=1.0):
    return {
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55] * 3},
        "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55] * 3},
        "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68] * 3},
        "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68] * 3},
        "gui": {"rotation": [20, -30, 0], "translation": [0, 0, 0], "scale": [gui] * 3},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5] * 3},
        "fixed": {"rotation": [0, 180, 0], "scale": [gui] * 3},
    }

MASCARA_DISPLAY = {
    "gui": {"rotation": [20, 200, 0], "translation": [0, -1.5, 0], "scale": [0.55] * 3},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.3] * 3},
    "fixed": {"rotation": [0, 180, 0], "scale": [0.6] * 3},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375] * 3},
    "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.4] * 3},
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
}

MODELS = {}   # nombre -> json
PREVIEW = {}  # nombre -> M (+rotz)

def guardar(m, rotz=None, display=None, parent=None):
    MODELS[m.nombre] = m.json(rotz, display, parent)
    PREVIEW[m.nombre] = (m, rotz)

# ================================================================== ARMAS
def katana(nombre, hoja, filo, hamon, tsuba, mango1, mango2, pomo):
    m = M(nombre)
    m.box(7, -11, 7, 9, -10, 9, pomo)
    for i, y in enumerate(range(-10, -1)):
        m.box(7, y, 7, 9, y + 1, 9, mango1 if i % 2 == 0 else mango2)
    m.box(6.8, -9, 7.6, 9.2, -8, 8.4, mango2)
    m.box(4.5, -1, 6.5, 11.5, 0, 9.5, tsuba)
    m.box(6.5, -1, 4.5, 9.5, 0, 11.5, tsuba)
    m.box(7.1, 0, 7.3, 8.9, 1.5, 8.7, tsuba)
    # hoja con curvatura (sori)
    seg = [(1.5, 8), (8, 14), (14, 20), (20, 25), (25, 29)]
    for k, (a, b) in enumerate(seg):
        dx = k * 0.25
        m.box(7.3 + dx, a, 7.75, 8.5 + dx, b, 8.25, hoja)
        m.box(8.5 + dx, a, 7.8, 9.0 + dx, b, 8.2, filo)
        m.box(8.3 + dx, a, 7.7, 8.5 + dx, b, 8.3, hamon)
    m.box(7.8 + 1.25, 29, 7.8, 9.1 + 1.25, 31, 8.2, filo)
    m.box(7.6 + 1.0, 29, 7.75, 9.0 + 1.0, 30, 8.25, hoja)
    guardar(m, -45, handheld(1.0, 0.5))

katana("kusanagi", "#D9E4EC", "#FFFFFF", "#8FD0FF", "#D9A62B", "#1E3A8A", "#E8E8E8", "#D9A62B")
katana("muramasa", "#2E2B33", "#E01530", "#7A0010", "#111111", "#8B0000", "#1A1A1A", "#8B0000")

def martillo():
    m = M("raijin")
    for i, y in enumerate(range(-13, 11, 3)):
        m.box(7, y, 7, 9, y + 3, 9, "#5B3A1E" if i % 2 else "#6E4826")
    m.box(6.6, -13, 6.6, 9.4, -12, 9.4, "#E0B030")
    m.box(6.6, 5, 6.6, 9.4, 6, 9.4, "#E0B030")
    # tambor taiko
    m.box(-1, 11, 3, 17, 21, 13, "#A51B1B")
    m.box(-1, 12, 2, 17, 20, 14, "#A51B1B")
    m.box(-1, 10, 4, 17, 22, 12, "#A51B1B")
    m.box(-2, 11, 4, -1, 21, 12, "#EADBB8")
    m.box(17, 11, 4, 18, 21, 12, "#EADBB8")
    for x in (0, 16):
        for y in (11, 15, 19):
            m.box(x, y, 1.6, x + 1, y + 1, 2.0, "#E0B030")
    m.box(3, 21.8, 7, 13, 22.4, 9, "#E0B030")
    # rayo dorado (tomoe estilizado)
    m.box(7, 14, 1.4, 10, 15, 2, "#FFE14D"); m.box(6, 15, 1.4, 8, 17, 2, "#FFE14D"); m.box(8, 17, 1.4, 10, 18, 2, "#FFE14D")
    guardar(m, -45, handheld(1.0, 0.55))

def abanico():
    m = M("fujin")
    for y in range(-10, 3, 2):
        m.box(7.3, y, 7.3, 8.7, y + 2, 8.7, "#2B2B2B" if y % 4 else "#C9A227")
    anchos = [2, 4, 6, 8, 9, 10, 10.5, 11, 11, 10.5, 10, 9, 7, 4]
    for i, w in enumerate(anchos):
        y = 3 + i * 1.3
        c = "#F2F2F2" if (i // 2) % 2 == 0 else "#2FA39B"
        m.box(8 - w, y, 7.6, 8 + w, y + 1.3, 8.4, c)
    m.box(5, 9, 7.5, 11, 15, 8.5, "#1D6E69")
    m.box(7, 11, 7.45, 9, 13, 8.55, "#F2F2F2")
    guardar(m, -45, handheld(0.9, 0.55))

def hacha():
    m = M("susanoo")
    for i, y in enumerate(range(-13, 15, 2)):
        m.box(7, y, 7, 9, y + 2, 9, "#1C2A44" if i % 2 else "#2A3B5E")
    m.box(6.5, 14, 6.5, 9.5, 16, 9.5, "#C9A227")
    # hoja
    m.box(9, 9, 7.6, 13, 21, 8.4, "#4A7BD0")
    m.box(13, 7, 7.65, 17, 23, 8.35, "#5E8FE6")
    m.box(17, 8, 7.7, 19, 22, 8.3, "#DDEBFF")
    m.box(14, 12, 7.5, 16, 14, 8.5, "#FFFFFF"); m.box(14, 16, 7.5, 16, 18, 8.5, "#FFFFFF")
    # pico trasero
    m.box(3, 13, 7.6, 7, 16, 8.4, "#4A7BD0"); m.box(1, 14, 7.7, 3, 15, 8.3, "#DDEBFF")
    guardar(m, -45, handheld(1.0, 0.55))

def yumi():
    m = M("hachiman")
    pts = [(-14, 9.5), (-10, 8.3), (-6, 7.4), (-2, 6.9), (2, 6.8), (6, 6.9), (10, 7.3), (14, 7.9), (18, 8.6), (22, 9.4), (26, 10.3), (30, 11.3)]
    for i in range(len(pts) - 1):
        (y1, x1), (y2, x2) = pts[i], pts[i + 1]
        x = min(x1, x2)
        m.box(x, y1, 7.4, x + 1.4, y2, 8.6, "#141414" if i % 3 else "#C9A227")
    m.box(6.2, 2, 7.2, 8.6, 6, 8.8, "#9E1B1B")
    m.box(11.6, -14, 7.9, 11.9, 30, 8.1, "#EDEDED")
    guardar(m, -45, arco(0.5))

def espejo():
    m = M("kagami")
    r = 7.5
    for y in range(-7, 8):
        w = math.sqrt(max(0, r * r - (y + 0.5) ** 2))
        m.box(8 - w, 8 + y, 7, 8 + w, 9 + y, 8, "#A8731F")
        w2 = max(0, w - 1.2)
        if w2 > 0: m.box(8 - w2, 8 + y, 6.6, 8 + w2, 9 + y, 7, "#F7EBB4" if y > -2 else "#E8D58A")
    m.box(6, 13, 6.5, 8, 14, 6.6, "#FFFFFF"); m.box(5, 12, 6.5, 6, 13, 6.6, "#FFFFFF")
    m.box(7, 7, 8, 9, 9, 9.5, "#7A4E12")
    guardar(m, None, objeto(0.9))

def magatama():
    m = M("magatama")
    cx, cy, r = 9, 10, 5
    for y in range(-5, 6):
        w = math.sqrt(max(0, r * r - (y + 0.5) ** 2))
        m.box(cx - w, cy + y, 6, cx + w, cy + y + 1, 10, "#1FAA6A")
    cola = [(4, 6, 10), (4, 5, 8), (3, 4, 6), (3, 5, 4), (4, 6, 2)]
    for (x1, x2, y) in cola:
        m.box(x1 + 0.5, y, 6.5, x2 + 2.5, y + 2, 9.5, "#16884F")
    m.box(9, 11, 5.8, 11, 13, 10.2, "#0B4F2E")
    m.box(10, 13, 5.9, 11, 14, 6, "#B9FFD9")
    guardar(m, None, objeto(1.0))

martillo(); abanico(); hacha(); yumi(); espejo(); magatama()

# ================================================================== MÁSCARAS (cabeza)
def mascara_oni(nombre="mascara_oni", piel="#C21E1E", sombra="#8A1010"):
    m = M(nombre)
    m.box(2, 2, -1.5, 14, 14, 0.5, piel)
    m.box(3, 1, -1.2, 13, 2, 0.5, piel)
    m.box(1.5, 6, -1.2, 2, 12, 1, sombra); m.box(14, 6, -1.2, 14.5, 12, 1, sombra)
    m.box(3, 10.5, -2, 7, 11.5, -1.5, "#111111"); m.box(9, 10.5, -2, 13, 11.5, -1.5, "#111111")   # cejas
    m.box(4, 8, -1.8, 7, 10, -1.5, "#FFD23F"); m.box(9, 8, -1.8, 12, 10, -1.5, "#FFD23F")         # ojos
    m.box(5, 8.5, -1.9, 6, 9.5, -1.8, "#111111"); m.box(10, 8.5, -1.9, 11, 9.5, -1.8, "#111111")
    m.box(7, 5.5, -2.5, 9, 8, -1.5, sombra)                                                        # nariz
    m.box(4, 3, -1.8, 12, 5, -1.5, "#2A0A0A")                                                     # boca
    m.box(4.5, 2, -2, 5.5, 4, -1.7, "#F3EEDC"); m.box(10.5, 2, -2, 11.5, 4, -1.7, "#F3EEDC")      # colmillos
    m.box(3, 14, -1, 5, 18, 1, "#EDE3C8"); m.box(3.5, 18, -0.5, 4.5, 21, 0.5, "#EDE3C8"); m.box(3.5, 21, -0.5, 4.5, 22, 0.5, "#222222")
    m.box(11, 14, -1, 13, 18, 1, "#EDE3C8"); m.box(11.5, 18, -0.5, 12.5, 21, 0.5, "#EDE3C8"); m.box(11.5, 21, -0.5, 12.5, 22, 0.5, "#222222")
    m.box(1.5, 9, 0.5, 2, 10, 15, "#111111"); m.box(14, 9, 0.5, 14.5, 10, 15, "#111111")            # cordón
    m.box(2, 9, 15, 14, 10, 15.5, "#111111")
    return m

guardar(mascara_oni(), None, MASCARA_DISPLAY, "minecraft:block/block")
guardar(mascara_oni("mob_oni"), None, MASCARA_DISPLAY, "minecraft:block/block")

def tengu():
    m = M("mob_tengu")
    m.box(2, 2, -1.5, 14, 14, 0.5, "#D42A2A")
    m.box(7, 6, -9, 9, 8.5, -1.5, "#C02020"); m.box(7.3, 6.3, -11, 8.7, 8, -9, "#B01818")        # nariz larga
    m.box(2.5, 11, -2.3, 7.5, 13, -1.5, "#FFFFFF"); m.box(8.5, 11, -2.3, 13.5, 13, -1.5, "#FFFFFF")  # cejas blancas
    m.box(4, 9, -1.8, 6.5, 10.5, -1.5, "#111111"); m.box(9.5, 9, -1.8, 12, 10.5, -1.5, "#111111")
    m.box(3, 2, -2.2, 13, 5, -1.5, "#FFFFFF")                                                   # barba
    m.box(5, 16, 5, 11, 19, 11, "#111111"); m.box(6, 14, 4, 10, 16, 12, "#111111")               # tokin (gorrito)
    return m

def kappa():
    m = M("mob_kappa")
    m.box(1, 14, 1, 15, 15, 15, "#2E7D32")
    m.box(3, 15, 3, 13, 15.5, 13, "#8FD3FF")                                                   # plato de agua
    m.box(1, 15, 1, 15, 16, 3, "#2E7D32"); m.box(1, 15, 13, 15, 16, 15, "#2E7D32")
    m.box(1, 15, 3, 3, 16, 13, "#2E7D32"); m.box(13, 15, 3, 15, 16, 13, "#2E7D32")
    for x in range(0, 16, 3): m.box(x, 11, 15, x + 2, 15, 16, "#1B4D1E")                       # pelo
    m.box(5, 4, -4, 11, 7, -0.5, "#E0B030")                                                    # pico
    return m

def yurei():
    m = M("mob_yurei")
    m.box(2, 13, -1, 14, 15, 0, "#FFFFFF"); m.box(6, 13, -1.5, 10, 17, -1, "#FFFFFF")          # hitaikakushi
    m.box(-0.5, -6, -0.5, 1, 16, 16, "#0A0A0A"); m.box(15, -6, -0.5, 16.5, 16, 16, "#0A0A0A")  # pelo largo
    m.box(0, -8, 15, 16, 16, 16.5, "#0A0A0A"); m.box(0, 16, 0, 16, 17, 16, "#0A0A0A")
    m.box(1, 0, -1, 3, 12, 0, "#0A0A0A"); m.box(13, 0, -1, 15, 12, 0, "#0A0A0A")
    return m

def gaki():
    m = M("mob_gaki")
    m.box(-0.5, 0, -0.5, 16.5, 17, 16.5, "#3B3026")
    m.box(1, 0, -1, 15, 12, -0.5, "#1A1410")
    m.box(4, 7, -1.2, 6, 9, -1, "#FF6A00"); m.box(10, 7, -1.2, 12, 9, -1, "#FF6A00")
    return m

for f in (tengu, kappa, yurei, gaki):
    guardar(f(), None, MASCARA_DISPLAY, "minecraft:block/block")

# ================================================================== PIEZAS DE JEFES (ItemDisplay, centro = pivote)
NONE = None
SK_R, SK_D = "#B3231F", "#7E1513"
def shuten():
    leg = M("b_shuten_pierna")
    leg.box(5, -14, 5, 11, 8, 11, SK_R); leg.box(4.5, -16, 3, 11.5, -14, 11, "#151515")
    leg.box(4, 0, 4, 12, 8, 12, "#E3A21A"); leg.box(4, 2, 3.9, 12, 3, 12.1, "#151515"); leg.box(4, 5, 3.9, 12, 6, 12.1, "#151515")
    guardar(leg)
    t = M("b_shuten_torso")
    t.box(-2, 8, 2, 18, 28, 14, SK_R)
    t.box(0, 10, 1.6, 16, 22, 2, SK_D); t.box(7.5, 10, 1.4, 8.5, 22, 1.6, "#5A0E0C")
    t.box(-2, 8, 1, 18, 12, 15, "#E3A21A"); t.box(-2, 9, 0.9, 18, 10, 15.1, "#151515")
    for x in range(0, 17, 4): t.box(x, 25, 1, x + 3, 27, 2, "#3B3B3B")                         # collar de cuentas
    t.box(-4, 24, 3, 20, 30, 13, SK_R)                                                         # hombros
    guardar(t)
    h = M("b_shuten_cabeza")
    h.box(1, 8, 1, 15, 22, 15, SK_R)
    h.box(0, 14, 10, 16, 26, 17, "#121212"); h.box(-1, 20, 2, 17, 25, 12, "#121212")            # melena
    h.box(2, 16, 0.5, 7, 18, 1, "#FFD23F"); h.box(9, 16, 0.5, 14, 18, 1, "#FFD23F")
    h.box(4, 16.5, 0.3, 5, 17.5, 0.5, "#111111"); h.box(11, 16.5, 0.3, 12, 17.5, 0.5, "#111111")
    h.box(2, 18.5, 0.4, 7, 19.5, 1, "#121212"); h.box(9, 18.5, 0.4, 14, 19.5, 1, "#121212")
    h.box(6.5, 12.5, -0.5, 9.5, 16, 1, SK_D)
    h.box(3, 9, 0.5, 13, 12, 1, "#2A0A0A"); h.box(4, 9, 0.2, 5, 12.5, 0.5, "#F3EEDC"); h.box(11, 9, 0.2, 12, 12.5, 0.5, "#F3EEDC")
    h.box(2, 22, 4, 5, 28, 7, "#EDE3C8"); h.box(2.5, 28, 4.5, 4.5, 31, 6.5, "#EDE3C8"); h.box(2.5, 31, 4.5, 4.5, 32, 6.5, "#222222")
    h.box(11, 22, 4, 14, 28, 7, "#EDE3C8"); h.box(11.5, 28, 4.5, 13.5, 31, 6.5, "#EDE3C8"); h.box(11.5, 31, 4.5, 13.5, 32, 6.5, "#222222")
    h.box(0, 11, 6, 1, 14, 8, "#E0B030"); h.box(15, 11, 6, 16, 14, 8, "#E0B030")
    guardar(h)
    for lado in ("i", "d"):
        a = M("b_shuten_brazo_" + lado)
        a.box(4, -12, 4, 12, 8, 12, SK_R); a.box(3.5, -6, 3.5, 12.5, -3, 12.5, "#E0B030")
        a.box(4, -16, 3, 12, -12, 12, SK_D)
        if lado == "d":   # kanabō
            a.box(6, -15, -16, 10, -11, 8, "#3A3A3A")
            for z in range(-15, 6, 3):
                a.box(5.5, -13.5, z, 10.5, -12.5, z + 1, "#9A9A9A"); a.box(7.5, -15.5, z, 8.5, -10.5, z + 1, "#9A9A9A")
            a.box(6.5, -14.5, 8, 9.5, -11.5, 12, "#5B3A1E")
        guardar(a)

def tamamo():
    F, F2, R = "#F4E6C4", "#E8C77C", "#C8102E"
    b = M("b_tamamo_cuerpo")
    b.box(2, 4, -8, 14, 15, 22, F)
    b.box(2.5, 3.5, -6, 13.5, 4, 20, "#FFFFFF")
    b.box(1.9, 12, -2, 14.1, 13, 10, R)
    for (x, z) in ((3, -6), (9, -6), (3, 15), (9, 15)):
        b.box(x, -12, z, x + 4, 5, z + 4, F2); b.box(x - 0.2, -12, z - 0.2, x + 4.2, -10, z + 4.2, "#2A2A2A")
    guardar(b)
    h = M("b_tamamo_cabeza")
    h.box(2, 3, -6, 14, 14, 5, F)
    h.box(5, 3, -13, 11, 9, -6, F); h.box(6.5, 7.5, -13.5, 9.5, 9, -13, "#1A1A1A")
    h.box(2, 14, -2, 6, 22, 2, F); h.box(10, 14, -2, 14, 22, 2, F)
    h.box(3, 15, -2.3, 5, 20, -2, R); h.box(11, 15, -2.3, 13, 20, -2, R)
    h.box(3, 10, -6.3, 6, 11.5, -6, "#FFD23F"); h.box(10, 10, -6.3, 13, 11.5, -6, "#FFD23F")
    h.box(4, 10, -6.5, 5, 11.5, -6.3, "#111111"); h.box(11, 10, -6.5, 12, 11.5, -6.3, "#111111")
    h.box(3, 11.6, -6.4, 6.5, 12.4, -6, R); h.box(9.5, 11.6, -6.4, 13, 12.4, -6, R)
    h.box(7, 12, -6.4, 9, 14, -6, R)
    guardar(h)
    c = M("b_tamamo_cola")
    c.box(5, 5, 8, 11, 11, 16, F2); c.box(4, 4, 16, 12, 12, 24, F); c.box(4.5, 5, 24, 11.5, 12, 29, F)
    c.box(5.5, 6, 29, 10.5, 11, 32, "#FFFFFF")
    c.box(4.8, 9, 18, 11.2, 9.6, 22, R)
    guardar(c)

def jorogumo():
    N, Y, P = "#1B1B22", "#E3B21A", "#5A2D82"
    ab = M("b_joro_abdomen")
    ab.box(-4, 0, 8, 20, 20, 32, N)
    ab.box(-2, 2, 6, 18, 18, 8, N)
    for z in (12, 18, 24): ab.box(-4.2, 14, z, 20.2, 15.5, z + 2, Y)
    ab.box(5, 20, 14, 11, 20.3, 26, "#B01020"); ab.box(6.5, 20, 18, 9.5, 20.4, 22, N)
    guardar(ab)
    t = M("b_joro_torso")
    t.box(2, 2, -6, 14, 12, 10, "#2A2A33")
    t.box(4, 12, -4, 12, 28, 2, P); t.box(3.6, 16, -4.4, 12.4, 19, 2.4, "#E0B030")
    t.box(1, 24, -3, 15, 28, 1, P)
    t.box(-2, 20, -3, 1, 27, 0, P); t.box(15, 20, -3, 18, 27, 0, P)
    t.box(-2, 14, -4, 1, 20, -1, "#F2E6DA"); t.box(15, 14, -4, 18, 20, -1, "#F2E6DA")
    guardar(t)
    h = M("b_joro_cabeza")
    h.box(4, 8, 4, 12, 16, 12, "#F2E6DA")
    h.box(3.5, 10, 6, 12.5, 18, 13, "#0A0A0A"); h.box(3.5, 16, 3.5, 12.5, 17, 12.5, "#0A0A0A")
    h.box(3.5, -4, 11, 12.5, 16, 13.5, "#0A0A0A")
    h.box(5, 12, 3.8, 7, 13, 4, "#E01530"); h.box(9, 12, 3.8, 11, 13, 4, "#E01530")
    h.box(6, 13.5, 3.8, 7, 14, 4, "#E01530"); h.box(9, 13.5, 3.8, 10, 14, 4, "#E01530")
    h.box(7, 9.5, 3.8, 9, 10.2, 4, "#8B0000")
    h.box(6, 17, 6, 10, 19, 10, "#C9A227")
    guardar(h)
    p = M("b_joro_pata")
    p.box(8, 7, 7, 20, 9, 9, N); p.box(18, 9, 7, 20, 20, 9, N); p.box(20, 18, 7, 30, 20, 9, N)
    p.box(28, -14, 7.2, 30, 18, 8.8, N); p.box(28, 6, 6.9, 30, 7, 9.1, Y)
    guardar(p)

def orochi():
    G, G2, B = "#1E5B2A", "#2E7D3A", "#C9D88A"
    c = M("b_orochi_cuerpo")
    c.box(-8, -6, -6, 24, 10, 22, G)
    c.box(-4, 10, -2, 20, 16, 18, G2)
    c.box(-6, -7, -4, 22, -6, 20, B)
    for x in range(-6, 22, 5):
        for z in range(-4, 20, 5): c.box(x, 9.5, z, x + 3, 10.4, z + 3, "#123D1A")
    c.box(4, -6, 22, 12, 4, 32, G); c.box(6, -6, 32, 10, 0, 32, G)
    guardar(c)
    s = M("b_orochi_segmento")
    s.box(3, 3, -8, 13, 13, 8, G); s.box(4, 2.5, -8, 12, 3, 8, B)
    s.box(6, 13, -6, 10, 14.5, -2, "#123D1A"); s.box(6, 13, 2, 10, 14.5, 6, "#123D1A")
    guardar(s)
    h = M("b_orochi_cabeza")
    h.box(2, 2, -4, 14, 13, 8, G)
    h.box(3.5, 1, -14, 12.5, 8, -4, G2)                 # mandíbula superior
    h.box(4, -2, -12, 12, 1, -4, B)                     # mandíbula inferior abierta
    h.box(4.2, 1, -13.5, 11.8, 2, -4.5, "#7A0E14")      # boca
    for x in (4.5, 7.5, 10.5): h.box(x, 0, -13, x + 1, 2, -12, "#F3EEDC")
    h.box(2.5, 9, -5, 5, 11, -3.8, "#FF2A2A"); h.box(11, 9, -5, 13.5, 11, -3.8, "#FF2A2A")
    h.box(3, 12, 2, 5, 16, 12, "#D9C38F"); h.box(11, 12, 2, 13, 16, 12, "#D9C38F")
    h.box(3.5, 14, 12, 4.5, 17, 16, "#D9C38F"); h.box(11.5, 14, 12, 12.5, 17, 16, "#D9C38F")
    h.box(5, 8, -14.2, 6, 9, -14, "#0A0A0A"); h.box(10, 8, -14.2, 11, 9, -14, "#0A0A0A")
    guardar(h)

shuten(); tamamo(); jorogumo(); orochi()

# ================================================================== ICONOS 2D (16x16)
def icono(nombre, dib):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    dib(d)
    os.makedirs(f"{PACK}/assets/desafio/textures/item", exist_ok=True)
    im.save(f"{PACK}/assets/desafio/textures/item/{nombre}.png")
    MODELS[nombre] = {"parent": "minecraft:item/generated", "textures": {"layer0": f"desafio:item/{nombre}"}}

def cuerno(d):
    d.line([(4, 14), (6, 10), (9, 6), (12, 3), (13, 1)], fill="#EDE3C8", width=3)
    d.line([(12, 3), (13, 1)], fill="#2A2A2A", width=2); d.line([(4, 14), (5, 12)], fill="#B5A27A", width=3)
def pluma(d):
    d.line([(3, 14), (12, 2)], fill="#E8E8E8", width=1)
    for i in range(4, 13): d.line([(i - 2, 15 - i), (i + 1, 15 - i - 2)], fill="#1F6E8C" if i % 3 else "#C8102E")
def plato(d):
    d.ellipse([2, 3, 14, 13], fill="#2E7D32", outline="#1B4D1E"); d.ellipse([4, 5, 12, 11], fill="#8FD3FF"); d.point([(6, 6), (7, 6)], fill="#FFFFFF")
def seda(d):
    for i, c in enumerate(("#5A2D82", "#7B45A8", "#B48AD6")): d.ellipse([3 + i, 3 + i, 13 - i, 13 - i], outline=c)
    d.line([(13, 8), (15, 14)], fill="#B48AD6")
def esencia(d):
    d.ellipse([4, 6, 12, 14], fill="#5FD3FF"); d.polygon([(6, 7), (8, 1), (10, 7)], fill="#5FD3FF"); d.ellipse([6, 8, 10, 12], fill="#E6FBFF")
def polvo(d):
    d.polygon([(2, 14), (8, 6), (14, 14)], fill="#D98A1F"); d.point([(5, 10), (9, 9), (11, 12), (7, 12)], fill="#FFE09A")
def fragmento(d):
    d.polygon([(8, 1), (13, 7), (9, 15), (3, 9)], fill="#FFD23F", outline="#B8860B"); d.line([(8, 2), (6, 9)], fill="#FFF6C8")
def corazon(d):
    d.ellipse([2, 3, 9, 10], fill="#8B0000"); d.ellipse([7, 3, 14, 10], fill="#8B0000"); d.polygon([(2, 7), (14, 7), (8, 15)], fill="#8B0000")
    d.line([(5, 5), (7, 9), (9, 6), (11, 9)], fill="#FF3B3B")
def cola(d):
    d.ellipse([1, 6, 12, 15], fill="#E07A1F"); d.ellipse([8, 2, 15, 9], fill="#F4E6C4"); d.line([(3, 12), (8, 8)], fill="#FFB24D")
def ojo(d):
    d.ellipse([1, 4, 15, 12], fill="#E9D8F5"); d.ellipse([5, 4, 11, 12], fill="#5A2D82"); d.ellipse([7, 6, 9, 10], fill="#E01530")
def escama(d):
    d.polygon([(8, 1), (14, 6), (12, 14), (4, 14), (2, 6)], fill="#2E7D3A", outline="#123D1A"); d.line([(8, 3), (8, 13)], fill="#5FBF6A")
def ofuda(d):
    d.rectangle([4, 1, 11, 15], fill="#F5EBD0", outline="#B89B5E"); d.line([(7, 3), (7, 13)], fill="#C8102E", width=2)
    d.line([(5, 5), (10, 5)], fill="#C8102E"); d.line([(5, 9), (10, 9)], fill="#C8102E"); d.ellipse([5, 11, 10, 14], outline="#C8102E")
def geta(d):
    d.rectangle([2, 8, 14, 10], fill="#8B5A2B"); d.rectangle([3, 11, 5, 14], fill="#5B3A1E"); d.rectangle([11, 11, 13, 14], fill="#5B3A1E")
    d.line([(4, 8), (8, 4), (12, 8)], fill="#C8102E", width=1); d.rectangle([2, 7, 14, 8], fill="#A87444")
def pergamino(d):
    d.rectangle([3, 3, 13, 13], fill="#EBD9A8"); d.rectangle([1, 2, 3, 14], fill="#8B5A2B"); d.rectangle([13, 2, 15, 14], fill="#8B5A2B")
    for y in (5, 8, 11): d.line([(5, y), (11, y)], fill="#7B45A8")

for n, f in [("cuerno_oni", cuerno), ("pluma_tengu", pluma), ("plato_kappa", plato), ("seda_maldita", seda),
             ("esencia_yurei", esencia), ("hueso_gaki", polvo), ("fragmento_kami", fragmento), ("corazon_shuten", corazon),
             ("cola_kitsune", cola), ("ojo_jorogumo", ojo), ("escama_orochi", escama), ("ofuda", ofuda),
             ("geta_tengu", geta), ("pergamino", pergamino)]:
    icono(n, f)

# ================================================================== paleta + archivos de modelos
paleta = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for i, h in enumerate(PAL):
    paleta.putpixel((i % 16, i // 16), tuple(int(h[k:k + 2], 16) for k in (1, 3, 5)) + (255,))
os.makedirs(f"{PACK}/assets/desafio/textures/item", exist_ok=True)
paleta.save(f"{PACK}/assets/desafio/textures/item/paleta.png")
os.makedirs(f"{PACK}/assets/desafio/models/item", exist_ok=True)
for n, j in MODELS.items():
    json.dump(j, open(f"{PACK}/assets/desafio/models/item/{n}.json", "w"))

# ================================================================== overrides de ítems vanilla (CustomModelData)
GEN, HAND = "minecraft:item/generated", "minecraft:item/handheld"
CMD = {
    # base: (parent, textura vanilla, {cmd: modelo})
    "netherite_sword": (HAND, "netherite_sword", {2001: "kusanagi", 2002: "muramasa"}),
    "mace": (HAND, "mace", {2003: "raijin"}),
    "phantom_membrane": (GEN, "phantom_membrane", {2004: "fujin"}),
    "echo_shard": (GEN, "echo_shard", {2005: "kagami"}),
    "heart_of_the_sea": (GEN, "heart_of_the_sea", {2006: "magatama"}),
    "netherite_boots": (GEN, "netherite_boots", {2009: "geta_tengu"}),
    "netherite_axe": (HAND, "netherite_axe", {2011: "susanoo"}),
    "bone": (GEN, "bone", {1001: "cuerno_oni"}),
    "feather": (GEN, "feather", {1002: "pluma_tengu"}),
    "turtle_scute": (GEN, "turtle_scute", {1003: "plato_kappa"}),
    "string": (GEN, "string", {1004: "seda_maldita"}),
    "ghast_tear": (GEN, "ghast_tear", {1005: "esencia_yurei"}),
    "bone_meal": (GEN, "bone_meal", {1006: "hueso_gaki"}),
    "amethyst_shard": (GEN, "amethyst_shard", {1007: "fragmento_kami"}),
    "nether_star": (GEN, "nether_star", {1008: "corazon_shuten"}),
    "blaze_powder": (GEN, "blaze_powder", {1009: "cola_kitsune"}),
    "fermented_spider_eye": (GEN, "fermented_spider_eye", {1010: "ojo_jorogumo"}),
    "prismarine_shard": (GEN, "prismarine_shard", {1011: "escama_orochi"}),
}
paper = {2010: "ofuda"}
for i in range(8): paper[3000 + i] = "pergamino"
for i, n in enumerate(["mob_oni", "mob_tengu", "mob_kappa", "mob_yurei", "mob_gaki"]): paper[5101 + i] = n
piezas = ["b_shuten_pierna", "b_shuten_torso", "b_shuten_cabeza", "b_shuten_brazo_i", "b_shuten_brazo_d",
          "b_tamamo_cuerpo", "b_tamamo_cabeza", "b_tamamo_cola",
          "b_joro_abdomen", "b_joro_torso", "b_joro_cabeza", "b_joro_pata",
          "b_orochi_cuerpo", "b_orochi_segmento", "b_orochi_cabeza"]
for i, n in enumerate(piezas): paper[6001 + i] = n
CMD["paper"] = (GEN, "paper", paper)

VM = f"{PACK}/assets/minecraft/models/item"
os.makedirs(VM, exist_ok=True)
for base, (parent, tex, mp) in CMD.items():
    j = {"parent": parent, "textures": {"layer0": f"minecraft:item/{tex}"},
         "overrides": [{"predicate": {"custom_model_data": k}, "model": f"desafio:item/{v}"} for k, v in sorted(mp.items())]}
    json.dump(j, open(f"{VM}/{base}.json", "w"), indent=1)

# arco: conserva la animación vanilla y usa el yumi para todas las fases
bow = {"parent": "minecraft:item/generated", "textures": {"layer0": "minecraft:item/bow"},
       "display": arco(1.0) | {"gui": {"rotation": [0, 0, 0], "scale": [1, 1, 1]}},
       "overrides": [
           {"predicate": {"pulling": 1}, "model": "minecraft:item/bow_pulling_0"},
           {"predicate": {"pulling": 1, "pull": 0.65}, "model": "minecraft:item/bow_pulling_1"},
           {"predicate": {"pulling": 1, "pull": 0.9}, "model": "minecraft:item/bow_pulling_2"},
           {"predicate": {"custom_model_data": 2007}, "model": "desafio:item/hachiman"},
           {"predicate": {"custom_model_data": 2007, "pulling": 1}, "model": "desafio:item/hachiman"},
           {"predicate": {"custom_model_data": 2007, "pulling": 1, "pull": 0.65}, "model": "desafio:item/hachiman"},
           {"predicate": {"custom_model_data": 2007, "pulling": 1, "pull": 0.9}, "model": "desafio:item/hachiman"}]}
json.dump(bow, open(f"{VM}/bow.json", "w"), indent=1)
# máscara oni sobre calabaza tallada (se lleva en la cabeza)
json.dump({"parent": "minecraft:block/carved_pumpkin",
           "overrides": [{"predicate": {"custom_model_data": 2008}, "model": "desafio:item/mascara_oni"}]},
          open(f"{VM}/carved_pumpkin.json", "w"), indent=1)
# quitar el desenfoque naranja de la calabaza al llevar la máscara
os.makedirs(f"{PACK}/assets/minecraft/textures/misc", exist_ok=True)
Image.new("RGBA", (16, 16), (0, 0, 0, 0)).save(f"{PACK}/assets/minecraft/textures/misc/pumpkinblur.png")

# ================================================================== vista previa isométrica
def rot_pt(p, ang):
    if ang is None: return p
    a = math.radians(ang)
    x, y, z = p[0] - 8, p[1] - 8, p[2]
    return (x * math.cos(a) - y * math.sin(a) + 8, x * math.sin(a) + y * math.cos(a) + 8, z)

def preview(nombre, m, rotz, size=360):
    im = Image.new("RGBA", (size, size), (24, 24, 30, 255))
    d = ImageDraw.Draw(im)
    pts_all = []
    for e in m.els:
        (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
        for p in [(x1, y1, z1), (x2, y2, z2)]: pts_all.append(rot_pt(p, rotz))
    yaw, pitch = math.radians(-35), math.radians(25)
    def proj(p):
        x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
        x, z = x * math.cos(yaw) - z * math.sin(yaw), x * math.sin(yaw) + z * math.cos(yaw)
        y, z = y * math.cos(pitch) - z * math.sin(pitch), y * math.sin(pitch) + z * math.cos(pitch)
        return x, y, z
    ps = [proj(p) for p in pts_all]
    span = max(max(abs(p[0]) for p in ps), max(abs(p[1]) for p in ps)) + 2
    k = size / 2 / span
    faces = []
    for e in m.els:
        (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
        c = e["c"]
        quads = {
            "n": [(x1, y1, z1), (x2, y1, z1), (x2, y2, z1), (x1, y2, z1)], "s": [(x1, y1, z2), (x2, y1, z2), (x2, y2, z2), (x1, y2, z2)],
            "w": [(x1, y1, z1), (x1, y1, z2), (x1, y2, z2), (x1, y2, z1)], "e": [(x2, y1, z1), (x2, y1, z2), (x2, y2, z2), (x2, y2, z1)],
            "u": [(x1, y2, z1), (x2, y2, z1), (x2, y2, z2), (x1, y2, z2)], "d": [(x1, y1, z1), (x2, y1, z1), (x2, y1, z2), (x1, y1, z2)]}
        shade = {"n": 0.75, "s": 0.95, "w": 0.65, "e": 0.85, "u": 1.0, "d": 0.5}
        for f, q in quads.items():
            pq = [proj(rot_pt(p, rotz)) for p in q]
            depth = sum(p[2] for p in pq) / 4
            r, g, b = int(c[1:3], 16), int(c[3:5], 16), int(c[5:7], 16)
            s = shade[f]
            faces.append((depth, [(size / 2 + p[0] * k, size / 2 - p[1] * k) for p in pq], (int(r * s), int(g * s), int(b * s))))
    for depth, poly, cc in sorted(faces, key=lambda f: -f[0]):
        d.polygon(poly, fill=cc)
    d.text((8, 8), nombre, fill=(230, 230, 230))
    return im

ims = []
for n, (m, rz) in PREVIEW.items():
    ims.append(preview(n, m, rz))
cols = 5
rows = (len(ims) + cols - 1) // cols
sheet = Image.new("RGBA", (cols * 360, rows * 360), (10, 10, 14, 255))
for i, im in enumerate(ims):
    sheet.paste(im, ((i % cols) * 360, (i // cols) * 360))
sheet.save(f"{PREV}/modelos.png")
print("modelos:", len(MODELS), "paleta:", len(PAL))
