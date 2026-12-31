"""Prévia dos diagramas do Codex. Não substitui o teste no jogo."""
from math import cos, pi, sin
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
LIVE = ROOT / "src/main/resources/assets/nymora_runas/textures"
OUT = Path(__file__).resolve().parent
ORDER = [4, 1, 5, 0, 3, 2]
BROWN = (57, 41, 30, 255)
RED = (141, 48, 37, 255)
FAINT = (166, 120, 80, 255)
GOLD = (184, 146, 74, 255)
DX = [0, 53, 0, -53]
DY = [-53, 0, 53, 0]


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


def fill(dst, box, color):
    ImageDraw.Draw(dst).rectangle(box, fill=color)


def line(dst, x, y, a, b, color, w):
    n = max(1, max(abs(a - x), abs(b - y)))
    for i in range(n + 1):
        u = x + (a - x) * i // n - w // 2
        v = y + (b - y) * i // n - w // 2
        fill(dst, (u, v, u + w - 1, v + w - 1), color)


def ring(dst, x, y, radius, opening, color):
    for i in range(96):
        a = i * pi / 48
        if cos(a - opening) > 0.974:
            continue
        u = x + round(cos(a) * radius)
        v = y + round(sin(a) * radius)
        fill(dst, (u - 1, v - 1, u + 1, v + 1), color)


def rune(dst, i, x, y, size):
    blit(dst, LIVE / f"codex/ink/r{i}.png", (x - size // 2, y - size // 2), (size, size))


def flame(dst, x, y):
    fill(dst, (x - 4, y - 4, x + 4, y + 4), (255, 175, 40, 85))
    fill(dst, (x - 2, y - 2, x + 2, y + 2), RED)
    fill(dst, (x - 1, y - 3, x + 1, y + 1), GOLD)


def spark(dst, x, y, tx, ty, phase):
    u = (phase * 0.42) % 1
    px = x + round((tx - x) * u)
    py = y + round((ty - y) * u)
    fill(dst, (px - 1, py - 1, px + 1, py + 1), GOLD)


def seals(dst, cx, cy, radius, phase):
    ring(dst, cx, cy, radius, phase * 0.55, FAINT)
    ring(dst, cx, cy, max(10, radius - 11), -phase * 0.38, GOLD)
    for i in range(6):
        a = -pi / 2 + i * pi / 3
        rx = cx + round(cos(a) * radius)
        ry = cy + round(sin(a) * radius)
        line(dst, cx, cy, rx, ry, (141, 48, 37, 80), 1)
        rune(dst, ORDER[i], rx, ry, 16)
    flame(dst, cx, cy)
    spark(dst, cx, cy, cx + round(cos(phase) * radius), cy + round(sin(phase) * radius), phase)


def page():
    canvas = Image.new("RGBA", (420, 260), (0, 0, 0, 0))
    blit(canvas, LIVE / "gui/folio.png", (0, 0))
    blit(canvas, LIVE / "gui/ribbon.png", (30, -2))
    blit(canvas, LIVE / "gui/ribbon.png", (376, -2))
    return canvas, ImageDraw.Draw(canvas)


def title(draw, left, right):
    f = font(12)
    draw.text((106 - draw.textlength(left, font=f) / 2, 32), left, fill=RED, font=f)
    draw.text((313 - draw.textlength(right, font=f) / 2, 32), right, fill=RED, font=f)


def save(canvas, name):
    canvas.resize((840, 520), Image.NEAREST).save(OUT / name)


def main():
    OUT.mkdir(exist_ok=True)
    phase = 0.8
    body = font(11)

    c, d = page()
    title(d, "Capítulo I", "Fundamentos da Magia")
    d.text((31, 54), "A magia começa por uma pergunta.", fill=BROWN, font=body)
    d.text((31, 67), "Onde nasce a corrente?", fill=BROWN, font=body)
    seals(c, 106, 128, 28, phase)
    d.text((31, 176), "Cada fundamento governa um gesto.", fill=BROWN, font=body)
    save(c, "capitulo_i.png")

    c, d = page()
    title(d, "Capítulo III", "Aprendizado Rúnico")
    d.text((31, 54), "Cada traço tem direção e ordem.", fill=BROWN, font=body)
    ring(c, 79, 110, 26, phase * 0.8, FAINT)
    rune(c, ORDER[1], 79, 110, 22)
    flame(c, 79, 90)
    blit(c, LIVE / "item/cinzel.png", (117, 80), (48, 48))
    line(c, 109, 124, 149, 100, FAINT, 1)
    spark(c, 109, 124, 149, 100, phase)
    save(c, "capitulo_iii.png")

    c, d = page()
    title(d, "Capítulo V", "Instrumentos")
    blit(c, LIVE / "item/cinzel.png", (39, 60), (52, 52))
    line(c, 89, 94, 117, 94, FAINT, 1)
    spark(c, 89, 94, 117, 94, phase)
    seals(c, 143, 92, 24, phase)
    d.text((31, 150), "O pincel conduz a tinta.", fill=BROWN, font=body)
    save(c, "capitulo_v.png")

    c, d = page()
    title(d, "Capítulo IX", "A Travessia")
    seals(c, 106, 118, 34, phase)
    ring(c, 106, 118, 46, phase * 0.2, (166, 120, 80, 112))
    d.text((238, 54), "Seis fundamentos podem", fill=BROWN, font=body)
    d.text((238, 67), "participar de uma passagem.", fill=BROWN, font=body)
    save(c, "capitulo_ix.png")

    c, d = page()
    title(d, "Capítulo XI", "Colapso da Matéria")
    ring(c, 106, 108, 30, phase * 1.4, RED)
    ring(c, 106, 108, 18, -phase, FAINT)
    for i in range(6):
        a = -pi / 2 + i * pi / 3
        rune(c, ORDER[i], 106 + round(cos(a) * 26), 108 + round(sin(a) * 26), 15)
    d.text((31, 158), "A barreira poderá devolver tudo.", fill=BROWN, font=body)
    save(c, "capitulo_xi.png")
    print("wrote", OUT)


if __name__ == "__main__":
    main()
