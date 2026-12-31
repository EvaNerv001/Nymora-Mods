#!/usr/bin/env python3
"""Colar do Oni SIMPLES (juzu: so contas grandes de madeira, em volta do pescoco e caindo em U no peito), so com CUBOS, no grupo raiz "necklace" de oni.bbmodel.
Pode rodar de novo: tira so o colar antigo e refaz (o cabelo da mascara, feito por gerar_cabelo_colar_oni.py, fica intacto).   Uso: python3 modelos_bbmodel/oni/scripts/gerar_colar_oni.py   (Pillow)"""
import json, uuid, base64, io, os, math, copy
from PIL import Image

P = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
TEXNAME = "oni_colar.png"
nu = lambda: str(uuid.uuid4())
TEXEL = {"base": (0, 0), "high": (16, 0), "shade": (32, 0), "dark": (48, 0), "gold": (0, 0), "golds": (32, 0), "ivory": (0, 0), "ivorys": (32, 0)}   # azulejos 16x16 do atlas 64x64: conta | topo | base | cordão
COLORS = {}
def make_texture():
    """Textura SIMPLES: madeira lisa em tons de marrom (conta = marrom médio com borda escura e um pontinho de brilho; topo mais claro; base mais escura; cordão marrom escuro)."""
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0)); px = im.load()
    base = {"side": (122, 76, 42), "top": (146, 94, 54), "bot": (94, 58, 32)}
    for tile, (ox, oy) in (("side", (0, 0)), ("top", (16, 0)), ("bot", (32, 0))):
        for y in range(16):
            for x in range(16):
                c = base[tile]
                if x in (0, 15) or y in (0, 15): c = (70, 42, 24)                      # contorno
                if tile == "side" and (x, y) in ((4, 4), (5, 4), (4, 5)): c = (176, 122, 76)   # um brilho discreto
                px[ox + x, oy + y] = c + (255,)
    for y in range(16):
        for x in range(16): px[48 + x, y] = (56, 38, 26, 255)                           # cordão liso
    return im
def png_b64(im):
    b = io.BytesIO(); im.save(b, "PNG"); return base64.b64encode(b.getvalue()).decode()

def face(tex, k):
    x, y = TEXEL[k]; return {"uv": [x + 0.5, y + 0.5, x + 15.5, y + 15.5], "texture": tex}
def box(name, c, w, h, d, tex, side, up, down):
    f = {k: face(tex, side) for k in ("north", "east", "south", "west")}; f["up"] = face(tex, up); f["down"] = face(tex, down)
    return {"name": name, "box_uv": False, "render_order": "default", "locked": False, "export": True, "scope": 0, "allow_mirror_modeling": False,
            "from": [round(c[0] - w / 2, 4), round(c[1] - h / 2, 4), round(c[2] - d / 2, 4)], "to": [round(c[0] + w / 2, 4), round(c[1] + h / 2, 4), round(c[2] + d / 2, 4)],
            "autouv": 0, "color": 0, "origin": [round(v, 4) for v in c], "faces": f, "type": "cube", "uuid": nu()}
def bead(name, c, s, tex):
    """Conta redonda: 3 cubos cruzados SEM rotacao (nenhum canto entra no corpo)."""
    k = s * 0.68
    return [box(name + "x", c, s, k, k, tex, "base", "high", "shade"), box(name + "y", c, k, s, k, tex, "base", "high", "shade"),
            box(name + "z", c, k, k, s, tex, "base", "high", "shade")]

import math
def lerp3(a, b, t): return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))
def resample(path, step):
    out = []; seg = [(a, b, math.dist(a, b)) for a, b in zip(path, path[1:])]; total = sum(l for _, _, l in seg); n = max(1, int(round(total / step)))
    for k in range(n + 1):
        d = k * total / n
        for a, b, l in seg:
            if d <= l or (a, b, l) == seg[-1]: out.append(lerp3(a, b, min(1, d / l) if l else 0)); break
            d -= l
    return out
