# Exporta a animacao V22 do Blender para o clipe que o mod le.
import json
import math
from pathlib import Path

import bpy
from mathutils import Vector

ROOT = Path(__file__).resolve().parent
BLEND = ROOT / "Oni_Animacao_V22_steve_bare.blend"
OUT = ROOT.parents[1] / "src" / "main" / "resources" / "assets" / "etherealms_races" / "anim" / "oni_mask_v22.json"
FPS = 30
END = 4.60


def deg(v):
    return math.degrees(v)


def bb(v):
    return [v.x, v.z, v.y]


def aim(px, py, pz, target, right):
    sx = px
    sy = 22.0
    sz = pz
    dx = target[0] - sx
    dy = target[1] - sy
    dz = target[2] - sz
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


def sample(frame):
    scene = bpy.context.scene
    scene.frame_set(frame)
    t = (frame - 1) / FPS
    body = bpy.data.objects["Body"]
    head = bpy.data.objects["Head"]
    rarm = bpy.data.objects["RightArm"]
    larm = bpy.data.objects["LeftArm"]
    rleg = bpy.data.objects["RightLeg"]
    lleg = bpy.data.objects["LeftLeg"]
    held = bpy.data.objects["HeldMask"]
    rh = rarm.matrix_world @ Vector((0, 0, -12))
    lh = larm.matrix_world @ Vector((0, 0, -12))
    rhand = bb(rh)
    lhand = bb(lh)
    return {
        "t": round(t, 4),
        "body": [deg(body.rotation_euler.x), deg(body.rotation_euler.z), deg(body.rotation_euler.y)],
        "head": [deg(head.rotation_euler.x), deg(head.rotation_euler.z), deg(head.rotation_euler.y)],
        "rarm": aim(-5.0, 22.0, 0.0, rhand, True),
        "larm": aim(5.0, 22.0, 0.0, lhand, False),
        "rleg": [deg(rleg.rotation_euler.x), deg(rleg.rotation_euler.z)],
        "lleg": [deg(lleg.rotation_euler.x), deg(lleg.rotation_euler.z)],
        "crouch": max(0.0, 24.0 - body.location.z),
        "mask": bb(held.matrix_world.translation),
        "scale": held.scale.x,
        "rhand": rhand,
        "lhand": lhand,
    }


def main():
    bpy.ops.wm.open_mainfile(filepath=str(BLEND))
    last = int(round(END * FPS)) + 1
    frames = [sample(f) for f in range(1, last + 1)]
    OUT.parent.mkdir(parents=True, exist_ok=True)
    payload = {
        "name": "oni_mask_v22",
        "source": "blender/oni_v22/Oni_Animacao_V22_steve_bare.blend",
        "fps": FPS,
        "length": END,
        "frames": frames,
    }
    OUT.write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
    print("EXPORT_OK", OUT, "frames", len(frames), "t0", frames[0]["t"], "tN", frames[-1]["t"])


if __name__ == "__main__":
    main()
