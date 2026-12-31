import runpy
from pathlib import Path

import bpy
from mathutils import Vector

SCRIPT = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
OUT = (Path(__file__).resolve().parents[1] / "blender/oni_tchan_preview")
OUT.mkdir(parents=True, exist_ok=True)

runpy.run_path(str(SCRIPT), run_name="__main__")
scene = bpy.context.scene
mask = bpy.data.objects["Mask - independent"]
head = bpy.data.objects["Head"]
head_mesh = bpy.data.objects["Head mesh"]
face = bpy.data.objects.get("oni_mask_rosto")

def bbox_center(obj):
    corners = [obj.matrix_world @ Vector(c) for c in obj.bound_box]
    return sum(corners, Vector()) / 8.0

frames = {
    "idle": 1,
    "present": 1 + round(1.02 * 60),
    "vest": 1 + round(1.52 * 60),
    "roar": 1 + round(2.06 * 60),
    "hold": 1 + round(2.48 * 60),
    "end": 205,
}

print("ATTACH")
for name, frame in frames.items():
    scene.frame_set(frame)
    bpy.context.view_layer.update()
    hc = bbox_center(head_mesh)
    fc = bbox_center(face) if face else Vector()
    print(
        f"{name}\thead_mesh={tuple(round(v, 3) for v in hc)}"
        f"\tface={tuple(round(v, 3) for v in fc)}"
        f"\tdist={(fc - hc).length:.4f}"
        f"\tmask_loc={tuple(round(v, 3) for v in mask.matrix_world.translation)}"
        f"\thead_loc={tuple(round(v, 3) for v in head.matrix_world.translation)}"
    )
    print("  FACE_PARENT", face.parent.name if face and face.parent else None)
    for fang_name in ("oni_fang_esq", "oni_fang_dir"):
        fang = bpy.data.objects[fang_name]
        fang_c = bbox_center(fang)
        print(f"  {fang_name}\tworld={tuple(round(v, 3) for v in fang_c)}\tdist_face={(fang_c - fc).length:.4f}")

# Full-body camera
cam_data = bpy.data.cameras.new("TchanCam")
cam = bpy.data.objects.new("TchanCam", cam_data)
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
scene.display.shading.light = "STUDIO"
scene.display.shading.color_type = "MATERIAL"

for name, frame in frames.items():
    scene.frame_set(frame)
    scene.render.filepath = str(OUT / f"full_{name}.png")
    bpy.ops.render.render(write_still=True)
    print("RENDERED", scene.render.filepath)

# Side view of roar
cam.location = (3.6, 0.0, 1.5)
direction = Vector((0.0, 0.0, 1.0)) - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.frame_set(frames["roar"])
scene.render.filepath = str(OUT / "full_roar_side.png")
bpy.ops.render.render(write_still=True)
print("RENDERED", scene.render.filepath)
print("INSPECT_DONE")
