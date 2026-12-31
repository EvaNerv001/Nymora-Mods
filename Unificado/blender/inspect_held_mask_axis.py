import json
from pathlib import Path

path = (Path(__file__).resolve().parents[1] / "modelos_bbmodel/oni/Oni_Skill_Mask.bbmodel")
data = json.loads(path.read_text(encoding="utf-8"))
print("GROUPS")
for group in data.get("groups", []):
    if "mask" in group.get("name", "") or "held" in group.get("name", ""):
        print(group.get("name"), "origin", group.get("origin"), "rot", group.get("rotation"))

print("ELEMENTS")
for element in data["elements"]:
    name = element.get("name", "")
    if "held_mask" not in name and "fang" not in name and "rosto" not in name:
        continue
    verts = element.get("vertices") or {}
    if not verts:
        print(name, "cube", element.get("from"), element.get("to"), "origin", element.get("origin"), "rot", element.get("rotation"))
        continue
    xs = [v[0] for v in verts.values()]
    ys = [v[1] for v in verts.values()]
    zs = [v[2] for v in verts.values()]
    print(
        name,
        "origin", element.get("origin"),
        "rot", element.get("rotation"),
        "x", round(min(xs), 2), round(max(xs), 2),
        "y", round(min(ys), 2), round(max(ys), 2),
        "z", round(min(zs), 2), round(max(zs), 2),
    )
