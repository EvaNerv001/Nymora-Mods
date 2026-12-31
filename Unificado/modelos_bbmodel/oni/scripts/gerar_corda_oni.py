#!/usr/bin/env python3
"""Corda BORDADA da máscara do Oni (substitui o cabelo da máscara, que foi retirado).
  * oni.bbmodel: grupos `cordon_1` / `cordon_2` (irmãos de maskon_N, dentro de ears1/ears2). Aparecem de 1,45 s da animação de vestir até o fim da de tirar
    (a corda envolve a cabeça ANTES da máscara chegar ao rosto e fica até a máscara sair: ver MaskState.cordShown). Faixa que sai das laterais da máscara,
    dá a volta na cabeça por fora da camada "hat", NÓ atrás com duas pontas e borlas douradas.
  * Oni_Skill_Mask.bbmodel (máscara na mão): grupo `corda_held` DENTRO de `held_mask` (cresce/some junto com a máscara) com duas tiras (d/e) que balançam
    (animação `donmask`: 0-3,4 s vestir; 3,4-4,6 s tirar, o v94 tinha só vestir).
  * Cor: `horn_corda_*` = textura clara multiplicada pela COR DO CHIFRE (igual à borda da máscara). Bordado `corda_bordado_*` = fios creme/dourado/vermelho FIXOS (as cores da máscara).
  * Textura oni_corda.png (128x128, uv 64): ROPE (trança da faixa), EDGE (debrum escuro), VERT (trança vertical das pontas), KNOT (nó) e a fileira de fios (v=60).
Pode rodar de novo.   Uso: python3 modelos_bbmodel/oni/scripts/gerar_corda_oni.py   (Pillow)"""
import json, uuid, base64, io, os, copy, math, random
from PIL import Image

P = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
TEXNAME = "oni_corda.png"; OLDTEX = ("oni_cabelo_colar.png", TEXNAME)
nu = lambda: str(uuid.uuid4())
PX = 2                                    # 128 px / 64 uv
THREAD = {"cream": 0, "creamdk": 1, "creamhi": 2, "gold": 3, "golddk": 4, "goldhi": 5, "red": 6, "redhi": 7}
RES = {"rope": (0, 0, 64, 10), "edge": (0, 10, 64, 12), "vert": (0, 14, 8, 46), "knot": (10, 14, 22, 26)}
Y0, Y1 = 27.2, 28.6                       # altura da faixa (altura dos olhos da máscara)
YC = (Y0 + Y1) / 2
IN, OUT = 4.52, 4.78                      # a camada "hat" da cabeça vai até 4.5: a corda fica COLADA por fora (antes 4.55-4.95: mais afastada e mais grossa)
CT = 0.3                                  # espessura da ligação que sai da borda da máscara (antes 0.4)
ZF, ZB = -4.6, 4.52                      # frente (junto da borda da máscara, antes -4.7) e fundo
STEP = 1.7
DENS = 6.7                                # uv por unidade do modelo (128 px / 64 uv: ~13 px por unidade, perto dos ~12 da máscara)

