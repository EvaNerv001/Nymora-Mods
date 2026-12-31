import base64
import json
import zlib
from pathlib import Path

script = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
text = script.read_text(encoding="utf-8")
# MODEL_DATA is assigned on line 1
ns = {}
exec(text.splitlines()[0], ns)
data = json.loads(zlib.decompress(base64.b64decode(ns["MODEL_DATA"])))

wanted = ("oni_fang_esq", "oni_fang_dir", "oni_mask_rosto", "oni_tooth_sup_1", "horn_oni_mask_rosto")
print("ELEMENTS")
for element in data["elements"]:
    if element.get("name") not in wanted:
        continue
    verts = element.get("vertices") or {}
    ys = [v[1] for v in verts.values()] if verts else []
    xs = [v[0] for v in verts.values()] if verts else []
    zs = [v[2] for v in verts.values()] if verts else []
    print(
        element.get("name"),
        "type=", element.get("type"),
        "origin=", element.get("origin"),
        "rotation=", element.get("rotation"),
        "from=", element.get("from"),
        "to=", element.get("to"),
    )
    if verts:
        print(
            "  vert_count", len(verts),
            "x", round(min(xs), 3), round(max(xs), 3),
            "y", round(min(ys), 3), round(max(ys), 3),
            "z", round(min(zs), 3), round(max(zs), 3),
        )

print("GROUPS")
for group in data["groups"]:
    name = group.get("name", "")
    if "fang" in name or "mask" in name or "tooth" in name or name in ("maskon_1", "head"):
        print(name, "origin=", group.get("origin"), "rotation=", group.get("rotation"))
