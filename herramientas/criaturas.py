"""Genera los modelos de las criaturas del mod (código Java de LayerDefinition) y sus texturas.
Coordenadas de diseño: píxeles, Y hacia arriba, suelo en Y=0, el frente mira a -Z.
Uso: python3 herramientas/criaturas.py  (desde la raíz del repo)"""
import os, random
from PIL import Image

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = f"{RAIZ}/mod/src/main/resources/assets/desafioextremo/textures/entity"
JAVA = f"{RAIZ}/mod/src/main/java/com/hyrostudio/desafio/cliente/Capas.java"
os.makedirs(TEX, exist_ok=True)
os.makedirs(os.path.dirname(JAVA), exist_ok=True)


class Parte:
    def __init__(self, nombre, pivote, padre):
        self.nombre, self.pivote, self.padre = nombre, pivote, padre
        self.cubos, self.hijos = [], []


class Criatura:
    def __init__(self, nombre):
        self.nombre = nombre
        self.partes = {}
        self.raiz = []

    def parte(self, nombre, pivote, padre=None):
        p = Parte(nombre, pivote, padre)
        self.partes[nombre] = p
        (self.partes[padre].hijos if padre else self.raiz).append(p)
        return nombre

    def cubo(self, parte, x1, y1, z1, x2, y2, z2, rol, decal=None):
        """decal: lista de (cara, x, y, w, h, rol); cara en front/top/back/left/right; y=0 arriba."""
        self.partes[parte].cubos.append(dict(b=(min(x1, x2), min(y1, y2), min(z1, z2), max(x1, x2), max(y1, y2), max(z1, z2)),
                                             rol=rol, decal=decal or []))


# ------------------------------------------------------------------ empaquetado + pintura
def empaquetar(c):
    rects = []
    for p in c.partes.values():
        for cu in p.cubos:
            x1, y1, z1, x2, y2, z2 = cu["b"]
            w, h, d = x2 - x1, y2 - y1, z2 - z1
            cu["whd"] = (w, h, d)
            rects.append((2 * (w + d), d + h, cu))
    rects.sort(key=lambda r: -r[1])
    for tam in (64, 128, 256, 512):
        x = y = fila = 0
        ok = True
        for rw, rh, cu in rects:
            if x + rw > tam:
                x, y, fila = 0, y + fila, 0
            if y + rh > tam or rw > tam:
                ok = False
                break
            cu["uv"] = (x, y)
            x += rw
            fila = max(fila, rh)
        if ok:
            return tam
    raise Exception("textura demasiado grande")


ESC = 4  # resolución de la textura: 4 píxeles por unidad del modelo


