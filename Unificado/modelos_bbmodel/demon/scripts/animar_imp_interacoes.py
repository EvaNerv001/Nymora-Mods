#!/usr/bin/env python3
"""Clipes das INTERAÇÕES (tecla V) dos diabretes. Não mexe nos clipes existentes (só troca o próprio clipe se rodar de novo).
  bump  (2,0 s)  ORIGINAL  cumprimento de toque (soquinho): ergue o punho, encosta no do jogador no 0,85 s, comemora (pulinho, asas, rabo)  -> unholy_summon, _2, _3
  laugh (3,0 s)  SHADOW    risada compartilhada: cabeça jogada para trás, mandíbula abrindo e fechando, ombros/asas tremendo, mãos na barriga, rabo chicoteando -> unholy_summon_shadow, _2, _3
Graus; ossos pelos nomes do modelo (imp, body, head, jaw, right_arm...).  Uso: python3 animar_imp_interacoes.py"""
import json, math, os, uuid
D = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
def kf(ch, t, v): return {"channel": ch, "uuid": str(uuid.uuid4()), "time": round(t, 3), "interpolation": "catmullrom", "data_points": [{"x": v[0], "y": v[1], "z": v[2]}]}
def osc(f, length, step=0.05):
    return [(round(i * step, 3), f(i * step)) for i in range(int(round(length / step)) + 1)]
def env(t, length, a=0.3, b=0.4): return max(0.0, min(1.0, t / a, (length - t) / b))
def mirror(keys, sx=-1): return [(t, (v[0], -v[1], sx * v[2])) for t, v in keys]
def lag(keys, dt, k=1.0): return [(t + dt, tuple(x * k for x in v)) for t, v in keys if t + dt <= keys[-1][0]]

# ---------- ORIGINAL: cumprimento de toque ----------
def bump():
    L = 2.0; c = {}
    c["body"] = {"rotation": [(0, (0, 0, 0)), (.35, (6, 0, 0)), (.75, (-12, 0, 0)), (.85, (-20, 0, 0)), (1.05, (-8, 0, 0)), (1.5, (2, 0, 0)), (2, (0, 0, 0))]}
    c["head"] = {"rotation": [(0, (0, 0, 0)), (.35, (10, -8, 0)), (.75, (8, 0, 0)), (.85, (4, 0, 0)), (1.0, (14, 0, 6)), (1.35, (10, 0, -6)), (1.7, (4, 0, 0)), (2, (0, 0, 0))]}
    c["jaw"] = {"rotation": [(0, (0, 0, 0)), (.8, (0, 0, 0)), (1.0, (-30, 0, 0)), (1.3, (-10, 0, 0)), (1.5, (-26, 0, 0)), (1.8, (0, 0, 0)), (2, (0, 0, 0))]}
    c["right_arm"] = {"rotation": [(0, (8, 0, 0)), (.35, (40, 0, -8)), (.75, (88, 0, -12)), (.85, (102, 0, -12)), (.95, (92, 0, -12)), (1.35, (60, 0, -8)), (1.75, (18, 0, 0)), (2, (8, 0, 0))]}
    c["right_forearm"] = {"rotation": [(0, (0, 0, 0)), (.35, (35, 0, 0)), (.75, (18, 0, 0)), (.85, (6, 0, 0)), (.95, (14, 0, 0)), (1.4, (30, 0, 0)), (1.8, (5, 0, 0)), (2, (0, 0, 0))]}
    c["left_arm"] = {"rotation": [(0, (0, 0, 0)), (.5, (-14, 0, 12)), (1.0, (-8, 0, 12)), (1.4, (30, 0, 8)), (1.8, (0, 0, 0)), (2, (0, 0, 0))]}
    c["left_forearm"] = {"rotation": [(0, (0, 0, 0)), (.5, (10, 0, 0)), (1.4, (40, 0, 0)), (1.8, (0, 0, 0)), (2, (0, 0, 0))]}
    rw = [(0, (0, 0, 0)), (.6, (0, 0, -10)), (.85, (0, 0, -34)), (1.2, (0, 0, 12)), (1.5, (0, 0, -14)), (1.8, (0, 0, 0)), (2, (0, 0, 0))]
    c["right_wing"] = {"rotation": rw}; c["left_wing"] = {"rotation": mirror(rw)}
    ta = [(0, (0, 0, 0)), (.4, (0, 14, 0)), (.8, (0, -14, 0)), (1.0, (-10, 22, 0)), (1.3, (-10, -22, 0)), (1.6, (-6, 14, 0)), (2, (0, 0, 0))]
    c["imp_tail_a"] = {"rotation": ta}; c["imp_tail_b"] = {"rotation": lag(ta, .08, .9)}; c["imp_tail_c"] = {"rotation": lag(ta, .16, .9)}; c["imp_tail_d"] = {"rotation": lag(ta, .24, .9)}
    c["right_leg"] = {"rotation": [(0, (0, 0, 0)), (.7, (-6, 0, 0)), (.9, (-14, 0, 0)), (1.2, (4, 0, 0)), (2, (0, 0, 0))]}
    c["left_leg"] = {"rotation": [(0, (0, 0, 0)), (.7, (8, 0, 0)), (1.0, (10, 0, 0)), (1.3, (0, 0, 0)), (2, (0, 0, 0))]}
    c["imp"] = {"position": [(0, (0, 0, 0)), (.9, (0, 0, 0)), (1.05, (0, 1.4, 0)), (1.2, (0, 0, 0)), (1.4, (0, 1.0, 0)), (1.55, (0, 0, 0)), (2, (0, 0, 0))]}
    return L, c

