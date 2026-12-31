import json
import math
from pathlib import Path

# held_mask_rosto is flat in Y, so its thickness axis is Y. After the hold rotation it must stand up.
# Face mask oni_mask_rosto sits at negative Z, which is the character front in Blockbench.
path = (Path(__file__).resolve().parents[1] / "modelos_bbmodel/oni/Oni_Skill_Mask.bbmodel")
data = json.loads(path.read_text(encoding="utf-8"))
face = next(e for e in data["elements"] if e.get("name") == "held_mask_rosto")
verts = list(face["vertices"].values())
# Use the extreme Y vertices as the two sides of the plate.
ys = [v[1] for v in verts]
print("face_y", min(ys), max(ys), "z", min(v[2] for v in verts), max(v[2] for v in verts))

def rot_x(p, deg):
    a = math.radians(deg)
    x, y, z = p
    return (x, y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a))

def rot_z(p, deg):
    a = math.radians(deg)
    x, y, z = p
    return (x * math.cos(a) - y * math.sin(a), x * math.sin(a) + y * math.cos(a), z)

# Game stores bone degrees, then BbModel adds them and applies ZYX with converted signs.
# From BbModel line 118: angles (-rx, ry, -rz), order Z Y X.
def game_point(p, rx, ry, rz):
    # Apply the same converted Euler the renderer uses.
    x, y, z = p
    # rotate X by -rx
    a = math.radians(-rx)
    y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
    # rotate Y by ry
    a = math.radians(ry)
    x, z = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
    # rotate Z by -rz
    a = math.radians(-rz)
    x, y = x * math.cos(a) - y * math.sin(a), x * math.sin(a) + y * math.cos(a)
    return (x, y, z)

origin = (-6.0, 9.0, 0.0)
# A point on the +Y side and a point on the -Y side of the plate, relative to the held_mask origin.
plus = (0.0, 0.4, 0.0)
minus = (0.0, -0.4, 0.0)
for label, angles in (("current", (-90, 0, -180)), ("flip_yaw", (-90, 0, 0)), ("flip_both", (-90, 180, -180))):
    a = game_point(plus, *angles)
    b = game_point(minus, *angles)
    print(label, "plusY", tuple(round(v, 3) for v in a), "minusY", tuple(round(v, 3) for v in b))
