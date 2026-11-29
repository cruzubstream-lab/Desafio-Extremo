"""Genera el paquete de recursos de Desafío Extremo: sonidos japoneses sintetizados,
iconos de vida (máscara Oni) y barras de jefe del HUD."""
import json, os, subprocess, shutil, zipfile
import numpy as np
from PIL import Image, ImageDraw

OUT = "/home/claude/pack/DesafioExtremo-Pack"
SR = 44100
shutil.rmtree(OUT, ignore_errors=True)
SND = f"{OUT}/assets/desafio/sounds"
os.makedirs(SND)
rng = np.random.default_rng(7)

def t(d): return np.arange(int(SR * d)) / SR

def env(n, a=0.005, decay=3.0):
    x = np.arange(n) / SR
    e = np.exp(-decay * x)
    att = int(SR * a)
    if att > 0: e[:att] *= np.linspace(0, 1, att)
    return e

def taiko(d=1.0, f=70):
    x = t(d)
    freq = f * (1 + 1.5 * np.exp(-x * 25))
    ph = 2 * np.pi * np.cumsum(freq) / SR
    s = np.sin(ph) * env(len(x), 0.002, 5)
    s += rng.normal(0, 1, len(x)) * env(len(x), 0.001, 40) * 0.5
    return s

def gong(d=4.0, f=110):
    x = t(d)
    s = np.zeros_like(x)
    for k, (m, a, dec) in enumerate([(1, 1, 0.8), (1.48, .6, 1.1), (2.13, .5, 1.4), (2.71, .35, 1.8), (3.4, .25, 2.4), (4.9, .15, 3)]):
        wob = 1 + 0.004 * np.sin(2 * np.pi * (0.7 + k * 0.3) * x)
        s += a * np.sin(2 * np.pi * f * m * x * wob) * env(len(x), 0.01, dec)
    return s

def pluck(f, d=1.2, bright=0.5):
    n = int(SR * d)
    p = int(SR / f)
    buf = rng.uniform(-1, 1, p)
    out = np.zeros(n)
    for i in range(n):
        out[i] = buf[i % p]
        buf[i % p] = bright * (buf[i % p] + buf[(i + 1) % p]) * 0.5 + (1 - bright) * buf[i % p] * 0.996
    return out * env(n, 0.001, 1.5)

def bell(f, d=2.0):
    x = t(d)
    s = sum(a * np.sin(2 * np.pi * f * m * x) * env(len(x), 0.002, dc) for m, a, dc in [(1, 1, 1.5), (2.76, .4, 3), (5.4, .2, 5), (8.9, .1, 7)])
    return s

def drone(f, d=3.0):
    x = t(d)
    s = np.sin(2 * np.pi * f * x) + 0.5 * np.sin(2 * np.pi * f * 1.5 * x) + 0.3 * np.sin(2 * np.pi * f * 0.5 * x)
    lfo = 0.6 + 0.4 * np.sin(2 * np.pi * 0.5 * x)
    e = np.minimum(1, x / 0.4) * np.minimum(1, (d - x) / 0.8)
    return s * lfo * e

def noise_sweep(d=1.0, up=True):
    x = t(d)
    n = rng.normal(0, 1, len(x))
    # filtro simple de un polo con coeficiente variable
    out = np.zeros_like(n); y = 0
    for i in range(len(n)):
        k = 0.02 + 0.5 * (i / len(n) if up else 1 - i / len(n))
        y += k * (n[i] - y); out[i] = y
    return out * np.minimum(1, x / 0.05) * np.minimum(1, (d - x) / 0.2)

def square(f, d):
    x = t(d)
    return np.sign(np.sin(2 * np.pi * f * x)) * 0.4

def wood(f=900, d=0.12):
    x = t(d)
    return np.sin(2 * np.pi * f * x) * env(len(x), 0.0005, 45) + rng.normal(0, .3, len(x)) * env(len(x), 0.0005, 120)

def mix(*parts):
    """parts: (señal, inicio_seg, ganancia)"""
    end = max(int(st * SR) + len(s) for s, st, g in parts)
    out = np.zeros(end)
    for s, st, g in parts:
        i = int(st * SR); out[i:i + len(s)] += s * g
    return out

# Escala in-sen japonesa (D, Eb, G, A, C)
INSEN = [293.66, 311.13, 392.0, 440.0, 523.25, 587.33, 622.25, 783.99]

def melodia(notas, paso=0.18, d=1.2, bright=0.5):
    return mix(*[(pluck(INSEN[n] if isinstance(n, int) else n, d, bright), i * paso, 0.8) for i, n in enumerate(notas)])

