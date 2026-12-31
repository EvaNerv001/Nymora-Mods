import json
from pathlib import Path

p = (Path(__file__).resolve().parents[2] / "src/main/resources/assets/etherealms_races/anim/oni_mask_v22.json")
d = json.loads(p.read_text(encoding="utf-8"))
print("name", d.get("name"), "fps", d.get("fps"), "len", d.get("length"), "frames", len(d["frames"]), "bytes", p.stat().st_size)
print("keys", sorted(d["frames"][0].keys()))
for t in (0.0, 0.35, 0.65, 1.10, 1.50, 1.85, 2.20, 3.40, 3.60, 4.60):
    f = min(d["frames"], key=lambda x: abs(x["t"] - t))
    body = ",".join(f"{v:.1f}" for v in f["body"])
    head = ",".join(f"{v:.1f}" for v in f["head"])
    mask = ",".join(f"{v:.1f}" for v in f["mask"])
    rarm = ",".join(f"{v:.2f}" for v in f["rarm"])
    larm = ",".join(f"{v:.2f}" for v in f["larm"])
    rleg = ",".join(f"{v:.1f}" for v in f["rleg"])
    print(f"t={f['t']:.2f} body={body} head={head} scale={f['scale']:.2f} mask={mask} crouch={f['crouch']:.2f} rarm={rarm} larm={larm} rleg={rleg}")
