import runpy
from pathlib import Path

import bpy
from mathutils import Vector

SCRIPT = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
runpy.run_path(str(SCRIPT), run_name="__main__")
scene = bpy.context.scene

def center(obj):
    corners = [obj.matrix_world @ Vector(c) for c in obj.bound_box]
    return sum(corners, Vector()) / 8.0

for t in (0.0, 0.58, 1.20, 1.70):
    scene.frame_set(1 + round(t * 60))
    bpy.context.view_layer.update()
    face = center(bpy.data.objects["oni_mask_rosto"])
    fang = center(bpy.data.objects["oni_fang_esq"])
    head = center(bpy.data.objects["Head mesh"])
    print(
        f"t={t:.2f} face={tuple(round(v, 3) for v in face)} "
        f"fang={tuple(round(v, 3) for v in fang)} "
        f"head={tuple(round(v, 3) for v in head)} "
        f"fang_minus_face_y={fang.y - face.y:.3f}"
    )
