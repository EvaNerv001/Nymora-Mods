"""Três texturas 32x32 novas do item Grimório. Não altera o mod."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
OUT = Path(__file__).resolve().parent
KAR = Image.open(ROOT / "src/main/resources/assets/nymora_runas/textures/codex/r1.png").convert("RGBA")

# Contraste alto para slot escuro. Sem ruído.
K = (18, 12, 10, 255)
D = (46, 26, 22, 255)
L = (78, 42, 32, 255)
M = (112, 60, 44, 255)
H = (148, 82, 58, 255)
S = (36, 20, 18, 255)
P = (236, 220, 184, 255)
Q = (196, 168, 124, 255)
I0 = (46, 44, 42, 255)
I1 = (96, 92, 86, 255)
I2 = (156, 150, 140, 255)
G0 = (118, 86, 34, 255)
G1 = (184, 144, 62, 255)
G2 = (226, 194, 102, 255)
R0 = (88, 22, 26, 255)
R1 = (150, 38, 40, 255)
R2 = (188, 64, 54, 255)
T = (0, 0, 0, 0)


def blank():
    return Image.new("RGBA", (32, 32), T)


def put(px, x, y, c):
    if 0 <= x < 32 and 0 <= y < 32:
        px[x, y] = c


def rect(px, x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            put(px, x, y, c)


def hline(px, x0, x1, y, c):
    for x in range(x0, x1 + 1):
        put(px, x, y, c)


def vline(px, x, y0, y1, c):
    for y in range(y0, y1 + 1):
        put(px, x, y, c)


def outline_opaque(im):
    src = im.copy()
    sp, px = src.load(), im.load()
    for y in range(32):
        for x in range(32):
            if sp[x, y][3]:
                continue
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < 32 and 0 <= ny < 32 and sp[nx, ny][3]:
                    px[x, y] = K
                    break
    return im


def paste_kar(im, xy):
    im.alpha_composite(KAR, xy)


def well(px, x0, y0, x1, y1):
    rect(px, x0, y0, x1, y1, S)
    hline(px, x0, x1, y0, D)
    vline(px, x0, y0, y1, D)


def iron_corner(px, x, y, dx, dy):
    put(px, x, y, I1)
    put(px, x + dx, y, I2)
    put(px, x, y + dy, I2)
    put(px, x + dx * 2, y, I0)
    put(px, x, y + dy * 2, I0)
    put(px, x + dx, y + dy, G1)


def ribbon(px, x, y):
    rect(px, x, y, x + 2, y + 3, R1)
    vline(px, x, y, y + 3, R0)
    vline(px, x + 2, y, y + 2, R2)
    put(px, x + 1, y + 4, R0)


def proposta_a():
    """Tomo frontal: lombada, capa, fecho e KAR oficial."""
    im = blank()
    px = im.load()
    # silhueta em degraus
    rect(px, 5, 3, 25, 26, L)
    rect(px, 4, 4, 26, 25, L)
    # lombada
    rect(px, 4, 4, 7, 25, D)
    vline(px, 7, 4, 25, S)
    for y in (7, 13, 19):
        put(px, 5, y, I2)
        put(px, 6, y, I1)
    # capa com luz no alto/esquerda
    rect(px, 8, 4, 25, 25, M)
    hline(px, 8, 25, 4, H)
    hline(px, 8, 24, 5, H)
    vline(px, 8, 4, 24, H)
    hline(px, 9, 25, 25, D)
    vline(px, 25, 5, 25, D)
    # nicho escuro para o glifo oficial
    well(px, 8, 7, 23, 23)
    # páginas
    rect(px, 6, 26, 24, 27, P)
    hline(px, 7, 23, 28, Q)
    # fecho fora do glifo
    rect(px, 26, 13, 29, 17, G0)
    rect(px, 27, 14, 28, 16, I1)
    put(px, 27, 15, G2)
    # cantos
    iron_corner(px, 4, 4, 1, 1)
    iron_corner(px, 26, 4, -1, 1)
    iron_corner(px, 4, 25, 1, -1)
    iron_corner(px, 26, 25, -1, -1)
    paste_kar(im, (8, 8))
    ribbon(px, 14, 28)
    return outline_opaque(im)


def proposta_b():
    """Três quartos: topo e corte das folhas, capa em perspectiva."""
    im = blank()
    px = im.load()
    # topo das páginas
    for i, y in enumerate(range(4, 8)):
        hline(px, 9 + i, 22 + i, y, P if y < 6 else Q)
    hline(px, 10, 24, 4, P)
    # lombada inclinada
    for y in range(8, 25):
        x = 5 + (y - 8) // 6
        put(px, x, y, D)
        put(px, x + 1, y, D)
        put(px, x + 2, y, S)
    # capa
    for y in range(8, 25):
        x0 = 8 + (y - 8) // 6
        x1 = 24 + (y - 8) // 8
        for x in range(x0, x1 + 1):
            c = H if y < 11 or x == x0 else (D if x == x1 or y > 22 else M)
            put(px, x, y, c)
    # corte direito das folhas
    for y in range(8, 26):
        x = 25 + (y - 8) // 8
        put(px, x, y, P)
        put(px, x + 1, y, Q)
        put(px, x + 2, y, Q)
    # base
    hline(px, 7, 26, 25, Q)
    hline(px, 8, 25, 26, P)
    # nicho do glifo, inteiro sobre a capa
    well(px, 7, 9, 23, 23)
    iron_corner(px, 8, 8, 1, 1)
    iron_corner(px, 24, 8, -1, 1)
    iron_corner(px, 9, 24, 1, -1)
    iron_corner(px, 25, 24, -1, -1)
    # fecho
    rect(px, 27, 14, 30, 18, G0)
    put(px, 28, 16, G2)
    put(px, 29, 16, I1)
    paste_kar(im, (8, 9))
    ribbon(px, 15, 27)
    return outline_opaque(im)


def proposta_c():
    """Relicário: moldura de ferro, medalhão e KAR oficial."""
    im = blank()
    px = im.load()
    # corpo
    rect(px, 5, 3, 26, 26, I0)
    rect(px, 6, 4, 25, 25, I1)
    rect(px, 7, 5, 24, 24, L)
    # luz do couro
    hline(px, 8, 23, 6, M)
    vline(px, 8, 6, 23, M)
    hline(px, 8, 24, 24, D)
    vline(px, 24, 6, 24, D)
    # moldura com brilho
    hline(px, 6, 25, 4, I2)
    vline(px, 6, 4, 25, I2)
    hline(px, 6, 25, 25, I0)
    vline(px, 25, 4, 25, I0)
    # rebites
    for x, y in ((7, 5), (24, 5), (7, 24), (24, 24), (15, 4), (16, 25)):
        put(px, x, y, G2)
    # medalhão
    cx, cy, r = 16, 14, 11
    for y in range(32):
        for x in range(32):
            d = (x - cx) ** 2 + (y - cy) ** 2
            if (r - 1) ** 2 <= d <= r * r:
                put(px, x, y, G1)
            elif (r - 2) ** 2 <= d < (r - 1) ** 2:
                put(px, x, y, G0)
            elif d < (r - 2) ** 2:
                put(px, x, y, S)
    # páginas e fecho
    rect(px, 8, 26, 23, 27, P)
    hline(px, 9, 22, 28, Q)
    rect(px, 26, 13, 29, 17, G0)
    put(px, 27, 15, G2)
    paste_kar(im, (8, 6))
    ribbon(px, 14, 28)
    return outline_opaque(im)


def nn(im, scale):
    return im.resize((im.size[0] * scale, im.size[1] * scale), Image.NEAREST)


def font(size):
    try:
        return ImageFont.truetype(r"C:\Windows\Fonts\consola.ttf", size)
    except OSError:
        return ImageFont.load_default()


def slot_scene(icon32):
    icon16 = icon32.resize((16, 16), Image.NEAREST)
    scene = Image.new("RGBA", (18 * 9, 18), (0, 0, 0, 0))
    d = ImageDraw.Draw(scene)
    for i in range(9):
        x = i * 18
        d.rectangle((x, 0, x + 17, 17), fill=(139, 139, 139, 255))
        d.rectangle((x + 1, 1, x + 16, 16), fill=(55, 55, 55, 255))
        d.line((x, 0, x + 17, 0), fill=(255, 255, 255, 255))
        d.line((x, 0, x, 17), fill=(255, 255, 255, 255))
        d.line((x, 17, x + 17, 17), fill=(55, 55, 55, 255))
        d.line((x + 17, 0, x + 17, 17), fill=(55, 55, 55, 255))
    scene.alpha_composite(icon16, (4 * 18 + 1, 1))
    dark = Image.new("RGBA", scene.size, (12, 10, 12, 255))
    dark.alpha_composite(scene)
    return nn(dark, 8)


def hand_scene(icon32):
    scene = Image.new("RGBA", (160, 120), (16, 12, 14, 255))
    d = ImageDraw.Draw(scene)
    d.rectangle((108, 72, 159, 119), fill=(168, 124, 92, 255))
    d.rectangle((108, 72, 159, 78), fill=(196, 150, 112, 255))
    d.rectangle((108, 112, 159, 119), fill=(120, 84, 62, 255))
    scene.alpha_composite(nn(icon32, 3), (52, 18))
    return nn(scene, 3)


def sheet(name, icon):
    icon.save(OUT / f"{name}.png")
    nn(icon, 16).save(OUT / f"{name}_x16.png")
    slot_scene(icon).save(OUT / f"{name}_inventario.png")
    hand_scene(icon).save(OUT / f"{name}_mao.png")


def main():
    OUT.mkdir(exist_ok=True)
    props = {
        "proposta_a_frontal": proposta_a(),
        "proposta_b_tres_quartos": proposta_b(),
        "proposta_c_reliquia": proposta_c(),
    }
    for name, im in props.items():
        assert im.size == (32, 32)
        sheet(name, im)
        print(name, "ok")
    board = Image.new("RGBA", (3 * 540, 620), (16, 12, 12, 255))
    d = ImageDraw.Draw(board)
    f = font(18)
    labels = [
        ("proposta_a_frontal", "A  Tomo frontal"),
        ("proposta_b_tres_quartos", "B  Tres quartos"),
        ("proposta_c_reliquia", "C  Relicario"),
    ]
    for i, (name, label) in enumerate(labels):
        x = 14 + i * 540
        d.text((x, 10), label, fill=(220, 200, 170, 255), font=f)
        board.alpha_composite(Image.open(OUT / f"{name}_x16.png"), (x, 40))
        board.alpha_composite(nn(props[name], 4), (x, 560))
    board.save(OUT / "comparacao_propostas.png")


if __name__ == "__main__":
    main()