S = 2.0; STEP = 2.3   # contas grandes (diametro 2) com um fiozinho escuro entre elas, como na referencia
def cord(name, a, b, tex): return box(name, lerp3(a, b, .5), 0.6, 0.6, 0.6, tex, "dark", "dark", "dark")
def necklace(tex):
    """Estatico (acompanha o corpo): ombros e costas. Balanca: o U da frente, pendurado pelo pivo no pescoco."""
    u_path = [(3.6, 23.5, -2.6), (3.0, 21.8, -3.0), (1.8, 20.4, -3.3), (0, 19.8, -3.4), (-1.8, 20.4, -3.3), (-3.0, 21.8, -3.0), (-3.6, 23.5, -2.6)]
    U = resample(u_path, STEP); u = []
    for i, c in enumerate(U): u += bead("juzu_bead_%d" % i, c, S, tex)
    for i, (a, b) in enumerate(zip(U, U[1:])): u.append(cord("juzu_cord_%d" % i, a, b, tex))
    half = resample([U[0], (4.2, 24.0, -1.2), (4.4, 24.2, 0.2), (3.9, 23.8, 1.8), (2.5, 23.4, 2.6), (0, 23.4, 2.6)], STEP)
    seq = [U[0]] + half[1:] + [(-x, y, z) for x, y, z in reversed(half[1:-1])] + [U[-1]]
    els = []
    for i, c in enumerate(seq[1:-1]): els += bead("necklace_bead_%d" % i, c, S, tex)
    for i, (a, b) in enumerate(zip(seq, seq[1:])): els.append(cord("necklace_cord_%d" % i, a, b, tex))
    return els, u

def group(name, origin):
    return {"name": name, "uuid": nu(), "export": True, "locked": False, "scope": 0, "selected": False, "visibility": True,
            "_static": {"properties": {}, "temp_data": {}}, "origin": origin, "rotation": [0, 0, 0], "color": 0, "children": [], "reset": False,
            "shade": True, "mirror_uv": False, "autouv": 0, "isOpen": True, "primary_selected": False}

def purge(d):
    badg = {g["uuid"] for g in d["groups"] if (g["name"].startswith("necklace") or g["name"].startswith("chain_"))}
    ci = [i for i, t in enumerate(d["textures"]) if t["name"] == TEXNAME]       # TUDO que usa a textura do colar é do colar (apaga restos de versões antigas: borlas, presas, contas douradas...)
    bade = {e["uuid"] for e in d["elements"] if e.get("type") == "cube" and (any(f.get("texture") in ci for f in e["faces"].values()) or e["name"].startswith(("necklace", "juzu", "pend", "ts")))}
    d["groups"] = [g for g in d["groups"] if g["uuid"] not in badg]; d["elements"] = [e for e in d["elements"] if e["uuid"] not in bade]
    bad = badg | bade
    def clean(ch): return [c for c in ch if (c if isinstance(c, str) else c["uuid"]) not in bad]
    def walk(n):
        if isinstance(n, dict): n["children"] = clean(n["children"]); [walk(c) for c in n["children"]]
    d["outliner"] = clean(d["outliner"]); [walk(n) for n in d["outliner"]]

im = make_texture(); im.save(os.path.join(P, TEXNAME))
fn = os.path.join(P, "oni.bbmodel"); d = json.load(open(fn, encoding="utf-8")); purge(d)
tex = next((i for i, t in enumerate(d["textures"]) if t["name"] == TEXNAME), None)
if tex is None:
    tex = len(d["textures"]); t = copy.deepcopy(d["textures"][1]); t.update({"name": TEXNAME, "id": str(tex), "uuid": nu()}); d["textures"].append(t)
d["textures"][tex].update({"width": 64, "height": 64, "uv_width": 64, "uv_height": 64, "source": "data:image/png;base64," + png_b64(im)})
els, u = necklace(tex); root = group("necklace", [0, 24, 0]); sw = group("chain_juzu", [0, 23.7, -2.7])   # "chain_*" = grupo com fisica (BbModel)
d["groups"] += [root, sw]; d["elements"] += els + u
d["outliner"].append({"uuid": root["uuid"], "isOpen": True, "children": [e["uuid"] for e in els] + [{"uuid": sw["uuid"], "isOpen": True, "children": [e["uuid"] for e in u]}]})
json.dump(d, open(fn, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
print("ok: colar com", len(els), "cubos estaticos +", len(u), "no U que balanca")
