#!/usr/bin/env python3
"""Gera modelos_bbmodel/oni/Oni_Skill_Mask.bbmodel: a máscara NA MÃO (grupo preso ao braço direito) da habilidade Máscara Oni.
Pega as malhas da máscara de rosto de oni.bbmodel (grupo maskon_1). Rode depois de mexer na máscara:  python3 modelos_bbmodel/oni/scripts/gerar_mascara_mao.py"""
import json, uuid, copy, os
import numpy as np
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
LEN = 3.4
nu = lambda: str(uuid.uuid4())
src = json.load(open(os.path.join(R, "oni.bbmodel")))
gr = {g["uuid"]: g for g in src["groups"]}; els = {e["uuid"]: e for e in src["elements"]}
def find(o, name):
    for c in o:
        if isinstance(c, dict):
            if gr[c["uuid"]]["name"] == name: return c
            r = find(c["children"], name)
            if r: return r
mk = find(src["outliner"], "maskon_1")
C = np.array([0, 28, -4.2]); H = np.array([-6.0, 9.0, 0.0])        # centro da máscara no rosto / centro dela na mão (ponta do braço)
def tf(p): q = p - C; return np.array([-q[0], -q[2], -q[1]]) + H     # rosto da máscara (-Z) passa a olhar para o ombro (+Y); o "cima" dela vira a frente do braço
elements = []; ids = []
for u in mk["children"]:
    e = copy.deepcopy(els[u]); e["uuid"] = nu(); e["name"] = e["name"].replace("oni_", "held_")
    org = np.array(e["origin"], float)
    e["vertices"] = {k: [round(float(x), 4) for x in tf(np.array(v, float) + org)] for k, v in e["vertices"].items()}
    e["origin"] = [0, 0, 0]
    elements.append(e); ids.append(e["uuid"])
groups = []
def group(name, origin):
    g = {"name": name, "origin": list(map(float, origin)), "rotation": [0, 0, 0], "color": 0, "uuid": nu(), "export": True, "isOpen": True, "locked": False, "visibility": True, "autouv": 0}
    groups.append(g); return g
arm = group("right_arm", (-5, 22, 0)); held = group("held_mask", H)
def hermite(keys, x):
    t = [k[0] for k in keys]; v = [k[1] for k in keys]; n = len(t)
    if x <= t[0]: return v[0]
    if x >= t[-1]: return v[-1]
    i = 0
    while i < n - 2 and t[i + 1] <= x: i += 1
    def sl(j):
        if j <= 0: return (v[1] - v[0]) / (t[1] - t[0])
        if j >= n - 1: return (v[-1] - v[-2]) / (t[-1] - t[-2])
        return (v[j + 1] - v[j - 1]) / (t[j + 1] - t[j - 1])
    h = t[i + 1] - t[i]; u = (x - t[i]) / h; u2, u3 = u * u, u * u * u
    return (2*u3-3*u2+1)*v[i] + (u3-2*u2+u)*h*sl(i) + (-2*u3+3*u2)*v[i+1] + (u3-u2)*h*sl(i+1)
# escala da máscara na mão: nasce com "pop" no puxão (0,38 s), cresce até o tamanho cheio na apresentação, pulsa na tensão e some ao encaixar no rosto (1,62 s)
S = [(0, 0), (0.34, 0), (0.40, 0.72), (0.46, 0.60), (0.70, 0.64), (1.00, 1.00), (1.10, 1.00), (1.18, 1.08), (1.30, 1.00), (1.55, 1.00), (1.62, 0.92), (1.66, 0), (LEN, 0)]
kfs = []
for n in range(int(LEN * 50) + 1):
    t = round(n / 50, 4); v = max(0.0, hermite(S, t))
    kfs.append({"channel": "scale", "data_points": [{"x": round(v, 4), "y": round(v, 4), "z": round(v, 4)}], "uuid": nu(), "time": t, "color": -1, "interpolation": "linear"})
anim = {"uuid": nu(), "name": "donmask", "loop": "once", "override": False, "length": LEN, "snapping": 24, "selected": True, "anim_time_update": "", "blend_weight": "", "start_delay": "", "loop_delay": "",
        "animators": {held["uuid"]: {"name": "held_mask", "type": "bone", "keyframes": kfs}}}
outliner = [{"uuid": arm["uuid"], "isOpen": True, "children": [{"uuid": held["uuid"], "isOpen": True, "children": ids}]}]
t0 = copy.deepcopy(src["textures"][0]); t0["id"] = "0"
out = {"meta": {"format_version": "5.0", "model_format": "free", "box_uv": False}, "name": "Oni_Skill_Mask", "model_identifier": "", "visible_box": [1, 1, 0],
       "resolution": {"width": 64, "height": 64}, "elements": elements, "groups": groups, "outliner": outliner, "textures": [t0], "animations": [anim]}
json.dump(out, open(os.path.join(R, "Oni_Skill_Mask.bbmodel"), "w"), separators=(",", ":"))
print("ok", len(elements), "malhas")
