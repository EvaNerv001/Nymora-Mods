import runpy
from pathlib import Path

import bpy
from mathutils import Vector

SCRIPT = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
OUT = (Path(__file__).resolve().parents[1] / "blender/oni_tchan_preview")
runpy.run_path(str(SCRIPT), run_name="__main__")
scene = bpy.context.scene
scene.frame_set(1 + round(0.58 * 60))
bpy.context.view_layer.update()
scene.render.engine = "BLENDER_WORKBENCH"
scene.render.resolution_x = 800
scene.render.resolution_y = 600
scene.render.image_settings.file_format = "PNG"
scene.display.shading.light = "STUDIO"
scene.display.shading.color_type = "MATERIAL"
cam_data = bpy.data.cameras.new("SolidCam")
cam = bpy.data.objects.new("SolidCam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam
mask = bpy.data.objects["Mask - independent"].matrix_world.translation

views = {
    "front": (mask + Vector((0.0, -0.7, 0.05)), mask),
    "back": (mask + Vector((0.0, 0.7, 0.05)), mask),
    "liveish": (Vector((1.4, -2.0, 1.3)), Vector((0.0, -0.2, 1.0))),
}
for name, (loc, target) in views.items():
    cam.location = loc
    direction = Vector(target) - cam.location
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    scene.render.filepath = str(OUT / f"solid_{name}.png")
    bpy.ops.render.render(write_still=True)
    print("RENDERED", scene.render.filepath)
