#!/usr/bin/env python3
"""IRIS da MASCARA Oni: vermelho PERMANENTE (nao segue a cor de "Chifre e mascara") e COM BRILHO (full-bright, aparece no escuro). So a iris; o branco (esclera) e o contorno ficam como na textura original.
Cada quadradinho da malha da mascara cobre ~2,6x2,6 pixels da textura 96x96, entao os quadradinhos que tocam a iris (esq x12-16/y30-33, dir x42-46/y30-33) sao tirados do elemento tingido
e postos num elemento novo "glow_iris_*" com a textura oni_mask_eye.png = copia da textura original nessas areas, com os pixels da iris em vermelho vivo. O nome "glow" faz o BbModel desenhar sem sombra e sem tingir.
Vale para os dois modelos (oni.bbmodel = mascara no rosto, Oni_Skill_Mask.bbmodel = mascara na mao).
Rodar de novo e seguro (se o glow_iris_* ja existe, so atualiza a textura). Rodar DEPOIS de tingir_mascara_oni.py.  Uso: python3 modelos_bbmodel/oni/scripts/olho_vermelho_oni.py   (Pillow)"""
import json, uuid, base64, io, os, math
from PIL import Image

P = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
nu = lambda: str(uuid.uuid4())
BASE = Image.open(os.path.join(P, "oni_mask_pixel.png")).convert("RGBA"); BW, BH = BASE.size
IRIS_BOX = [(12, 30, 17, 34), (42, 30, 47, 34)]      # esq e dir (x0,y0,x1,y1; exclusivos); so conta pixel avermelhado (iris), nao o creme nem o preto
def is_iris(x, y):
    if not (0 <= x < BW and 0 <= y < BH): return False
    r, g, b, a = BASE.getpixel((x, y))
    return a > 128 and r > 1.25 * g and r > 1.25 * b and any(x0 <= x < x1 and y0 <= y < y1 for x0, y0, x1, y1 in IRIS_BOX)
IRIS = {(x, y) for y in range(BH) for x in range(BW) if is_iris(x, y)}

def face_rect(f, uvw, uvh):
    """retangulo (x0,y0,x1,y1) da face em PIXELS da textura 96x96, ou None"""
    uvs = [f["uv"][v] for v in f["vertices"] if v in f["uv"]]
    if not uvs: return None
    us = [u / uvw * BW for u, v in uvs]; vs = [v / uvh * BH for u, v in uvs]
    return min(us), min(vs), max(us), max(vs)

def touches_iris(r):
    x0, y0, x1, y1 = r
    if x1 - x0 < 0.01 and y1 - y0 < 0.01: return (int(x0), int(y0)) in IRIS          # face de um ponto so (parede lateral): o texel onde cai
    return any(x0 <= x + 0.5 <= x1 and y0 <= y + 0.5 <= y1 for (x, y) in IRIS)

def load(fname): return json.load(open(os.path.join(P, fname)))

def process(fname, prefixes, rects):
    """tira os quadradinhos da iris para glow_iris_*; devolve o json. Junta em rects as areas de textura que o glow usa."""
    m = load(fname); els = m["elements"]
    parents = {}
    def index(o):
        for c in o:
            if isinstance(c, dict):
                for k in c["children"]:
                    if not isinstance(k, dict): parents[k] = c
                index([k for k in c["children"] if isinstance(k, dict)])
    index(m["outliner"])
    uvw = m["textures"][0].get("uv_width", 64) or 64; uvh = m["textures"][0].get("uv_height", 64) or 64
    names = [t["name"] for t in m["textures"]]
    if "oni_mask_eye.png" in names: ei = names.index("oni_mask_eye.png")
    else:
        t0 = m["textures"][0]; t = dict(t0); t.update({"name": "oni_mask_eye.png", "id": str(len(m["textures"])), "uuid": nu(), "source": "", "path": ""})
        m["textures"].append(t); ei = len(m["textures"]) - 1
    if any(e["name"].startswith("glow_iris") for e in els):
        for e in els:
            if e["name"].startswith("glow_iris"):
                for f in e["faces"].values():
                    r = face_rect(f, uvw, uvh)
                    if r: rects.append(r)
        print("  ja tinha glow_iris"); return m, ei, 0
    total = 0
    for e in list(els):
        if e.get("type") != "mesh" or not e["name"].removeprefix("horn_").startswith(prefixes): continue
        eye = {}
        for fk, f in e["faces"].items():
            r = face_rect(f, uvw, uvh)
            if r and touches_iris(r): eye[fk] = f; rects.append(r)
        if not eye: continue
        used = {v for f in eye.values() for v in f["vertices"]}
        n = {k: v for k, v in e.items() if k not in ("faces", "vertices", "uuid", "name")}
        n["name"] = "glow_iris_" + e["name"]; n["uuid"] = nu(); n["vertices"] = {k: v for k, v in e["vertices"].items() if k in used}
        n["faces"] = {k: dict(f, texture=ei) for k, f in eye.items()}
        rest = {k: f for k, f in e["faces"].items() if k not in eye}
        par = parents[e["uuid"]]
        if rest:
            keep = {v for f in rest.values() for v in f["vertices"]}
            e["faces"] = rest; e["vertices"] = {k: v for k, v in e["vertices"].items() if k in keep}
            par["children"].insert(par["children"].index(e["uuid"]) + 1, n["uuid"])
        else:
            par["children"][par["children"].index(e["uuid"])] = n["uuid"]; els.remove(e)
        els.append(n); total += len(eye)
        print("  %s: %d quadradinhos tocam a iris -> glow" % (e["name"], len(eye)))
    return m, ei, total

def eye_texture(rects):
    """copia da textura original so nas areas usadas pelo glow (com 1px de folga); a iris vira vermelho vivo"""
    t = Image.new("RGBA", (BW, BH), (0, 0, 0, 0)); tp, bp = t.load(), BASE.load()
    for (x0, y0, x1, y1) in rects:
        for y in range(max(0, math.floor(y0) - 1), min(BH, math.ceil(y1) + 1)):
            for x in range(max(0, math.floor(x0) - 1), min(BW, math.ceil(x1) + 1)):
                r, g, b, a = bp[x, y]
                if a < 128: continue
                tp[x, y] = (238, 238, 238, 255) if min(r, g, b) > 140 else (38, 34, 34, 255)   # esclera = BRANCO puro; sombra/pele vermelha das bordas = escuro neutro (sem vermelho nem bege)
    for (x, y) in IRIS:
        tp[x, y] = (255, 36, 28, 255) if bp[x, y][0] >= 160 else (225, 20, 18, 255)    # vermelho vivo; os pixels mais escuros da iris ficam um pouco mais fundos
    return t

if __name__ == "__main__":
    rects = []; jobs = []
    for fname, pref in (("oni.bbmodel", ("oni_mask_rosto", "oni_mask_bordas")), ("Oni_Skill_Mask.bbmodel", ("held_mask_rosto", "held_mask_bordas"))):
        print(fname); m, ei, n = process(fname, pref, rects); jobs.append((fname, m, ei))
    EYE = eye_texture(rects); EYE.save(os.path.join(P, "oni_mask_eye.png"))
    buf = io.BytesIO(); EYE.save(buf, "PNG"); SRC = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()
    for fname, m, ei in jobs:
        m["textures"][ei]["source"] = SRC; json.dump(m, open(os.path.join(P, fname), "w"), separators=(",", ":"))
    print("iris: %d pixels | areas de textura: %d" % (len(IRIS), len(rects)))
