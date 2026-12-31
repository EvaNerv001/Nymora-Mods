#!/usr/bin/env python3
"""Faz a PELE da máscara Oni (oni.bbmodel = máscara no rosto, Oni_Skill_Mask.bbmodel = máscara na mão) seguir a cor escolhida em "Chifre e máscara".
A máscara é uma malha de pixels (1 quadradinho por texel). Aqui cada quadradinho é olhado na textura original:
  - pele vermelha  -> vai para um elemento novo "horn_mask_*" com uma textura CINZA (o jogo multiplica pela cor escolhida; a cor padrão fica igual à original);
  - olhos (branco), boca (preto), dentes/presas (creme), pontinhos verdes -> ficam como estão, com a textura original (não tingem).
Rodar de novo é seguro (refaz a partir de oni_mask_pixel.png). Uso: python3 modelos_bbmodel/oni/scripts/tingir_mascara_oni.py   (Pillow)"""
import json, uuid, base64, io, os, math
from PIL import Image

P = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
nu = lambda: str(uuid.uuid4())
BASE = Image.open(os.path.join(P, "oni_mask_pixel.png")).convert("RGBA")
H0 = (0xB5, 0x38, 0x2C)                                   # cor padrão do chifre/máscara (Customization.HORN[0])
LUM0 = 0.299 * H0[0] + 0.587 * H0[1] + 0.114 * H0[2]

def is_skin(r, g, b, a):
    return a > 128 and r >= 20 and r > 1.25 * g and r > 1.25 * b          # vermelho/marrom avermelhado; não pega branco, creme, preto nem verde

def soft(x):                                              # luminância relativa; realce suave para não estourar
    return x if x < 0.8 else 0.8 + 0.2 * math.tanh((x - 0.8) / 0.2)

def gray_texture():
    g = Image.new("RGBA", BASE.size, (0, 0, 0, 0)); sp, bp = g.load(), BASE.load()
    for y in range(BASE.size[1]):
        for x in range(BASE.size[0]):
            r, gg, b, a = bp[x, y]
            v = int(round(255 * max(0.0, min(1.0, soft((0.299 * r + 0.587 * gg + 0.114 * b) / LUM0)))))
            sp[x, y] = (v, v, v, a)
    return g
GRAY = gray_texture()
buf = io.BytesIO(); GRAY.save(buf, "PNG"); GRAY_SRC = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()
GRAY.save(os.path.join(P, "oni_mask_tint.png"))

def skin_face(face, verts_uv, uvw, uvh):
    us = [u for u, v in verts_uv]; vs = [v for u, v in verts_uv]
    px = int((sum(us) / len(us)) / uvw * BASE.size[0]); py = int((sum(vs) / len(vs)) / uvh * BASE.size[1])
    px = max(0, min(BASE.size[0] - 1, px)); py = max(0, min(BASE.size[1] - 1, py))
    return is_skin(*BASE.getpixel((px, py)))

def process(fname, prefixes):
    path = os.path.join(P, fname)
    m = json.load(open(path))
    # textura cinza: reaproveita se já existe (rodar duas vezes não duplica)
    names = [t["name"] for t in m["textures"]]
    if "oni_mask_tint.png" in names:
        gi = names.index("oni_mask_tint.png"); m["textures"][gi]["source"] = GRAY_SRC
    else:
        t0 = m["textures"][0]; t = dict(t0); t.update({"name": "oni_mask_tint.png", "id": str(len(m["textures"])), "uuid": nu(), "source": GRAY_SRC, "path": ""})
        m["textures"].append(t); gi = len(m["textures"]) - 1
    uvw = m["textures"][0].get("uv_width", 64) or 64; uvh = m["textures"][0].get("uv_height", 64) or 64
    # desfaz uma passada anterior: junta de volta os "horn_*" no elemento original (por nome) -> mais simples: lê só elementos ainda não separados
    els = m["elements"]; by = {e["uuid"]: e for e in els}
    parents = {}
    def index(o):
        for c in o:
            if isinstance(c, dict):
                for k in c["children"]:
                    if not isinstance(k, dict): parents[k] = c
                index([k for k in c["children"] if isinstance(k, dict)])
    index(m["outliner"])
    made = 0
    for e in list(els):
        if e.get("type") != "mesh" or not e["name"].startswith(prefixes): continue
        if any(f.get("texture") == gi for f in e["faces"].values()): continue     # já tingido
        skin, other = {}, {}
        for fk, f in e["faces"].items():
            uvs = [tuple(f["uv"][v]) for v in f["vertices"] if v in f["uv"]]
            (skin if uvs and skin_face(f, uvs, uvw, uvh) else other)[fk] = f
        if not skin: continue
        def sub(name, faces, tex):
            used = {v for f in faces.values() for v in f["vertices"]}
            n = {k: v for k, v in e.items() if k not in ("faces", "vertices", "uuid", "name")}
            n["name"] = name; n["uuid"] = nu(); n["vertices"] = {k: v for k, v in e["vertices"].items() if k in used}
            n["faces"] = {k: (dict(f, texture=tex) if tex is not None else f) for k, f in faces.items()}
            return n
        tinted = sub("horn_" + e["name"], skin, gi)
        par = parents[e["uuid"]]
        if other:
            e["vertices"] = sub(e["name"], other, None)["vertices"]; e["faces"] = other
            par["children"].insert(par["children"].index(e["uuid"]) + 1, tinted["uuid"])
        else:
            par["children"][par["children"].index(e["uuid"])] = tinted["uuid"]; els.remove(e)
        els.append(tinted); made += 1
        print("  %s: %d quadradinhos de pele (tingem) + %d de olho/boca/dente (ficam)" % (e["name"], len(skin), len(other)))
    json.dump(m, open(path, "w"), separators=(",", ":"))
    return made

print("oni.bbmodel"); process("oni.bbmodel", ("oni_mask_rosto", "oni_mask_bordas"))
print("Oni_Skill_Mask.bbmodel"); process("Oni_Skill_Mask.bbmodel", ("held_mask_rosto", "held_mask_bordas"))
