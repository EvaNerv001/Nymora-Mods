#!/usr/bin/env python3
"""Deixa SÓ o globo do meio do olho vermelho e brilhante. O olho (esclera = branco acinzentado) e o CONTORNO do olho ficam fixos (não tingem, textura original); o resto da máscara segue a personalização.
Rodar DEPOIS de tingir_mascara_oni.py e olho_vermelho_oni.py. Seguro rodar de novo. Uso: python3 modelos_bbmodel/oni/scripts/olho_fix_oni.py (Pillow)"""
import json, uuid, base64, io, os
from PIL import Image
P = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
nu = lambda: str(uuid.uuid4())
BASE = Image.open(os.path.join(P, "oni_mask_pixel.png")).convert("RGBA"); BW, BH = BASE.size
IRIS_BOX = [(12, 30, 17, 34), (42, 30, 47, 34)]
EYE_BOX = [(4, 28, 24, 38), (35, 28, 55, 38)]       # região dos olhos (x0,y0,x1,y1) em pixels da textura 96x96
def is_iris(x, y):
    r, g, b, a = BASE.getpixel((x, y))
    return a > 128 and r > 1.25 * g and r > 1.25 * b and any(x0 <= x < x1 and y0 <= y < y1 for x0, y0, x1, y1 in IRIS_BOX)
IRIS = {(x, y) for y in range(BH) for x in range(BW) if is_iris(x, y)}
def in_eye(cx, cy): return any(x0 <= cx < x1 and y0 <= cy < y1 for x0, y0, x1, y1 in EYE_BOX)

EYE = Image.new("RGBA", (BW, BH), (0, 0, 0, 0)); ep, bp = EYE.load(), BASE.load()
for x0, y0, x1, y1 in EYE_BOX:            # olho fixo: contorno = pixel ORIGINAL; esclera (claro) = branco acinzentado
    for y in range(y0, y1):
        for x in range(x0, x1):
            r, g, b, a = bp[x, y]
            if a > 128: ep[x, y] = (222, 222, 222, 255) if min(r, g, b) > 140 else (r, g, b, 255)
for x, y in IRIS: ep[x, y] = (255, 36, 28, 255) if bp[x, y][0] >= 160 else (225, 20, 18, 255)
EYE.save(os.path.join(P, "oni_mask_eye.png"))
buf = io.BytesIO(); EYE.save(buf, "PNG"); EYE_SRC = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()

def process(fname, prefixes):
    path = os.path.join(P, fname); m = json.load(open(path)); els = m["elements"]
    names = [t["name"] for t in m["textures"]]; gi, ei = names.index("oni_mask_tint.png"), names.index("oni_mask_eye.png")
    m["textures"][ei]["source"] = EYE_SRC
    uvw = m["textures"][0].get("uv_width", 64) or 64; uvh = m["textures"][0].get("uv_height", 64) or 64
    parents = {}
    def index(o):
        for c in o:
            if isinstance(c, dict):
                for k in c["children"]:
                    if not isinstance(k, dict): parents[k] = c
                index([k for k in c["children"] if isinstance(k, dict)])
    index(m["outliner"])
    def center(f):
        uvs = [f["uv"][v] for v in f["vertices"] if v in f["uv"]]
        if not uvs: return None
        return sum(u for u, v in uvs) / len(uvs) / uvw * BW, sum(v for u, v in uvs) / len(uvs) / uvh * BH
    def tinted_from(e, faces):   # (nome antigo: agora cria o elemento FIXO do olho, textura oni_mask_eye.png)
        used = {v for f in faces.values() for v in f["vertices"]}
        n = {k: v for k, v in e.items() if k not in ("faces", "vertices", "uuid", "name")}
        n["name"] = "oni_eye_" + e["name"].removeprefix("glow_iris_").removeprefix("horn_eye_").removeprefix("horn_"); n["uuid"] = nu()
        n["vertices"] = {k: v for k, v in e["vertices"].items() if k in used}; n["faces"] = {k: dict(f, texture=ei) for k, f in faces.items()}
        return n
    def detach(e, move):                       # tira "move" do elemento e; devolve o novo elemento tingido
        if not move: return
        n = tinted_from(e, move); par = parents[e["uuid"]]; rest = {k: f for k, f in e["faces"].items() if k not in move}
        if rest:
            keep = {v for f in rest.values() for v in f["vertices"]}
            e["faces"] = rest; e["vertices"] = {k: v for k, v in e["vertices"].items() if k in keep}
            par["children"].insert(par["children"].index(e["uuid"]) + 1, n["uuid"])
        else:
            par["children"][par["children"].index(e["uuid"])] = n["uuid"]; els.remove(e)
        els.append(n); parents[n["uuid"]] = par
    glow = tint = 0
    for e in list(els):
        if e.get("type") != "mesh": continue
        if e["name"].startswith("glow_iris"):            # só fica brilhando a face cujo CENTRO está no globo; a face vira um quadrado todo vermelho
            move = {}
            for fk, f in e["faces"].items():
                c = center(f)
                if c and (int(c[0]), int(c[1])) in IRIS:
                    px, py = int(c[0]), int(c[1]); glow += 1
                    for v in f["vertices"]: f["uv"][v] = [(px + 0.5) / BW * uvw, (py + 0.5) / BH * uvh]
                    f["texture"] = ei
                else: move[fk] = f
            detach(e, move); tint += len(move)
        elif e["name"].startswith(prefixes) or e["name"].removeprefix("horn_").startswith(prefixes) or e["name"].startswith(("horn_eye_", "oni_eye_")):
            move = {}
            for fk, f in e["faces"].items():
                c = center(f)
                if c and f.get("texture") != ei and in_eye(*c) and (int(c[0]), int(c[1])) not in IRIS: move[fk] = f
            detach(e, move); tint += len(move)
    json.dump(m, open(path, "w"), separators=(",", ":"))
    print(fname, "- faces brilhando:", glow, "| faces do olho que voltaram a tingir:", tint)

process("oni.bbmodel", ("oni_mask_rosto", "oni_mask_bordas"))
process("Oni_Skill_Mask.bbmodel", ("held_mask_rosto", "held_mask_bordas"))
