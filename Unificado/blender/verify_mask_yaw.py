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
cam_data = bpy.data.cameras.new("YawCam")
cam = bpy.data.objects.new("YawCam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam

def center(obj):
    corners = [obj.matrix_world @ Vector(c) for c in obj.bound_box]
    return sum(corners, Vector()) / 8.0

for t, tag in ((0.0, "hip"), (0.58, "pull"), (1.20, "rise"), (1.70, "worn"), (2.04, "roar")):
    scene.frame_set(1 + round(t * 60))
    bpy.context.view_layer.update()
    mask = bpy.data.objects["Mask - independent"]
    face = center(bpy.data.objects["oni_mask_rosto"])
    fang = center(bpy.data.objects["oni_fang_esq"])
    head = center(bpy.data.objects["Head mesh"])
    print(
        f"{tag} rot={tuple(round(v, 3) for v in mask.rotation_euler)} "
        f"face={tuple(round(v, 3) for v in face)} fang={tuple(round(v, 3) for v in fang)} "
        f"head={tuple(round(v, 3) for v in head)} fang_y-face_y={fang.y - face.y:.3f} face_head={(face - head).length:.3f}"
    )
    cam.location = Vector((face.x + 0.15, face.y - 0.9, face.z + 0.05))
    direction = face - cam.location
    cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    scene.render.filepath = str(OUT / f"yaw_{tag}.png")
    bpy.ops.render.render(write_still=True)
    print("RENDERED", scene.render.filepath)

# Wider pull view, same angle as the live viewport.
scene.frame_set(1 + round(0.58 * 60))
cam.location = (1.5, -2.1, 1.35)
direction = Vector((0.0, -0.15, 1.0)) - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.render.filepath = str(OUT / "yaw_pull_wide.png")
bpy.ops.render.render(write_still=True)
print("RENDERED", scene.render.filepath)
