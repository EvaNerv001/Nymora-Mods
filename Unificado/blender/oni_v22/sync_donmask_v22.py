import json
from pathlib import Path

root = (Path(__file__).resolve().parents[2] / "")
bb_path = root / "modelos_bbmodel/oni/Oni_Skill_Mask.bbmodel"
model = json.loads(bb_path.read_text(encoding="utf-8"))
anim = model["animations"][0]
print("clip", anim.get("name"), "len", anim.get("length"))
updated = 0
for animator in anim["animators"].values():
    if animator.get("name") != "held_mask":
        continue
    template = animator["keyframes"][0]
    animator["keyframes"] = []
    for t in (0.0, 4.6):
        k = dict(template)
        k["channel"] = "scale"
        k["time"] = t
        k["interpolation"] = "linear"
        k["data_points"] = [{"x": "1", "y": "1", "z": "1"}]
        animator["keyframes"].append(k)
    updated = len(animator["keyframes"])
print("held_mask scale keys", updated, "constant 1; MaskPath.hold owns V22 scale")
bb_path.write_text(json.dumps(model, separators=(",", ":")), encoding="utf-8")
