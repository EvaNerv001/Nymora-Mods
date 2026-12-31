# Exporta a animacao Oni continua para o JSON que o mod le.
import json
import math
import runpy
from pathlib import Path

import bpy
from mathutils import Vector

ROOT = (Path(__file__).resolve().parents[1] / "")
SCRIPT = ROOT / "blender" / "Oni_Animacao_Blender_Tchan.py"
OUT = ROOT / "src" / "main" / "resources" / "assets" / "etherealms_races" / "anim" / "oni_mask_v22.json"
FPS = 30
DON = 3.40
END = 4.60
S = 1.0 / 16.0


def deg(v):
    return math.degrees(v)


def px(v):
    return v / S


def aim(px_, py, pz, target):
    dx = target[0] - px_
    dy = target[1] - py
    dz = target[2] - pz
    length = math.sqrt(dx * dx + dy * dy + dz * dz)
    if length < 1e-4:
        return [0.0, 0.0, 0.0]
    dx /= length
    dy /= length
    dz /= length
    s = max(-1.0, min(1.0, -dz))
    a1 = math.asin(s)
    best = 1e9
    brx = brz = 0.0
    for branch in range(2):
        a = a1 if branch == 0 else ((math.pi - a1) if a1 >= 0 else (-math.pi - a1))
        ca = math.cos(a)
        b = 0.0 if abs(ca) < 1e-4 else math.atan2(dx / ca, -dy / ca)
        rx = -a
        rz = -b
        while rz > math.pi:
            rz -= math.pi * 2
        while rz < -math.pi:
            rz += math.pi * 2
        score = rz * rz + (8.0 if rx < -3.05 or rx > 0.75 else 0.0) + (4.0 if abs(rz) > 2.4 else 0.0)
        if score < best:
            best = score
            brx, brz = rx, rz
    return [max(-3.05, min(0.75, brx)), 0.0, max(-2.4, min(2.4, brz))]


def wrist(name):
    obj = bpy.data.objects[name]
    tip = obj.matrix_world @ Vector((0.0, 0.0, 0.5))
    return [px(tip.x), px(tip.z), px(tip.y)]


def ends(name):
    """Pontas do segmento no espaço do Blockbench: X, Y para cima, Z = Y do Blender."""
    obj = bpy.data.objects[name]
    a = obj.matrix_world @ Vector((0.0, 0.0, -0.5))
    b = obj.matrix_world @ Vector((0.0, 0.0, 0.5))
    return [px(a.x), px(a.z), px(a.y)], [px(b.x), px(b.z), px(b.y)]


def sample_don(frame):
    scene = bpy.context.scene
    scene.frame_set(frame)
    bpy.context.view_layer.update()
    body = bpy.data.objects["Torso"]
    head = bpy.data.objects["Head"]
    mask = bpy.data.objects["Mask - independent"]
    rhand = wrist("fore_-1")
    lhand = wrist("fore_1")
    crouch = max(0.0, 12.0 - px(body.location.z))
    loc = mask.matrix_world.translation
    rua, rub = ends("upper_-1")
    rfa, rfb = ends("fore_-1")
    lua, lub = ends("upper_1")
    lfa, lfb = ends("fore_1")
    rta, rtb = ends("thigh_-1")
    rsa, rsb = ends("shin_-1")
    lta, ltb = ends("thigh_1")
    lsa, lsb = ends("shin_1")
    return {
        "t": round((frame - 1) / 60.0, 4),
        "body": [deg(body.rotation_euler.x), 0.0, 0.0],
        "head": [deg(head.rotation_euler.x), 0.0, 0.0],
        "rarm": aim(-5.0, 22.0, 0.0, rhand),
        "larm": aim(5.0, 22.0, 0.0, lhand),
        "rleg": [crouch * 7.5, crouch * 4.0],
        "lleg": [-crouch * 3.0, -crouch * 4.0],
        "crouch": crouch,
        "mask": [px(loc.x), px(loc.z), px(loc.y)],
        "scale": mask.scale.x,
        "rhand": rhand,
        "lhand": lhand,
        "rua": rua, "rub": rub, "rfa": rfa, "rfb": rfb,
        "lua": lua, "lub": lub, "lfa": lfa, "lfb": lfb,
        "rta": rta, "rtb": rtb, "rsa": rsa, "rsb": rsb,
        "lta": lta, "ltb": ltb, "lsa": lsa, "lsb": lsb,
    }


