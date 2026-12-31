"""Replica o leitor MaskBlenderClip: o jogo nao abre .blend, abre este JSON."""
import json
from pathlib import Path

root = (Path(__file__).resolve().parents[2] / "")
clip_path = root / "src/main/resources/assets/etherealms_races/anim/oni_mask_v22.json"
bb_path = root / "modelos_bbmodel/oni/Oni_Skill_Mask.bbmodel"
oni_path = root / "modelos_bbmodel/oni/oni.bbmodel"
java_reader = (root / "src/main/java/etherealms/races/client/render/MaskBlenderClip.java").read_text(encoding="utf-8")
java_bb = (root / "src/main/java/etherealms/races/client/render/BbModel.java").read_text(encoding="utf-8")
java_motion = (root / "src/main/java/etherealms/races/client/render/MaskMotion.java").read_text(encoding="utf-8")
java_path = (root / "src/main/java/etherealms/races/client/render/MaskPath.java").read_text(encoding="utf-8")

clip = json.loads(clip_path.read_text(encoding="utf-8"))
need = ["t", "body", "head", "rarm", "larm", "rleg", "lleg", "mask", "scale", "crouch"]
frames = clip["frames"]
assert clip["name"] == "oni_mask_v22"
assert clip["source"].endswith(".blend")
assert len(frames) == 139
for fr in frames:
    for k in need:
        assert k in fr, k
    assert len(fr["body"]) == 3 and len(fr["mask"]) == 3 and len(fr["rarm"]) == 3

def at(time):
    t = max(0.0, min(clip["length"], time))
    if t <= frames[0]["t"]:
        return frames[0]
    if t >= frames[-1]["t"]:
        return frames[-1]
    i = 0
    while i < len(frames) - 2 and frames[i + 1]["t"] < t:
        i += 1
    a, b = frames[i], frames[i + 1]
    u = (t - a["t"]) / max(1e-4, b["t"] - a["t"])
    out = {"t": t}
    for k in ("crouch", "scale"):
        out[k] = a[k] + (b[k] - a[k]) * u
    for k in ("body", "head", "rarm", "larm", "rleg", "lleg", "mask"):
        out[k] = [a[k][j] + (b[k][j] - a[k][j]) * u for j in range(len(a[k]))]
    return out

samples = {t: at(t) for t in (0.0, 0.35, 1.10, 1.50, 2.20, 3.40, 3.60, 4.60)}
assert abs(samples[0.0]["mask"][1] - 12.6) < 0.05
assert abs(samples[1.50]["mask"][1] - 28.0) < 0.05
assert samples[2.20]["body"][0] < -20
assert abs(samples[4.60]["mask"][0] + 3.1) < 0.05

bb = json.loads(bb_path.read_text(encoding="utf-8"))
held = None
for animator in bb["animations"][0]["animators"].values():
    if animator.get("name") == "held_mask":
        held = animator["keyframes"]
assert held and all(abs(float(k["data_points"][0]["x"]) - 1.0) < 1e-6 for k in held)

oni = json.loads(oni_path.read_text(encoding="utf-8"))
assert oni.get("animations") in (None, [])

assert "oni_mask_v22.json" in java_reader
assert ".blend" not in java_bb.split("parseAnimations")[1][:800]
assert "MaskBlenderClip.ready()" in java_motion
assert "MaskBlenderClip.ready()" in java_path
assert "if (MaskBlenderClip.ready()) { applyClip" in java_motion

print("READER_OK frames", len(frames), "source", clip["source"])
for t, fr in samples.items():
    print(f"  t={t:.2f} mask={['%.2f' % v for v in fr['mask']]} body0={fr['body'][0]:.2f} scale={fr['scale']:.2f}")
print("BBMODEL_READER blend=no json_anim=yes")
print("PLAYBACK MaskMotion/MaskPath wired to MaskBlenderClip")
print("DONMASK held_mask scale constant 1")
