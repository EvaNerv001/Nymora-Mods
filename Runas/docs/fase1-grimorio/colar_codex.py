"""Renderiza o Colar da Permanência circular para a amostra do Codex."""
from pathlib import Path
from math import cos, radians, sin
import struct
import zlib

ROOT = Path(__file__).resolve().parents[2]
MODEL = ROOT / "art/models/permanence_necklace/circular/model.py"
LIVE = ROOT / "src/main/resources/assets/nymora_runas/textures/codex/necklace.png"
OUT = Path(__file__).resolve().parent / "colar"
OUT.mkdir(exist_ok=True)


def load_model():
    src = MODEL.read_text(encoding="utf8")
    cut = src.split("ids={e['uuid']", 1)[0]
    ns = {"__file__": str(MODEL), "__name__": "colar_modelo"}
    exec(cut, ns)
    return ns


def render(ns, n, scale, rot, mid):
    quads = ns["quads"]
    tex = ns["tex"]
    pixels = [bytes(4)] * (n * n)
    zbuf = [1e5] * (n * n)
    a = radians(rot)

    def screen(q):
        x, y, z = q
        return (n / 2 + (x * cos(a) - z * sin(a)) * scale, n / 2 - (y + mid) * scale, x * sin(a) + z * cos(a))

    for g, i, vs in quads:
        vs = list(map(screen, vs))
        x, y, z = vs[0]
        dx, dy, dz = [vs[1][k] - vs[0][k] for k in range(3)]
        ex, ey, ez = [vs[3][k] - vs[0][k] for k in range(3)]
        det = dx * ey - ex * dy
        if abs(det) < 0.00001:
            continue
        for j in range(max(0, int(min(v[1] for v in vs))), min(n, int(max(v[1] for v in vs)) + 1)):
            for k in range(max(0, int(min(v[0] for v in vs))), min(n, int(max(v[0] for v in vs)) + 1)):
                u = ((k + 0.5 - x) * ey - (j + 0.5 - y) * ex) / det
                v = ((j + 0.5 - y) * dx - (k + 0.5 - x) * dy) / det
                depth = z + u * dz + v * ez
                l = j * n + k
                if min(u, v) >= 0 and max(u, v) < 1 and depth < zbuf[l]:
                    zbuf[l] = depth
                    pixels[l] = tex(min(11, i), min(7, int(v * 8)), min(7, int((1 - u) * 8)))
    return pixels


def write_png(path, n, pixels):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))

    raw = b"".join(b"\0" + b"".join(pixels[i : i + n]) for i in range(0, n * n, n))
    path.write_bytes(
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", struct.pack(">2I5B", n, n, 8, 6, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(raw, 9))
        + chunk(b"IEND", b"")
    )


def main():
    ns = load_model()
    # Mesmo enquadramento da prévia frente, em 128x128 e fundo transparente.
    pixels = render(ns, 128, 16, 0, 3.4)
    write_png(LIVE, 128, pixels)
    write_png(OUT / "necklace_128.png", 128, pixels)
    print("wrote", LIVE)


if __name__ == "__main__":
    main()