def pintar(c, tam, paleta, ruido=7, semilla=1, estilos=None):
    import math
    estilos = estilos or {}
    rnd = random.Random(semilla)
    T = tam * ESC
    im = Image.new("RGBA", (T, T), (0, 0, 0, 0))
    px = im.load()

    def color(rol):
        h = paleta[rol]
        return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))

    def put(x, y, rgb):
        if 0 <= x < T and 0 <= y < T:
            px[x, y] = tuple(max(0, min(255, int(v))) for v in rgb) + (255,)

    def mezcla(a, b, t):
        return tuple(a[i] * (1 - t) + b[i] * t for i in range(3))

    ORO = (224, 176, 48)

    def rect(x, y, w, h, rgb, mult, estilo):
        X, Y, W, H = x * ESC, y * ESC, w * ESC, h * ESC
        base = tuple(v * mult for v in rgb)
        oscuro = tuple(v * 0.62 for v in base)
        claro = tuple(min(255, v * 1.25 + 12) for v in base)
        for i in range(W):
            for j in range(H):
                n = rnd.randint(-ruido, ruido)
                col = tuple(v + n for v in base)
                u, v = i / max(1, W - 1), j / max(1, H - 1)
                if estilo == "bordado":
                    col = mezcla(col, oscuro, 0.15 * v)
                    if j < 2 or j >= H - 2: col = ORO
                    ci, cj = (i % 12) - 6, (j % 12) - 6
                    if ((i // 12) + (j // 12)) % 2 == 0 and ci * ci + cj * cj <= 8:
                        col = mezcla(ORO, (255, 230, 140), 0.3 if ci * ci + cj * cj <= 2 else 0)
                elif estilo == "lacado":
                    col = mezcla(col, claro, max(0, 0.35 - abs(u - 0.3)) )
                    if i < 1 or j < 1 or i >= W - 1 or j >= H - 1: col = ORO
                elif estilo == "saco":
                    if (i % 3 == 0) or (j % 3 == 0): col = mezcla(col, oscuro, 0.35)
                    if rnd.random() < 0.04: col = mezcla(col, claro, 0.4)
                elif estilo == "pluma":
                    fila = (i + j // 3) % 6
                    col = mezcla(col, claro if fila == 0 else oscuro, 0.35 if fila in (0, 3) else 0.1)
                    col = mezcla(col, (80, 60, 140), 0.12 * v)
                elif estilo == "jade":
                    m = ((i // 3) % 4, (j // 3) % 4)
                    if m in ((0, 0), (1, 0), (2, 0), (2, 1), (2, 2), (1, 2)) and (i % 3 == 0 or j % 3 == 0):
                        col = mezcla(col, oscuro, 0.55)
                    if j < 2 or j >= H - 2: col = ORO
                    col = mezcla(col, claro, 0.15 * (1 - v))
                elif estilo == "brillo":
                    col = mezcla(col, claro, 0.25 * (1 - v))
                    if abs((i - j * 0.6) - W * 0.25) < 1.5: col = mezcla(col, (255, 255, 255), 0.6)
                elif estilo == "pelaje":
                    if rnd.random() < 0.18: col = mezcla(col, oscuro if rnd.random() < 0.5 else claro, 0.35)
                    if (i + rnd.randint(0, 1)) % 4 == 0: col = mezcla(col, oscuro, 0.12)
                elif estilo == "escama":
                    fy = j % 6
                    fx = (i + (3 if (j // 6) % 2 else 0)) % 6
                    d = (fx - 3) ** 2 + (fy - 0) ** 2
                    if 7 <= d <= 11: col = mezcla(col, oscuro, 0.5)
                    elif d < 7: col = mezcla(col, claro, 0.15)
                elif estilo == "metal":
                    col = mezcla(col, claro if j % 4 == 0 else col, 0.2)
                elif estilo == "piel":
                    col = mezcla(col, oscuro, 0.12 * v)
                elif estilo == "madera":
                    if (j + int(2 * math.sin(i * 0.4))) % 5 == 0: col = mezcla(col, oscuro, 0.4)
                put(X + i, Y + j, col)
        if estilo == "saco" and W > 8 and H > 8:
            for _ in range(2):
                pw, ph = rnd.randint(4, max(5, W // 2)), rnd.randint(4, max(5, H // 2))
                ox, oy = rnd.randint(0, W - pw), rnd.randint(0, H - ph)
                parche = mezcla(base, claro, 0.25)
                for i in range(pw):
                    for j in range(ph):
                        borde = i in (0, pw - 1) or j in (0, ph - 1)
                        put(X + ox + i, Y + oy + j, oscuro if borde and (i + j) % 2 == 0 else parche)

    for p in c.partes.values():
        for cu in p.cubos:
            u, v = cu["uv"]
            w, h, d = cu["whd"]
            rgb = color(cu["rol"])
            est = estilos.get(cu["rol"], "")
            caras = {"top": (u + d, v, w, d, 1.12), "bottom": (u + d + w, v, w, d, 0.6),
                     "right": (u, v + d, d, h, 0.85), "front": (u + d, v + d, w, h, 1.0),
                     "left": (u + d + w, v + d, d, h, 0.8), "back": (u + 2 * d + w, v + d, w, h, 0.9)}
            for (x, y, ww, hh, m) in caras.values():
                if ww > 0 and hh > 0:
                    rect(x, y, ww, hh, rgb, m, est)
            for (cara, dx, dy, dw, dh, rol) in cu["decal"]:
                x, y, ww, hh, m = caras[cara]
                dw, dh = min(dw, ww - dx), min(dh, hh - dy)
                if dw > 0 and dh > 0:
                    rect(x + dx, y + dy, dw, dh, color(rol), 1.0 if cara != "top" else 1.08, estilos.get(rol, ""))
    return im


def java_capa(c, tam, metodo):
    L = [f"    public static LayerDefinition {metodo}() {{",
         "        MeshDefinition mesh = new MeshDefinition();",
         "        PartDefinition root = mesh.getRoot();"]

    def emitir(p, padre_var, padre_piv):
        px, py, pz = p.pivote
        if padre_piv is None:
            off = (px, 24 - py, pz)
        else:
            off = (px - padre_piv[0], -(py - padre_piv[1]), pz - padre_piv[2])
        cl = "CubeListBuilder.create()"
        for cu in p.cubos:
            x1, y1, z1, x2, y2, z2 = cu["b"]
            w, h, d = cu["whd"]
            u, v = cu["uv"]
            cl += f".texOffs({u}, {v}).addBox({x1 - px}F, {py - y2}F, {z1 - pz}F, {w}F, {h}F, {d}F)"
        var = "p_" + p.nombre
        L.append(f'        PartDefinition {var} = {padre_var}.addOrReplaceChild("{p.nombre}", {cl}, '
                 f'PartPose.offset({off[0]}F, {off[1]}F, {off[2]}F));')
        for hj in p.hijos:
            emitir(hj, var, p.pivote)

    for p in c.raiz:
        emitir(p, "root", None)
    L.append(f"        return LayerDefinition.create(mesh, {tam}, {tam});")
    L.append("    }")
    return "\n".join(L)


# ================================================================== diseños
def oni():
    c = Criatura("oni")
    for lado, s in (("d", -1), ("i", 1)):
        n = c.parte("pierna_" + lado, (4 * s, 14, 0))
        c.cubo(n, 4 * s - 3, 2, -3, 4 * s + 3, 14, 3, "piel")
        c.cubo(n, 4 * s - 3, 0, -4, 4 * s + 3, 2, 3, "piel2")
    n = c.parte("cuerpo", (0, 14, 0))
    c.cubo(n, -8, 17, -4, 8, 30, 5, "piel", [("front", 7, 3, 2, 9, "piel2"), ("front", 3, 2, 3, 3, "piel2"), ("front", 10, 2, 3, 3, "piel2")])
    c.cubo(n, -9, 10, -5, 9, 17, 6, "taparrabo", [("front", 2, 1, 2, 6, "raya"), ("front", 8, 1, 2, 6, "raya"), ("front", 14, 1, 2, 6, "raya"),
                                                   ("back", 4, 1, 2, 6, "raya"), ("back", 11, 1, 2, 6, "raya")])
    for bx in (-7, -3, 2, 6):
        c.cubo(n, bx, 5, -6, bx + 1, 10, -5, "borla")
    c.cubo(n, -9, 16, -5, 9, 17, 6, "oro")
    c.cubo(n, -6, 27, -5, 6, 29, -4, "metal", [("front", 1, 0, 1, 2, "oro"), ("front", 5, 0, 2, 2, "oro"), ("front", 10, 0, 1, 2, "oro")])
    n = c.parte("cabeza", (0, 30, 0))
    c.cubo(n, -5, 30, -5, 5, 40, 5, "piel", [("front", 1, 2, 3, 1, "pelo"), ("front", 6, 2, 3, 1, "pelo"),
                                              ("front", 2, 3, 2, 2, "ojo"), ("front", 6, 3, 2, 2, "ojo"),
                                              ("front", 2, 7, 6, 2, "boca"), ("front", 2, 7, 1, 2, "diente"), ("front", 7, 7, 1, 2, "diente")])
    c.cubo(n, -1, 33, -6, 1, 36, -5, "piel2")
    c.cubo(n, -6, 31, 3, 6, 42, 6, "pelo")
    c.cubo(n, -6, 40, -4, 6, 42, 6, "pelo")
    c.cubo(n, -5, 42, -1, -3, 47, 1, "cuerno", [("top", 0, 0, 2, 2, "punta")])
    c.cubo(n, 3, 42, -1, 5, 47, 1, "cuerno", [("top", 0, 0, 2, 2, "punta")])
    for lado, s in (("d", -1), ("i", 1)):
        n = c.parte("brazo_" + lado, (10 * s, 28, 0))
        c.cubo(n, 10 * s - 3, 12, -3, 10 * s + 3, 30, 3, "piel")
        c.cubo(n, 10 * s - 4, 16, -4, 10 * s + 4, 18, 4, "oro")
        if lado == "d":
            c.cubo(n, -12, 11, -20, -8, 15, -2, "metal", [("top", 0, 2, 4, 1, "oro"), ("top", 0, 8, 4, 1, "oro"), ("top", 0, 14, 4, 1, "oro")])
            c.cubo(n, -11, 12, -3, -9, 14, 2, "madera")
    return c


def tengu():
    c = Criatura("tengu")
    for lado, s in (("d", -1), ("i", 1)):
        n = c.parte("pierna_" + lado, (2 * s, 12, 0))
        c.cubo(n, 2 * s - 2, 0, -2, 2 * s + 2, 12, 2, "hakama")
    n = c.parte("cuerpo", (0, 12, 0))
    c.cubo(n, -5, 12, -3, 5, 24, 3, "tunica", [("front", 4, 0, 2, 12, "cinta")])
    c.cubo(n, -3, 20, -4, -1, 22, -3, "pompon")
    c.cubo(n, 1, 20, -4, 3, 22, -3, "pompon")
    n = c.parte("cabeza", (0, 24, 0))
    c.cubo(n, -4, 24, -4, 4, 32, 4, "rojo", [("front", 1, 1, 3, 1, "blanco"), ("front", 4, 1, 3, 1, "blanco"),
                                              ("front", 2, 2, 1, 1, "negro"), ("front", 5, 2, 1, 1, "negro"),
                                              ("front", 1, 5, 6, 3, "blanco")])
    c.cubo(n, -1, 27, -10, 1, 29, -4, "rojo2")
    c.cubo(n, -2, 32, -2, 2, 35, 2, "negro")
    for lado, s in (("d", -1), ("i", 1)):
        n = c.parte("brazo_" + lado, (6 * s, 23, 0))
        c.cubo(n, 6 * s - 2, 12, -2, 6 * s + 2, 24, 2, "tunica")
        n = c.parte("ala_" + lado, (2 * s, 22, 3))
        x1, x2 = (2, 15) if s > 0 else (-15, -2)
        c.cubo(n, x1, 8, 3, x2, 24, 4, "pluma", [("front", 0, 12, 13, 4, "pluma2"), ("back", 0, 12, 13, 4, "pluma2"),
                                                  ("front", 0, 6, 13, 1, "pluma2"), ("back", 0, 6, 13, 1, "pluma2")])
    return c


def kappa():
    c = Criatura("kappa")
    for lado, s in (("d", -1), ("i", 1)):
        n = c.parte("pierna_" + lado, (2 * s, 6, 0))
        c.cubo(n, 2 * s - 2, 0, -2, 2 * s + 2, 6, 2, "verde")
    n = c.parte("cuerpo", (0, 6, 0))
    c.cubo(n, -5, 6, -3, 5, 16, 3, "verde")
    c.cubo(n, -6, 7, 3, 6, 17, 7, "caparazon", [("back", 1, 1, 4, 4, "caparazon2"), ("back", 7, 1, 4, 4, "caparazon2"),
                                                 ("back", 4, 5, 4, 4, "caparazon2")])
    c.cubo(n, -4, 7, -4, 4, 15, -3, "barriga")
    n = c.parte("cabeza", (0, 16, 0))
    c.cubo(n, -4, 16, -4, 4, 23, 4, "verde", [("front", 1, 2, 2, 2, "ojo"), ("front", 5, 2, 2, 2, "ojo")])
    c.cubo(n, -5, 20, -5, 5, 22, 5, "pelo")
    c.cubo(n, -3, 23, -3, 3, 24, 3, "agua")
    c.cubo(n, -2, 17, -7, 2, 19, -4, "pico")
    for lado, s in (("d", -1), ("i", 1)):
        n = c.parte("brazo_" + lado, (6 * s, 15, 0))
        c.cubo(n, 6 * s - 1, 7, -2, 6 * s + 2, 15, 1, "verde")
    return c


def yurei():
    c = Criatura("yurei")
    n = c.parte("cuerpo", (0, 4, 0))
    c.cubo(n, -5, 6, -3, 5, 22, 3, "kimono", [("front", 0, 0, 10, 2, "kimono2"), ("front", 4, 2, 2, 14, "kimono2")])
    c.cubo(n, -4, 1, -2, 4, 6, 2, "kimono2")
    n = c.parte("cabeza", (0, 22, 0))
    c.cubo(n, -4, 22, -4, 4, 30, 4, "piel", [("front", 2, 3, 1, 1, "ojo"), ("front", 5, 3, 1, 1, "ojo"), ("front", 3, 6, 2, 1, "boca")])
    c.cubo(n, -5, 10, 3, 5, 31, 5, "pelo")
    c.cubo(n, -5, 30, -5, 5, 31, 5, "pelo")
    c.cubo(n, -5, 14, -5, -3, 30, -4, "pelo")
    c.cubo(n, 3, 14, -5, 5, 30, -4, "pelo")
    c.cubo(n, -1, 28, -5, 1, 30, -4, "kimono")
    for lado, s in (("d", -1), ("i", 1)):
        n = c.parte("brazo_" + lado, (6 * s, 21, 0))
        c.cubo(n, 6 * s - 2, 18, -12, 6 * s + 1, 22, -1, "kimono")
        c.cubo(n, 6 * s - 2, 18, -14, 6 * s + 1, 21, -12, "piel")
    return c


def gaki():
    c = Criatura("gaki")
    for lado, s in (("d", -1), ("i", 1)):
        n = c.parte("pierna_" + lado, (2 * s, 8, 0))
        c.cubo(n, 2 * s - 1, 0, -1, 2 * s + 1, 8, 1, "piel")
    n = c.parte("cuerpo", (0, 8, 0))
    c.cubo(n, -5, 8, -5, 5, 16, 3, "piel2")
    c.cubo(n, -4, 16, -3, 4, 22, 3, "piel", [("front", 1, 1, 6, 1, "costilla"), ("front", 1, 3, 6, 1, "costilla")])
    n = c.parte("cabeza", (0, 21, -2))
    c.cubo(n, -4, 19, -10, 4, 27, -2, "piel", [("front", 1, 2, 2, 2, "ojo"), ("front", 5, 2, 2, 2, "ojo"),
                                                ("front", 1, 5, 6, 3, "boca"), ("front", 2, 5, 1, 1, "diente"), ("front", 5, 5, 1, 1, "diente")])
    c.cubo(n, -4, 27, -9, 4, 28, -3, "pelo")
    for lado, s in (("d", -1), ("i", 1)):
        n = c.parte("brazo_" + lado, (5 * s, 21, -1))
        c.cubo(n, 5 * s - 1, 5, -2, 5 * s + 1, 21, 0, "piel")
    return c


def jorogumo():
    c = Criatura("jorogumo")
    n = c.parte("abdomen", (0, 8, 6))
    c.cubo(n, -8, 4, 6, 8, 18, 24, "negro", [("top", 2, 3, 12, 2, "raya"), ("top", 2, 8, 12, 2, "raya"), ("top", 2, 13, 12, 2, "raya"),
                                              ("top", 6, 5, 4, 3, "rojo"), ("back", 2, 2, 12, 2, "raya")])
    n = c.parte("cefalo", (0, 6, 0))
    c.cubo(n, -6, 3, -6, 6, 10, 6, "negro2")
    n = c.parte("torso", (0, 10, -3))
    c.cubo(n, -4, 10, -6, 4, 22, 0, "kimono", [("front", 3, 0, 2, 12, "kimono2")])
    c.cubo(n, -5, 14, -7, 5, 16, 1, "oro")
    n = c.parte("cabeza", (0, 22, -3))
    c.cubo(n, -3, 22, -6, 3, 28, 0, "piel", [("front", 1, 2, 1, 1, "rojo"), ("front", 4, 2, 1, 1, "rojo"),
                                              ("front", 1, 1, 1, 1, "rojo"), ("front", 4, 1, 1, 1, "rojo"), ("front", 2, 4, 2, 1, "labio")])
    c.cubo(n, -4, 12, 0, 4, 29, 2, "pelo")
    c.cubo(n, -4, 28, -7, 4, 29, 1, "pelo")
    c.cubo(n, -4, 22, -7, -3, 28, 0, "pelo")
    c.cubo(n, 3, 22, -7, 4, 28, 0, "pelo")
    c.cubo(n, -1, 29, -4, 1, 31, -2, "oro")
    for lado, s in (("d", -1), ("i", 1)):
        n = c.parte("brazo_" + lado, (5 * s, 21, -3))
        c.cubo(n, 5 * s - 1, 13, -5, 5 * s + 2, 21, -2, "kimono")
    for k, z in enumerate((-4, -1, 2, 5)):
        for lado, s in (("d", -1), ("i", 1)):
            n = c.parte(f"pata_{lado}{k}", (6 * s, 7, z))
            xa1, xa2 = (6, 18) if s > 0 else (-18, -6)
            c.cubo(n, xa1, 6, z - 1, xa2, 8, z + 1, "negro")
            xb1, xb2 = (18, 20) if s > 0 else (-20, -18)
            c.cubo(n, xb1, 0, z - 1, xb2, 8, z + 1, "negro", [("front", 0, 2, 2, 1, "raya")])
    return c


def zorro():
    c = Criatura("tamamo")
    n = c.parte("cuerpo", (0, 14, 0))
    c.cubo(n, -5, 10, -10, 5, 19, 12, "blanco", [("top", 1, 4, 8, 2, "rojo"), ("top", 4, 8, 2, 8, "rojo")])
    for nom, x, z in (("pata_dd", -3, -7), ("pata_id", 3, -7), ("pata_dt", -3, 9), ("pata_it", 3, 9)):
        n = c.parte(nom, (x, 10, z))
        c.cubo(n, x - 2, 0, z - 2, x + 2, 10, z + 2, "dorado", [("front", 0, 8, 4, 2, "negro")])
    n = c.parte("cabeza", (0, 17, -10))
    c.cubo(n, -5, 13, -18, 5, 22, -9, "blanco", [("front", 1, 3, 3, 1, "oro"), ("front", 6, 3, 3, 1, "oro"),
                                                  ("front", 2, 3, 1, 1, "negro"), ("front", 7, 3, 1, 1, "negro"),
                                                  ("front", 4, 0, 2, 3, "rojo"), ("front", 0, 2, 1, 4, "rojo"), ("front", 9, 2, 1, 4, "rojo")])
    c.cubo(n, -2, 13, -23, 2, 17, -18, "blanco", [("front", 1, 0, 2, 1, "negro")])
    c.cubo(n, -5, 22, -14, -2, 27, -12, "blanco", [("front", 1, 1, 1, 3, "rojo")])
    c.cubo(n, 2, 22, -14, 5, 27, -12, "blanco", [("front", 1, 1, 1, 3, "rojo")])
    for k in range(9):
        n = c.parte(f"cola{k}", (0, 17, 11))
        c.cubo(n, -2, 15, 11, 2, 19, 27, "dorado", [("top", 0, 8, 4, 1, "rojo")])
        c.cubo(n, -2, 15, 27, 2, 19, 31, "blanco")
    return c


def orochi():
    c = Criatura("orochi")
    import math
    n = c.parte("cuerpo", (0, 10, 0))
    c.cubo(n, -12, 0, -12, 12, 16, 12, "verde", [("top", 2, 2, 4, 4, "escama"), ("top", 10, 6, 4, 4, "escama"), ("top", 16, 14, 4, 4, "escama"),
                                                  ("front", 2, 12, 20, 4, "vientre"), ("back", 2, 12, 20, 4, "vientre")])
    c.cubo(n, -3, 0, 12, 3, 6, 30, "verde", [("top", 1, 2, 4, 2, "escama"), ("top", 1, 9, 4, 2, "escama")])
    for i in range(8):
        a = 2 * math.pi * i / 8
        bx, bz = round(math.cos(a) * 7), round(math.sin(a) * 7)
        prev = None
        for j in range(3):
            py = 14 + 10 * j
            n = c.parte(f"cuello{i}_{j}", (bx, py, bz), prev)
            c.cubo(n, bx - 3, py, bz - 3, bx + 3, py + 11, bz + 3, "verde2" if j % 2 else "verde",
                   [("front", 1, 2, 4, 6, "vientre"), ("back", 2, 3, 2, 2, "escama")])
            prev = n
        hy = 44
        n = c.parte(f"cabeza{i}", (bx, hy, bz), prev)
        c.cubo(n, bx - 4, hy, bz - 9, bx + 4, hy + 7, bz + 2, "verde", [("front", 1, 1, 2, 2, "ojo"), ("front", 5, 1, 2, 2, "ojo"),
                                                                         ("top", 3, 2, 2, 6, "escama")])
        c.cubo(n, bx - 3, hy + 1, bz - 15, bx + 3, hy + 5, bz - 9, "verde2", [("front", 1, 0, 1, 1, "negro"), ("front", 4, 0, 1, 1, "negro")])
        c.cubo(n, bx - 4, hy + 7, bz - 2, bx - 2, hy + 10, bz + 3, "cuerno")
        c.cubo(n, bx + 2, hy + 7, bz - 2, bx + 4, hy + 10, bz + 3, "cuerno")
        m = c.parte(f"mandibula{i}", (bx, hy + 1, bz - 8), n)
        c.cubo(m, bx - 3, hy - 1, bz - 14, bx + 3, hy + 1, bz - 8, "vientre", [("top", 0, 0, 6, 6, "boca"), ("top", 0, 0, 1, 2, "diente"),
                                                                                ("top", 5, 0, 1, 2, "diente")])
    return c


# ================================================================== pieles (paletas por textura)
PIELES = {
    "oni": (oni, {"piel": "#B3231F", "piel2": "#7E1513", "pelo": "#151515", "cuerno": "#EDE3C8", "punta": "#2A2A2A", "borla": "#E8841A",
                  "taparrabo": "#C41E1E", "raya": "#151515", "metal": "#3E3E46", "oro": "#E0B030", "ojo": "#FFD23F",
                  "boca": "#2A0A0A", "diente": "#F3EEDC", "madera": "#5B3A1E"}),
    "shuten": (oni, {"piel": "#C41E1E", "piel2": "#7A0E14", "pelo": "#F0EEE8", "cuerno": "#E8C04A", "punta": "#8B6A10", "borla": "#C8102E",
                     "taparrabo": "#F0F0F0", "raya": "#151515", "metal": "#1C1C22", "oro": "#FFD23F", "ojo": "#FF2A2A",
                     "boca": "#120202", "diente": "#FFFFFF", "madera": "#3A2412"}),
    "tengu": (tengu, {"hakama": "#2B2B3A", "tunica": "#E8E2D0", "cinta": "#B01818", "pompon": "#F0F0F0", "rojo": "#D42A2A",
                      "rojo2": "#B01818", "blanco": "#FFFFFF", "negro": "#111111", "pluma": "#1A1A1A", "pluma2": "#3A3A4A"}),
    "kappa": (kappa, {"verde": "#3E8E41", "caparazon": "#5B4A2A", "caparazon2": "#3D3019", "barriga": "#E6D27A",
                      "ojo": "#FFE14D", "pelo": "#1B4D1E", "agua": "#8FD3FF", "pico": "#E0B030"}),
    "yurei": (yurei, {"kimono": "#F4F4F4", "kimono2": "#D8DDE6", "piel": "#E9F0F5", "ojo": "#5FD3FF", "boca": "#2A2A3A", "pelo": "#0A0A0A"}),
    "gaki": (gaki, {"piel": "#7A6A55", "piel2": "#8E7A5E", "costilla": "#5A4A38", "ojo": "#FF6A00", "boca": "#1A0A05",
                    "diente": "#E8E0C8", "pelo": "#2A2018"}),
    "jorogumo": (jorogumo, {"negro": "#1B1B22", "negro2": "#2A2A33", "raya": "#E3B21A", "rojo": "#E01530", "kimono": "#5A2D82",
                            "kimono2": "#3E1D5E", "oro": "#E0B030", "piel": "#F2E6DA", "labio": "#B01020", "pelo": "#0A0A0A"}),
    "joro_cria": (jorogumo, {"negro": "#2A1F33", "negro2": "#3A2A44", "raya": "#9C6BD6", "rojo": "#FF4060", "kimono": "#7B45A8",
                             "kimono2": "#5A2D82", "oro": "#C9A227", "piel": "#E8D8E8", "labio": "#901030", "pelo": "#1A1020"}),
    "tamamo": (zorro, {"blanco": "#F4ECD8", "dorado": "#E8B85C", "rojo": "#C8102E", "oro": "#FFD23F", "negro": "#1A1A1A"}),
    "orochi": (orochi, {"verde": "#1E5B2A", "verde2": "#2E7D3A", "vientre": "#C9D88A", "escama": "#123D1A", "ojo": "#FF2A2A",
                        "negro": "#0A0A0A", "cuerno": "#D9C38F", "boca": "#7A0E14", "diente": "#F3EEDC"}),
}

ESTILOS = {
    "oni": {"taparrabo": "bordado", "piel": "piel", "metal": "metal", "madera": "madera", "pelo": "pelaje"},
    "shuten": {"taparrabo": "bordado", "piel": "bordado", "metal": "metal", "madera": "madera", "pelo": "pelaje"},
    "tengu": {"pluma": "pluma", "pluma2": "pluma", "rojo": "lacado", "tunica": "saco", "hakama": "pelaje"},
    "kappa": {"verde": "jade", "caparazon": "madera", "barriga": "jade"},
    "yurei": {"kimono": "brillo", "kimono2": "brillo", "pelo": "brillo"},
    "gaki": {"piel": "saco", "piel2": "saco"},
    "jorogumo": {"negro": "pluma", "negro2": "pluma", "kimono": "bordado", "pelo": "brillo"},
    "joro_cria": {"negro": "pluma", "negro2": "pluma", "kimono": "bordado"},
    "tamamo": {"blanco": "pelaje", "dorado": "pelaje"},
    "orochi": {"verde": "escama", "verde2": "escama"},
}

METODOS = {"oni": "oni", "tengu": "tengu", "kappa": "kappa", "yurei": "yurei", "gaki": "gaki",
           "jorogumo": "jorogumo", "tamamo": "tamamo", "orochi": "orochi"}

capas = {}
for tex, (fab, paleta) in PIELES.items():
    c = fab()
    tam = empaquetar(c)
    pintar(c, tam, paleta, semilla=sum(map(ord, tex)), estilos=ESTILOS.get(tex)).save(f"{TEX}/{tex}.png")
    met = METODOS.get(c.nombre)
    if met and met not in capas:
        capas[met] = java_capa(c, tam, met)

with open(JAVA, "w") as f:
    f.write("package com.hyrostudio.desafio.cliente;\n\n")
    f.write("import net.minecraft.client.model.geom.PartPose;\nimport net.minecraft.client.model.geom.builders.*;\n\n")
    f.write("/** GENERADO por herramientas/criaturas.py — no editar a mano. */\npublic final class Capas {\n    private Capas() {}\n\n")
    f.write("\n\n".join(capas.values()))
    f.write("\n}\n")
print("texturas:", len(PIELES), "capas:", list(capas))
