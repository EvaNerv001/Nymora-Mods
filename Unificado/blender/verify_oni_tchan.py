import runpy
from pathlib import Path

import bpy
from mathutils import Vector

SCRIPT = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
OUT = (Path(__file__).resolve().parents[1] / "blender/oni_tchan_preview")
OUT.mkdir(parents=True, exist_ok=True)

runpy.run_path(str(SCRIPT), run_name="__main__")
scene = bpy.context.scene
print("HAS_CUBE", bpy.data.objects.get("Cube") is not None)
print("FRAME_END", scene.frame_end, "FPS", scene.render.fps)

mask = bpy.data.objects["Mask - independent"]
head = bpy.data.objects["Head"]
feet = [bpy.data.objects["shin_-1"], bpy.data.objects["shin_1"]]

def world(obj):
    return obj.matrix_world.translation.copy()

checks = {
    "idle": 1,
    "grab": 1 + round(0.36 * 60),
    "present": 1 + round(1.02 * 60),
    "vest": 1 + round(1.52 * 60),
    "inhale": 1 + round(1.74 * 60),
    "roar": 1 + round(2.06 * 60),
    "hold": 1 + round(2.48 * 60),
    "end": 205,
}

print("MASK_HEAD")
for name, frame in checks.items():
    scene.frame_set(frame)
    bpy.context.view_layer.update()
    dist = (world(mask) - world(head)).length
    print(f"{name}\tframe={frame}\tmask_head={dist:.4f}\thead={tuple(round(v, 3) for v in world(head))}\tmask={tuple(round(v, 3) for v in world(mask))}")

print("FEET")
plant = {}
for name, frame in (("idle", 1), ("roar", checks["roar"]), ("end", 205)):
    scene.frame_set(frame)
    bpy.context.view_layer.update()
    for foot in feet:
        # shin cube center; planted feet should stay near the same XY
        loc = world(foot)
        print(f"{name}\t{foot.name}\t{tuple(round(v, 3) for v in loc)}")
        plant.setdefault(foot.name, []).append(loc)

for foot_name, locs in plant.items():
    drift = max((a - b).length for a in locs for b in locs)
    print(f"DRIFT {foot_name} {drift:.4f}")

scene.render.engine = "BLENDER_WORKBENCH"
scene.render.resolution_x = 960
scene.render.resolution_y = 540
scene.render.image_settings.file_format = "PNG"
cam = bpy.data.objects.get("Camera")
if cam:
    scene.camera = cam
    cam.location = (3.4, -4.2, 2.15)
    cam.rotation_euler = (1.15, 0.0, 0.68)

for name, frame in checks.items():
    scene.frame_set(frame)
    scene.render.filepath = str(OUT / f"tchan_{name}.png")
    bpy.ops.render.render(write_still=True)
    print("RENDERED", scene.render.filepath)

print("VERIFY_DONE")
