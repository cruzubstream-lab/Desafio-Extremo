"""Diseño del SPAWN de Desafío Extremo: Santuario del Despertar (leyenda japonesa apocalíptica).
Genera plugin/src/main/resources/estructuras/spawn.txt.gz (lo pega el plugin) y una vista previa PNG.
Coordenadas relativas al centro de la plaza; y=0 es el suelo de la plaza; el sur (+Z) es la entrada."""
import gzip, math, os, random

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SALIDA = f"{RAIZ}/plugin/src/main/resources/estructuras/spawn.txt.gz"
PREVIA = "/home/claude/pack/previews/spawn.png"
os.makedirs(os.path.dirname(SALIDA), exist_ok=True)

B = {}          # (x,y,z) -> blockdata
CARTELES = []   # (x,y,z,[líneas])
R = random.Random(29)


def s(x, y, z, b):
    B[(int(x), int(y), int(z))] = b


def caja(x1, y1, z1, x2, y2, z2, b):
    for x in range(min(x1, x2), max(x1, x2) + 1):
        for y in range(min(y1, y2), max(y1, y2) + 1):
            for z in range(min(z1, z2), max(z1, z2) + 1):
                s(x, y, z, b)


def aire(x1, y1, z1, x2, y2, z2):
    caja(x1, y1, z1, x2, y2, z2, "minecraft:air")


def escalera(mat, facing, half="bottom", shape="straight"):
    return f"minecraft:{mat}_stairs[facing={facing},half={half},shape={shape}]"


def losa(mat, tipo="bottom"):
    return f"minecraft:{mat}_slab[type={tipo}]"


# ============================================================ plaza
RP = 30
for x in range(-RP, RP + 1):
    for z in range(-RP, RP + 1):
        d = math.hypot(x, z)
        if d > RP + 0.4:
            continue
        r = R.random()
        if d > RP - 1.5:
            b = "minecraft:polished_blackstone_bricks"
        elif abs(x) <= 2 and z > 0 or abs(z) <= 1 and abs(x) > 8:
            b = "minecraft:polished_andesite"           # caminos
        elif int(d) % 7 == 0:
            b = "minecraft:red_nether_bricks"           # anillos rojos
        else:
            b = ("minecraft:cracked_stone_bricks" if r < 0.18 else "minecraft:mossy_stone_bricks" if r < 0.3
                 else "minecraft:stone_bricks")
        s(x, 0, z, b)
# grietas apocalípticas con magma y obsidiana llorosa
for _ in range(9):
    a = R.random() * math.tau
    x, z = math.cos(a) * R.randint(8, 24), math.sin(a) * R.randint(8, 24)
    for k in range(R.randint(4, 8)):
        x += math.cos(a + R.uniform(-0.6, 0.6))
        z += math.sin(a + R.uniform(-0.6, 0.6))
        if math.hypot(x, z) < RP - 2:
            s(x, 0, z, "minecraft:magma_block" if k % 3 else "minecraft:crying_obsidian")


# ============================================================ estatua de Yamata-no-Orochi (centro)
def disco(cx, y, cz, r, b):
    for x in range(-r, r + 1):
        for z in range(-r, r + 1):
            if math.hypot(x, z) <= r + 0.3:
                s(cx + x, y, cz + z, b)


for i, r in enumerate((7, 6, 5, 4)):
    disco(0, 1 + i, 0, r, "minecraft:mossy_cobblestone" if i % 2 else "minecraft:green_terracotta")
disco(0, 5, 0, 3, "minecraft:moss_block")
for i in range(8):
    a = math.tau * i / 8
    for t in range(0, 15):
        rad = 1.5 + t * 0.5 + math.sin(t * 0.5 + i) * 0.6
        y = 5 + t
        cx, cz = math.cos(a) * rad, math.sin(a) * rad
        for dx in (0, 1):
            for dz in (0, 1):
                s(cx + dx, y, cz + dz, "minecraft:green_terracotta" if (t + dx) % 3 else "minecraft:green_concrete")
    # cabeza
    hx, hz = math.cos(a) * (1.5 + 14 * 0.5) , math.sin(a) * (1.5 + 14 * 0.5)
    fx, fz = math.cos(a), math.sin(a)
    for k in range(-1, 4):
        for dy in (0, 1, 2):
            for w in (-1, 0, 1):
                px = hx + fx * k - fz * w
                pz = hz + fz * k + fx * w
                s(px, 19 + dy, pz, "minecraft:green_terracotta")
    for w in (-1, 1):
        s(hx + fx * 3 - fz * w, 21, hz + fz * 3 + fx * w, "minecraft:redstone_block")          # ojos
        s(hx - fz * w * 1.2, 22, hz + fx * w * 1.2, "minecraft:bone_block[axis=y]")           # cuernos
        s(hx - fz * w * 1.2, 23, hz + fx * w * 1.2, "minecraft:bone_block[axis=y]")
    for w in (-1, 0, 1):
        s(hx + fx * 4 - fz * w, 19, hz + fz * 4 + fx * w, "minecraft:white_concrete")         # colmillos
    s(hx + fx * 4, 20, hz + fz * 4, "minecraft:black_concrete")
