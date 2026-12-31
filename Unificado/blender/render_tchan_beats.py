import runpy
from pathlib import Path

import bpy
from mathutils import Vector

SCRIPT = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
OUT = (Path(__file__).resolve().parents[1] / "blender/oni_tchan_preview")
runpy.run_path(str(SCRIPT), run_name="__main__")
scene = bpy.context.scene
cam_data = bpy.data.cameras.new("BeatCam")
cam = bpy.data.objects.new("BeatCam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam
cam.location = (2.6, -3.4, 1.7)
direction = Vector((0.0, 0.0, 1.0)) - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
cam_data.lens = 50
scene.render.engine = "BLENDER_WORKBENCH"
scene.render.resolution_x = 960
scene.render.resolution_y = 720
scene.render.image_settings.file_format = "PNG"
for name, t in (("grab", 0.36), ("pull", 0.74), ("inhale", 1.74)):
    scene.frame_set(1 + round(t * 60))
    scene.render.filepath = str(OUT / f"beat_{name}.png")
    bpy.ops.render.render(write_still=True)
    print("RENDERED", scene.render.filepath)
print("HAS_CUBE", bpy.data.objects.get("Cube") is not None)
