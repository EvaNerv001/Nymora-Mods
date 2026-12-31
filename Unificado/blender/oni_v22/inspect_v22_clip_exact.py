import json
from pathlib import Path

p = (Path(__file__).resolve().parents[2] / "src/main/resources/assets/etherealms_races/anim/oni_mask_v22.json")
d = json.loads(p.read_text(encoding="utf-8"))
print("source", d.get("source"))
for t in (0.0, 0.35, 0.65, 1.10, 1.50, 1.85, 2.20, 3.40, 3.60, 4.52, 4.60):
    f = min(d["frames"], key=lambda x: abs(x["t"] - t))
    print(
        f"t={f['t']:.4f} scale={f['scale']:.4f} crouch={f['crouch']:.4f} "
        f"mask={f['mask']} body={f['body']} head={f['head']} "
        f"rarm={f['rarm']} rhand={f['rhand']} lhand={f['lhand']}"
    )
missing = []
need = ["t", "body", "head", "rarm", "larm", "rleg", "lleg", "mask", "scale", "crouch"]
for i, f in enumerate(d["frames"]):
    for k in need:
        if k not in f:
            missing.append((i, k))
print("missing", missing)
print("t_monotonic", all(d["frames"][i]["t"] <= d["frames"][i + 1]["t"] for i in range(len(d["frames"]) - 1)))