# ---------- SHADOW: risada compartilhada ----------
def laugh():
    L = 3.0; c = {}; w = 2 * math.pi * 5           # 5 "ha" por segundo
    E = lambda t: env(t, L)
    c["head"] = {"rotation": osc(lambda t: (E(t) * (16 + 7 * math.sin(w * t)), 0, E(t) * 5 * math.sin(w * t * .5)), L)}
    c["jaw"] = {"rotation": osc(lambda t: (-E(t) * (24 + 12 * math.sin(w * t + 1.2)), 0, 0), L)}
    c["body"] = {"rotation": osc(lambda t: (E(t) * (8 + 4 * math.sin(w * t + .6)), 0, E(t) * 3 * math.sin(w * t * .5)), L)}
    for side, sg in (("right", 1), ("left", -1)):
        c[side + "_arm"] = {"rotation": osc(lambda t, sg=sg: (E(t) * (32 + 5 * math.sin(w * t + 1.5)), 0, sg * E(t) * 6), L)}
        c[side + "_forearm"] = {"rotation": osc(lambda t: (E(t) * (55 + 6 * math.sin(w * t + 2.0)), 0, 0), L)}
        c[side + "_wing"] = {"rotation": osc(lambda t, sg=sg: (0, 0, -sg * E(t) * (10 + 14 * math.sin(w * t + .3))), L)}
        c[side + "_leg"] = {"rotation": osc(lambda t, sg=sg: (E(t) * 6 * math.sin(w * t * .5 + (0 if sg > 0 else math.pi)), 0, 0), L)}
    for i, n in enumerate(("imp_tail_a", "imp_tail_b", "imp_tail_c", "imp_tail_d")):
        c[n] = {"rotation": osc(lambda t, i=i: (-E(t) * 6, E(t) * 22 * math.sin(w * t * .5 - i * .5), 0), L)}
    c["imp"] = {"position": osc(lambda t: (0, E(t) * 0.5 * (1 + math.sin(w * t * 2 - 1)), 0), L)}
    return L, c

def inject(fn, name, spec):
    d = json.load(open(fn, encoding="utf-8")); L, bones = spec; G = {}
    def walk(n):
        if isinstance(n, dict): G[n["name"]] = n["uuid"]; [walk(c) for c in n.get("children", [])]
    [walk(n) for n in d["outliner"]]
    d["animations"] = [a for a in d["animations"] if a["name"] != name]; an = {}
    for b, ch in bones.items():
        if b not in G: continue
        keys = []
        for chan, pts in ch.items(): keys += [kf(chan, t, v) for t, v in pts]
        an[G[b]] = {"name": b, "type": "bone", "keyframes": keys}
    d["animations"].append({"uuid": str(uuid.uuid4()), "name": name, "length": L, "loop": "once", "override": False, "animators": an, "anim_time_update": "", "blend_weight": "", "start_delay": "", "loop_delay": ""})
    json.dump(d, open(fn, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":")); print(os.path.basename(fn), name, len(an), "ossos")
for f in ("unholy_summon", "unholy_summon_2", "unholy_summon_3"): inject(os.path.join(D, f + ".bbmodel"), "bump", bump())
for f in ("unholy_summon_shadow", "unholy_summon_shadow_2", "unholy_summon_shadow_3"): inject(os.path.join(D, f + ".bbmodel"), "laugh", laugh())
