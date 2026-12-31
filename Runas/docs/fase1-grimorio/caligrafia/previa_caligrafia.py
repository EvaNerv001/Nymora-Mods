"""Prévia estática da caligrafia. Não substitui o teste no Minecraft."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
ASSETS = ROOT / "src/main/resources/assets/nymora_runas/textures"
OUT = Path(__file__).resolve().parent

PATHS = {
    "AER": [[4, 13, 8, 3, 12, 13], [7, 10, 9, 10]],
    "KAR": [[8, 1, 14, 8, 8, 15, 2, 8, 8, 1], [7, 8, 9, 8]],
    "LYN": [[1, 5, 6, 5, 10, 11, 15, 11], [1, 11, 6, 11, 10, 5, 15, 5]],
    "VEY": [[6, 3, 2, 8, 6, 13], [10, 3, 14, 8, 10, 13], [7, 8, 9, 8]],
    "THAR": [[3, 2, 8, 7, 13, 2], [8, 7, 8, 14], [4, 10, 8, 14, 12, 10]],
    "SEL": [[3, 3, 13, 3, 13, 13, 3, 13, 3, 3], [1, 8, 15, 8], [8, 5, 8, 11]],
}


def font(size):
    try:
        return ImageFont.truetype(r"C:\Windows\Fonts\georgia.ttf", size)
    except OSError:
        return ImageFont.load_default()


def draw_path(draw, path, color, width):
    pts = [(249 + path[i] * 8, 66 + path[i + 1] * 8) for i in range(0, len(path), 2)]
    draw.line(pts, fill=color, width=width)


def main():
    OUT.mkdir(exist_ok=True)
    folio = Image.open(ASSETS / "gui/folio.png").convert("RGBA")
    sheet = Image.new("RGBA", (folio.width * 2, folio.height * 3), (18, 12, 10, 255))
    names = list(PATHS)
    for n, name in enumerate(names):
        canvas = folio.copy()
        d = ImageDraw.Draw(canvas)
        d.text((48, 28), name, fill=(141, 48, 37, 255), font=font(12))
        d.text((236, 28), "Caligrafia", fill=(141, 48, 37, 255), font=font(12))
        guide = Image.open(ASSETS / f"codex/ink/guide{n}.png").convert("RGBA")
        faded = guide.copy()
        faded.putalpha(faded.getchannel("A").point(lambda a: int(a * 0.34)))
        canvas.alpha_composite(faded.resize((128, 128), Image.NEAREST), (249, 66))
        paths = PATHS[name]
        draw_path(d, paths[0], (57, 41, 30, 255), 4)
        if len(paths) > 1:
            draw_path(d, paths[1], (197, 144, 56, 180), 2)
        ox, oy = 249 + paths[0][0] * 8, 66 + paths[0][1] * 8
        d.ellipse((ox - 3, oy - 3, ox + 3, oy + 3), fill=(255, 207, 104, 255))
        d.text((250, 200), "Traço 2  ·  Orientação Arcana", fill=(141, 48, 37, 255), font=font(10))
        x = (n % 2) * folio.width
        y = (n // 2) * folio.height
        sheet.alpha_composite(canvas, (x, y))
    sheet.resize((sheet.width * 2, sheet.height * 2), Image.NEAREST).save(OUT / "previa_caligrafia.png")
    print("wrote", OUT / "previa_caligrafia.png")


if __name__ == "__main__":
    main()
