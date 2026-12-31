import math
import bpy
from mathutils import Euler, Vector

bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete(use_global=False)
arm = bpy.data.objects.new("RightArm", None)
bpy.context.scene.collection.objects.link(arm)
arm.location = (-5, 0, 22)
arm.rotation_mode = "XYZ"

def hand():
    bpy.context.view_layer.update()
    h = arm.matrix_world @ Vector((0, 0, -12))
    return tuple(round(v, 2) for v in h)

print("rest", hand())
for axis, deg in (("X", 40), ("X", -40), ("Y", 40), ("Z", 40), ("Z", -40)):
    e = [0, 0, 0]
    e["XYZ".index(axis)] = math.radians(deg)
    arm.rotation_euler = Euler(e, "XYZ")
    print(axis, deg, hand())
