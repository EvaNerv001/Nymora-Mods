#!/usr/bin/env python3
"""Refaz os CHIFRES do modelos_bbmodel/oni/oni.bbmodel em estilo MINECRAFT (so CUBOS, nada de malha):
  estilo 1 (ears1) = dois chifres saindo dos cantos de cima da TESTA, grossos na raiz, em arco para fora e para cima (como a mascara oni);
  estilo 2 (ears2) = um chifre so, saindo da TESTA (a frente do rosto, acima dos olhos), para cima e um pouco para a frente.
Cada chifre e uma fileira de cubinhos pequenos (escadinha diagonal) que afinam da raiz para a ponta, com nozinhos e uma pontinha clara. A textura (cinza, a cor escolhida na criacao tinge) e gerada aqui: degrade base escura -> ponta clara,
aneis, rachaduras e um brilho vertical, tudo em pixel art. Tira a malha antiga e as mascaras guardadas na lateral da cabeca.
Uso: python3 modelos_bbmodel/oni/scripts/gerar_chifres_oni.py   (Pillow)"""
import json, uuid, base64, io, os, math
from PIL import Image

P = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
nu = lambda: str(uuid.uuid4())
TEX = 1                       # indice da textura do chifre dentro do .bbmodel (a 0 e a da mascara)
HEAD_TOP = 32.0               # topo da cabeca (a camada de chapeu vai ate 32.5)

# ---------------------------------------------------------------- definicao dos chifres
def horn_cubes(base, side, axis, th0, th1, w0, w1, n, step=0.8, length=1.05, root=0.7, fwd=0.0):
    """Chifre na TESTA feito de n cubinhos pequenos, seguindo uma curva (escadinha diagonal), afinando da raiz para a ponta.
    base = centro da raiz (x,y,z); axis 'z' = inclina PARA O LADO (par de chifres: side -1 direita / +1 esquerda), axis 'x' = inclina PARA A FRENTE (chifre unico);
    th0 -> th1 = angulo (graus) em relacao a vertical na raiz e na ponta (a curva vai endireitando)."""
    cubes, p = [], list(base)
    for i in range(n):
        t = i / (n - 1); th = math.radians(th0 + (th1 - th0) * t)
        d = (side * math.sin(th), math.cos(th), 0.0) if axis == "z" else (0.0, math.cos(th), -math.sin(th))
        w = w0 + (w1 - w0) * t ** 0.9; dp = w * 0.88
        c = [p[0] + d[0] * length / 2, p[1] + d[1] * length / 2, p[2] + d[2] * length / 2]   # fwd: o chifre tambem se inclina um pouco PARA A FRENTE (-z), como na referencia
        rot = [0, 0, round(-side * math.degrees(th), 3)] if axis == "z" else [round(-math.degrees(th), 3), 0, 0]
        role = "base" if i == 0 else "tip" if i == n - 1 else "seg%d" % i
        cubes.append(dict(role=role, c=c, w=w, d=dp, h=length, rot=rot, t0=i / n, t1=(i + 1) / n))
        if i % 3 == 2 and i < n - 2:                                      # nozinho (anel fino) a cada 3 cubinhos
            r = [c[0] + d[0] * length * 0.45, c[1] + d[1] * length * 0.45, c[2] + d[2] * length * 0.45]
            cubes.append(dict(role="ring%d" % i, c=r, w=w + 0.4, d=dp + 0.4, h=0.4, rot=rot, t0=i / n, t1=i / n + 0.04))
        p = [p[0] + d[0] * step, p[1] + d[1] * step, p[2] + d[2] * step - fwd * step]
    cubes[0]["w"] += root; cubes[0]["d"] += root                          # raiz um pouco mais larga (entra na testa)
    for c in cubes:
        cx, cy, cz = c["c"]
        c["from"] = [round(cx - c["w"] / 2, 3), round(cy - c["h"] / 2, 3), round(cz - c["d"] / 2, 3)]
        c["to"] = [round(cx + c["w"] / 2, 3), round(cy + c["h"] / 2, 3), round(cz + c["d"] / 2, 3)]
    return cubes