def make_texture():
    im = Image.new("RGBA", (128, 128), (0, 0, 0, 0)); px = im.load(); rnd = random.Random(7)
    def put(x, y, g):
        g = max(0, min(255, int(g + rnd.uniform(-7, 7)))); px[x, y] = (g, g, min(255, g + 2), 255)
    # ROPE: trança torcida (fios diagonais, sulco escuro entre eles) em tons de cinza como a mask_tint
    x0, y0, x1, y1 = [v * PX for v in RES["rope"]]
    for y in range(y0, y1):
        for x in range(x0, x1):
            ph = ((x + y * 1.5) % 10) / 10.0
            g = 150 + 100 * (0.5 + 0.5 * math.cos(2 * math.pi * ph)) - (38 if ph < 0.1 or ph > 0.92 else 0)
            if y - y0 < 2 or y1 - 1 - y < 2: g *= 0.72             # bordas da faixa escurecem (volume)
            elif y - y0 == 2 or y1 - 2 - y == 0: g *= 0.9
            put(x, y, g)
    # EDGE: debrum escuro com torção pequena
    x0, y0, x1, y1 = [v * PX for v in RES["edge"]]
    for y in range(y0, y1):
        for x in range(x0, x1): put(x, y, 118 + 26 * (0.5 + 0.5 * math.cos((x + y * 2) * 0.9)))
    # VERT: trança vertical (pontas)
    x0, y0, x1, y1 = [v * PX for v in RES["vert"]]
    for y in range(y0, y1):
        for x in range(x0, x1):
            ph = ((y + x * 1.5) % 9) / 9.0
            g = 150 + 100 * (0.5 + 0.5 * math.cos(2 * math.pi * ph)) - (38 if ph < 0.1 else 0)
            if x - x0 < 2 or x1 - 1 - x < 2: g *= 0.74
            put(x, y, g)
    # KNOT: espiral
    x0, y0, x1, y1 = [v * PX for v in RES["knot"]]
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    for y in range(y0, y1):
        for x in range(x0, x1):
            r = math.hypot(x - cx, y - cy); a = math.atan2(y - cy, x - cx)
            g = 150 + 100 * (0.5 + 0.5 * math.cos(r * 1.3 + a * 2)); g *= 0.78 + 0.22 * min(1, (12 - abs(x - cx)) / 6)
            put(x, y, g)
    # fios (cores da máscara: creme dos olhos/dentes, vermelho da borda, dourado dos chifres), SEM tingimento
    cols = {"cream": (238, 226, 196), "creamdk": (206, 190, 152), "creamhi": (252, 247, 228), "gold": (236, 178, 52), "golddk": (170, 112, 26), "goldhi": (255, 222, 120), "red": (150, 30, 28), "redhi": (196, 56, 44)}
    for k, u in THREAD.items():
        for dx in range(PX):
            for dy in range(PX): px[u * PX + dx, 60 * PX + dy] = cols[k] + (255,)
    return im
def png_b64(im):
    b = io.BytesIO(); im.save(b, "PNG"); return base64.b64encode(b.getvalue()).decode()

def tface(tex, k):
    u = THREAD[k]; return {"uv": [u + 0.25, 60.25, u + 0.75, 60.75], "texture": tex}
def rface(tex, reg, w=None, h=None):
    x0, y0, x1, y1 = RES[reg]
    if w is not None: x1 = x0 + max(1.0, min(x1 - x0, w))
    if h is not None: y1 = y0 + max(1.0, min(y1 - y0, h))
    return {"uv": [x0, y0, x1, y1], "texture": tex}

