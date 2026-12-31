#!/usr/bin/env python3
"""Gera TODOS os assets do felino (Python 3 + Pillow + numpy):
  (Feline.bbmodel e feline_ears_tail.png são do autor e NÃO são gerados aqui; build_body() é só um exemplo alternativo)
  modelos_bbmodel/feline/Feline_Pounce.bbmodel   garras do bote (claws_r / claws_l) + animação 'pounce'
  modelos_bbmodel/feline/feline_pounce.png       textura das garras (marfim, 4 tons + contorno)
  src/main/resources/assets/etherealms_races/textures/effect/pounce_slash.png   512x512, 4x4 quadros de 128x128
  + prévias em previews/.   Uso: python3 modelos_bbmodel/feline/scripts/gen_feline_assets.py
"""
import base64, io, json, math, os, random, uuid
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))   # raiz (scripts -> feline -> modelos_bbmodel -> raiz)
MODEL_DIR = os.path.join(ROOT, "modelos_bbmodel", "feline")
FX_DIR = os.path.join(ROOT, "src/main/resources/assets/etherealms_races/textures/effect")
PREV = os.environ.get("PREVIEW_DIR", os.path.join(ROOT, "saidas_scripts", "feline", "previas"))   # fora de modelos_bbmodel: o jogo lê todo .png dessa pasta
for d in (MODEL_DIR, FX_DIR, PREV): os.makedirs(d, exist_ok=True)
U = lambda: str(uuid.uuid4())