def lerp_frame(a, b, u, t):
    def mix(x, y):
        if isinstance(x, list):
            return [x[i] + (y[i] - x[i]) * u for i in range(len(x))]
        return x + (y - x) * u

    return {
        "t": round(t, 4),
        "body": mix(a["body"], b["body"]),
        "head": mix(a["head"], b["head"]),
        "rarm": mix(a["rarm"], b["rarm"]),
        "larm": mix(a["larm"], b["larm"]),
        "rleg": mix(a["rleg"], b["rleg"]),
        "lleg": mix(a["lleg"], b["lleg"]),
        "crouch": mix(a["crouch"], b["crouch"]),
        "mask": mix(a["mask"], b["mask"]),
        "scale": mix(a["scale"], b["scale"]),
        "rhand": mix(a["rhand"], b["rhand"]),
        "lhand": mix(a["lhand"], b["lhand"]),
        "rua": mix(a["rua"], b["rua"]), "rub": mix(a["rub"], b["rub"]),
        "rfa": mix(a["rfa"], b["rfa"]), "rfb": mix(a["rfb"], b["rfb"]),
        "lua": mix(a["lua"], b["lua"]), "lub": mix(a["lub"], b["lub"]),
        "lfa": mix(a["lfa"], b["lfa"]), "lfb": mix(a["lfb"], b["lfb"]),
        "rta": mix(a["rta"], b["rta"]), "rtb": mix(a["rtb"], b["rtb"]),
        "rsa": mix(a["rsa"], b["rsa"]), "rsb": mix(a["rsb"], b["rsb"]),
        "lta": mix(a["lta"], b["lta"]), "ltb": mix(a["ltb"], b["ltb"]),
        "lsa": mix(a["lsa"], b["lsa"]), "lsb": mix(a["lsb"], b["lsb"]),
    }


def at_time(don, t):
    if t <= don[0]["t"]:
        return don[0]
    if t >= don[-1]["t"]:
        return don[-1]
    i = 0
    while i < len(don) - 2 and don[i + 1]["t"] < t:
        i += 1
    a, b = don[i], don[i + 1]
    u = (t - a["t"]) / max(1e-4, b["t"] - a["t"])
    return lerp_frame(a, b, u, t)


def main():
    runpy.run_path(str(SCRIPT), run_name="__main__")
    don = [sample_don(f) for f in range(1, 206)]
    frames = []
    last = int(round(END * FPS))
    for i in range(last + 1):
        t = i / FPS
        if t <= DON:
            frames.append(at_time(don, t))
            frames[-1]["t"] = round(t, 4)
            continue
        off = t - DON
        if off <= 0.20:
            src = at_time(don, DON)
        else:
            u = max(0.0, min(1.0, (off - 0.20) / (1.12 - 0.20)))
            src = at_time(don, 1.52 * (1.0 - u))
        frame = dict(src)
        frame["t"] = round(t, 4)
        frames.append(frame)

    OUT.parent.mkdir(parents=True, exist_ok=True)
    payload = {
        "name": "oni_mask_tchan",
        "source": "blender/Oni_Animacao_Blender_Tchan.py",
        "fps": FPS,
        "length": END,
        "frames": frames,
    }
    OUT.write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
    pull = at_time(don, 0.58)
    worn = at_time(don, 1.70)
    print("EXPORT_OK", OUT, "frames", len(frames), "t0", frames[0]["t"], "tN", frames[-1]["t"])
    print("PULL", pull["mask"], "scale", round(pull["scale"], 3))
    print("WORN", worn["mask"], "scale", round(worn["scale"], 3))
    print("END", frames[-1]["mask"], "scale", round(frames[-1]["scale"], 3))


if __name__ == "__main__":
    main()