# estilo 1: dois chifres nos cantos de cima da TESTA, abrindo na diagonal | estilo 2: um chifre so, no meio da testa, inclinado para a frente e curvando para cima
# Posicao dos chifres copiada dos modelos do Blockbench (oni_style1_mascara_2chifres / oni_style_2_mascara_minecraft):
# cada chifre = 6 cubos (raiz, 4 segmentos, ponta) dentro de um GRUPO inclinado (-53 graus para frente, +-25,5 para fora), no alto da frente do rosto.
# formato do cubo: (from, to, rotacao, origem do giro)
BB_ROLES = ["base", "seg1", "seg2", "seg3", "seg4", "tip"]
BB = {
    "horn1_r": dict(origin=[-3.45, 32.2, -5.2], rotation=[-53, 0, 25.5], cubes=[
        ([-4.25, 30.2, -6.6], [-2.45, 31.2, -5.2], [0, 0, 0], [-3.45, 30.2, -6.2]), ([-4.15, 31.2, -6.4], [-2.55, 32.2, -5.3], [8, 0, 0], [-3.55, 31.2, -6.3]),
        ([-3.95, 32.1, -6.2], [-2.75, 33.1, -5.1], [24.5, 0, 0], [-1.65, 32.1, -6.1]), ([-3.85, 32.7, -5.8], [-2.85, 33.7, -4.9], [34.5, 0, 0], [-1.75, 32.7, -5.7]),
        ([-3.65, 33.2, -5.3], [-3.05, 34.2, -4.7], [44.5, 0, 0], [-1.85, 33.2, -5.3]), ([-3.55, 33.7, -4.7], [-3.15, 34.4, -4.3], [49.5, 0, 0], [-1.85, 33.7, -4.8])]),
    "horn1_l": dict(origin=[3.45, 32.2, -5.2], rotation=[-53, 0, -25.5], cubes=[
        ([2.45, 30.2, -6.6], [4.25, 31.2, -5.2], [0, 0, 0], [3.45, 30.2, -6.2]), ([2.55, 31.2, -6.4], [4.15, 32.2, -5.3], [8, 0, 0], [3.55, 31.2, -6.3]),
        ([2.75, 32.1, -6.2], [3.95, 33.1, -5.1], [24.5, 0, 0], [1.65, 32.1, -6.1]), ([2.85, 32.7, -5.8], [3.85, 33.7, -4.9], [34.5, 0, 0], [1.75, 32.7, -5.7]),
        ([3.05, 33.2, -5.3], [3.65, 34.2, -4.7], [44.5, 0, 0], [1.85, 33.2, -5.3]), ([3.15, 33.7, -4.7], [3.55, 34.4, -4.3], [49.5, 0, 0], [1.85, 33.7, -4.8])]),
    "horn2": dict(origin=[-0.24999, 31.60082, -5.90096], rotation=[-56.24647, -0.54829, -0.47101], cubes=[
        ([-0.74999, 29.60082, -7.00096], [0.75001, 30.60082, -5.90096], [0, 0, 0], [-0.24999, 29.60082, -6.90096]), ([-0.64999, 30.60082, -6.80096], [0.65001, 31.60082, -6.00096], [8, 0, 0], [-0.34999, 30.60082, -7.00096]),
        ([-0.44999, 31.50082, -6.60096], [0.45001, 32.50082, -5.80096], [24.5, 0, 0], [1.55001, 31.50082, -6.80096]), ([-0.34999, 32.10082, -6.20096], [0.35001, 33.10082, -5.60096], [34.5, 0, 0], [1.45001, 32.10082, -6.40096]),
        ([-0.14999, 32.60082, -5.70096], [0.15001, 33.60082, -5.40096], [44.5, 0, 0], [1.35001, 32.60082, -6.00096]), ([-0.04999, 33.10082, -5.10096], [0.05001, 33.80082, -5.00096], [49.5, 0, 0], [1.35001, 33.10082, -5.50096])]),
}
DZ = {"horn1_r": 1.3, "horn1_l": 1.3, "horn2": 1.6}   # empurra o chifre PARA TRAS (+z) ate encostar na testa (no bbmodel original ele ficava em cima da espessura da mascara, solto na frente do rosto)
def from_bb(h, dz=0.0):
    n = len(h["cubes"]); cubes = []
    sh = lambda v: [v[0], v[1], round(v[2] + dz, 5)]
    for i, (f, t, rot, org) in enumerate(h["cubes"]):
        f, t, org = sh(f), sh(t), sh(org)
        cubes.append(dict(role=BB_ROLES[i], **{"from": list(f), "to": list(t)}, rot=list(rot), org=list(org), w=round(t[0] - f[0], 4), h=round(t[1] - f[1], 4), d=round(t[2] - f[2], 4), t0=i / n, t1=(i + 1) / n))
    return dict(cubes=cubes, origin=sh(h["origin"]), rotation=h["rotation"])