# ======================================================================= mini-escritor de .bbmodel
class BB:
    def __init__(self, name, ident, img):
        self.name, self.ident, self.img = name, ident, img
        self.elements, self.groups, self.outliner, self.anims = [], [], [], []
        self.gid = {}
    def group(self, name, origin, rot=(0, 0, 0), parent=None):
        g = {"name": name, "origin": list(origin), "rotation": list(rot), "color": 0, "uuid": U(), "export": True, "isOpen": True,
             "locked": False, "visibility": True, "autouv": 0}
        node = {"uuid": g["uuid"], "isOpen": True, "children": []}
        self.groups.append(g); self.gid[name] = (g, node)
        (self.gid[parent][1]["children"] if parent else self.outliner).append(node)
        return name
    def cube(self, name, frm, to, uvs, parent, rot=(0, 0, 0), origin=None):
        """uvs = {face: [x1,y1,x2,y2]} em pixels da textura"""
        o = origin or [(frm[i] + to[i]) / 2 for i in range(3)]
        e = {"name": name, "box_uv": False, "rescale": False, "locked": False, "light_emission": 0, "render_order": "default",
             "allow_mirror_modeling": True, "from": list(frm), "to": list(to), "autouv": 0, "color": 0, "origin": list(o),
             "rotation": list(rot), "faces": {f: {"uv": uvs[f], "texture": 0} for f in ("north", "south", "east", "west", "up", "down")},
             "type": "cube", "uuid": U()}
        self.elements.append(e); self.gid[parent][1]["children"].append(e["uuid"])
    def anim(self, name, length, loop, tracks):
        """tracks = {grupo: {canal: [(t,(x,y,z)),...]}}"""
        an = {}
        for gname, chans in tracks.items():
            g = self.gid[gname][0]
            kfs = [{"channel": ch, "data_points": [{"x": v[0], "y": v[1], "z": v[2]}], "uuid": U(), "time": t, "color": -1,
                    "interpolation": "catmullrom"} for ch, pts in chans.items() for t, v in pts]
            an[g["uuid"]] = {"name": gname, "type": "bone", "keyframes": kfs}
        self.anims.append({"uuid": U(), "name": name, "loop": loop, "override": False, "length": length, "snapping": 24,
                           "selected": False, "anim_time_update": "", "blend_weight": "", "start_delay": "", "loop_delay": "", "animators": an})
    def save(self, path):
        buf = io.BytesIO(); self.img.save(buf, "PNG"); w, h = self.img.size
        tex = {"name": self.ident, "path": "", "folder": "", "namespace": "", "id": "0", "group": "", "scope": 0, "width": w, "height": h,
               "uv_width": w, "uv_height": h, "particle": False, "use_as_default": True, "layers_enabled": False, "sync_to_project": "",
               "file_format": "png", "render_mode": "default", "render_sides": "auto", "wrap_mode": "limited", "pbr_channel": "color",
               "fps": 7, "force_translucent": False, "frame_time": 1, "frame_order_type": "loop", "frame_order": "", "frame_interpolate": False,
               "visible": True, "internal": True, "saved": False, "uuid": U(), "source": "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()}
        doc = {"meta": {"format_version": "5.0", "model_format": "free", "box_uv": False}, "name": self.name, "model_identifier": self.ident,
               "visible_box": [1, 1, 0], "resolution": {"width": w, "height": h}, "elements": self.elements, "groups": self.groups,
               "outliner": self.outliner, "textures": [tex], "animations": self.anims}
        json.dump(doc, open(path, "w"), indent=1)

# ======================================================================= atlas com rects estilo "box UV"
class Atlas:
    def __init__(self, w, h): self.w, self.h, self.img = w, h, Image.new("RGBA", (w, h), (0, 0, 0, 0)); self.x = self.y = self.row = 0; self.cells = {}
    def alloc(self, key, dx, dy, dz):
        dx, dy, dz = max(1, round(dx)), max(1, round(dy)), max(1, round(dz)); cw, ch = 2 * (dx + dz), dz + dy
        if self.x + cw > self.w: self.x, self.y, self.row = 0, self.y + self.row, 0
        assert self.y + ch <= self.h, "atlas cheio"
        cx, cy = self.x, self.y; self.x += cw; self.row = max(self.row, ch)
        r = lambda x, y, w, h: [cx + x, cy + y, cx + x + w, cy + y + h]
        faces = {"north": r(dz, dz, dx, dy), "south": r(2 * dz + dx, dz, dx, dy), "east": r(0, dz, dz, dy), "west": r(dz + dx, dz, dz, dy),
                 "up": r(dz, 0, dx, dz), "down": r(dz + dx, 0, dx, dz)}
        self.cells[key] = faces; return faces
    def px(self, f, x, y, c):
        r = self.cells[f[0]][f[1]] if isinstance(f, tuple) else f
        if 0 <= x < r[2] - r[0] and 0 <= y < r[3] - r[1]: self.img.putpixel((r[0] + x, r[1] + y), c)
    def fill(self, key, fn):
        """fn(face, x, y, w, h) -> RGBA|None, chamado em cada pixel de cada face"""
        for face, r in self.cells[key].items():
            w, h = r[2] - r[0], r[3] - r[1]
            for y in range(h):
                for x in range(w):
                    c = fn(face, x, y, w, h)
                    if c is not None: self.img.putpixel((r[0] + x, r[1] + y), c)

# ======================================================================= 1) GARRAS DO BOTE
def build_claws():
    D = 8                                   # texels por pixel do modelo (garra fina = precisa de densidade)
    IV = [(252, 247, 228, 255), (234, 224, 196, 255), (204, 190, 156, 255), (160, 143, 110, 255)]   # marfim/osso
    OUT, OUT_T, TIP = (62, 48, 40, 255), (40, 30, 26, 255), (118, 98, 72, 255)                       # contorno marrom escuro; ponta mais escura
    segs = [("s0", 1.0, 2.5), ("s1", 0.8, 1.4), ("s2", 0.6, 1.3), ("s3", 0.4, 1.4)]   # 4 segmentos: afinam até uma ponta fina
    at = Atlas(128, 128); cells = {}
    for k, w, ln in segs: cells[k] = at.alloc(k, w * D, ln * D, w * D)
    def paint(k, last):
        def fn(face, x, y, w, h):
            if face in ("up", "down"):
                edge = x in (0, w - 1) or y in (0, h - 1); return OUT if edge else IV[2]
            if x in (0, w - 1) or y == h - 1: return OUT_T if last else OUT
            if y == 0: return IV[3]                                               # junta com o segmento de cima
            t = x / max(1, w - 1)
            tone = 0 if t < .30 else 1 if t < .62 else 2                          # luz da esquerda
            if y > h * .62: tone = min(3, tone + 1)                               # escurece rumo à ponta
            if last and y > h * .45: return TIP if t > .45 else IV[3]
            return IV[tone]
        at.fill(k, fn)
    for i, (k, w, ln) in enumerate(segs): paint(k, i == len(segs) - 1)
    bb = BB("Feline_Pounce", "feline_pounce", at.img)
    # braço D em x<0 (padrão do mod); mão desce até y=12; as garras nascem na ponta da mão (começam 0.3px DENTRO dela)
    for side, name, cx, arm in (("r", "claws_r", -6.0, "right_arm"), ("l", "claws_l", 6.0, "left_arm")):
        pass
    bb.group("right_arm", (-5, 22, 0)); bb.group("left_arm", (5, 22, 0))
    for name, cx, arm in (("claws_r", -6.0, "right_arm"), ("claws_l", 6.0, "left_arm")):
        bb.group(name, (cx, 12, 0), parent=arm)
        for i, dx in enumerate((-1.35, 0.0, 1.35)):
            x, z, y = cx + dx, 0.0, 14.0   # centro da palma (z=0) e 1px DENTRO da mão: não aparece vão
            bend = [5, 10, 16, 24]; parent = name   # curva crescente = garra de gato; parent = name   # curva cada vez maior = gancho
            for j, (k, w, ln) in enumerate(segs):
                g = bb.group(f"clawg_{name[-1]}{i}_{j}", (x, y, z), (bend[j], 0, 0), parent=parent)
                bb.cube(f"claw_{name[-1]}{i}_{j}", (x - w / 2, y - ln, z - w / 2), (x + w / 2, y, z + w / 2), cells[k], g)
                parent, y = g, y - ln
    # ---- ANIMAÇÃO "pounce" (0.9 s): cada dedo desembainha em sequência (com overshoot), curva, abre em leque no golpe e recolhe.
    # Golpe da direita em T_R, da esquerda em T_L (iguais aos da coreografia de corpo em PounceMotion.java).
    T_R, T_L = 0.20, 0.20
    sgn_spread = (-5, 0, 5)                                   # leque: dedo de fora abre para fora
    def finger_tracks(side, i, ts, t_out):
        st = max(0.0, ts - 0.17) + i * 0.028                     # surge antes do golpe, um dedo depois do outro
        rt = t_out + i * 0.025                                   # recolhe no fim, também em sequência
        tr = {}
        tr[f"clawg_{side}{i}_0"] = {
            "scale": [(0, (.3, 0, .3)), (st, (.3, 0, .3)), (st + .05, (.7, .7, .7)), (st + .09, (1.15, 1.35, 1.15)), (st + .15, (1, 1, 1)),
                      (ts + .05, (1, 1.12, 1)), (ts + .14, (1, 1, 1)), (rt, (1, 1, 1)), (rt + .08, (.8, .6, .8)), (rt + .17, (.3, 0, .3))],
            "rotation": [(0, (0, 0, 0)), (st + .06, (0, 0, 0)), (ts - .04, (0, 0, sgn_spread[i] * .35)), (ts + .02, (0, 0, sgn_spread[i])),
                         (ts + .16, (0, 0, sgn_spread[i] * .5)), (rt, (0, 0, 0)), (rt + .17, (0, 0, 0))]}
        for j, (c0, cs, cw) in ((1, (12, 6, -1)), (2, (16, 8, -2)), (3, (20, 10, -4))):   # (curvado no começo, no golpe, chicote)
            tr[f"clawg_{side}{i}_{j}"] = {"rotation": [(0, (c0, 0, 0)), (st + .08, (c0, 0, 0)), (ts - .05, (cs, 0, 0)), (ts + .02, (cw, 0, 0)),
                                                       (ts + .14, (cs * .5, 0, 0)), (rt, (cs * .4, 0, 0)), (rt + .12, (c0 * 1.2, 0, 0)), (rt + .17, (c0 * 1.2, 0, 0))]}
        return tr
    def hand_track(ts, t_out):
        return {"scale": [(0, (1, 1, 1)), (0.9, (1, 1, 1))],
                "rotation": [(0, (0, 0, 0)), (0.9, (0, 0, 0))]}
    tracks = {"claws_r": hand_track(T_R, .58), "claws_l": hand_track(T_L, .66)}
    for side, ts, t_out in (("r", T_R, .58), ("l", T_L, .58)):
        for i in range(3): tracks.update(finger_tracks(side, i, ts, t_out))
    bb.anim("pounce", 0.9, "once", tracks)
    bb.save(os.path.join(MODEL_DIR, "Feline_Pounce.bbmodel")); at.img.save(os.path.join(MODEL_DIR, "feline_pounce.png"))
    return bb, at.img

# ======================================================================= 2) ORELHAS / RABO / PELOS (gato=1, lince=2)
def build_body():
    at = Atlas(64, 64); rnd = random.Random(7)
    FUR = [(255, 255, 255, 255), (238, 238, 238, 255), (214, 214, 214, 255), (186, 186, 186, 255)]    # clara: multiplicada pela pelagem
    def fur(face, x, y, w, h, dark=0, stripe=False, rag=0.0):
        n = rnd.random(); t = 1 if n < .55 else 0 if n < .75 else 2 if n < .93 else 3
        if face == "down": t = min(3, t + 1)
        if stripe and (y % 4 in (0, 1)) and face not in ("up", "down"): t = 3
        t = min(3, t + dark)
        if rag and face not in ("up",) and y >= h - 2 and rnd.random() < rag: return (0, 0, 0, 0)
        if rag and face not in ("up", "down") and (x in (0, w - 1)) and rnd.random() < rag * .6: return (0, 0, 0, 0)
        return FUR[t]
    PINK, CREAM = [(255, 176, 190, 255), (235, 140, 160, 255)], [(255, 226, 212, 255), (232, 196, 182, 255)]
    # ---- tipos de textura (chave, dx,dy,dz em px, função de pintura)
    T = {}
    def add(key, d, fn): at.alloc(key, *d); at.fill(key, fn)
    add("c_core", (2, 2, 2), lambda f, x, y, w, h: fur(f, x, y, w, h)); add("c_core_s", (2, 2, 2), lambda f, x, y, w, h: fur(f, x, y, w, h, stripe=True))
    add("c_fluff", (3, 3, 2), lambda f, x, y, w, h: fur(f, x, y, w, h, rag=.38)); add("c_tip", (2, 2, 2), lambda f, x, y, w, h: fur(f, x, y, w, h, dark=2))
    add("l_core", (3, 3, 2), lambda f, x, y, w, h: fur(f, x, y, w, h)); add("l_fluff", (4, 4, 2), lambda f, x, y, w, h: fur(f, x, y, w, h, rag=.4))
    add("l_tip", (3, 3, 2), lambda f, x, y, w, h: FUR[3] if rnd.random() < .8 else (120, 120, 120, 255))
    for k, d in (("e1", (3, 1, 2)), ("e2", (2, 1, 1)), ("e3", (2, 1, 1)), ("e4", (1, 1, 1))): add("c_" + k, d, lambda f, x, y, w, h: fur(f, x, y, w, h))
    for k, d in (("e1", (3, 1, 2)), ("e2", (3, 1, 2)), ("e3", (2, 1, 1)), ("e4", (1, 1, 1))): add("l_" + k, d, lambda f, x, y, w, h: fur(f, x, y, w, h))
    add("l_tuft", (1, 3, 1), lambda f, x, y, w, h: (92, 92, 92, 255) if (y + x) % 3 else (60, 60, 60, 255))     # tufos escuros e definidos
    add("in_c", (2, 1, 1), lambda f, x, y, w, h: PINK[(x + y) % 2]); add("in_l", (2, 1, 1), lambda f, x, y, w, h: CREAM[(x + y) % 2])
    add("c_cheek", (1, 2, 2), lambda f, x, y, w, h: fur(f, x, y, w, h, rag=.3)); add("l_ruff", (1, 3, 2), lambda f, x, y, w, h: fur(f, x, y, w, h, rag=.45))
    add("l_collar", (9, 2, 5), lambda f, x, y, w, h: fur(f, x, y, w, h, rag=.5)); add("l_cuff", (5, 2, 5), lambda f, x, y, w, h: fur(f, x, y, w, h, rag=.4))
    bb = BB("Feline", "feline", at.img); C = at.cells
    bb.group("head", (0, 24, 0))
    def ear(side, v):                                  # side: -1 = direita do jogador (x<0), +1 = esquerda
        s = -side; sx = lambda x: x * s               # espelha em X
        nm = "r" if side < 0 else "l"; p = f"ears{v}_{nm}"
        if v == 1:
            L = [("c_e1", (-4.0, 31.7, -2.6), (-1.0, 32.9, -0.6)), ("c_e2", (-3.7, 32.9, -2.3), (-1.3, 33.9, -0.9)),
                 ("c_e3", (-3.4, 33.9, -2.1), (-1.6, 34.9, -1.1)), ("c_e4", (-3.1, 34.9, -1.9), (-1.9, 35.6, -1.3))]
            inner = [("in_c", (-3.5, 31.9, -2.72), (-1.5, 32.8, -2.6)), ("in_c", (-3.15, 32.9, -2.42), (-1.85, 33.7, -2.3)), ("in_c", (-2.9, 33.9, -2.2), (-2.1, 34.6, -2.1))]
            piv, rot = (sx(-2.5), 31.9, -1.6), (-7, 0, 10 * s * -1)
        else:
            L = [("l_e1", (-4.0, 31.7, -2.8), (-0.8, 33.0, -0.6)), ("l_e2", (-3.7, 33.0, -2.5), (-1.1, 34.4, -0.8)),
                 ("l_e3", (-3.4, 34.4, -2.2), (-1.4, 35.8, -1.0)), ("l_e4", (-3.1, 35.8, -1.9), (-1.7, 36.8, -1.3))]
            inner = [("in_l", (-3.5, 31.9, -2.92), (-1.3, 33.0, -2.8)), ("in_l", (-3.2, 33.1, -2.62), (-1.6, 34.3, -2.5)), ("in_l", (-2.9, 34.5, -2.32), (-1.9, 35.6, -2.2))]
            piv, rot = (sx(-2.4), 31.9, -1.7), (-5, 0, 8 * s * -1)
        bb.group(p, piv, rot, parent="head")
        fx = lambda a, b: ([sx(a[0]), a[1], a[2]], [sx(b[0]), b[1], b[2]]) if s > 0 else ([a[0], a[1], a[2]], [b[0], b[1], b[2]])
        def mk(a, b):
            a2 = [sx(a[0]), a[1], a[2]]; b2 = [sx(b[0]), b[1], b[2]]
            return [min(a2[0], b2[0]), a2[1], a2[2]], [max(a2[0], b2[0]), b2[1], b2[2]]
        for i, (k, a, b) in enumerate(L):
            f, t = mk(a, b); bb.cube(f"fur_ear_{nm}{i}", f, t, C[k], p)
        for i, (k, a, b) in enumerate(inner):
            f, t = mk(a, b); bb.cube(f"ear_inner_{nm}{i}", f, t, C[k], p)
        if v == 2:                                       # TUFOS na ponta: 3 fios de geometria própria em leque
            tx = sx(-2.4)
            for j, ang in enumerate((-17, 0, 17)):
                tg = f"ears2_tuft_{nm}{j}"; bb.group(tg, (tx, 36.6, -1.6), (0, 0, ang * s * -1 * (1 if j != 1 else 0)), parent=p)
                h = (3.4, 4.0, 3.4)[j]; ox = (0.0, 0.0, 0.0)[j]
                bb.cube(f"fur_tuft_{nm}{j}", (tx - .25, 36.5, -1.75), (tx + .25, 36.5 + h, -1.45), C["l_tuft"], tg)
        return p
    for sd in (-1, 1):
        for v in (1, 2): ear(sd, v)
    # ---- rabo do GATO: cadeia de 7 segmentos (núcleo + camada felpuda); curva para cima; o mod balança (física + andar/correr)
    def tail(v, n, L, core, fluff, tip, y0, bends, wc, wf):
        parent = None
        for i in range(n):
            z0 = 2.0 + i * L; g = f"tail{v}_{chr(97 + i)}"
            bb.group(g, (0, y0, z0), (bends[i], 0, 0), parent=parent)
            ck = tip if i == n - 1 else (core + "_s" if (v == 1 and i % 2) else core)
            bb.cube(f"fur_tail_core{v}_{i}", (-wc / 2, y0 - wc / 2, z0), (wc / 2, y0 + wc / 2, z0 + L), C[ck], g)
            if i != n - 1 or v == 1:
                bb.cube(f"fur_tail_fluff{v}_{i}", (-wf / 2, y0 - wf / 2, z0 + .1), (wf / 2, y0 + wf / 2, z0 + L - .1 + (.25 if i == n - 1 else 0)), C[fluff], g)
            parent = g
    tail(1, 7, 2.3, "c_core", "c_fluff", "c_tip", 13.2, [-4, -9, -10, -9, -9, -8, -8], 1.8, 2.9)
    # ---- rabo do LINCE: curto e grosso, 2 segmentos, ponta preta
    tail(2, 2, 1.9, "l_core", "l_fluff", "l_tip", 13.4, [-16, -14], 2.6, 3.6)
    bb.cube("fur_tail_blk2", (-1.9, 13.4 - 1.9, 5.7), (1.9, 13.4 + 1.9, 6.4), C["l_tip"], "tail2_b")
    # ---- pelos extras: gato = tufos de bochecha; lince = bochechas longas, gola e punhos peludos (camadas de geometria)
    for sd, nm in ((-1, "r"), (1, "l")):
        s = -sd
        bb.group(f"ears1_cheek_{nm}", (s * -4.2, 26.5, -1.3), (0, 0, 6 * s * -1), parent="head")
        bb.cube(f"fur_cheek1_{nm}", (min(s * -4.9, s * -4.0), 25.4, -2.3), (max(s * -4.9, s * -4.0), 27.4, -0.3), C["c_cheek"], f"ears1_cheek_{nm}")
        bb.group(f"ears2_ruff_{nm}", (s * -4.2, 28.2, -1.4), (0, 0, 13 * s), parent="head")
        bb.cube(f"fur_ruff2_{nm}", (min(s * -5.3, s * -4.0), 24.9, -2.5), (max(s * -5.3, s * -4.0), 28.2, -0.3), C["l_ruff"], f"ears2_ruff_{nm}")
        bb.group(f"ears2_cuff_arm_{'right' if sd < 0 else 'left'}", (s * -5, 22, 0))
        bb.cube(f"fur_cuff2_{nm}", (s * -6 - 2.4, 12.6, -2.45), (s * -6 + 2.4, 14.3, 2.45), C["l_cuff"], f"ears2_cuff_arm_{'right' if sd < 0 else 'left'}")
    bb.group("ears2_collar", (0, 24, 0))
    bb.cube("fur_collar2", (-4.35, 22.5, -2.4), (4.35, 24.4, 2.4), C["l_collar"], "ears2_collar")
    # ---- animações das orelhas (loop 'idle' + reação ao correr/cair); a cauda é movida pela física do mod (sem keyframes)
    tw = lambda t0, a, sg: [(0, (0, 0, 0)), (t0, (0, 0, 0)), (t0 + .1, (-6, 0, a * sg)), (t0 + .22, (3, 0, -a * .5 * sg)), (t0 + .4, (0, 0, 0)), (4.0, (0, 0, 0))]
    idle, run, fall = {}, {}, {}
    for v in (1, 2):
        for nm, sg, t0 in (("r", 1, 1.4), ("l", -1, 2.7)):
            g = f"ears{v}_{nm}"; idle[g] = {"rotation": tw(t0, 9, sg)}
            run[g] = {"rotation": [(0, (16, 0, 3 * sg)), (1, (16, 0, 3 * sg))]}; fall[g] = {"rotation": [(0, (9, 0, 16 * sg)), (1, (9, 0, 16 * sg))]}
    bb.anim("idle", 4.0, "loop", idle); bb.anim("run", 1.0, "loop", run); bb.anim("fall", 1.0, "loop", fall)
    bb.save(os.path.join(MODEL_DIR, "Feline.bbmodel")); at.img.save(os.path.join(MODEL_DIR, "feline_ears_tail.png"))
    return bb, at.img

# ======================================================================= 3) CORTE (pounce_slash.png 512x512, 16 quadros 128x128)
PAL = {"hi": (255, 238, 226), "edge": (255, 168, 148), "flesh": (222, 52, 60), "mid": (166, 22, 42), "dark": (100, 10, 28), "void": (44, 4, 16),
       "blood": (190, 16, 34), "bhi": (255, 98, 98)}
FS, COLS, ROWS = 128, 4, 4
def build_slash():
    rnd = random.Random(1337); N = 110
    strokes = []
    for k in range(2):                                          # corte em X: duas marcas que se cruzam no centro
        sg = 1 if k == 0 else -1
        p0 = np.array([64 - sg * 50.0, 12.0]); p2 = np.array([64 + sg * 50.0, 116.0]); p1 = (p0 + p2) / 2 + np.array([sg * 8.0, -6.0])
        ts = np.linspace(0, 1, N); pts = ((1 - ts)[:, None] ** 2) * p0 + (2 * (1 - ts) * ts)[:, None] * p1 + (ts[:, None] ** 2) * p2
        tan = np.gradient(pts, axis=0); tan /= np.linalg.norm(tan, axis=1)[:, None]; nor = np.stack([-tan[:, 1], tan[:, 0]], 1)
        wmax = 8.4
        base = wmax * np.sin(np.pi * ts) ** 0.62
        jl = np.array([rnd.uniform(-1.8, 1.4) for _ in range(N)]); jr = np.array([rnd.uniform(-1.4, 1.8) for _ in range(N)])
        for i in range(0, N, rnd.randint(5, 9)): jl[i:i + 3] *= 2.1; jr[i:i + 2] *= 1.6            # bordas rasgadas
        wl = np.maximum(0.0, base + jl * (np.sin(np.pi * ts) > .15)); wr = np.maximum(0.0, base + jr * (np.sin(np.pi * ts) > .15))
        strokes.append((pts, nor, wl, wr, ts))
    anchors = []
    for k, (pts, nor, wl, wr, ts) in enumerate(strokes):         # pontos de onde o sangue escorre (borda de baixo)
        for t in (.42, .62, .8):
            i = int(t * (N - 1)) + rnd.randint(-3, 3); b = pts[i] - nor[i] * wl[i] * .5 + np.array([0, wl[i] * .6]); anchors.append((b, rnd.randint(14, 34), rnd.random() * .3))
    specks = []
    for _ in range(18):
        k = rnd.randrange(2); pts = strokes[k][0]; i = rnd.randrange(12, N - 12); a = rnd.uniform(0, 2 * math.pi); r = rnd.uniform(9, 24)
        specks.append((pts[i][0] + math.cos(a) * r, pts[i][1] + math.sin(a) * r + 6, rnd.choice((1, 1, 2, 2, 3)), rnd.random() * .5))
    noise = np.random.RandomState(5).rand(FS // 2, FS // 2).repeat(2, 0).repeat(2, 1)             # máscara de "desfazer em pixels" (blocos 2x2)
    def poly(d, pts, nor, wl, wr, i0, i1, grow, col):
        L = [(pts[i] - nor[i] * (wl[i] + grow if wl[i] + grow > 0 else 0)) for i in range(i0, i1)]; R = [(pts[i] + nor[i] * (wr[i] + grow if wr[i] + grow > 0 else 0)) for i in range(i1 - 1, i0 - 1, -1)]
        if len(L) >= 2: d.polygon([tuple(map(float, p)) for p in L + R], fill=PAL[col] + (255,))
    def frame(f):
        im = Image.new("RGBA", (FS, FS), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
        prog = [.16, .36, .58, .8, 1.0, 1.0][min(f, 5)] if f < 6 else 1.0
        for k, (pts, nor, wl, wr, ts) in enumerate(strokes):
            p = min(1.0, max(0.0, (prog - k * .06) / (1 - .12))) if f < 5 else 1.0
            i1 = int(p * N)
            if i1 < 3: continue
            glow = 1.4 + (1.2 if 4 <= f <= 6 else 0)
            poly(d, pts, nor, wl, wr, 0, i1, glow, "edge"); poly(d, pts, nor, wl, wr, 0, i1, 0, "flesh")
            poly(d, pts, nor, wl * .66, wr * .66, 0, i1, 0, "mid"); poly(d, pts, nor, wl * .4, wr * .4, 0, i1, 0, "dark"); poly(d, pts, nor, wl * .16, wr * .16, 0, i1, 0, "void")
            for i in range(0, i1 - 1):                                              # brilho nas bordas (esquerda clara, direita rosada)
                if wl[i] > 2.2 and (i // 4) % 5 != 3: pt = pts[i] - nor[i] * (wl[i] + .6); d.point((float(pt[0]), float(pt[1])), fill=PAL["hi"] + (255,))
                if wr[i] > 2.6 and i % 3 == 0: pt = pts[i] + nor[i] * (wr[i] + .4); d.point((float(pt[0]), float(pt[1])), fill=PAL["edge"] + (255,))
            if f < 5:                                                              # ponta do risco ainda "quente"
                for i in range(max(0, i1 - 7), i1): pt = pts[i]; d.ellipse([pt[0] - 1.5, pt[1] - 1.5, pt[0] + 1.5, pt[1] + 1.5], fill=PAL["hi"] + (255,))
        if f >= 5:                                                                 # respingos
            for (x, y, s, ph) in specks:
                if f >= 5 + int(ph * 6): d.rectangle([x, y, x + s - 1, y + s - 1], fill=PAL["blood" if s < 3 else "dark"] + (255,))
        if f >= 5:                                                                 # sangue: contas -> escorre -> gota se solta
            for (b, mx, ph) in anchors:
                g = max(0.0, min(1.0, (f - 5.0 - ph * 3) / 5.0)); ln = mx * g ** .85; x, y = int(b[0]), int(b[1])
                d.ellipse([x - 1.5, y - 1.5, x + 1.5, y + 1.5], fill=PAL["blood"] + (255,))
                if ln > 2:
                    stem = ln - (max(0, f - 9) * 3 if f >= 10 else 0)
                    if stem > 1: d.rectangle([x - 1, y, x, y + stem], fill=PAL["blood"] + (255,)); d.line([x - 1, y, x - 1, y + stem], fill=PAL["bhi"] + (255,))
                    hy = y + ln + (max(0, f - 9) * 7 if f >= 10 else 0)
                    d.ellipse([x - 2, hy - 2, x + 1, hy + 2], fill=PAL["blood"] + (255,)); d.point((x - 2, hy - 1), fill=PAL["bhi"] + (255,))
        a = np.array(im)
        if f >= 11:                                                                # desfaz em pixels
            thr = (f - 10) / 5.6; a[noise < thr] = 0
        a[a[..., 3] > 0, 3] = 255; return Image.fromarray(a)
    sheet = Image.new("RGBA", (FS * COLS, FS * ROWS), (0, 0, 0, 0))
    for f in range(16): sheet.paste(frame(f), ((f % COLS) * FS, (f // COLS) * FS))
    cols = {tuple(c[:3]) for c in np.array(sheet).reshape(-1, 4) if c[3]}; assert cols <= set(PAL.values()) and len(cols) <= 8, cols
    sheet.save(os.path.join(FX_DIR, "pounce_slash.png"))
    return sheet

# ======================================================================= PRÉVIAS (rasterizador de software simples, com a MESMA hierarquia do .bbmodel)
def rot(rx, ry, rz):
    rx, ry, rz = map(math.radians, (rx, ry, rz)); cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    X = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]); Y = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]); Z = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Z @ Y @ X
def render(bbs, variant, size=(420, 520), yaw=28, pitch=14, scale=9.0, pose=None, skin=(214, 170, 120), pounce_t=None, gate=True, extra=None, center=(0, 18, 0)):
    """variant 1/2: mostra grupos ears/tail com esse dígito. pose: {role: rx_deg} (braços etc.)"""
    W, H = size; col = np.zeros((H, W, 4), np.uint8); col[...] = (34, 28, 48, 255); zb = np.full((H, W), -1e9)
    cy, sy_, cp, sp = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)), math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    def proj(p):
        x, y, z = p[0] - center[0], p[1] - center[1], p[2] - center[2]
        x1, z1 = x * cy + z * sy_, -x * sy_ + z * cy; y1, z2 = y * cp - z1 * sp, y * sp + z1 * cp
        return np.array([W / 2 + x1 * scale, H / 2 + (20 if center[1] == 18 else 0) - y1 * scale, z2])
    def tri(P, UV, tex, tint, shade):
        xs, ys = P[:, 0], P[:, 1]; x0, x1, y0, y1 = int(max(0, xs.min())), int(min(W - 1, xs.max() + 1)), int(max(0, ys.min())), int(min(H - 1, ys.max() + 1))
        if x1 <= x0 or y1 <= y0: return
        gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
        d = (P[1, 1] - P[2, 1]) * (P[0, 0] - P[2, 0]) + (P[2, 0] - P[1, 0]) * (P[0, 1] - P[2, 1])
        if abs(d) < 1e-9: return
        a = ((P[1, 1] - P[2, 1]) * (gx - P[2, 0]) + (P[2, 0] - P[1, 0]) * (gy - P[2, 1])) / d
        b = ((P[2, 1] - P[0, 1]) * (gx - P[2, 0]) + (P[0, 0] - P[2, 0]) * (gy - P[2, 1])) / d; c = 1 - a - b
        m = (a >= -1e-4) & (b >= -1e-4) & (c >= -1e-4)
        if not m.any(): return
        z = a * P[0, 2] + b * P[1, 2] + c * P[2, 2]; u = a * UV[0, 0] + b * UV[1, 0] + c * UV[2, 0]; v = a * UV[0, 1] + b * UV[1, 1] + c * UV[2, 1]
        if tex is None: t = np.zeros(m.shape + (4,), np.float32); t[...] = (*tint, 255)
        else:
            th, tw = tex.shape[:2]; t = tex[np.clip(v.astype(int), 0, th - 1), np.clip(u.astype(int), 0, tw - 1)].astype(np.float32)
            if tint: t[..., :3] *= np.array(tint) / 255.0
        ok = m & (z > zb[y0:y1 + 1, x0:x1 + 1]) & (t[..., 3] > 128)
        sub = col[y0:y1 + 1, x0:x1 + 1]; zs = zb[y0:y1 + 1, x0:x1 + 1]
        sub[ok, :3] = np.clip(t[ok, :3] * shade, 0, 255).astype(np.uint8); zs[ok] = z[ok]
    def box(frm, to, M, tex, uvs, tint, rot_o=None):
        x0, y0, z0 = frm; x1, y1, z1 = to
        V = {"n": [(x0, y1, z0), (x1, y1, z0), (x1, y0, z0), (x0, y0, z0)], "s": [(x1, y1, z1), (x0, y1, z1), (x0, y0, z1), (x1, y0, z1)],
             "e": [(x0, y1, z1), (x0, y1, z0), (x0, y0, z0), (x0, y0, z1)], "w": [(x1, y1, z0), (x1, y1, z1), (x1, y0, z1), (x1, y0, z0)],
             "u": [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], "d": [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)]}
        names = {"n": "north", "s": "south", "e": "east", "w": "west", "u": "up", "d": "down"}; sh = {"n": .95, "s": .8, "e": .75, "w": .85, "u": 1.0, "d": .6}
        for k, vs in V.items():
            P = np.array([proj(M(np.array(v, float))) for v in vs])
            if tex is not None:
                fu = uvs[names[k]]; u1, v1, u2, v2 = fu["uv"] if isinstance(fu, dict) else fu; UV = np.array([[u1, v1], [u2, v1], [u2, v2], [u1, v2]], float)
            else: UV = np.zeros((4, 2))
            tri(P[[0, 1, 2]], UV[[0, 1, 2]], tex, tint, sh[k]); tri(P[[0, 2, 3]], UV[[0, 2, 3]], tex, tint, sh[k])
    # jogador "genérico" (o jogador real usa a própria skin; aqui só para dar escala)
    ID = lambda p: p
    def Rot(o, R): o = np.array(o, float); return lambda p: R @ (p - o) + o
    comp = lambda *fs: (lambda p: __import__("functools").reduce(lambda a, f: f(a), reversed(fs), p))
    pose = pose or {}
    arm_r = comp(*([Rot((-5, 22, 0), rot(pose.get("arm", 0), 0, 0))] if pose.get("arm") else [ID]))
    arm_l = comp(*([Rot((5, 22, 0), rot(pose.get("arm", 0), 0, 0))] if pose.get("arm") else [ID]))
    body_m = comp(*([Rot((0, 24, 0), rot(pose.get("body", 0), 0, 0))] if pose.get("body") else [ID]))
    S = lambda c, k: tuple(int(x * k) for x in c)
    only = pose.get("only_arm")
    for frm, to, M, c in (((-8, 12, -2), (-4, 24, 2), arm_r, skin),) if only else (((-4, 24, -2), (4, 36 - 4, 2), body_m, S(skin, .55)), ((-4, 12, -2), (4, 24, 2), body_m, S((70, 90, 160), 1)), ((-8, 12, -2), (-4, 24, 2), arm_r, skin), ((4, 12, -2), (8, 24, 2), arm_l, skin),
                          ((-4, 0, -2), (0, 12, 2), ID, (60, 60, 80)), ((0, 0, -2), (4, 12, 2), ID, (60, 60, 80))):
        box(frm, to, M, None, None, c)
    if not only: box((-4, 24, -4), (4, 32, 4), comp(body_m, Rot((0, 24, 0), rot(pose.get("head", 0), 0, 0))), None, None, skin)
    for bb, img in bbs:
        tex = np.array(img.convert("RGBA")); gmap = {g["uuid"]: g for g in bb.groups}
        def walk(node, M, vis=True):
            g = gmap[node["uuid"]]; nm = g["name"]
            if pose.get('only_arm') and nm == 'left_arm': return
            if gate and ((nm.startswith("ears") or nm.startswith("tail")) and len(nm) > 4 and nm[4].isdigit() and int(nm[4]) != variant): return
            o = np.array(g["origin"], float); R = rot(*g["rotation"])
            if nm in ("right_arm", "left_arm") : base = arm_r if nm == "right_arm" else arm_l
            elif nm.startswith("ears2_cuff_arm"): base = arm_r if nm.endswith("right") else arm_l
            elif nm == "head" or nm.startswith("ears"): base = comp(body_m, Rot((0, 24, 0), rot(pose.get("head", 0), 0, 0)))
            elif nm.startswith("tail"): base = body_m
            elif nm.startswith("claws") or nm[:5] in ("claw_",): base = M
            else: base = M
            if nm == "head" or nm.startswith("tail") or nm.startswith("ears2_collar"): pass
            cur = M
            if nm in ("right_arm", "left_arm") or nm.startswith("ears2_cuff") or nm == "head": cur = base
            elif nm.startswith("tail") and M is ID: cur = base
            # animação do pounce (escala/rotação das garras)
            extraM = ID
            if pounce_t is not None and nm.startswith(("claws_", "clawg_")):
                an = bb.anims[0]["animators"]; a = next(v for v in an.values() if v["name"] == nm)
                def sample(ch, t, default):
                    ks = sorted([(k["time"], k["data_points"][0]) for k in a["keyframes"] if k["channel"] == ch], key=lambda z: z[0])
                    if not ks: return default
                    if t <= ks[0][0]: p = ks[0][1]; return (p["x"], p["y"], p["z"])
                    for (t0, p0), (t1, p1) in zip(ks, ks[1:]):
                        if t0 <= t <= t1: f = (t - t0) / (t1 - t0 or 1); return tuple(p0[c] + (p1[c] - p0[c]) * f for c in "xyz")
                    p = ks[-1][1]; return (p["x"], p["y"], p["z"])
                sc = sample("scale", pounce_t, (1, 1, 1)); rr = sample("rotation", pounce_t, (0, 0, 0))
                extraM = lambda p, o=o, sc=sc, rr=rr: rot(*rr) @ ((p - o) * np.array(sc)) + o
            GM = comp(cur, (lambda p, o=o, R=R: R @ (p - o) + o), extraM)
            Mg = lambda p, GM=GM: GM(p)
            for ch in node["children"]:
                if isinstance(ch, dict): walk(ch, Mg)
                else:
                    e = next(x for x in bb.elements if x["uuid"] == ch)
                    Mc = (lambda p, Mg=Mg, e=e: Mg(rot(*e["rotation"]) @ (p - np.array(e["origin"], float)) + np.array(e["origin"], float)))
                    tint = None
                    if e["name"].startswith("fur_"): tint = skin if extra is None else extra
                    box(e["from"], e["to"], Mc, tex, e["faces"], tint)
        for n in bb.outliner: walk(n, ID)
    return Image.fromarray(col).convert("RGB")

