import runpy
from pathlib import Path

import bpy

SCRIPT = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
OUT = (Path(__file__).resolve().parents[1] / "blender/oni_tchan_preview")
OUT.mkdir(parents=True, exist_ok=True)

runpy.run_path(str(SCRIPT), run_name="__main__")
scene = bpy.context.scene
mask = bpy.data.objects["Mask - independent"]
head = bpy.data.objects["Head"]

samples = []
for frame in range(1, 206):
    scene.frame_set(frame)
    bpy.context.view_layer.update()
    samples.append((frame, (frame - 1) / 60.0, mask.matrix_world.translation.copy(), mask.scale.x))

print("SPEED_EVERY_6_FRAMES")
prev = samples[0]
plateau = 0
max_plateau = 0
jumps = []
for frame, t, loc, scale in samples[1:]:
    delta = (loc - prev[2]).length
    speed = delta * 60.0
    if 0.28 <= t <= 1.50 and speed < 0.04:
        plateau += 1
        max_plateau = max(max_plateau, plateau)
    else:
        plateau = 0
    if delta > 0.09:
        jumps.append((round(t, 3), round(delta, 4), round(speed, 3)))
    if frame % 6 == 1 or frame == 205:
        print(f"t={t:.2f} speed={speed:.3f} scale={scale:.3f} mask={tuple(round(v, 3) for v in loc)}")
    prev = (frame, t, loc, scale)

print("MAX_PLATEAU_FRAMES_DURING_TRAVEL", max_plateau)
print("JUMPS", jumps)

print("ATTACH")
for t in (1.40, 1.52, 1.58, 1.78, 2.04, 3.40):
    frame = 1 + round(t * 60)
    scene.frame_set(frame)
    bpy.context.view_layer.update()
    dist = (mask.matrix_world.translation - head.matrix_world.translation).length
    print(f"t={t:.2f} mask_head={dist:.4f} mask={tuple(round(v, 3) for v in mask.matrix_world.translation)}")

cam_data = bpy.data.cameras.new("FlowCam")
cam = bpy.data.objects.new("FlowCam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam
from mathutils import Vector
cam.location = (2.6, -3.4, 1.7)
direction = Vector((0.0, 0.0, 1.0)) - cam.location
cam.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
cam_data.lens = 50
scene.render.engine = "BLENDER_WORKBENCH"
scene.render.resolution_x = 640
scene.render.resolution_y = 480
scene.render.image_settings.file_format = "PNG"
for t in (0.20, 0.40, 0.58, 0.86, 1.12, 1.36, 1.52, 1.78, 2.04, 2.70):
    scene.frame_set(1 + round(t * 60))
    scene.render.filepath = str(OUT / f"flow_{t:.2f}.png")
    bpy.ops.render.render(write_still=True)
    print("RENDERED", scene.render.filepath)
print("HAS_CUBE", bpy.data.objects.get("Cube") is not None)
print("AUDIT_DONE")
