"""Gera prévias pixeladas da Fase 1. Não altera assets do mod."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent / "previas"
RUNE = ROOT / "src/main/resources/assets/nymora_runas/textures/codex"
OUT.mkdir(exist_ok=True)

LEATHER = (92, 58, 38, 255)
LEATHER_DK = (62, 38, 26, 255)
LEATHER_LT = (118, 76, 48, 255)
IRON = (92, 78, 68, 255)
IRON_DK = (58, 48, 42, 255)
RUST = (122, 72, 42, 255)
GOLD = (156, 122, 62, 255)
GOLD_DK = (110, 84, 42, 255)
PAPER = (232, 214, 176, 255)
PAPER_DK = (206, 184, 142, 255)
INK = (72, 48, 32, 255)
RED = (141, 48, 37, 255)
RIBBON = (132, 36, 32, 255)


def load_rune(name):
    im = Image.open(RUNE / name).convert("RGBA")
    return im


def paste_rune(dst, rune, xy, scale=1):
    glyph = rune.resize((rune.width * scale, rune.height * scale), Image.NEAREST)
    dst.alpha_composite(glyph, xy)


def draw_item():
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    for y in range(4, 29):
        for x in range(6, 27):
            px[x, y] = LEATHER
    for y in range(4, 29):
        px[6, y] = LEATHER_DK
        px[26, y] = LEATHER_LT
    for x in range(6, 27):
        px[x, 4] = LEATHER_LT
        px[x, 28] = LEATHER_DK
    # spine
    for y in range(5, 28):
        px[8, y] = LEATHER_DK
        px[9, y] = LEATHER
    # rusted corners
    for x, y in ((6, 4), (7, 4), (6, 5), (25, 4), (26, 4), (26, 5), (6, 27), (6, 28), (7, 28), (25, 28), (26, 28), (26, 27)):
        px[x, y] = IRON
    px[6, 4] = RUST
    px[26, 28] = RUST
    # dull clasp
    for y in range(14, 19):
        for x in range(24, 29):
            px[x, y] = GOLD_DK
    px[26, 16] = GOLD
    px[27, 16] = IRON
    # ribbon
    for y in range(28, 32):
        px[12, y] = RIBBON
        px[13, y] = RIBBON
    px[12, 31] = (90, 24, 22, 255)
    kar = load_rune("r1.png")
    paste_rune(img, kar, (12, 11), 1)
    img.save(OUT / "grimorio_mago_item_pixel_32.png")
    img.resize((256, 256), Image.NEAREST).save(OUT / "grimorio_mago_item_pixel.png")


def page_base(w, h):
    img = Image.new("RGBA", (w, h), (28, 20, 16, 255))
    d = ImageDraw.Draw(img)
    d.rectangle((18, 16, w - 19, h - 17), fill=LEATHER_DK, outline=IRON_DK)
    d.rectangle((28, 26, w // 2 - 8, h - 27), fill=PAPER)
    d.rectangle((w // 2 + 8, 26, w - 29, h - 27), fill=PAPER)
    d.rectangle((w // 2 - 6, 30, w // 2 + 6, h - 31), fill=LEATHER)
    return img, d


def draw_pages():
    img, d = page_base(640, 400)
    try:
        font = ImageFont.truetype("georgia.ttf", 18)
        small = ImageFont.truetype("georgia.ttf", 13)
    except OSError:
        font = ImageFont.load_default()
        small = font
    d.text((48, 40), "Fundamentos", fill=RED, font=font)
    d.text((48, 68), "A corrente nasce de um gesto.", fill=INK, font=small)
    d.text((48, 86), "A borda decide se ela fica.", fill=INK, font=small)
    # magic circle
    cx, cy, r = 168, 230, 78
    d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=INK)
    d.ellipse((cx - r + 14, cy - r + 14, cx + r - 14, cy + r - 14), outline=GOLD_DK)
    d.line((cx, cy - r, cx, cy + r), fill=PAPER_DK)
    d.line((cx - r, cy, cx + r, cy), fill=PAPER_DK)
    paste_rune(img, load_rune("r0.png"), (cx - 8, cy - r - 22), 1)
    paste_rune(img, load_rune("r1.png"), (cx + r + 6, cy - 8), 1)
    paste_rune(img, load_rune("r2.png"), (cx - 8, cy + r + 6), 1)
    paste_rune(img, load_rune("r3.png"), (cx - r - 22, cy - 8), 1)
    d.text((48, 330), "Cuidado: sem limite, a luz escapa.", fill=RED, font=small)
    d.text((360, 40), "Notas de campo", fill=RED, font=font)
    d.text((360, 70), "O anel interno guarda a origem.", fill=INK, font=small)
    d.text((360, 88), "O segundo anel conduz a memoria.", fill=INK, font=small)
    d.ellipse((430, 140, 560, 270), outline=INK)
    d.ellipse((454, 164, 536, 246), outline=GOLD_DK)
    paste_rune(img, load_rune("r4.png"), (488, 196), 1)
    paste_rune(img, load_rune("r5.png"), (400, 300), 1)
    d.text((424, 304), "O selo segura a passagem.", fill=INK, font=small)
    d.text((360, 340), "A ordem se descobre no ensaio.", fill=RED, font=small)
    img.save(OUT / "grimorio_mago_paginas_pixel.png")


def draw_cover():
    img = Image.new("RGBA", (640, 360), (28, 20, 16, 255))
    d = ImageDraw.Draw(img)
    d.rectangle((40, 30, 250, 330), fill=LEATHER, outline=LEATHER_DK)
    d.rectangle((48, 38, 242, 322), outline=IRON)
    for box in ((40, 30, 58, 48), (232, 30, 250, 48), (40, 312, 58, 330), (232, 312, 250, 330)):
        d.rectangle(box, fill=IRON)
    d.rectangle((228, 160, 258, 188), fill=GOLD_DK, outline=IRON_DK)
    paste_rune(img, load_rune("r1.png"), (128, 168), 2)
    d.rectangle((300, 40, 600, 320), fill=PAPER, outline=LEATHER_DK)
    d.ellipse((370, 90, 530, 250), outline=INK)
    d.ellipse((394, 114, 506, 226), outline=GOLD_DK)
    paste_rune(img, load_rune("r0.png"), (442, 162), 1)
    try:
        small = ImageFont.truetype("georgia.ttf", 14)
    except OSError:
        small = ImageFont.load_default()
    d.text((318, 270), "A forma se aprende no traco.", fill=INK, font=small)
    d.text((318, 290), "A funcao se prova no ensaio.", fill=RED, font=small)
    img.save(OUT / "grimorio_mago_capa_pixel.png")


if __name__ == "__main__":
    draw_item()
    draw_pages()
    draw_cover()
    print("ok", OUT)