def cube(name, x0, x1, y0, y1, z0, z1, tex, mode="band", thread=None):
    """mode: band (faixa; comprimento no eixo maior), vert (pontas), knot (nó), thread (peça de uma cor só, `thread` = nome do fio)."""
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    if mode == "thread": f = {k: tface(tex, thread) for k in ("north", "south", "east", "west", "up", "down")}
    elif mode == "knot": f = {k: rface(tex, "knot") for k in ("north", "south", "east", "west", "up", "down")}
    elif mode == "vert":
        f = {"north": rface(tex, "vert", dx * DENS, dy * DENS), "south": rface(tex, "vert", dx * DENS, dy * DENS), "east": rface(tex, "vert", dz * DENS, dy * DENS),
             "west": rface(tex, "vert", dz * DENS, dy * DENS), "up": rface(tex, "edge", max(dx, dz) * DENS), "down": rface(tex, "edge", max(dx, dz) * DENS)}
    else:
        long_z = dz >= dx                                                  # faixa que corre em z (laterais) ou em x (costas / ligações)
        lf = ("east", "west") if long_z else ("north", "south"); sf = ("north", "south") if long_z else ("east", "west")
        L = (dz if long_z else dx) * DENS
        f = {lf[0]: rface(tex, "rope", L), lf[1]: rface(tex, "rope", L), sf[0]: rface(tex, "edge", max(dx, dz) * DENS), sf[1]: rface(tex, "edge", max(dx, dz) * DENS),
             "up": rface(tex, "edge", L), "down": rface(tex, "edge", L)}
    c = [(x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2]
    return {"name": name, "box_uv": False, "render_order": "default", "locked": False, "export": True, "scope": 0, "allow_mirror_modeling": False,
            "from": [round(x0, 4), round(y0, 4), round(z0, 4)], "to": [round(x1, 4), round(y1, 4), round(z1, 4)], "autouv": 0, "color": 0,
            "origin": [round(v, 4) for v in c], "faces": f, "type": "cube", "uuid": nu()}
def solid(name, x0, x1, y0, y1, z0, z1, tex, thread): return cube(name, x0, x1, y0, y1, z0, z1, tex, "thread", thread)

def diamond(out, tex, axis, side, c, zback=None):
    """Losango creme (4 pontos, com brilho) + miolo dourado, na face de fora."""
    d, s, t = 0.5, 0.36, 0.09
    for i, (du, dv) in enumerate(((0, d), (0, -d), (d, 0), (-d, 0))):
        th = "creamhi" if i < 2 else "cream"
        if axis == "z":
            x0, x1 = (OUT, OUT + t) if side > 0 else (-OUT - t, -OUT)
            out.append(solid("corda_bordado_p%d" % len(out), x0, x1, YC + dv - s / 2, YC + dv + s / 2, c + du - s / 2, c + du + s / 2, tex, th))
        else:
            out.append(solid("corda_bordado_p%d" % len(out), c + du - s / 2, c + du + s / 2, YC + dv - s / 2, YC + dv + s / 2, ZB + (OUT - IN), ZB + (OUT - IN) + t, tex, th))
    m = 0.15
    if axis == "z":
        x0, x1 = (OUT, OUT + 0.13) if side > 0 else (-OUT - 0.13, -OUT)
        out.append(solid("corda_bordado_o%d" % len(out), x0, x1, YC - m, YC + m, c - m, c + m, tex, "gold"))
    else:
        out.append(solid("corda_bordado_o%d" % len(out), c - m, c + m, YC - m, YC + m, ZB + (OUT - IN), ZB + (OUT - IN) + 0.13, tex, "gold"))

def red_lines(out, tex, axis, side, a, b):
    """duas linhas vermelhas (como a borda da máscara) nas bordas da faixa, na face de fora."""
    for yy in (Y0 + 0.12, Y1 - 0.2):
        if axis == "z":
            x0, x1 = (OUT, OUT + 0.05) if side > 0 else (-OUT - 0.05, -OUT)
            out.append(solid("corda_bordado_linha%d" % len(out), x0, x1, yy, yy + 0.08, a, b, tex, "red"))
        else:
            out.append(solid("corda_bordado_linha%d" % len(out), a, b, yy, yy + 0.08, ZB + (OUT - IN), ZB + (OUT - IN) + 0.05, tex, "red"))

def tassel(out, tex, x0, x1, ytop, z0, z1, tag):
    out.append(solid("corda_bordado_borla_" + tag, x0 + 0.05, x1 - 0.05, ytop - 0.8, ytop, z0 - 0.03, z1 + 0.03, tex, "gold"))
    out.append(solid("corda_bordado_borlak_" + tag, x0 + 0.1, x1 - 0.1, ytop - 1.4, ytop - 0.8, z0, z1, tex, "golddk"))
    out.append(solid("corda_bordado_borlaf_" + tag, x0 + 0.18, x1 - 0.18, ytop - 0.55, ytop - 0.3, z0 - 0.05, z1 + 0.05, tex, "goldhi"))

def cord(tex):
    """corda completa em coordenadas da CABEÇA (grupo cordon_N)."""
    els = []
    for sx, nm in ((1, "d"), (-1, "e")):
        a, b = (IN, OUT) if sx > 0 else (-OUT, -IN)
        els.append(cube("horn_corda_lado_" + nm, a, b, Y0, Y1, ZF + CT, ZB, tex))
        ca, cb = (3.9, OUT) if sx > 0 else (-OUT, -3.9)
        els.append(cube("horn_corda_frente_" + nm, ca, cb, Y0, Y1, ZF, ZF + CT, tex))
    els.append(cube("horn_corda_costas", -OUT, OUT, Y0, Y1, ZB, ZB + (OUT - IN), tex))
    zc0 = ZB + (OUT - IN)
    els.append(cube("horn_corda_no", -0.85, 0.85, Y0 - 0.25, Y1 + 0.25, zc0, zc0 + 0.75, tex, "knot"))
    els.append(solid("corda_bordado_no", -0.3, 0.3, YC - 0.3, YC + 0.3, zc0 + 0.75, zc0 + 0.88, tex, "gold"))
    els.append(solid("corda_bordado_nobrilho", -0.12, 0.12, YC - 0.12, YC + 0.12, zc0 + 0.88, zc0 + 0.93, tex, "goldhi"))
    for sx, nm in ((1, "d"), (-1, "e")):
        x0, x1 = (0.15, 0.85) if sx > 0 else (-0.85, -0.15)
        els.append(cube("horn_corda_ponta_" + nm, x0, x1, 23.0, Y0 - 0.2, zc0 + 0.05, zc0 + 0.45, tex, "vert"))
        tassel(els, tex, x0, x1, 23.0, zc0 + 0.02, zc0 + 0.48, nm)
        cx = (x0 + x1) / 2
        for j, yy in enumerate((25.8, 24.6)):
            els.append(solid("corda_bordado_ponta_%s%d" % (nm, j), cx - 0.18, cx + 0.18, yy - 0.18, yy + 0.18, zc0 + 0.45, zc0 + 0.53, tex, "cream"))
    n = int((ZB - (ZF + CT)) / STEP); z0 = (ZF + CT) + ((ZB - (ZF + CT)) - (n - 1) * STEP) / 2
    for s in (1, -1):
        for i in range(n): diamond(els, tex, "z", s, z0 + i * STEP)
        red_lines(els, tex, "z", s, ZF + 0.5, ZB - 0.1)
    for i in range(5):
        cx = -3.4 + i * 1.7
        if abs(cx) >= 1.4: diamond(els, tex, "x", 1, cx)
    red_lines(els, tex, "x", 1, -OUT + 0.1, -1.1); red_lines(els, tex, "x", 1, 1.1, OUT - 0.1)
    return els

def strap(tex, sx, nm):
    """tira da máscara NA MÃO (lado sx), em coordenadas da cabeça: liga na borda da máscara, vai para trás e termina em borla."""
    els = []; ln = 3.4
    a, b = (IN, OUT) if sx > 0 else (-OUT, -IN)
    ca, cb = (3.9, OUT) if sx > 0 else (-OUT, -3.9)
    els.append(cube("horn_corda_frente_h" + nm, ca, cb, Y0, Y1, ZF, ZF + CT, tex))
    els.append(cube("horn_corda_lado_h" + nm, a, b, Y0, Y1, ZF + CT, ZF + CT + ln, tex))
    zc = ZF + CT + ln / 2
    s, t = 0.36, 0.09
    x0, x1 = (OUT, OUT + t) if sx > 0 else (-OUT - t, -OUT)
    for dv in (0.5, -0.5): els.append(solid("corda_bordado_hp%s%d" % (nm, len(els)), x0, x1, YC + dv - s / 2, YC + dv + s / 2, zc - s / 2, zc + s / 2, tex, "creamhi"))
    for du in (0.5, -0.5): els.append(solid("corda_bordado_hp%s%d" % (nm, len(els)), x0, x1, YC - s / 2, YC + s / 2, zc + du - s / 2, zc + du + s / 2, tex, "cream"))
    xo0, xo1 = (OUT, OUT + 0.13) if sx > 0 else (-OUT - 0.13, -OUT)
    els.append(solid("corda_bordado_ho%s" % nm, xo0, xo1, YC - 0.15, YC + 0.15, zc - 0.15, zc + 0.15, tex, "gold"))
    for yy in (Y0 + 0.12, Y1 - 0.2):
        els.append(solid("corda_bordado_hl%s%d" % (nm, len(els)), x0, x0 + (x1 - x0) * 0.55, yy, yy + 0.08, ZF + 0.5, ZF + CT + ln - 0.1, tex, "red"))
    ze = ZF + CT + ln
    xa, xb = (4.6, 4.9) if sx > 0 else (-4.9, -4.6)
    # borla pendurada no fim da tira (cai para baixo = -y da cabeça)
    els.append(solid("corda_bordado_hb%s" % nm, xa, xb, Y0 - 0.9, Y1 - 0.2, ze, ze + 0.5, tex, "gold"))
    els.append(solid("corda_bordado_hk%s" % nm, xa + 0.05, xb - 0.05, Y0 - 1.5, Y0 - 0.9, ze + 0.02, ze + 0.48, tex, "golddk"))
    return els

def to_held(e):
    """cabeça -> máscara na mão (x' = 6 - x, y' = y - 28, z' = z - 4.8; o grupo `corda_held` gira [90,180,0])."""
    e = copy.deepcopy(e); e["uuid"] = nu()
    f, t = e["from"], e["to"]
    e["from"] = [round(6 - t[0], 4), round(f[1] - 28, 4), round(f[2] - 4.8, 4)]; e["to"] = [round(6 - f[0], 4), round(t[1] - 28, 4), round(t[2] - 4.8, 4)]
    e["origin"] = [round((e["from"][i] + e["to"][i]) / 2, 4) for i in range(3)]
    return e

def group(name, origin, rot):
    return {"name": name, "uuid": nu(), "export": True, "locked": False, "scope": 0, "selected": False, "visibility": True,
            "_static": {"properties": {}, "temp_data": {}}, "origin": origin, "rotation": rot, "color": 0, "children": [], "reset": False,
            "shade": True, "mirror_uv": False, "autouv": 0, "isOpen": True, "primary_selected": False}

KEYS = ("maskhair", "corda", "horn_corda", "cordon")
def purge(d):
    badg = {g["uuid"] for g in d["groups"] if g["name"].startswith(KEYS)}
    bade = {e["uuid"] for e in d["elements"] if e["name"].startswith(KEYS)}
    d["groups"] = [g for g in d["groups"] if g["uuid"] not in badg]; d["elements"] = [e for e in d["elements"] if e["uuid"] not in bade]
    bad = badg | bade
    def clean(ch): return [c for c in ch if (c if isinstance(c, str) else c["uuid"]) not in bad]
    def walk(n):
        if isinstance(n, dict): n["children"] = clean(n["children"]); [walk(c) for c in n["children"]]
    d["outliner"] = clean(d["outliner"]); [walk(n) for n in d["outliner"]]
    for an in d.get("animations", []):
        for k in [k for k in an.get("animators", {}) if k in badg]: del an["animators"][k]

def put_texture(d, im):
    src = "data:image/png;base64," + png_b64(im)
    for i, t in enumerate(d["textures"]):
        if t["name"] in OLDTEX:
            t.update({"name": TEXNAME, "width": 128, "height": 128, "uv_width": 64, "uv_height": 64, "source": src}); return i
    t = copy.deepcopy(d["textures"][1]); i = len(d["textures"])
    t.update({"name": TEXNAME, "id": str(i), "uuid": nu(), "width": 128, "height": 128, "uv_width": 64, "uv_height": 64, "source": src}); d["textures"].append(t); return i

def find_nodes(d, name):
    out = []; names = {g["uuid"]: g["name"] for g in d["groups"]}
    def walk(o, par=None):
        for x in o:
            if isinstance(x, dict):
                if names.get(x["uuid"]) == name: out.append((x, par))
                walk(x["children"], x)
    walk(d["outliner"]); return out

def kf(channel, time, x, y, z, interp):
    return {"channel": channel, "data_points": [{"x": x, "y": y, "z": z}], "uuid": nu(), "time": time, "color": -1, "interpolation": interp}

im = make_texture(); im.save(os.path.join(P, TEXNAME))
old = os.path.join(P, "oni_cabelo_colar.png")
if os.path.exists(old): os.remove(old)

# ---------------------------------------------------------------- oni.bbmodel (cabeça)
fn = os.path.join(P, "oni.bbmodel"); d = json.load(open(fn, encoding="utf-8"))
mk = {gn: find_nodes(d, gn) for gn in ("maskon_1", "maskon_2")}
purge(d); tex = put_texture(d, im); n = 0
for gname, num in (("maskon_1", "1"), ("maskon_2", "2")):
    nodes = find_nodes(d, gname)
    for node, parent in nodes:
        els = cord(tex); n = len(els); d["elements"] += els
        g = group("cordon_" + num, [0, 24, 0], [0, 0, 0]); d["groups"].append(g)
        (parent["children"] if parent else d["outliner"]).append({"uuid": g["uuid"], "isOpen": False, "children": [e["uuid"] for e in els]})
json.dump(d, open(fn, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))

# ---------------------------------------------------------------- Oni_Skill_Mask.bbmodel (máscara na mão)
fh = os.path.join(P, "Oni_Skill_Mask.bbmodel"); h = json.load(open(fh, encoding="utf-8"))
ref = [g for g in h["groups"] if g["name"] in ("corda_held", "maskhair_held")]
rot = ref[0]["rotation"] if ref else [90, 180, 0]
purge(h); tex = put_texture(h, im)
held_node = find_nodes(h, "held_mask")[0][0]
outer = group("corda_held", [0, 0, 0], rot); h["groups"].append(outer)
outer_node = {"uuid": outer["uuid"], "isOpen": True, "children": []}
inner = {}
for sx, nm in ((1, "d"), (-1, "e")):
    els = [to_held(e) for e in strap(tex, sx, nm)]; h["elements"] += els
    gi = group("corda_held_" + nm, [round(6 - sx * 4.5, 3), -0.1, -9.3], [0, 0, 0]); h["groups"].append(gi); inner[nm] = gi
    outer_node["children"].append({"uuid": gi["uuid"], "isOpen": False, "children": [e["uuid"] for e in els]})
held_node["children"].append(outer_node)
an = h["animations"][0]; an["length"] = 4.6
for nm, sg in (("d", 1), ("e", -1)):                                    # tiras balançando: puxão, apresentação, encaixe (varre para trás) e a de tirar
    T = [(0, 0), (.36, 0), (.55, 14), (.8, -9), (1.05, 12), (1.3, -4), (1.45, 26), (1.62, 38), (3.4, 0), (3.98, 0), (4.1, 18), (4.28, -12), (4.45, 6), (4.6, 0)]
    an["animators"][inner[nm]["uuid"]] = {"name": "corda_held_" + nm, "type": "bone", "keyframes": [kf("rotation", t, 0, sg * a, 0, "catmullrom") for t, a in T]}
hm = an["animators"][held_node.get("uuid")]                              # escala da máscara: parte de tirar (3,4 a 4,6 s)
hm["keyframes"] = [k for k in hm["keyframes"] if k["time"] <= 3.401]
for t, v in ((3.96, 0), (4.0, .95), (4.1, .88), (4.25, .72), (4.4, .45), (4.5, 0), (4.6, 0)): hm["keyframes"].append(kf("scale", t, v, v, v, "linear"))
json.dump(h, open(fh, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
print("ok: corda com", n, "cubos na cabeça |", sum(1 for e in h["elements"] if e["name"].startswith(("horn_corda", "corda_bordado_h"))), "peças na máscara da mão")
