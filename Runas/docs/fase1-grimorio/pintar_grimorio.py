"""Redesenha o Grimório a partir da silhueta original. Glifo oficial KAR."""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
TEX = ROOT / "src/main/resources/assets/nymora_runas/textures"
ANTES = Path(__file__).resolve().parent / "antes"
KAR = Image.open(TEX / "codex/r1.png").convert("RGBA")

IRON = (108, 98, 88, 255)
IRON_D = (68, 60, 54, 255)
IRON_L = (148, 136, 122, 255)
GOLD = (168, 132, 72, 255)
GOLD_D = (118, 90, 48, 255)
GOLD_L = (196, 160, 92, 255)
LEATHER = (68, 40, 32, 255)
LEATHER_M = (92, 52, 38, 255)
LEATHER_D = (48, 28, 24, 255)
PAPER_RULE = (176, 146, 104, 255)
AMBER = (186, 132, 58, 255)
RED = (148, 42, 38, 255)


def put(px, x, y, c, w, h):
    if 0 <= x < w and 0 <= y < h and px[x, y][3]:
        px[x, y] = c


def put_any(px, x, y, c, w, h):
    if 0 <= x < w and 0 <= y < h:
        px[x, y] = c


def iron_corner(px, x, y, dx, dy, w, h, size=9):
    for i in range(size):
        put(px, x + dx * i, y, IRON_D, w, h)
        put(px, x, y + dy * i, IRON_D, w, h)
        if i < size - 1:
            put(px, x + dx * i, y + dy, IRON, w, h)
            put(px, x + dx, y + dy * i, IRON, w, h)
    put(px, x + dx, y + dy, IRON_L, w, h)
    put(px, x + dx * 2, y + dy * 2, GOLD, w, h)
    put(px, x + dx * 4, y, IRON, w, h)
    put(px, x, y + dy * 4, IRON, w, h)


def remap(im, table):
    px = im.load()
    w, h = im.size
    for y in range(h):
        for x in range(w):
            c = px[x, y]
            if c in table:
                px[x, y] = table[c]
    return im


def paste_kar(img, xy, scale=1):
    g = KAR.resize((16 * scale, 16 * scale), Image.NEAREST)
    img.alpha_composite(g, xy)


def paint_folio():
    im = Image.open(ANTES / "folio.png").convert("RGBA")
    # couro um pouco mais fundo; ouro fosco; papel permanece claro
    remap(im, {
        (112, 67, 51, 255): (86, 50, 38, 255),
        (152, 99, 66, 255): (108, 66, 48, 255),
        (116, 67, 41, 255): (90, 52, 36, 255),
        (197, 139, 69, 255): GOLD,
        (245, 206, 120, 255): GOLD_L,
        (119, 80, 46, 255): (96, 68, 42, 255),
    })
    px = im.load()
    w, h = im.size
    iron_corner(px, 5, 5, 1, 1, w, h)
    iron_corner(px, 414, 5, -1, 1, w, h)
    iron_corner(px, 5, 254, 1, -1, w, h)
    iron_corner(px, 414, 254, -1, -1, w, h)
    # anéis originais: só o metal do vinco, sem tocar o papel
    src = Image.open(ANTES / "folio.png").convert("RGBA")
    sp = src.load()
    for y in range(h):
        for x in range(203, 218):
            c = sp[x, y]
            if c == (245, 206, 120, 255) or c == (246, 227, 185, 255):
                px[x, y] = IRON_L
            elif c == (197, 139, 69, 255):
                px[x, y] = IRON
    # filete interno discreto, fora do texto
    for x in range(18, 200):
        put(px, x, 19, PAPER_RULE, w, h)
        put(px, x, 236, PAPER_RULE, w, h)
    for x in range(220, 402):
        put(px, x, 19, PAPER_RULE, w, h)
        put(px, x, 236, PAPER_RULE, w, h)
    for y in range(19, 237):
        put(px, 18, y, PAPER_RULE, w, h)
        put(px, 199, y, PAPER_RULE, w, h)
        put(px, 220, y, PAPER_RULE, w, h)
        put(px, 401, y, PAPER_RULE, w, h)
    im.save(TEX / "gui/folio.png")