for a in range(0, 360, 45):
    x, z = math.cos(math.radians(a + 22)) * 8.5, math.sin(math.radians(a + 22)) * 8.5
    s(x, 1, z, "minecraft:soul_soil")
    s(x, 2, z, "minecraft:soul_campfire[lit=true]")


# ============================================================ linterna de piedra (tōrō)
def toro(x, z, alma=False):
    s(x, 1, z, "minecraft:stone_brick_wall[up=true]")
    s(x, 2, z, "minecraft:stone_brick_wall[up=true]")
    s(x, 3, z, "minecraft:chiseled_stone_bricks")
    s(x, 4, z, "minecraft:soul_lantern[hanging=false]" if alma else "minecraft:lantern[hanging=false]")
    s(x, 5, z, losa("stone_brick"))


for a in range(0, 360, 30):
    if 75 < a < 105:   # deja libre la entrada sur
        continue
    toro(round(math.cos(math.radians(a)) * (RP - 3)), round(math.sin(math.radians(a)) * (RP - 3)), a % 60 == 0)
for z in range(12, 28, 5):           # avenida de la entrada
    toro(-4, z)
    toro(4, z, True)


# ============================================================ gran torii (entrada sur)
def torii(cz, alto=10, medio=6):
    for x in (-medio, medio):
        s(x, 1, cz, "minecraft:polished_blackstone")
        caja(x, 2, cz, x, alto, cz, "minecraft:red_concrete")
    caja(-medio - 1, alto - 2, cz, medio + 1, alto - 2, cz, "minecraft:red_concrete")          # nuki
    caja(-medio - 2, alto + 1, cz, medio + 2, alto + 1, cz, "minecraft:black_concrete")        # kasagi
    caja(-medio - 1, alto, cz, medio + 1, alto, cz, "minecraft:red_concrete")
    s(-medio - 3, alto + 2, cz, losa("blackstone"))
    s(medio + 3, alto + 2, cz, losa("blackstone"))
    s(-medio - 3, alto + 1, cz, escalera("blackstone", "east", "top"))
    s(medio + 3, alto + 1, cz, escalera("blackstone", "west", "top"))
    caja(0, alto - 1, cz, 0, alto - 1, cz, "minecraft:gold_block")                               # placa


torii(29, 11, 6)
torii(10, 8, 4)


# ============================================================ templo principal (honden) al norte
def tejado(x1, z1, x2, z2, y, mat="deepslate_tile", capas=5, vuelo=2):
    """Tejado a cuatro aguas con aleros que suben en las esquinas."""
    x1 -= vuelo; z1 -= vuelo; x2 += vuelo; z2 += vuelo
    for c in range(capas):
        a1, b1, a2, b2 = x1 + c, z1 + c, x2 - c, z2 - c
        if a1 > a2 or b1 > b2:
            break
        yy = y + c
        for x in range(a1, a2 + 1):
            s(x, yy, b1, escalera(mat, "south"))
            s(x, yy, b2, escalera(mat, "north"))
        for z in range(b1, b2 + 1):
            s(a1, yy, z, escalera(mat, "east"))
            s(a2, yy, z, escalera(mat, "west"))
        s(a1, yy, b1, escalera(mat, "south", shape="outer_left"))
        s(a2, yy, b1, escalera(mat, "south", shape="outer_right"))
        s(a1, yy, b2, escalera(mat, "north", shape="outer_right"))
        s(a2, yy, b2, escalera(mat, "north", shape="outer_left"))
        caja(a1 + 1, yy, b1 + 1, a2 - 1, yy, b2 - 1, f"minecraft:{mat}s")
        if c == 0:   # puntas levantadas
            for (px, pz) in ((a1, b1), (a2, b1), (a1, b2), (a2, b2)):
                s(px, yy + 1, pz, losa(mat))
    top = y + capas
    cx1, cx2 = x1 + capas, x2 - capas
    zc = (z1 + z2) // 2
    caja(cx1, top, zc, cx2, top, zc, losa(mat))
    s(cx1 - 1, top, zc, "minecraft:gold_block")
    s(cx2 + 1, top, zc, "minecraft:gold_block")


