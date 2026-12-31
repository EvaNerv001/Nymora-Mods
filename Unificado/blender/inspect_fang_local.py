import runpy
from pathlib import Path

import bpy
from mathutils import Vector

SCRIPT = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
runpy.run_path(str(SCRIPT), run_name="__main__")

names = [
    "oni_mask_rosto",
    "horn_oni_mask_rosto",
    "horn_oni_mask_bordas",
    "oni_fang_esq",
    "oni_fang_dir",
    "oni_tooth_sup_1",
]
print("LOCAL_BOUNDS")
for name in names:
    obj = bpy.data.objects[name]
    xs = [v.co.x for v in obj.data.vertices]
    ys = [v.co.y for v in obj.data.vertices]
    zs = [v.co.z for v in obj.data.vertices]
    print(
        f"{name}\tparent={obj.parent.name}\tloc={tuple(round(v, 4) for v in obj.location)}"
        f"\trot={tuple(round(v, 4) for v in obj.rotation_euler)}"
        f"\tscale={tuple(round(v, 4) for v in obj.scale)}"
        f"\tx=({min(xs):.4f},{max(xs):.4f}) y=({min(ys):.4f},{max(ys):.4f}) z=({min(zs):.4f},{max(zs):.4f})"
        f"\tverts={len(obj.data.vertices)}"
    )

# Also dump bbmodel origins if present in MODEL_DATA via the already imported meshes only.
scene = bpy.context.scene
for label, frame in (("idle", 1), ("vest", 92), ("roar", 125)):
    scene.frame_set(frame)
    bpy.context.view_layer.update()
    print("FRAME", label)
    for name in ("oni_mask_rosto", "oni_fang_esq", "oni_fang_dir"):
        obj = bpy.data.objects[name]
        corners = [obj.matrix_world @ Vector(c) for c in obj.bound_box]
        center = sum(corners, Vector()) / 8.0
        print(f"  {name}\tworld={tuple(round(v, 3) for v in center)}")