def paint_cover():
    im = Image.open(ANTES / "cover.png").convert("RGBA")
    remap(im, {
        (197, 139, 69, 255): GOLD,
        (245, 206, 120, 255): GOLD_L,
        (187, 133, 69, 255): (150, 116, 64, 255),
        (255, 247, 209, 255): GOLD_L,
    })
    px = im.load()
    w, h = im.size
    # apaga o losango antigo
    for y in range(66, 182):
        for x in range(68, 160):
            if px[x, y][3]:
                px[x, y] = LEATHER
    iron_corner(px, 5, 5, 1, 1, w, h)
    iron_corner(px, 204, 5, -1, 1, w, h)
    iron_corner(px, 5, 254, 1, -1, w, h)
    iron_corner(px, 204, 254, -1, -1, w, h)
    cx, cy, r = 113, 124, 34
    for y in range(cy - r - 2, cy + r + 3):
        for x in range(cx - r - 2, cx + r + 3):
            d = (x - cx) ** 2 + (y - cy) ** 2
            if (r - 1) ** 2 <= d <= r ** 2:
                put_any(px, x, y, GOLD, w, h)
            elif (r - 3) ** 2 <= d < (r - 1) ** 2:
                put_any(px, x, y, GOLD_D, w, h)
            elif d < (r - 3) ** 2:
                put_any(px, x, y, LEATHER_D, w, h)
    for dx, dy in ((0, -r - 5), (0, r + 5), (-r - 5, 0), (r + 5, 0)):
        put_any(px, cx + dx, cy + dy, AMBER, w, h)
        put_any(px, cx + dx + 1, cy + dy, GOLD_D, w, h)
    paste_kar(im, (cx - 16, cy - 16), 2)
    # fecho fosco
    for y in range(114, 136):
        for x in range(186, 209):
            if px[x, y][3] and px[x, y][0] > 160:
                px[x, y] = GOLD if px[x, y][0] < 220 else GOLD_L
    im.save(TEX / "gui/cover.png")


def paint_ribbon():
    im = Image.open(ANTES / "ribbon.png").convert("RGBA")
    remap(im, {
        (238, 112, 65, 255): (176, 64, 54, 255),
        (210, 81, 54, 255): (164, 52, 46, 255),
        (245, 206, 120, 255): GOLD_L,
        (197, 139, 69, 255): GOLD,
    })
    px = im.load()
    w, h = im.size
    # costura discreta
    for y in range(3, 26, 4):
        if px[3, y][3]:
            px[3, y] = (114, 30, 40, 255)
        if px[8, y][3]:
            px[8, y] = (184, 56, 48, 255)
    im.save(TEX / "gui/ribbon.png")


def paint_item():
    im = Image.open(ANTES / "grimorio.png").convert("RGBA")
    remap(im, {
        (245, 206, 120, 255): GOLD_L,
        (197, 139, 69, 255): GOLD,
        (238, 112, 65, 255): (176, 64, 54, 255),
    })
    px = im.load()
    w, h = im.size
    # limpa o losango antigo no centro da capa
    for y in range(8, 20):
        for x in range(8, 21):
            r, g, b, a = px[x, y]
            if a and (r > 140 or (r > 90 and g < 70)):
                px[x, y] = (71, 36, 36, 255)
    paste_kar(im, (7, 7), 1)
    # cantos de ferro discretos, sem cobrir o fecho
    for x, y in ((8, 6), (21, 7), (6, 19)):
        if px[x, y][3]:
            px[x, y] = IRON
    im.save(TEX / "item/grimorio.png")


if __name__ == "__main__":
    paint_folio()
    paint_cover()
    paint_ribbon()
    paint_item()
    print("painted")
