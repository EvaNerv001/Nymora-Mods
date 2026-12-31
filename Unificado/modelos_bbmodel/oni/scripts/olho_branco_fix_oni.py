#!/usr/bin/env python3
"""OLHO DA MÁSCARA ONI: o branco do olho é FIXO e BRANCO (não muda com a personalização).
1) Células (quadradinhos da malha) da camada TINGIDA ("horn_*_rosto", textura 2 = cinza x cor escolhida) que caem DENTRO do olho e são escuras/claras (contorno, sombra, esclera)
   voltam para a camada FIXA ("*_rosto", textura 0). Pele vermelha em volta do olho continua tingindo.
2) Os texels claros/bege da esclera, na textura original, viram BRANCO.
IMPORTANTE: as coordenadas UV da malha estão em espaço 64; a textura oni_mask_pixel.png tem 96 px  ->  px = uv * 1.5.
Vale para oni.bbmodel (rosto) e Oni_Skill_Mask.bbmodel (máscara da habilidade). Seguro rodar de novo.  Uso: python3 olho_branco_fix_oni.py (Pillow)"""
import base64, io, json, math, os, uuid
from PIL import Image
P = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
B = Image.open(os.path.join(P, "oni_mask_pixel.png")).convert("RGBA"); K = B.width / 64.0
EYES = [(3.0, 17.5, 15.0, 25.0), (25.0, 17.5, 37.0, 25.0)]      # olho esquerdo / direito (uv 64)
WHITE = (238, 238, 238, 255)
center = lambda f: ((min(v[0] for v in f["uv"].values()) + max(v[0] for v in f["uv"].values())) / 2, (min(v[1] for v in f["uv"].values()) + max(v[1] for v in f["uv"].values())) / 2)
in_eye = lambda c: any(x0 <= c[0] <= x1 and y0 <= c[1] <= y1 for x0, y0, x1, y1 in EYES)
def texel(c): return B.getpixel((min(B.width - 1, int(c[0] * K)), min(B.height - 1, int(c[1] * K))))
def move_cell(c):                                  # na pele tingida: só sai o que é contorno escuro ou esclera clara; pele vermelha fica
    r, g, b, a = texel(c); return in_eye(c) and (max(r, g, b) < 100 or g > 0.65 * r)
def fix(fn, src_name, dst_name):
    d = json.load(open(fn, encoding="utf-8")); moved = 0; white = {}
    for e in d["elements"]:
        if e.get("type") != "mesh" or e["name"] != src_name: continue
        order = {"in_front": "behind"}.get(e.get("render_order"), e.get("render_order"))        # cópia "in_front" da pele casa com "behind" da camada fixa
        dst = next((x for x in d["elements"] if x.get("type") == "mesh" and x["name"] == dst_name and x.get("render_order") == order), None)
        if dst is None: continue
        assert not any(e.get("rotation", [0, 0, 0])) and not any(dst.get("rotation", [0, 0, 0])), "malha rotacionada"
        off = [e["origin"][i] - dst["origin"][i] for i in range(3)]; tex0 = next(iter(dst["faces"].values()))["texture"]
        for fid in [k for k, f in e["faces"].items() if move_cell(center(f))]:
            f = e["faces"].pop(fid); mp = {}
            for v in f["vertices"]:
                nv = uuid.uuid4().hex[:4]; mp[v] = nv; dst["vertices"][nv] = [round(e["vertices"][v][i] + off[i], 5) for i in range(3)]
            nf = dict(f); nf["vertices"] = [mp[v] for v in f["vertices"]]; nf["uv"] = {mp[v]: u for v, u in f["uv"].items()}; nf["texture"] = tex0
            dst["faces"][uuid.uuid4().hex[:4]] = nf; moved += 1
    for e in d["elements"]:                         # esclera -> branco (texels claros/bege das células fixas do olho)
        if e.get("type") != "mesh" or e["name"] != dst_name: continue
        for f in e["faces"].values():
            if not in_eye(center(f)): continue
            us = [v[0] for v in f["uv"].values()]; vs = [v[1] for v in f["uv"].values()]
            for y in range(math.floor(min(vs) * K), math.ceil(max(vs) * K)):
                for x in range(math.floor(min(us) * K), math.ceil(max(us) * K)):
                    r, g, b, a = B.getpixel((x, y))
                    if a > 128 and min(r, g, b) >= 80 and g > 0.65 * r: white[(x, y)] = 1
    t = d["textures"][0]; im = Image.open(io.BytesIO(base64.b64decode(t["source"].split(",")[1]))).convert("RGBA"); px = im.load()
    for x, y in white: px[x, y] = WHITE
    buf = io.BytesIO(); im.save(buf, "PNG"); t["source"] = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()
    json.dump(d, open(fn, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    print(os.path.basename(fn), ":", moved, "células voltaram para a camada fixa,", len(white), "texels do olho viraram branco")
fix(os.path.join(P, "oni.bbmodel"), "horn_oni_mask_rosto", "oni_mask_rosto")
fix(os.path.join(P, "Oni_Skill_Mask.bbmodel"), "horn_held_mask_rosto", "held_mask_rosto")
