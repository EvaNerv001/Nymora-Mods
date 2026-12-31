#!/usr/bin/env python3
"""Clipes das interacoes NOVAS do Diabrete ORIGINAL (menu radial, tecla V), em unholy_summon.bbmodel. Nao mexe nos clipes existentes (so troca o proprio clipe se rodar de novo).
  challenge (2,4 s)  DESAFIAR: agacha em postura de combate, punhos em guarda, asas abertas, mandibula rosnando, cauda chicoteando, chama o jogador ("venha") e relaxa.
  cheer     (2,6 s)  COMEMORAR JUNTOS: braços para cima, dois pulinhos (0,45 s e 1,25 s), asas batendo, cauda balançando, cabeça para cima rindo.
Graus. Uso: python3 animar_imp_original_extras.py"""
import json, math, os, uuid
D = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
def kf(ch, t, v, ip="catmullrom"): return {"channel": ch, "uuid": str(uuid.uuid4()), "time": round(t, 3), "interpolation": ip, "data_points": [{"x": v[0], "y": v[1], "z": v[2]}]}
def osc(f, t0, t1, step=0.05): n = int(round((t1 - t0) / step)); return [(round(t0 + i * step, 3), f(t0 + i * step)) for i in range(n + 1)]
def env(t, a, b, fi=0.3, fo=0.35): return max(0.0, min(1.0, (t - a) / fi, (b - t) / fo))
def mirror(keys): return [(t, (v[0], -v[1], -v[2])) for t, v in keys]
def challenge():
    L = 2.4; c = {}; E = lambda t: env(t, 0.0, L, 0.35, 0.4); w = 2 * math.pi * 1.4
    c["body"] = {"rotation": osc(lambda t: (E(t) * (-14 + 2.5 * math.sin(w * 4 * t)), 0, E(t) * 3 * math.sin(w * 2 * t)), 0, L)}                     # inclina para a frente e balança como um lutador
    c["head"] = {"rotation": osc(lambda t: (E(t) * (-10 + 3 * math.sin(w * 4 * t)), E(t) * 6 * math.sin(w * t), 0), 0, L)}
    c["jaw"] = {"rotation": osc(lambda t: (-E(t) * (28 + 8 * math.sin(w * 6 * t)) * (1 if 0.3 < t < 1.3 or 1.9 < t < 2.2 else 0.35), 0, 0), 0, L)}     # rosnado
    beck = lambda t: env(t, 1.3, 1.95, 0.12, 0.12) * math.sin((t - 1.3) * 2 * math.pi * 2.2)                                                           # chama com a mão ("venha")
    c["right_arm"] = {"rotation": osc(lambda t: (E(t) * 92 - 6 * beck(t), 0, -E(t) * 10), 0, L)}; c["right_forearm"] = {"rotation": osc(lambda t: (E(t) * (70 + 30 * beck(t)), 0, 0), 0, L)}
    c["left_arm"] = {"rotation": osc(lambda t: (E(t) * 84 + 2 * math.sin(w * 4 * t), 0, E(t) * 10), 0, L)}; c["left_forearm"] = {"rotation": osc(lambda t: (E(t) * 78, 0, 0), 0, L)}
    rw = osc(lambda t: (0, 0, -E(t) * (36 + 8 * math.sin(w * 3 * t))), 0, L); c["right_wing"] = {"rotation": rw}; c["left_wing"] = {"rotation": mirror(rw)}
    ta = osc(lambda t: (-E(t) * 16, E(t) * 24 * math.sin(w * 3 * t), 0), 0, L)
    c["imp_tail_a"] = {"rotation": ta}; c["imp_tail_b"] = {"rotation": [(t + .06, tuple(x * .9 for x in v)) for t, v in ta if t + .06 <= L]}; c["imp_tail_c"] = {"rotation": [(t + .12, tuple(x * .9 for x in v)) for t, v in ta if t + .12 <= L]}
    c["right_leg"] = {"rotation": osc(lambda t: (E(t) * 10, 0, 0), 0, L)}; c["left_leg"] = {"rotation": osc(lambda t: (-E(t) * 12, 0, 0), 0, L)}                  # base aberta, uma perna atrás
    c["imp"] = {"position": osc(lambda t: (0, -E(t) * (0.9 + 0.15 * math.sin(w * 4 * t)), 0), 0, L)}                                                      # agachado
    return L, c
def cheer():
    L = 2.6; c = {}; E = lambda t: env(t, 0.0, L, 0.3, 0.4); w = 2 * math.pi * 3.0
    hop = lambda t: max(0.0, math.sin(math.pi * (t - 0.4) / 0.45)) if 0.4 <= t <= 0.85 else max(0.0, math.sin(math.pi * (t - 1.2) / 0.45)) if 1.2 <= t <= 1.65 else 0.0
    c["imp"] = {"position": osc(lambda t: (0, 2.2 * hop(t) - E(t) * 0.0 + (-0.8 * max(0.0, math.sin(math.pi * (t - 0.1) / 0.3)) if 0.1 <= t <= 0.4 else 0.0), 0), 0, L, 0.05)}   # agacha e salta duas vezes
    c["body"] = {"rotation": osc(lambda t: (E(t) * (5 + 4 * hop(t)), 0, E(t) * 4 * math.sin(w * t * 0.5)), 0, L)}
    c["head"] = {"rotation": osc(lambda t: (E(t) * (14 + 5 * math.sin(w * t)), 0, E(t) * 5 * math.sin(w * t * 0.5)), 0, L)}
    c["jaw"] = {"rotation": osc(lambda t: (-E(t) * (14 + 14 * math.sin(w * t + 1)), 0, 0), 0, L)}                                                          # ri/grita de alegria
    c["right_arm"] = {"rotation": osc(lambda t: (E(t) * (150 + 8 * math.sin(w * t)), 0, -E(t) * (14 + 6 * math.sin(w * t))), 0, L)}; c["left_arm"] = {"rotation": osc(lambda t: (E(t) * (150 + 8 * math.sin(w * t + 1.3)), 0, E(t) * (14 + 6 * math.sin(w * t + 1.3))), 0, L)}
    c["right_forearm"] = {"rotation": osc(lambda t: (E(t) * (22 + 10 * math.sin(w * t)), 0, 0), 0, L)}; c["left_forearm"] = {"rotation": osc(lambda t: (E(t) * (22 + 10 * math.sin(w * t + 1.3)), 0, 0), 0, L)}
    rw = osc(lambda t: (0, 0, -E(t) * (18 + 26 * math.sin(w * 1.6 * t))), 0, L); c["right_wing"] = {"rotation": rw}; c["left_wing"] = {"rotation": mirror(rw)}
    ta = osc(lambda t: (-E(t) * 10, E(t) * 26 * math.sin(w * 0.8 * t), 0), 0, L)
    c["imp_tail_a"] = {"rotation": ta}; c["imp_tail_b"] = {"rotation": [(t + .07, tuple(x * .9 for x in v)) for t, v in ta if t + .07 <= L]}; c["imp_tail_c"] = {"rotation": [(t + .14, tuple(x * .9 for x in v)) for t, v in ta if t + .14 <= L]}
    c["right_leg"] = {"rotation": osc(lambda t: (-18 * hop(t), 0, 0), 0, L)}; c["left_leg"] = {"rotation": osc(lambda t: (-18 * hop(t), 0, 0), 0, L)}              # pernas encolhem no salto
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
for n, s in (("challenge", challenge()), ("cheer", cheer())): inject(os.path.join(D, "unholy_summon.bbmodel"), n, s)
