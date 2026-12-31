"""Compõe a página do Codex com a amostra do colar."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
LIVE = ROOT / "src/main/resources/assets/nymora_runas/textures"
OUT = Path(__file__).resolve().parent
BROWN = (57, 41, 30, 255)
RED = (141, 48, 37, 255)


def font(size):
    try:
        return ImageFont.truetype(r"C:\Windows\Fonts\consola.ttf", size)
    except OSError:
        return ImageFont.load_default()


def blit(dst, src, xy, size=None):
    im = Image.open(src).convert("RGBA")
    if size:
        im = im.resize(size, Image.NEAREST)
    dst.alpha_composite(im, xy)


def main():
    canvas = Image.new("RGBA", (420, 260), (0, 0, 0, 0))
    blit(canvas, LIVE / "gui/folio.png", (0, 0))
    blit(canvas, LIVE / "gui/ribbon.png", (30, -2))
    blit(canvas, LIVE / "gui/ribbon.png", (376, -2))
    d = ImageDraw.Draw(canvas)
    f = font(11)
    title = font(12)
    d.text((58, 31), "Capítulo V", fill=RED, font=title)
    d.text((268, 31), "Instrumentos", fill=RED, font=title)
    blit(canvas, LIVE / "codex/necklace.png", (54, 54), (96, 96))
    d.text((31, 158), "O Colar da Permanência conserva", fill=BROWN, font=f)
    d.text((31, 171), "a memória da forma de seu", fill=BROWN, font=f)
    d.text((31, 184), "portador.", fill=BROWN, font=f)
    d.text((238, 54), "A matéria não desaparece durante", fill=BROWN, font=f)
    d.text((238, 67), "a travessia. Ela é desfeita em", fill=BROWN, font=f)
    d.text((238, 80), "incontáveis fragmentos.", fill=BROWN, font=f)
    d.text((28, 223), "‹ Voltar", fill=RED, font=f)
    d.text((146, 223), "Índice", fill=RED, font=f)
    canvas.resize((840, 520), Image.NEAREST).save(OUT / "pagina_colar.png")
    print("wrote", OUT / "pagina_colar.png")


if __name__ == "__main__":
    main()
