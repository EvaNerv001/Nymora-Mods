"""Apresenta o Pincel Rúnico atual. Não substitui o asset do mod."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
SRC = ROOT / "src/main/resources/assets/nymora_runas/textures/item/cinzel.png"
OUT = Path(__file__).resolve().parent


def font(size):
    try:
        return ImageFont.truetype(r"C:\Windows\Fonts\consola.ttf", size)
    except OSError:
        return ImageFont.load_default()


def main():
    OUT.mkdir(exist_ok=True)
    brush = Image.open(SRC).convert("RGBA")
    real = brush.copy()
    real.save(OUT / "pincel_atual_32.png")
    nearest = brush.resize((brush.width * 8, brush.height * 8), Image.NEAREST)
    nearest.save(OUT / "pincel_atual_32_x8.png")

    slot = Image.new("RGBA", (18, 18), (139, 139, 139, 255))
    draw = ImageDraw.Draw(slot)
    draw.rectangle((0, 0, 17, 17), outline=(55, 55, 55, 255))
    icon = brush.resize((16, 16), Image.NEAREST)
    slot.alpha_composite(icon, (1, 1))
    slot.resize((144, 144), Image.NEAREST).save(OUT / "pincel_atual_inventario_x8.png")

    sheet = Image.new("RGBA", (520, 220), (24, 18, 16, 255))
    d = ImageDraw.Draw(sheet)
    title = font(16)
    note = font(12)
    d.text((16, 12), "Pincel Rúnico atual — 32×32", fill=(232, 210, 170, 255), font=title)
    d.text((16, 34), "Referência artística nova não estava anexada. Asset do mod inalterado.", fill=(180, 150, 120, 255), font=note)
    sheet.alpha_composite(real.resize((32, 32), Image.NEAREST), (24, 70))
    d.text((20, 110), "inventário", fill=(200, 170, 130, 255), font=note)
    sheet.alpha_composite(nearest, (120, 64))
    d.text((120, 196), "nearest-neighbor ×8", fill=(200, 170, 130, 255), font=note)
    sheet.save(OUT / "pincel_atual_apresentacao.png")
    print("wrote", OUT)


if __name__ == "__main__":
    main()
