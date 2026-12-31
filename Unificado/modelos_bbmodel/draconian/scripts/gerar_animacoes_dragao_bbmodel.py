#!/usr/bin/env python3
"""Converte as animações do Draconato que hoje estão no código (DragonMotion.java: scales() e breath()) em um .bbmodel editável no Blockbench:
modelos_bbmodel/draconian/Draconian_Skill_Animations.bbmodel  (esqueleto do jogador + 2 animações: dragon_scales 2,4 s e dragon_breath 3,4 s).
Conversão usada pelo próprio mod (BbModel.java, linha ~160): rotação BB = (-xRot, +yRot, -zRot) em graus; posição BB = (dx, -dy, dz).
O nome tem "skill" de propósito: o mod trata como modelo de efeito e NÃO o usa como corpo da raça. Uso: python3 modelos_bbmodel/draconian/scripts/gerar_animacoes_dragao_bbmodel.py"""
import json, math, os, uuid

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "..", "..", "tools", "fontes", "draconian", "Draconian_Poses_Reference.bbmodel")   # (só referência para editar as POSES no Blockbench; o Draconian_Skill_Animations.bbmodel do mod agora é o das ESCAMAS 3D: tools/gen_dragon_assets.py)
def uid(): return str(uuid.uuid4())
def smooth(x): x = max(0.0, min(1.0, x)); return x * x * (3 - 2 * x)

class Curve:   # igual a MaskMotion.Curve (Hermite por chaves)
    def __init__(self, *tv): self.t = list(tv[0::2]); self.v = list(tv[1::2])
    def sl(self, i):
        t, v, n = self.t, self.v, len(self.t)
        if i <= 0: return (v[1] - v[0]) / (t[1] - t[0])
        if i >= n - 1: return (v[n-1] - v[n-2]) / (t[n-1] - t[n-2])
        return (v[i+1] - v[i-1]) / (t[i+1] - t[i-1])
    def at(self, x):
        t, v, n = self.t, self.v, len(self.t)
        if x <= t[0]: return v[0]
        if x >= t[-1]: return v[-1]
        i = 0
        while i < n - 2 and t[i+1] <= x: i += 1
        h = t[i+1] - t[i]; u = (x - t[i]) / h; u2 = u*u; u3 = u2*u
        return (2*u3 - 3*u2 + 1)*v[i] + (u3 - 2*u2 + u)*h*self.sl(i) + (-2*u3 + 3*u2)*v[i+1] + (u3 - u2)*h*self.sl(i+1)

E = 3.40; GROW = 2.4          # BreathState.LEN / ScaleState.GROW_LEN
BX = Curve(0,0,.30,-.14,.55,-.28,.90,-.32,1.20,-.40,1.32,-.10,1.40,.38,1.55,.46,2.00,.42,2.60,.30,3.00,.10,E,0)
BY = Curve(0,0,.30,.08,.55,.14,.90,.10,1.20,.36,1.32,-.30,1.40,0,2.00,.06,2.60,.03,E,0)
HX = Curve(0,0,.30,-.30,.55,-.52,.90,-.55,1.20,-.58,1.32,-.15,1.40,.06,2.00,.06,2.60,.04,3.00,.01,E,0)
HY = Curve(0,0,.30,.10,.55,.18,.90,.12,1.20,.40,1.32,-.30,1.40,0,E,0)
AX = Curve(0,0,.30,-.80,.55,-1.15,.90,-1.30,1.20,-1.35,1.32,-.20,1.40,.30,1.55,.45,2.00,.40,2.60,.30,3.00,.08,E,0)
AY = Curve(0,0,.30,-.20,.55,-.50,.90,-.55,1.20,-.55,1.32,.20,1.40,.35,2.00,.30,2.60,.20,3.00,.05,E,0)
AZ = Curve(0,0,.30,.10,.55,.15,.90,.15,1.20,.15,1.32,.90,1.40,1.10,1.55,1.15,2.00,1.10,2.60,.90,3.00,.30,E,0)
SDZ = Curve(0,0,.30,.5,.55,1.4,.90,1.8,1.20,2.0,1.32,.5,1.40,0,E,0)
LGX = Curve(0,0,.30,0,.55,-.12,.90,-.15,1.20,-.18,1.32,-.10,1.40,-.35,2.00,-.40,2.60,-.22,3.00,-.05,E,0)
LGZ = Curve(0,0,.30,.12,.55,.25,.90,.28,1.20,.30,1.32,.30,1.40,.34,2.00,.34,2.60,.20,3.00,.05,E,0)

BONES = ["body", "head", "right_arm", "left_arm", "right_leg", "left_leg"]
def pose_breath(s):
    """-> {osso: (xRot, yRot, zRot, dx, dy, dz)} no espaço do ModelPart (y para baixo), partindo da pose parada."""
    w = smooth(s / 0.15) * smooth((E - s) / 0.40)
    a, lgx, lgz, sdz = BX.at(s), LGX.at(s), LGZ.at(s), SDZ.at(s) * w
    drop = 12 * (1 - math.cos(lgz * w) * math.cos(lgx * w)); up = drop + 12 * (1 - math.cos(a))
    armpos = (0, up - sdz / 3.5, sdz)
    return {
        "body": (a, BY.at(s) * w, 0, 0, up, 0), "head": (HX.at(s) * w, HY.at(s) * w, 0, 0, up, 0),
        "right_arm": (AX.at(s) * w, AY.at(s) * w, AZ.at(s) * w, *armpos), "left_arm": (AX.at(s) * w, -AY.at(s) * w, -AZ.at(s) * w, *armpos),
        "right_leg": (lgx * w, 0, lgz * w, 0, drop, 10 * math.sin(a)), "left_leg": (lgx * w, 0, -lgz * w, 0, drop, 10 * math.sin(a))}
