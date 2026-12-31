"""Monta a folha oficial A-Z a partir das texturas do mod."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
INK = ROOT / "src/main/resources/assets/nymora_runas/textures/codex/ink"
OUT = Path(__file__).resolve().parent / "alfabeto_ancestral_AZ_oficial.png"
LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"


def font(size):
    try:
        return ImageFont.truetype(r"C:\Windows\Fonts\consola.ttf", size)
    except OSError:
        return ImageFont.load_default()


def main():
    missing = [ch for ch in LETTERS if not (INK / f"letter_{ch.lower()}.png").exists()]
    if missing:
        raise SystemExit("faltam " + "".join(missing))
    cell, pad, cols = 96, 16, 13
    w = pad + cols * (cell + pad)
    h = 70 + 2 * (cell + 34) + 20
    canvas = Image.new("RGBA", (w, h), (232, 214, 176, 255))
    draw = ImageDraw.Draw(canvas)
    title, label = font(20), font(16)
    draw.text((pad, 16), "Alfabeto Ancestral — A–Z", fill=(90, 42, 32, 255), font=title)
    for i, ch in enumerate(LETTERS):
        col, row = i % cols, i // cols
        x = pad + col * (cell + pad)
        y = 56 + row * (cell + 34)
        glyph = Image.open(INK / f"letter_{ch.lower()}.png").convert("RGBA")
        if glyph.size != (128, 128):
            raise SystemExit(f"{ch} nao esta em 128x128")
        glyph = glyph.resize((cell - 16, cell - 16), Image.Resampling.NEAREST)
        canvas.alpha_composite(glyph, (x + 8, y + 8))
        draw.text((x + cell / 2 - 6, y + cell + 4), ch, fill=(90, 42, 32, 255), font=label)
    canvas.save(OUT)
    print("wrote", OUT)


if __name__ == "__main__":
    main()
