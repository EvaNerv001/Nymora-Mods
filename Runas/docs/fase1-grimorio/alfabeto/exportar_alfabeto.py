"""Exporta o alfabeto oficial encontrado. Não inventa glifos."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
INK = ROOT / "src/main/resources/assets/nymora_runas/textures/codex/ink"
OUT = Path(__file__).resolve().parent
FOUND = "ABCDEHIMNORSUV"
MISSING = "FGJKLPQTWXYZ"
LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"


def font(size):
    try:
        return ImageFont.truetype(r"C:\Windows\Fonts\consola.ttf", size)
    except OSError:
        return ImageFont.load_default()


def main():
    OUT.mkdir(exist_ok=True)
    cell, pad, cols = 96, 18, 13
    rows = 2
    w = pad + cols * (cell + pad)
    h = 78 + rows * (cell + 36) + 28
    canvas = Image.new("RGBA", (w, h), (24, 18, 16, 255))
    draw = ImageDraw.Draw(canvas)
    title = font(20)
    label = font(16)
    note = font(13)
    draw.text((pad, 16), "Alfabeto Ancestral — conferência A–Z", fill=(232, 210, 170, 255), font=title)
    draw.text((pad, 42), "Glifos oficiais encontrados no projeto. Casas vazias = letra ausente, sem substituição.", fill=(180, 150, 120, 255), font=note)
    for i, ch in enumerate(LETTERS):
        col, row = i % cols, i // cols
        x = pad + col * (cell + pad)
        y = 72 + row * (cell + 36)
        draw.rectangle((x, y, x + cell - 1, y + cell - 1), outline=(120, 90, 60, 255))
        path = INK / f"letter_{ch.lower()}.png"
        if path.exists():
            glyph = Image.open(path).convert("RGBA").resize((cell - 16, cell - 16), Image.NEAREST)
            canvas.alpha_composite(glyph, (x + 8, y + 8))
            draw.text((x + cell / 2 - 6, y + cell + 6), ch, fill=(220, 190, 140, 255), font=label)
        else:
            draw.text((x + 28, y + 36), "?", fill=(141, 48, 37, 255), font=title)
            draw.text((x + cell / 2 - 6, y + cell + 6), ch, fill=(141, 48, 37, 255), font=label)
    dest = OUT / "alfabeto_ancestral_AZ.png"
    canvas.save(dest)
    print("found", FOUND)
    print("missing", MISSING)
    print("wrote", dest)


if __name__ == "__main__":
    main()