# plataforma con escalones
caja(-12, 1, -38, 12, 2, -20, "minecraft:polished_andesite")
caja(-12, 3, -38, 12, 3, -20, "minecraft:dark_oak_planks")
for i, z in enumerate((-19, -18)):
    caja(-4, 1, z, 4, 2 - i, z, "minecraft:polished_andesite")
    caja(-4, 3 - i, z, 4, 3 - i, z, escalera("polished_andesite", "north"))
# pilares, muros y ventanas
for x in range(-10, 11, 4):
    for z in (-35, -22):
        caja(x, 4, z, x, 10, z, "minecraft:red_concrete")
for z in range(-35, -21, 4):
    for x in (-10, 10):
        caja(x, 4, z, x, 10, z, "minecraft:red_concrete")
for x in range(-9, 10):
    for z in (-35, -22):
        if B.get((x, 4, z)) != "minecraft:red_concrete":
            caja(x, 4, z, x, 5, z, "minecraft:dark_oak_planks")
            caja(x, 6, z, x, 9, z, "minecraft:white_terracotta" if x % 2 else "minecraft:stripped_dark_oak_log[axis=y]")
            s(x, 10, z, "minecraft:dark_oak_planks")
for z in range(-34, -22):
    for x in (-10, 10):
        if B.get((x, 4, z)) != "minecraft:red_concrete":
            caja(x, 4, z, x, 5, z, "minecraft:dark_oak_planks")
            caja(x, 6, z, x, 9, z, "minecraft:white_terracotta" if z % 2 else "minecraft:stripped_dark_oak_log[axis=y]")
            s(x, 10, z, "minecraft:dark_oak_planks")
aire(-2, 4, -22, 2, 8, -22)                                  # puerta
caja(-3, 9, -22, 3, 9, -22, "minecraft:dark_oak_planks")
caja(-9, 11, -34, 9, 11, -23, "minecraft:dark_oak_planks")   # techo interior
tejado(-10, -35, 10, -22, 11, capas=6, vuelo=3)
tejado(-5, -31, 5, -26, 18, capas=3, vuelo=2)                # segundo nivel
# interior: altar de Izanami
caja(-3, 4, -34, 3, 4, -32, "minecraft:polished_blackstone_bricks")
caja(-2, 5, -34, 2, 5, -33, "minecraft:gold_block")
s(0, 6, -34, "minecraft:soul_lantern[hanging=false]")
for x in (-2, 2):
    s(x, 6, -33, "minecraft:red_candle[candles=4,lit=true]")
for x in (-7, 7):
    for z in (-32, -26):
        s(x, 10, z, "minecraft:lantern[hanging=true]")
s(-9, 4, -34, "minecraft:cobweb"); s(9, 9, -23, "minecraft:cobweb"); s(-9, 9, -34, "minecraft:cobweb")
CARTELES.append((0, 4, -21, ["§4§lDESAFÍO", "§4§lEXTREMO", "§7Santuario del", "§7Despertar"]))
CARTELES.append((-6, 4, -21, ["§c2 VIDAS", "§7Muere con vidas:", "§7no pierdes nada", "§7Última: todo"]))
CARTELES.append((6, 4, -21, ["§62 PM - 8 PM", "§76 h por día", "§cDía 5: GULAG", "§2Día 7: OROCHI"]))


