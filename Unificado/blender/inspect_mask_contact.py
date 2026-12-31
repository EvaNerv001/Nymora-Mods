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
scene.display.shading.color_type = "TEXTURE"
cam_data = bpy.data.cameras.new("ContactCam")
cam = bpy.data.objects.new("ContactCam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam

def look(loc, target):
    cam.location = loc
    direction = Vector(target) - cam.location
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()

# User viewport is a three-quarter view from the front-right.
for t, tag in ((0.0, "hip"), (0.40, "leave"), (0.58, "pull"), (1.20, "rise")):
    scene.frame_set(1 + round(t * 60))
    bpy.context.view_layer.update()
    mask = bpy.data.objects["Mask - independent"].matrix_world.translation
    look((1.6, -2.2, 1.35), (mask.x, mask.y, mask.z))
    scene.render.filepath = str(OUT / f"contact_{tag}.png")
    bpy.ops.render.render(write_still=True)
    print("RENDERED", scene.render.filepath, "mask", tuple(round(v, 3) for v in mask))

# Which local side carries the Oni face: sample a textured polygon center and its normal.
face = bpy.data.objects["oni_mask_rosto"]
scene.frame_set(1 + round(0.58 * 60))
bpy.context.view_layer.update()
print("PULL_FACE_POLYS")
shown = 0
for poly in face.data.polygons:
    center = face.matrix_world @ poly.center
    normal = (face.matrix_world.to_3x3() @ poly.normal).normalized()
    if shown < 8:
        print(shown, "c", tuple(round(v, 3) for v in center), "n", tuple(round(v, 3) for v in normal))
        shown += 1