def guardar(nombre, s, vol=0.9):
    s = s / (np.max(np.abs(s)) + 1e-9) * vol
    wav = f"/tmp/{nombre}.wav"
    import wave
    with wave.open(wav, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((s * 32767).astype(np.int16).tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4", f"{SND}/{nombre}.ogg"], check=True)

S = {}
S["muerte"] = mix((taiko(1.2, 60), 0, 1), (gong(3.5, 98), 0.05, 0.7), (pluck(INSEN[0] / 2, 2, 0.3), 0.3, 0.5))
S["muerte_final"] = mix((taiko(1.2, 50), 0, 1), (taiko(1.2, 50), 0.35, 1), (gong(5, 73), 0.4, 0.9), (drone(55, 4), 0.6, 0.4))
S["inicio"] = mix((taiko(1, 65), 0, 1), (taiko(1, 65), .3, .8), (taiko(1, 55), .6, 1), (gong(5, 82), .9, .9), (melodia([0, 1, 2, 3, 4, 3, 1, 0], .2, 1.5), 1.2, .6))
S["ruleta_tick"] = wood(1100, 0.08)
for i, c in enumerate(["naranja", "rojo", "celeste", "verde", "rosado"]):
    notas = [[2, 4, 6], [0, 1, 0], [3, 5, 7], [2, 3, 4], [4, 6, 7]][i]
    S["ruleta_" + c] = mix((melodia(notas, 0.09, 1.4, 0.55), 0, 1), (bell(INSEN[notas[-1]] , 2), .3, .5), (taiko(.8, 80), 0, .6))
S["pvp_on"] = mix((taiko(1, 60), 0, 1), (taiko(1, 60), .15, 1), (taiko(1, 60), .3, 1), (noise_sweep(.8, True), 0, .3), (pluck(INSEN[1], 1.5, .4), .35, .7))
S["pvp_off"] = mix((bell(INSEN[4], 2.5), 0, 1), (bell(INSEN[2], 2.5), .25, .7))
S["alarma"] = mix((square(880, .15), 0, 1), (square(660, .15), .17, 1))
S["infeccion"] = mix((drone(45, 3.5), 0, 1), (noise_sweep(2.5, False), 0, .6), (gong(3, 61), .1, .6))
S["infeccion_fin"] = mix((bell(INSEN[3], 2.5), 0, 1), (bell(INSEN[5], 2.5), .2, .7), (bell(INSEN[7], 2.5), .4, .5))
S["dificultad"] = mix((gong(3, 87), 0, .8), (melodia([1, 0, 1, 0], .25, 1.2, .3), .2, .9))
S["anuncio"] = mix((bell(INSEN[2], 2.5), 0, 1), (bell(INSEN[4], 2.5), .15, .8))
S["mini_evento"] = melodia([0, 2, 3, 4, 6, 7], .1, 1.3, .6)
S["mision"] = melodia([2, 3, 4, 7], .1, 1.2, .6)
S["mision_nueva"] = mix((bell(INSEN[5], 2), 0, .8), (melodia([4, 7], .12, 1, .6), .1, .8))
S["legendario"] = mix((gong(4, 110), 0, .6), (melodia([0, 2, 3, 4, 6, 7, 7], .12, 1.5, .55), .1, 1))
S["kusanagi"] = mix((noise_sweep(.5, True), 0, 1), (pluck(INSEN[6], .6, .7), .05, .4))
S["raijin"] = mix((noise_sweep(1.2, False), 0, 1), (taiko(1, 40), 0, 1))
S["magatama"] = mix((bell(INSEN[4], 2), 0, 1), (bell(INSEN[6], 2), .1, .6), (bell(INSEN[7], 2), .2, .4))
S["gulag_abre"] = mix((gong(6, 55), 0, 1), (drone(41, 5), .3, .5), (taiko(1.2, 45), 0, .9))
S["gulag_llegada"] = mix((drone(55, 3), 0, .7), (bell(INSEN[1] / 2, 3), .3, .6))
S["gulag_inicio"] = mix(*[(taiko(.8, 62), i * .22, 1) for i in range(6)], (gong(4, 73), 1.4, .9))
S["gulag_cuenta"] = taiko(.7, 75)
S["gulag_lucha"] = mix((taiko(1, 50), 0, 1), (gong(3, 98), 0, .8), (noise_sweep(.6, True), 0, .4))
S["gulag_caida"] = mix((taiko(1, 45), 0, 1), (pluck(INSEN[1] / 2, 1.5, .3), .1, .6))
S["gulag_gana"] = mix((gong(4, 130), 0, .6), (melodia([0, 2, 4, 7, 6, 7], .13, 1.4, .6), .1, 1))
S["gulag_cierra"] = mix((gong(6, 49), 0, 1), (taiko(1, 40), 0, .8))
for j, f in [("shuten", 55), ("tamamo", 92), ("jorogumo", 70), ("orochi", 41)]:
    S["jefe_" + j] = mix((taiko(1.2, f), 0, 1), (taiko(1.2, f), .3, 1), (gong(5, f * 1.5), .5, .9), (drone(f, 4), .3, .4))
S["jefe_derrotado"] = mix((gong(4, 110), 0, .7), (melodia([4, 3, 2, 3, 4, 6, 7], .14, 1.5, .55), .2, 1))
S["mazmorra"] = mix((drone(49, 4), 0, .8), (bell(INSEN[1] / 2, 3), .5, .4))
S["final_inicio"] = mix((drone(36, 6), 0, .7), *[(taiko(1.2, 48), .4 * i, 1) for i in range(5)], (gong(6, 55), 2, 1))
S["final_pvp"] = mix(*[(taiko(.8, 58), .15 * i, 1) for i in range(8)], (gong(4, 73), 1.2, 1))
S["victoria"] = mix((gong(6, 130), 0, .6), (melodia([0, 2, 3, 4, 6, 7, 6, 7], .16, 1.6, .55), .2, 1), (taiko(1, 60), 0, .8), (taiko(1, 60), 1.5, .8))

sounds = {}
for k, s in S.items():
    guardar(k, s)
    sounds[k] = {"sounds": [{"name": f"desafio:{k}"}], "subtitle": f"Desafío Extremo: {k}"}
json.dump(sounds, open(f"{OUT}/assets/desafio/sounds.json", "w"), indent=1)

# ---------------- iconos de vida (máscara Oni dorada / apagada)
def mascara(path, base, sombra, ojos):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.polygon([(2, 1), (4, 5), (3, 5)], fill=sombra)      # cuerno izq
    d.polygon([(13, 1), (11, 5), (12, 5)], fill=sombra)   # cuerno der
    d.ellipse([2, 3, 13, 15], fill=base, outline=sombra)
    d.polygon([(4, 7), (7, 8), (4, 9)], fill=ojos)         # ojo izq
    d.polygon([(11, 7), (8, 8), (11, 9)], fill=ojos)       # ojo der
    d.rectangle([5, 11, 10, 12], fill=sombra)              # boca
    d.point([(5, 13), (10, 13)], fill=(255, 255, 255, 255))  # colmillos
    im.save(path)

FT = f"{OUT}/assets/desafio/textures/font"
os.makedirs(FT)
mascara(f"{FT}/vida.png", (255, 196, 40, 255), (150, 80, 0, 255), (120, 0, 0, 255))
mascara(f"{FT}/vida_perdida.png", (70, 70, 70, 255), (35, 35, 35, 255), (20, 20, 20, 255))
os.makedirs(f"{OUT}/assets/minecraft/font")
json.dump({"providers": [
    {"type": "bitmap", "file": "desafio:font/vida.png", "ascent": 8, "height": 12, "chars": [""]},
    {"type": "bitmap", "file": "desafio:font/vida_perdida.png", "ascent": 8, "height": 12, "chars": [""]},
]}, open(f"{OUT}/assets/minecraft/font/default.json", "w"), indent=1)

# ---------------- barras del HUD: el fondo blanco transparente; la línea de progreso blanca se ve (brújula)
BB = f"{OUT}/assets/minecraft/textures/gui/sprites/boss_bar"
os.makedirs(BB)
Image.new("RGBA", (182, 5), (0, 0, 0, 0)).save(f"{BB}/white_background.png")
line = Image.new("RGBA", (182, 5), (0, 0, 0, 0))
ImageDraw.Draw(line).rectangle([0, 2, 181, 2], fill=(255, 255, 255, 230))
for x in range(0, 182, 23): ImageDraw.Draw(line).rectangle([x, 1, x, 3], fill=(255, 255, 255, 230))
line.save(f"{BB}/white_progress.png")

json.dump({"pack": {"pack_format": 34, "supported_formats": [34, 34],
                    "description": "§4§lDESAFÍO EXTREMO §7— HyroStudio"}}, open(f"{OUT}/pack.mcmeta", "w"), indent=1)
logo = Image.new("RGBA", (128, 128), (20, 0, 0, 255))
d = ImageDraw.Draw(logo)
d.rectangle([20, 30, 108, 40], fill=(200, 20, 20)); d.rectangle([14, 22, 114, 28], fill=(30, 30, 30))
d.rectangle([32, 30, 42, 110], fill=(200, 20, 20)); d.rectangle([86, 30, 96, 110], fill=(200, 20, 20))
d.rectangle([28, 50, 100, 56], fill=(200, 20, 20))
logo.save(f"{OUT}/pack.png")

zp = "/home/claude/pack/DesafioExtremo-Pack.zip"
if os.path.exists(zp): os.remove(zp)
with zipfile.ZipFile(zp, "w", zipfile.ZIP_DEFLATED) as z:
    for root, _, files in os.walk(OUT):
        for f in files:
            full = os.path.join(root, f)
            z.write(full, os.path.relpath(full, OUT))
print("ok", len(S), "sonidos")
