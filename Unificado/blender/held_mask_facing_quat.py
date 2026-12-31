import math
from mathutils import Euler, Quaternion, Vector

def apply(p, rx, ry, rz):
    q = Quaternion()
    q = Quaternion((0, 0, 1), rz) @ Quaternion((0, 1, 0), ry) @ Quaternion((1, 0, 0), rx)
    return q @ Vector(p)

# held_mask plate normal is along Y. Character front in this renderer is -Z after the player pose conversion.
for label, angles in (
    ("current", (-90, 0, -180)),
    ("no_yaw", (-90, 0, 0)),
    ("yaw_180", (-90, 180, -180)),
    ("rx_plus", (90, 0, -180)),
):
    rx, ry, rz = [math.radians(a) for a in angles]
    plus = apply((0, 1, 0), rx, ry, rz)
    print(label, "plusY", tuple(round(v, 3) for v in plus))