SBX = Curve(0,0,.25,.10,.55,.16,.90,.18,1.15,-.10,1.35,-.30,1.70,-.10,GROW,0)
SHX = Curve(0,0,.55,.18,.90,.20,1.15,-.10,1.35,-.38,1.70,-.12,GROW,0)
SAX = Curve(0,0,.25,-.60,.55,-1.15,.90,-1.20,1.15,-.30,1.35,.25,1.70,.12,GROW,0)
SAY = Curve(0,0,.25,-.50,.55,-1.00,.90,-1.05,1.15,-.20,1.35,.25,1.70,.10,GROW,0)
SAZ = Curve(0,0,.55,.05,.90,.05,1.15,.50,1.35,1.15,1.70,.50,GROW,0)
SSZ = Curve(0,0,.90,0,1.35,1.5,1.80,.4,GROW,0)
def pose_scales(s):
    """Armadura de Escamas NOVA ("Despertar das Escamas"): cruza os braços, explode abrindo o peito, relaxa (igual a DragonMotion.scales)."""
    w = smooth(s / 0.2) * smooth((GROW - s) / 0.5); sdz = SSZ.at(s) * w; z = (0, 0, 0, 0, 0, 0)
    armpos = (0, -sdz / 3.5, sdz)
    return {"body": (SBX.at(s) * w, 0, 0, 0, 0, 0), "head": (SHX.at(s) * w, 0, 0, 0, 0, 0),
            "right_arm": (SAX.at(s) * w, SAY.at(s) * w, SAZ.at(s) * w, *armpos), "left_arm": (SAX.at(s) * w, -SAY.at(s) * w, -SAZ.at(s) * w, *armpos),
            "right_leg": z, "left_leg": z}

def r(v): return round(v, 3)
def animation(name, length, fn, step):
    animators = {}
    n = int(round(length / step))
    for b in BONES:
        kfs = []
        for ch in ("rotation", "position"):
            for i in range(n + 1):
                t = min(length, i * step); x, y, z, dx, dy, dz = fn(t)[b]
                dp = (r(-math.degrees(x)), r(math.degrees(y)), r(-math.degrees(z))) if ch == "rotation" else (r(dx), r(-dy), r(dz))
                kfs.append({"channel": ch, "data_points": [{"x": str(dp[0]), "y": str(dp[1]), "z": str(dp[2])}], "uuid": uid(), "time": r(t), "color": -1, "interpolation": "catmullrom"})
        animators[GROUP[b]] = {"name": b, "type": "bone", "rotation_global": False, "quaternion_interpolation": False, "keyframes": kfs}
    return {"uuid": uid(), "name": name, "loop": "once", "override": False, "length": length, "snapping": 24, "selected": False, "group_name": "", "scope": 0,
            "anim_time_update": "", "blend_weight": "", "start_delay": "", "loop_delay": "", "animators": animators}

# esqueleto do jogador (direita = X negativo, como o resto dos modelos do mod)
PARTS = {  # nome: (pivô, from, to, cor)
    "body": ([0, 24, 0], [-4, 12, -2], [4, 24, 2], 1), "head": ([0, 24, 0], [-4, 24, -4], [4, 32, 4], 2),
    "right_arm": ([-5, 22, 0], [-8, 12, -2], [-4, 24, 2], 3), "left_arm": ([5, 22, 0], [4, 12, -2], [8, 24, 2], 4),
    "right_leg": ([-1.9, 12, 0], [-3.9, 0, -2], [0.1, 12, 2], 5), "left_leg": ([1.9, 12, 0], [-0.1, 0, -2], [3.9, 12, 2], 6)}
GROUP = {b: uid() for b in BONES}
def build():
    elements, groups, outliner = [], [], []
    for b in BONES:
        pv, fr, to, col = PARTS[b]; cu = uid()
        elements.append({"name": b + "_cubo", "box_uv": False, "render_order": "default", "locked": False, "export": True, "scope": 0, "allow_mirror_modeling": False,
                         "from": fr, "to": to, "autouv": 0, "color": col, "origin": pv, "rotation": [0, 0, 0],
                         "faces": {f: {"uv": [0, 0, 0, 0]} for f in ("north", "east", "south", "west", "up", "down")}, "type": "cube", "uuid": cu})
        groups.append({"name": b, "uuid": GROUP[b], "export": True, "locked": False, "scope": 0, "selected": False, "visibility": True, "_static": {"properties": {}, "temp_data": {}},
                       "origin": pv, "rotation": [0, 0, 0], "color": col, "children": [], "reset": False, "shade": True, "mirror_uv": False, "autouv": 0, "isOpen": True, "primary_selected": False})
        outliner.append({"uuid": GROUP[b], "isOpen": True, "children": [cu]})
    return {"meta": {"format_version": "5.0", "model_format": "free", "box_uv": False}, "name": "Draconian_Skill_Animations", "model_identifier": "", "visible_box": [1, 1, 0],
            "variable_placeholders": "", "multi_file_ruleset": "", "variable_placeholder_buttons": [], "timeline_setups": [], "unhandled_root_fields": {},
            "resolution": {"width": 64, "height": 64}, "elements": elements, "groups": groups, "outliner": outliner, "textures": [],
            "animations": [animation("dragon_scales", GROW, pose_scales, 0.05), animation("dragon_breath", E, pose_breath, 0.05)]}
if __name__ == "__main__":
    json.dump(build(), open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=1); print("ok", os.path.normpath(OUT), os.path.getsize(OUT) // 1024, "KB")
