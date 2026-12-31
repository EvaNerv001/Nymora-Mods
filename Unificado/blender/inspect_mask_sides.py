import runpy
from pathlib import Path

import bpy
from mathutils import Vector

SCRIPT = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
OUT = (Path(__file__).resolve().parents[1] / "blender/oni_tchan_preview")
runpy.run_path(str(SCRIPT), run_name="__main__")
scene = bpy.context.scene
face = bpy.data.objects["oni_mask_rosto"]
mask = bpy.data.objects["Mask - independent"]

def avg_normal_world(obj):
    n = Vector()
    mw = obj.matrix_world.to_3x3()
    for poly in obj.data.polygons:
        n += mw @ poly.normal
    return n.normalized() if n.length else n

print("FACE_LOCAL_BOUNDS")
xs = [v.co.x for v in face.data.vertices]
ys = [v.co.y for v in face.data.vertices]
zs = [v.co.z for v in face.data.vertices]
print("x", round(min(xs), 4), round(max(xs), 4), "y", round(min(ys), 4), round(max(ys), 4), "z", round(min(zs), 4), round(max(zs), 4))

for label, t in (("hip", 0.0), ("pull", 0.58), ("front", 0.86), ("worn", 1.70)):
    scene.frame_set(1 + round(t * 60))
    bpy.context.view_layer.update()
    print(label, "mask_rot", tuple(round(v, 3) for v in mask.rotation_euler), "face_n", tuple(round(v, 3) for v in avg_normal_world(face)), "face_loc", tuple(round(v, 3) for v in face.matrix_world.translation))

cam_data = bpy.data.cameras.new("SideCam")
cam = bpy.data.objects.new("SideCam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam
scene.render.engine = "BLENDER_WORKBENCH"
scene.render.resolution_x = 800
scene.render.resolution_y = 600
scene.render.image_settings.file_format = "PNG"
scene.display.shading.color_type = "TEXTURE"

# Front camera, character faces -Y, so camera on -Y sees the front.
views = {
    "front": ((0.0, -2.4, 1.15), (0.0, 0.0, 1.05)),
    "back": ((0.0, 2.4, 1.15), (0.0, 0.0, 1.05)),
}
for t, tag in ((0.58, "pull"), (0.86, "front"), (1.70, "worn")):
    scene.frame_set(1 + round(t * 60))
    for view, (loc, target) in views.items():
        cam.location = loc
        direction = Vector(target) - cam.location
        cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
        scene.render.filepath = str(OUT / f"side_{tag}_{view}.png")
        bpy.ops.render.render(write_still=True)
        print("RENDERED", scene.render.filepath)