# ============================================================ pagoda de 5 pisos (este)
def pagoda(cx, cz):
    y = 1
    caja(cx - 7, y, cz - 7, cx + 7, y, cz + 7, "minecraft:polished_blackstone_bricks")
    for piso in range(5):
        h = 5 if piso == 0 else 4
        m = 5 - piso
        y0 = y + 1
        for dx in (-m, m):
            for dz in (-m, m):
                caja(cx + dx, y0, cz + dz, cx + dx, y0 + h - 1, cz + dz, "minecraft:red_concrete")
        for k in range(-m + 1, m):
            for (px, pz) in ((cx + k, cz - m), (cx + k, cz + m), (cx - m, cz + k), (cx + m, cz + k)):
                caja(px, y0, pz, px, y0 + h - 1, pz, "minecraft:white_terracotta")
                if abs(k) <= 1:
                    s(px, y0 + 1, pz, "minecraft:spruce_trapdoor[half=top,open=true,facing=north]" if pz < cz else "minecraft:dark_oak_planks")
        caja(cx - m, y0 + h, cz - m, cx + m, y0 + h, cz + m, "minecraft:dark_oak_planks")
        tejado(cx - m, cz - m, cx + m, cz + m, y0 + h, capas=2, vuelo=2)
        y = y0 + h + 1
    caja(cx, y, cz, cx, y + 3, cz, "minecraft:stone_brick_wall[up=true]")
    s(cx, y + 4, cz, "minecraft:gold_block")
    s(cx, y + 5, cz, "minecraft:lightning_rod")
    aire(cx - 1, 2, cz + 5, cx + 1, 4, cz + 5)


pagoda(21, -6)


# ============================================================ estanque con puente rojo (oeste)
for x in range(-27, -12):
    for z in range(-8, 9):
        d = math.hypot((x + 20) / 7.5, z / 8.5)
        if d < 1.0:
            s(x, 0, z, "minecraft:water")
            s(x, -1, z, "minecraft:water")
            s(x, -2, z, "minecraft:mud")
            if R.random() < 0.08:
                s(x, 1, z, "minecraft:lily_pad")
        elif d < 1.15:
            s(x, 0, z, "minecraft:mossy_cobblestone")
for z, alto in zip(range(-8, 9), [1, 1, 2, 2, 3, 3, 3, 3, 3, 3, 3, 3, 3, 2, 2, 1, 1]):
    for x in (-21, -20, -19):
        s(x, alto, z, "minecraft:red_concrete" if x != -20 else "minecraft:dark_oak_planks")
    s(-22, alto + 1, z, "minecraft:red_stained_glass_pane" if False else "minecraft:crimson_fence")
    s(-18, alto + 1, z, "minecraft:crimson_fence")


# ============================================================ campanario (sureste)
cx, cz = 15, 17
for dx in (-2, 2):
    for dz in (-2, 2):
        caja(cx + dx, 1, cz + dz, cx + dx, 6, cz + dz, "minecraft:red_concrete")
caja(cx - 2, 7, cz - 2, cx + 2, 7, cz + 2, "minecraft:dark_oak_planks")
tejado(cx - 2, cz - 2, cx + 2, cz + 2, 8, capas=2, vuelo=1)
s(cx, 6, cz, "minecraft:bell[attachment=ceiling,facing=north]")


# ============================================================ cerezos (vivos y quemados)
def cerezo(x, z, vivo=True):
    h = R.randint(5, 7)
    caja(x, 1, z, x, h, z, "minecraft:cherry_log[axis=y]" if vivo else "minecraft:dark_oak_log[axis=y]")
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            for dy in range(0, 3):
                d = math.hypot(dx, dz) + dy * 0.8
                if d < 3.2 and R.random() < (0.85 if vivo else 0.12):
                    s(x + dx, h + dy, z + dz, "minecraft:cherry_leaves[persistent=true]" if vivo else "minecraft:coal_block")
    if not vivo:
        s(x + 1, h - 1, z, "minecraft:dark_oak_log[axis=x]"); s(x + 2, h, z, "minecraft:dark_oak_log[axis=x]")
        s(x, 1, z + 1, "minecraft:soul_soil"); s(x, 2, z + 1, "minecraft:soul_campfire[lit=true]")


for (x, z, v) in ((-14, 20, True), (-22, 14, True), (-24, -14, False), (12, -16, True), (-12, -14, False),
                  (24, 12, False), (-6, 22, True), (8, 24, True), (26, -20, True), (-27, 4, False)):
    cerezo(x, z, v)

