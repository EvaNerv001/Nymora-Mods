#!/usr/bin/env python3
"""Shadow Imp NÍVEL 2 (unholy_summon_shadow_2.bbmodel): tira as ADAGAS das mãos (lâmina, guarda, cabo, pomo e chamas) e deixa as mãos FECHADAS (punhos),
e coloca um COLDRE em cada coxa (parte de fora): 2 cintos de couro com fivela de ferro, bainha roxo-escura com bordas de ferro obsidiana, runas gravadas e ponta de metal,
com a adaga ENCAIXADA (guarda de ferro, cabo trançado preto e gemas de ametista brilhantes). Os cubos ficam no grupo da perna, então andam/correm/voam com ela.
Textura: 8 azulejos 16x16 pintados numa área livre da própria textura (x=800,y=208). Uso: python3 adicionar_coldre_shadow2.py  (Pillow, numpy). Seguro rodar de novo."""
import base64, copy, io, json, os, random, uuid
from PIL import Image
D = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
FN = os.path.join(D, "unholy_summon_shadow_2.bbmodel"); PNG = os.path.join(D, "unholy_summon_shadow_2.png")
TX, TY = 800, 208                                                       # canto da área livre 128x64 da textura 1024x1024
TILES = ["belt", "buckle", "sheath", "rune", "iron", "wrap", "guard", "gem"]
def tile_xy(n): i = TILES.index(n); return TX + (i % 8) * 16, TY + (i // 8) * 16
# ---------------- pintura dos azulejos ----------------
def paint(im):
    px = im.load()
    def put(n, f):
        ox, oy = tile_xy(n)
        for y in range(16):
            for x in range(16): px[ox + x, oy + y] = f(x, y) + (255,)
    R = random.Random(11)
    put("belt", lambda x, y: (70, 42, 28) if y in (0, 15) else (150, 96, 62) if y == 1 else (86, 52, 34) if y == 14 else (60, 36, 24) if (y in (3, 12) and x % 4 < 2) else (118, 74, 46) if R.random() > .12 else (104, 64, 40))
    put("buckle", lambda x, y: (52, 54, 66) if x in (0, 15) or y in (0, 15) else (70, 72, 88) if (x in (1, 14) or y in (1, 14)) else (60, 62, 74) if 6 <= x <= 9 and 3 <= y <= 12 else (154, 156, 172) if y < 4 or y > 11 else (124, 126, 142))
    put("sheath", lambda x, y: (40, 26, 38) if x in (0, 15) else (50, 32, 46) if y in (0, 15) else (96, 66, 82) if R.random() < .06 else (66, 44, 58) if x % 5 else (58, 38, 52))
    glyph = {(7, 2), (7, 3), (7, 4), (7, 5), (7, 6), (7, 7), (7, 8), (7, 9), (7, 10), (7, 11), (7, 12), (5, 4), (6, 5), (8, 5), (9, 4), (5, 9), (6, 10), (8, 10), (9, 9), (4, 7), (10, 7), (3, 6), (11, 6), (3, 8), (11, 8), (6, 13), (8, 13)}
    put("rune", lambda x, y: (40, 26, 38) if x in (0, 15) else (150, 96, 200) if (x, y) in glyph and (x + y) % 2 == 0 else (118, 72, 170) if (x, y) in glyph else (50, 32, 46) if y in (0, 15) else (66, 44, 58))
    put("iron", lambda x, y: (96, 98, 116) if y == 0 or x == 0 else (34, 34, 44) if y == 15 or x == 15 else (150, 152, 170) if (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)) else (56, 56, 70) if (x + y) % 5 else (48, 48, 60))
    put("wrap", lambda x, y: (96, 88, 106) if (x + y) % 4 == 0 else (60, 54, 68) if (x + y) % 4 == 1 else (30, 26, 34))
    put("guard", lambda x, y: (110, 112, 132) if y < 2 or x < 2 else (30, 30, 40) if y > 13 or x > 13 else (74, 74, 92) if (x // 4 + y // 4) % 2 else (62, 62, 78))
    put("gem", lambda x, y: (236, 206, 255) if (x, y) in ((4, 4), (5, 4), (4, 5)) else (92, 40, 150) if x in (0, 15) or y in (0, 15) else (206, 140, 255) if x + y < 14 and x > 1 and y > 1 else (160, 80, 230))
# ---------------- modelo ----------------
def build():
    d = json.load(open(FN, encoding="utf-8")); G = {}
    def idx(n):
        if isinstance(n, dict): G[n["name"]] = n; [idx(c) for c in n["children"]]
    [idx(n) for n in d["outliner"]]
    E = {e["uuid"]: e for e in d["elements"]}
    # 1) tira a adaga: pomo, cabo, guarda, lâmina e fogo (e tudo dentro); mantém a palma e os dedos = punho fechado
    dead = set(); deadg = set()
    def collect(n):
        if isinstance(n, str): dead.add(n); return
        deadg.add(n["uuid"]); [collect(c) for c in n["children"]]
    for side in ("r", "l"):
        g = G["dagger_" + side]
        for sub in ("pommel", "grip", "guard", "blade", "fire"):
            n = next((c for c in g["children"] if isinstance(c, dict) and c["name"] == "dagger_%s_%s" % (side, sub)), None)
            if n: collect(n)
        g["children"] = [c for c in g["children"] if not (isinstance(c, dict) and c["uuid"] in deadg)]
    # remove também os cubos soltos de coldres antigos (reexecução)
    old = {u for u, e in E.items() if e["name"].startswith("holster_")}
    for g in G.values(): g["children"] = [c for c in g["children"] if not (isinstance(c, str) and (c in old or c in dead))]
    d["elements"] = [e for e in d["elements"] if e["uuid"] not in dead and e["uuid"] not in old]
    for a in d["animations"]: a["animators"] = {u: v for u, v in a["animators"].items() if u not in deadg}
    for e in d["elements"]: pass
    # 2) coldre nas duas coxas
    proto = next(e for e in d["elements"] if e["name"] == "right_thigh_skin")
    TILT = 19.7; C = (-2.65, 14.15, -0.17)
    def add(leg, side, name, tile_by_face, x0, x1, y0, y1, z0, z1, rot=0.0):
        s = -1 if side == "r" else 1                                      # direita = lado de fora é -x
        cx = s * (-C[0]) if False else (C[0] if side == "r" else -C[0])
        fx0, fx1 = (C[0] + x0, C[0] + x1) if side == "r" else (-C[0] - x1, -C[0] - x0)
        e = copy.deepcopy(proto); e["uuid"] = str(uuid.uuid4()); e["name"] = "holster_%s_%s" % (side, name)
        e["from"] = [round(fx0, 3), round(C[1] + y0, 3), round(C[2] + z0, 3)]; e["to"] = [round(fx1, 3), round(C[1] + y1, 3), round(C[2] + z1, 3)]
        if rot == 0: e["origin"] = [(C[0] if side == "r" else -C[0]), C[1], C[2]]
        else:                                                              # peça girada sobre si mesma (losango): o CENTRO acompanha a inclinação da coxa, depois gira em torno dele
            import math
            cxr, cyr, czr = (fx0 + fx1) / 2 - (C[0] if side == "r" else -C[0]), (y0 + y1) / 2, (z0 + z1) / 2
            a = math.radians(TILT); ny, nz = cyr * math.cos(a) - czr * math.sin(a), cyr * math.sin(a) + czr * math.cos(a)
            mx, my, mz = (C[0] if side == "r" else -C[0]) + cxr, C[1] + ny, C[2] + nz; hx, hy, hz = (fx1 - fx0) / 2, (y1 - y0) / 2, (z1 - z0) / 2
            e["from"] = [round(mx - hx, 3), round(my - hy, 3), round(mz - hz, 3)]; e["to"] = [round(mx + hx, 3), round(my + hy, 3), round(mz + hz, 3)]; e["origin"] = [mx, my, mz]
        e["rotation"] = [TILT + rot, 0, 0]
        outer = "west" if side == "r" else "east"
        for k in ("north", "south", "east", "west", "up", "down"):
            t = tile_by_face.get(k) or tile_by_face.get("outer" if k == outer else "*") or tile_by_face.get("*")
            x, y = tile_xy(t); e["faces"][k] = {"uv": [x + .5, y + .5, x + 15.5, y + 15.5], "texture": 0}
        d["elements"].append(e); G["right_leg" if side == "r" else "left_leg"]["children"].append(e["uuid"]); return e
    for side in ("r", "l"):
        o = -1                                                            # offsets de "fora" em negativo no espaço da perna direita (espelhado automaticamente à esquerda)
        for yb in (1.9, -0.7):                                            # 2 cintos de couro (passam por cima da bainha) + fivela de ferro na frente
            add(0, side, "belt_%.1f" % yb, {"*": "belt"}, -2.55, 1.45, yb - 0.45, yb + 0.45, -1.45, 1.45)
            add(0, side, "buckle_%.1f" % yb, {"*": "iron", "north": "buckle"}, -0.6, 0.6, yb - 0.5, yb + 0.5, -1.7, -1.45)
            add(0, side, "buckle_prong_%.1f" % yb, {"*": "iron"}, -0.12, 0.12, yb - 0.55, yb + 0.55, -1.8, -1.7)
        add(0, side, "sheath", {"*": "sheath", "outer": "rune"}, -2.35, -1.25, -3.4, 2.4, -0.85, 0.85)          # bainha com runas na frente (lado de fora)
        add(0, side, "sheath_trim_f", {"*": "iron"}, -2.4, -1.2, -3.4, 2.4, -1.0, -0.85)                        # bordas de ferro obsidiana
        add(0, side, "sheath_trim_b", {"*": "iron"}, -2.4, -1.2, -3.4, 2.4, 0.85, 1.0)
        add(0, side, "sheath_throat", {"*": "iron"}, -2.5, -1.1, 2.4, 3.0, -1.05, 1.05)                          # boca da bainha
        add(0, side, "sheath_tip_a", {"*": "iron"}, -2.3, -1.3, -4.3, -3.4, -0.6, 0.6)                           # ponta de metal em 2 degraus
        add(0, side, "sheath_tip_b", {"*": "iron"}, -2.15, -1.45, -4.9, -4.3, -0.32, 0.32)
        add(0, side, "dagger_guard", {"*": "guard"}, -2.25, -1.35, 3.0, 3.5, -1.35, 1.35)                        # adaga encaixada: guarda de ferro
        add(0, side, "dagger_guard_tip_f", {"*": "guard"}, -2.25, -1.35, 3.5, 4.1, -1.35, -0.85)
        add(0, side, "dagger_guard_tip_b", {"*": "guard"}, -2.25, -1.35, 3.5, 4.1, 0.85, 1.35)
        add(0, side, "glow_dagger_guard_gem", {"*": "gem"}, -2.32, -2.2, 3.08, 3.42, -0.28, 0.28)                # gema da guarda (brilha)
        add(0, side, "dagger_grip", {"*": "wrap"}, -2.1, -1.5, 3.5, 5.0, -0.32, 0.32)                          # cabo trançado preto
        add(0, side, "dagger_pommel_cap", {"*": "guard"}, -2.2, -1.4, 5.0, 5.4, -0.5, 0.5)
        add(0, side, "glow_dagger_pommel_gem", {"*": "gem"}, -2.15, -1.45, 5.4, 6.0, -0.35, 0.35, rot=45.0)      # pomo em losango com ametista (brilha)
    return d
def main():
    im = Image.open(PNG).convert("RGBA"); paint(im); im.save(PNG)
    d = build(); buf = io.BytesIO(); im.save(buf, "PNG")
    d["textures"][0]["source"] = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()
    json.dump(d, open(FN, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    print("ok: sem adagas nas mãos;", sum(1 for e in d["elements"] if e["name"].startswith("holster_")), "cubos de coldre")
main()
