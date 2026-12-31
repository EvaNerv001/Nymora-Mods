import runpy
from pathlib import Path

import bpy
from mathutils import Vector

SCRIPT = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
runpy.run_path(str(SCRIPT), run_name="__main__")
scene = bpy.context.scene
scene.frame_set(1 + round(2.06 * 60))
bpy.context.view_layer.update()

print("ROAR_OBJECTS")
for obj in scene.objects:
    if obj.type != "MESH":
        continue
    corners = [obj.matrix_world @ Vector(c) for c in obj.bound_box]
    center = sum(corners, Vector()) / 8.0
    print(
        f"{obj.name}\tparent={obj.parent.name if obj.parent else None}"
        f"\tcenter={tuple(round(v, 3) for v in center)}"
        f"\tloc={tuple(round(v, 3) for v in obj.matrix_world.translation)}"
        f"\tdim={tuple(round(v, 3) for v in obj.dimensions)}"
        f"\thide={obj.hide_viewport}"
    )

print("FIRST_PYTHON_COMPARE")