# ============================================================ ruinas y detalles
for (x, z) in ((-18, 24), (19, 25), (-25, -20), (14, -25)):
    for k in range(R.randint(3, 6)):
        s(x + R.randint(-1, 1), 1 + k // 3, z + R.randint(-1, 1), R.choice(["minecraft:cracked_stone_bricks", "minecraft:mossy_cobblestone", "minecraft:cobweb"]))
    s(x, 1, z + 2, "minecraft:skeleton_skull[rotation=%d]" % R.randint(0, 15))
CARTELES.append((0, 1, 18, ["§7Bienvenido al", "§4§lFIN DE LOS", "§4§lDIOSES", "§8/misiones"]))
s(0, 1, 18, "minecraft:dark_oak_sign[rotation=0]")
for (x, y, z, _) in CARTELES[:3]:
    s(x, y, z, "minecraft:dark_oak_sign[rotation=8]")
SPAWN = (0, 1, 15)

# ============================================================ escritura
paleta = {}
lineas = ["LIMPIAR 34 45", "CIMIENTO 33 14 minecraft:stone", f"SPAWN {SPAWN[0]} {SPAWN[1]} {SPAWN[2]} 180"]
for b in sorted(set(B.values())):
    paleta[b] = len(paleta)
    lineas.append(f"P {paleta[b]} {b}")
for (x, y, z), b in sorted(B.items(), key=lambda kv: (kv[0][1], kv[0][0], kv[0][2])):
    lineas.append(f"B {x} {y} {z} {paleta[b]}")
for (x, y, z, ls) in CARTELES:
    lineas.append("S %d %d %d|%s" % (x, y, z, "|".join(ls)))
with gzip.open(SALIDA, "wt", encoding="utf-8") as f:
    f.write("\n".join(lineas) + "\n")
print("bloques:", len(B), "paleta:", len(paleta))

# ============================================================ vista previa isométrica
COL = {"stone_bricks": (122, 122, 122), "cracked": (105, 105, 105), "mossy": (95, 115, 80), "andesite": (135, 138, 138),
       "red_nether": (110, 20, 22), "blackstone": (45, 40, 48), "magma": (200, 90, 20), "crying": (60, 10, 120),
       "green_terracotta": (76, 83, 42), "green_concrete": (73, 91, 36), "moss": (89, 109, 45), "redstone": (220, 20, 20),
       "bone": (230, 225, 200), "white_concrete": (235, 235, 235), "black_concrete": (20, 20, 25), "soul": (90, 190, 220),
       "lantern": (250, 200, 90), "wall": (120, 120, 120), "chiseled": (115, 115, 115), "slab": (125, 125, 125),
       "red_concrete": (160, 35, 35), "gold": (245, 200, 50), "deepslate": (60, 60, 68), "dark_oak": (66, 43, 20),
       "white_terracotta": (210, 180, 160), "water": (50, 90, 200), "mud": (60, 55, 50), "lily": (40, 120, 40),
       "crimson": (110, 30, 50), "cherry_log": (60, 30, 40), "cherry_leaves": (235, 170, 205), "coal": (25, 25, 25),
       "campfire": (240, 120, 40), "cobweb": (220, 220, 220), "skull": (200, 200, 190), "candle": (200, 40, 40),
       "bell": (230, 190, 60), "sign": (66, 43, 20), "trapdoor": (100, 70, 40), "rod": (200, 120, 80)}


def color(b):
    for k, v in COL.items():
        if k in b:
            return v
    return (150, 150, 150)


from PIL import Image, ImageDraw
W, Hh = 1700, 1250
im = Image.new("RGB", (W, Hh), (18, 18, 26))
d = ImageDraw.Draw(im)
k = 15
ox, oy = W / 2 + 60, Hh * 0.62


def proj(x, y, z):
    return ox + (x - z) * k * 0.87, oy + (x + z) * k * 0.5 - y * k


orden = sorted((p for p, b in B.items() if b != "minecraft:air"), key=lambda p: (p[0] + p[2], p[1]))
for (x, y, z) in orden:
    c = color(B[(x, y, z)])
    top = [proj(x, y + 1, z), proj(x + 1, y + 1, z), proj(x + 1, y + 1, z + 1), proj(x, y + 1, z + 1)]
    left = [proj(x, y, z + 1), proj(x + 1, y, z + 1), proj(x + 1, y + 1, z + 1), proj(x, y + 1, z + 1)]
    right = [proj(x + 1, y, z), proj(x + 1, y, z + 1), proj(x + 1, y + 1, z + 1), proj(x + 1, y + 1, z)]
    d.polygon(left, fill=tuple(int(v * 0.72) for v in c))
    d.polygon(right, fill=tuple(int(v * 0.85) for v in c))
    d.polygon(top, fill=c)
d.text((20, 20), "Spawn — Santuario del Despertar (vista desde el sureste)", fill=(230, 230, 230))
im.save(PREVIA)
print("vista previa:", PREVIA)