HORNS = {k: from_bb(v, DZ[k]) for k, v in BB.items()}

# ---------------------------------------------------------------- textura (pixel art cinza; a cor escolhida multiplica)
def hnoise(a, b, c=0):
    n = (a * 374761393 + b * 668265263 + c * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0

FACE_SHADE = {"north": 1.00, "south": 0.74, "east": 0.88, "west": 0.80, "up": 1.00, "down": 0.55}
def texel(face, role, u, v, wpx, hpx, t0, t1, seed):
    """Cor (0..255) de um texel: (u,v) dentro da face; t0..t1 = trecho do chifre (0 raiz, 1 ponta) que a face cobre (v=0 e o lado da ponta)."""
    t = t1 - (v + 0.5) / hpx * (t1 - t0) if face not in ("up", "down") else (t0 + t1) / 2
    b = 0.50 + 0.50 * max(0.0, min(1.0, t)) ** 0.8                  # raiz escura -> ponta clara
    if role == "tip": b = 0.93 + 0.07 * (v / max(1, hpx))
    if role == "base": b = 0.42 + 0.10 * hnoise(u, v, seed)
    if role.startswith("ring"): b = 0.62 + 0.25 * t
    if role.startswith("seg"):
        if v == hpx - 1: b *= 0.82                                    # sombra embaixo de cada cubinho
        if face == "north" and u == 0: b *= 1.14                      # brilho de um lado (reflexo)
        if face in ("north", "east", "west") and hnoise(u, v, seed) > 0.80: b *= 0.74   # pontinhos escuros (rachaduras/poros)
    b *= FACE_SHADE[face]
    b += (hnoise(u, v, seed + 7) - 0.5) * 0.07
    return int(max(0, min(255, round(255 * min(1.0, b)))))

def build_atlas(horns):
    """Aloca um retangulo na textura 64x64 para cada face (prateleiras) e pinta. O chifre esquerdo reaproveita as UVs do direito (mesmo formato)."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0)); px = img.load()
    x = y = rowh = 0; seed = 1
    for name, h in horns.items():
        if name == "horn1_l":
            for c, r in zip(h["cubes"], horns["horn1_r"]["cubes"]): c["uv"] = dict(r["uv"])
            continue
        for c in h["cubes"]:
            c["uv"] = {}
            dx, dy, dz = c["w"], c["h"], c["d"]
            dims = {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)}
            for face, (w, hh) in dims.items():
                if face == "down" and c["role"] == "base": continue            # por baixo da raiz = dentro da testa
                wpx, hpx = max(1, round(w)), max(1, round(hh))
                if x + wpx > 64: x = 0; y += rowh + 1; rowh = 0
                if y + hpx > 64: raise SystemExit("textura cheia: diminua os chifres")
                seed += 1
                for v in range(hpx):
                    for u in range(wpx):
                        g = texel(face, c["role"], u, v, wpx, hpx, c["t0"], c["t1"], seed)
                        px[x + u, y + v] = (g, g, g, 255)
                c["uv"][face] = [x, y, x + wpx, y + hpx]
                x += wpx + 1; rowh = max(rowh, hpx)
    return img

# ---------------------------------------------------------------- monta o .bbmodel
def cube_json(hname, c):
    f, t = c["from"], c["to"]
    faces = {k: ({"uv": c["uv"][k], "texture": TEX} if k in c["uv"] else {"uv": [0, 0, 0, 0], "texture": None}) for k in ("north", "south", "east", "west", "up", "down")}
    return {"name": "horn_%s_%s" % (hname[4:], c["role"]), "box_uv": False, "rescale": False, "locked": False, "light_emission": 0, "render_order": "default",
            "allow_mirror_modeling": False, "from": f, "to": t, "autouv": 0, "color": 0, "inflate": 0.0,
            "origin": c["org"], "rotation": c["rot"],
            "faces": faces, "type": "cube", "uuid": nu()}

if __name__ == "__main__":
    img = build_atlas(HORNS)
    img.save(os.path.join(P, "oni_horn_light.png"))
    buf = io.BytesIO(); img.save(buf, "PNG"); HSRC = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()

    m = json.load(open(os.path.join(P, "oni.bbmodel")))
    gr = {g["uuid"]: g for g in m["groups"]}

    def walk(o):
        for c in o:
            if isinstance(c, dict): yield c; yield from walk(c["children"])
    def allels(n):
        for c in n["children"]:
            if isinstance(c, dict): yield from allels(c)
            else: yield c

    # 1) tira chifres antigos (malha) e mascaras guardadas
    drop_g = {u for u, g in gr.items() if g["name"].startswith(("horn", "maskoff"))}
    gone = set()
    for n in walk(m["outliner"]):
        if n["uuid"] in drop_g: gone.update(allels(n))
    def prune(o):
        out = []
        for c in o:
            if isinstance(c, dict):
                if c["uuid"] in drop_g: continue
                c["children"] = prune(c["children"])
            out.append(c)
        return out
    m["outliner"] = prune(m["outliner"])
    m["elements"] = [e for e in m["elements"] if e["uuid"] not in gone]
    m["groups"] = [g for g in m["groups"] if g["uuid"] not in drop_g]

    # 2) chifres novos dentro de ears1 / ears2 (dentro da cabeca: giram com ela)
    def attach(ears_name, hname):
        e = next(g for g in m["groups"] if g["name"] == ears_name)
        node = next(n for n in walk(m["outliner"]) if n["uuid"] == e["uuid"])
        cubes = [cube_json(hname, c) for c in HORNS[hname]["cubes"]]
        first = HORNS[hname]["cubes"][0]
        g = {"name": hname, "origin": HORNS[hname]["origin"], "rotation": HORNS[hname]["rotation"], "color": 0, "uuid": nu(), "export": True, "isOpen": False, "locked": False, "visibility": True, "autouv": 0}
        m["groups"].append(g); m["elements"].extend(cubes)
        node["children"].insert(0, {"uuid": g["uuid"], "isOpen": False, "children": [c["uuid"] for c in cubes]})
    attach("ears1", "horn1_r"); attach("ears1", "horn1_l"); attach("ears2", "horn2")

    m["textures"][TEX]["source"] = HSRC; m["textures"][TEX]["width"] = 64; m["textures"][TEX]["height"] = 64
    json.dump(m, open(os.path.join(P, "oni.bbmodel"), "w"), separators=(",", ":"))
    print("ok:", [g["name"] for g in m["groups"]], "| cubos de chifre:", sum(len(h["cubes"]) for h in HORNS.values()))