def previews(body, claws, sheet):
    (bbb, ib), (bbc, ic) = body, claws
    # variações felinas: 3 vistas cada
    tiles = []
    for v in (1, 2):
        for yaw, pitch in ((25, 12), (155, 12), (95, 8)):
            tiles.append(render([(bbb, ib)], v, yaw=yaw, pitch=pitch, scale=9.5, skin=(236, 190, 120), extra=(236, 190, 120)))
    W, H = tiles[0].size; out = Image.new("RGB", (W * 3, H * 2))
    for i, t in enumerate(tiles): out.paste(t, ((i % 3) * W, (i // 3) * H))
    out.save(os.path.join(PREV, "feline_variants_gato_lince.png"))
    # garras: ampliação da textura + render do braço em pose de bote em vários instantes
    big = ic.resize((ic.width * 4, ic.height * 4), Image.NEAREST); bg = Image.new("RGBA", big.size, (40, 34, 56, 255)); bg.alpha_composite(big); bg.convert("RGB").save(os.path.join(PREV, "garras_textura_ampliada.png"))
    tl = [render([(bbc, ic)], 1, size=(330, 330), yaw=-65, pitch=8, scale=26, pose={"arm": 135, "only_arm": 1}, pounce_t=t, gate=False, center=(-6, 27, -6.5)) for t in (0.0, 0.1, 0.25, 0.45, 0.72, 0.86)]
    w, h = tl[0].size; g = Image.new("RGB", (w * 3, h * 2))
    for i, t in enumerate(tl): g.paste(t, ((i % 3) * w, (i // 3) * h))
    g.save(os.path.join(PREV, "garras_animacao_bote.png"))
    # spritesheet
    bgs = Image.new("RGBA", (sheet.width * 2, sheet.height * 2), (58, 46, 64, 255)); s2 = sheet.resize((sheet.width * 2, sheet.height * 2), Image.NEAREST); bgs.alpha_composite(s2)
    dr = ImageDraw.Draw(bgs)
    for i in range(16): x, y = (i % COLS) * FS * 2, (i // COLS) * FS * 2; dr.rectangle([x, y, x + FS * 2 - 1, y + FS * 2 - 1], outline=(110, 90, 130, 255)); dr.text((x + 4, y + 3), str(i), fill=(255, 255, 255, 255))
    bgs.convert("RGB").save(os.path.join(PREV, "corte_spritesheet_ampliada.png"))

if __name__ == "__main__":
    claws = build_claws(); sheet = build_slash(); print("ok (garras + corte). Feline.bbmodel NÃO é gerado: é o modelo do autor (orelhas/rabos). build_body() é só um exemplo alternativo.")
