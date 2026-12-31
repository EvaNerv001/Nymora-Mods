import base64
import json
import zlib
from pathlib import Path

script = (Path(__file__).resolve().parents[1] / "blender/Oni_Animacao_Blender_Tchan.py")
ns = {}
exec(script.read_text(encoding="utf-8").splitlines()[0], ns)
data = json.loads(zlib.decompress(base64.b64decode(ns["MODEL_DATA"])))
groups = {g["uuid"]: g for g in data["groups"]}
elements = {e["uuid"]: e for e in data["elements"]}

def walk(nodes, active=False):
    for node in nodes:
        if isinstance(node, dict):
            group = groups[node["uuid"]]
            yield from walk(node["children"], active or group["name"] == "maskon_1")
        elif active and node in elements:
            yield elements[node]

print("MASKON")
for element in walk(data["outliner"]):
    print(
        element.get("name"),
        "origin=", element.get("origin"),
        "rotation=", element.get("rotation"),
        "verts=", len(element.get("vertices") or {}),
    )
