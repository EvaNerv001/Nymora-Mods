#!/usr/bin/env python3
"""Chifres do Oni (horn1_l, horn1_r, horn2) em oni.bbmodel: MESMA forma e posição (os 6 cubos de cada chifre não mudam de lugar, tamanho nem rotação).
  * Textura nova oni_horn_light.png (128x128, uv 64): antes cada face era UM pixel cinza aleatório (manchado). Agora cada segmento tem uma faixa com
    estrias de queratina no sentido do comprimento, base mais escura -> ponta clara (a cor escolhida em "Cor do chifre" multiplica essa textura clara).
  * +4 cubos por chifre: anéis de relevo `horn_*_ring*` na base e nos 3 primeiros segmentos (mesma rotação/pivô do segmento: acompanham o chifre).
Pode rodar de novo.   Uso: python3 modelos_bbmodel/oni/scripts/gerar_chifre_oni.py   (Pillow)"""
import json, uuid, base64, io, os, copy, math, random
from PIL import Image

P = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
TEX = "oni_horn_light.png"; DENS = 7.0; PX = 2
PARTS = ("base", "seg1", "seg2", "seg3", "seg4", "tip")                    # banda 0..5 (base escura -> ponta clara)
RINGS = ("base", "seg1", "seg2", "seg3")
TONE = [(150, 190), (170, 205), (190, 220), (205, 232), (218, 242), (232, 255)]   # (embaixo, em cima) de cada banda
BAND_V = 9; RING_V = 54
nu = lambda: str(uuid.uuid4())

def make_texture():
    im = Image.new("RGBA", (128, 128), (0, 0, 0, 0)); px = im.load(); rnd = random.Random(11)
    for b in range(6):
        lo, hi = TONE[b]; y0 = b * BAND_V * PX; h = 8 * PX
        for x in range(0, 32 * PX):
            u = (x % (16 * PX)) / PX                                           # estrias: várias ondas fixas por coluna (mesma em toda a banda)
            col = 8 * math.sin(u * 1.9 + b) + 6 * math.sin(u * 3.7 + 2 * b) + (-14 if (int(u * 1.3 + b * 3) % 7 == 0) else 0)
            for y in range(h):
                t = 1 - y / (h - 1)                                            # t=1 no topo da banda
                g = lo + (hi - lo) * t + col + rnd.uniform(-4, 4)
                if y < 2 or y >= h - 2: g *= 0.80                              # arestas escurecem (volume)
                if x % (16 * PX) < 2 or x % (16 * PX) >= 15 * PX: g *= 0.86
                if y % 14 == 7 and rnd.random() < 0.5: g -= 12                 # pequenas rachaduras horizontais
                g = max(40, min(255, int(g))); px[x, y0 + y] = (g, g, min(255, g + 2), 255)
    # tampas (up/down) por banda: tom médio liso
    for b in range(6):
        for x in range(32 * PX, 56 * PX):
            for y in range(b * BAND_V * PX, b * BAND_V * PX + 8 * PX): g = int(sum(TONE[b]) / 2 * (0.78 if x < 44 * PX else 1.0)); px[x, y] = (g, g, g + 2, 255)
    # anel: chanfro (topo claro, meio, base escura) + estrias
    y0 = RING_V * PX
    for x in range(0, 56 * PX):
        for y in range(0, 6 * PX):
            t = y / (6 * PX - 1); g = 232 - 120 * t + 8 * math.sin(x * 0.9) + rnd.uniform(-4, 4); g = max(60, min(255, int(g))); px[x, y0 + y] = (g, g, g + 2, 255)
    return im
def png_b64(im):
    b = io.BytesIO(); im.save(b, "PNG"); return base64.b64encode(b.getvalue()).decode()

