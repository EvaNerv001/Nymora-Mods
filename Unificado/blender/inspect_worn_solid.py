import runpy
from pathlib import Path

import bpy
from mathutils import Vector

SCRIPT = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
OUT = (Path(__file__).resolve().parents[1] / "blender/oni_tchan_preview")
runpy.run_path(str(SCRIPT), run_name="__main__")
scene = bpy.context.scene
scene.render.engine = "BLENDER_WORKBENCH"
scene.render.resolution_x = 800
scene.render.resolution_y = 600
scene.render.image_settings.file_format = "PNG"
scene.display.shading.color_type = "MATERIAL"
cam_data = bpy.data.cameras.new("WornCam")
cam = bpy.data.objects.new("WornCam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam

for t, tag in ((0.0, "hip"), (1.70, "worn")):
    scene.frame_set(1 + round(t * 60))
    bpy.context.view_layer.update()
    mask = bpy.data.objects["Mask - independent"].matrix_world.translation
    cam.location = mask + Vector((0.15, -0.85, 0.08))
    direction = mask - cam.location
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    scene.render.filepath = str(OUT / f"solid_{tag}_close.png")
    bpy.ops.render.render(write_still=True)
    print("RENDERED", tag, tuple(round(v, 3) for v in mask), "rot", tuple(round(v, 3) for v in bpy.data.objects["Mask - independent"].rotation_euler))