def band_faces(el, band, v0, vh):
    """UV das faces de um cubo: norte/sul = largura (x), leste/oeste = profundidade (z), em u 0.. e u 16..; tampas em u 32.. / 44.."""
    f, t = el["from"], el["to"]; w, ln, dp = t[0] - f[0], t[1] - f[1], t[2] - f[2]
    hh = max(1.0, min(vh, ln * DENS))
    out = {}
    for k, old in el["faces"].items():
        if old.get("texture") is None: out[k] = old; continue                   # face escondida (ex.: fundo da base) continua sem textura
        if k in ("north", "south"): uv = [0, v0, min(15, max(2, w * DENS)), v0 + hh]
        elif k in ("east", "west"): uv = [16, v0, 16 + min(15, max(2, dp * DENS)), v0 + hh]
        elif k == "up": uv = [44, v0, 50, v0 + 6]
        else: uv = [32, v0, 38, v0 + 6]
        out[k] = {"uv": [round(x, 3) for x in uv], "texture": old["texture"]}
    return out

im = make_texture(); im.save(os.path.join(P, TEX))
fn = os.path.join(P, "oni.bbmodel"); d = json.load(open(fn, encoding="utf-8"))
# tira anéis de uma rodada anterior
bad = {e["uuid"] for e in d["elements"] if "_ring" in e["name"] and e["name"].startswith("horn")}
d["elements"] = [e for e in d["elements"] if e["uuid"] not in bad]
def clean(n):
    if isinstance(n, dict): n["children"] = [c for c in n["children"] if (c if isinstance(c, str) else c["uuid"]) not in bad]; [clean(c) for c in n["children"]]
[clean(n) for n in d["outliner"]]
# textura
ti = [i for i, t in enumerate(d["textures"]) if t["name"] == TEX][0]
d["textures"][ti].update({"width": 128, "height": 128, "uv_width": 64, "uv_height": 64, "source": "data:image/png;base64," + png_b64(im)})
by = {e["name"]: e for e in d["elements"]}
groups = {g["uuid"]: g["name"] for g in d["groups"]}
def horns(o):
    for x in o:
        if isinstance(x, dict):
            if groups.get(x["uuid"], "").startswith("horn"): yield x
            else: yield from horns(x["children"])
n_ring = 0; n_cube = 0
for node in horns(d["outliner"]):
    gname = groups[node["uuid"]]                                              # horn1_l / horn1_r / horn2
    pre = {"horn1_l": "horn_1_l_", "horn1_r": "horn_1_r_", "horn2": "horn_2_"}[gname]
    for bi, part in enumerate(PARTS):
        el = by[pre + part]; el["faces"] = band_faces(el, bi, bi * BAND_V, 8); n_cube += 1
    for part in RINGS:
        src = by[pre + part]; r = copy.deepcopy(src); r["uuid"] = nu(); r["name"] = pre + "ring_" + part
        f, t = src["from"], src["to"]; g = 0.12
        r["from"] = [round(f[0] - g, 4), round(t[1] - 0.30, 4), round(f[2] - g, 4)]; r["to"] = [round(t[0] + g, 4), round(t[1] - 0.04, 4), round(t[2] + g, 4)]
        w, dp = r["to"][0] - r["from"][0], r["to"][2] - r["from"][2]
        r["faces"] = {"north": {"uv": [0, RING_V, min(15, w * DENS), RING_V + 3], "texture": ti}, "south": {"uv": [0, RING_V, min(15, w * DENS), RING_V + 3], "texture": ti},
                      "east": {"uv": [16, RING_V, 16 + min(15, dp * DENS), RING_V + 3], "texture": ti}, "west": {"uv": [16, RING_V, 16 + min(15, dp * DENS), RING_V + 3], "texture": ti},
                      "up": {"uv": [44, RING_V, 50, RING_V + 3], "texture": ti}, "down": {"uv": [32, RING_V, 38, RING_V + 3], "texture": ti}}
        d["elements"].append(r); node["children"].append(r["uuid"]); n_ring += 1
json.dump(d, open(fn, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
print("ok:", n_cube, "cubos de chifre refeitos (mesma forma),", n_ring, "anéis novos")
