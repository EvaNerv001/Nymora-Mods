"""Compõe o layout real do Codex com os PNGs do mod. Não é arte conceitual."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
LIVE = ROOT / "src/main/resources/assets/nymora_runas/textures"
ANTES = Path(__file__).resolve().parent / "antes"
OUT = Path(__file__).resolve().parent / "render"
OUT.mkdir(exist_ok=True)

BROWN = (57, 41, 30, 255)
RED = (141, 48, 37, 255)
FAINT = (166, 120, 80, 255)
GOLD = (184, 146, 74, 255)
IRON = (108, 98, 88, 255)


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


def text(draw, s, xy, fill, fnt):
    draw.text(xy, s, fill=fill, font=fnt)


def center(draw, s, cx, y, fill, fnt):
    w = draw.textlength(s, font=fnt)
    draw.text((cx - w / 2, y), s, fill=fill, font=fnt)


def button(draw, s, x, y, w, refined=False, hover=False):
    draw.rectangle((x + 2, y + 1, x + w - 3, y + 18), fill=(104, 64, 45, 48) if not hover else (141, 48, 37, 64))
    if refined:
        metal = RED if hover else IRON
        rivet = GOLD
        draw.rectangle((x + 1, y, x + 4, y), fill=metal)
        draw.rectangle((x + 1, y, x + 1, y + 3), fill=metal)
        draw.rectangle((x + w - 5, y, x + w - 2, y), fill=metal)
        draw.rectangle((x + w - 2, y, x + w - 2, y + 3), fill=metal)
        draw.rectangle((x + 1, y + 19, x + 4, y + 19), fill=metal)
        draw.rectangle((x + 1, y + 16, x + 1, y + 19), fill=metal)
        draw.rectangle((x + w - 5, y + 19, x + w - 2, y + 19), fill=metal)
        draw.rectangle((x + w - 2, y + 16, x + w - 2, y + 19), fill=metal)
        draw.point((x + 2, y + 1), fill=rivet)
        draw.point((x + w - 3, y + 1), fill=rivet)
    draw.line((x + 5, y, x + w - 6, y), fill=RED if hover else FAINT)
    draw.line((x + 5, y + 19, x + w - 6, y + 19), fill=RED if hover else FAINT)
    center(draw, s, x + w / 2, y + 5, RED if hover else BROWN, font(11))


def rule(draw, mid, y, refined):
    if refined:
        draw.line((mid - 58, y, mid + 58, y), fill=GOLD)
        draw.rectangle((mid - 60, y - 1, mid - 58, y + 1), fill=IRON)
        draw.rectangle((mid + 58, y - 1, mid + 60, y + 1), fill=IRON)
        draw.rectangle((mid - 1, y - 1, mid + 1, y + 1), fill=RED)
    else:
        draw.line((mid - 58, y, mid + 58, y), fill=(139, 96, 57, 112))
        draw.rectangle((mid - 1, y - 1, mid + 1, y + 1), fill=RED)


def assets(tag):
    if tag == "antes":
        return {
            "folio": ANTES / "folio.png",
            "cover": ANTES / "cover.png",
            "ribbon": ANTES / "ribbon.png",
            "item": ANTES / "grimorio.png",
            "map": LIVE / "codex/ink/v5.png",
            "ink": LIVE / "codex/ink",
        }
    return {
        "folio": LIVE / "gui/folio.png",
        "cover": LIVE / "gui/cover.png",
        "ribbon": LIVE / "gui/ribbon.png",
        "item": LIVE / "item/grimorio.png",
        "map": LIVE / "codex/ink/v5.png",
        "ink": LIVE / "codex/ink",
    }


def book(tag, refined):
    a = assets(tag)
    canvas = Image.new("RGBA", (420, 260), (0, 0, 0, 0))
    blit(canvas, a["folio"], (0, 0))
    blit(canvas, a["ribbon"], (30, -2))
    blit(canvas, a["ribbon"], (376, -2))
    return canvas, ImageDraw.Draw(canvas), a


def render(tag, refined=False):
    f = font(11)
    title = font(12)
    canvas, d, a = book(tag, refined)
    center(d, "G R I M Ó R I O", 106, 30, RED, title)
    if refined:
        rule(d, 106, 43, True)
    blit(canvas, a["map"], (52, 47), (108, 108))
    center(d, "N Y M O R A", 106, 159, BROWN, f)
    text(d, "Sob a cinza das eras, uma escrita", (29, 176), BROWN, f)
    text(d, "ainda respira.", (29, 189), BROWN, f)
    center(d, "Índice  ·  1 / 2", 313, 29, RED, f)
    if refined:
        rule(d, 313, 43, True)
    chapters = [("I", "Fundamentos da Magia", "3"), ("II", "Alfabeto Ancestral", "5"),
                ("III", "Aprendizado Rúnico", "7"), ("IV", "Combinações", "15"),
                ("V", "Instrumentos", "17"), ("VI", "Círculo da Travessia", "19")]
    for i, (ch, name, num) in enumerate(chapters):
        y = 54 + i * 20
        text(d, ch, (232, y), RED, f)
        text(d, name, (255, y), BROWN, f)
        text(d, num, (378, y), RED, f)
    center(d, "0 de 6 dominadas", 276, 223, RED, f)
    canvas.resize((840, 520), Image.NEAREST).save(OUT / f"{tag}_indice.png")

    page, d, a = book(tag, refined)
    center(d, "Capítulo I", 106, 31, RED, title)
    center(d, "Fundamentos da Magia", 313, 31, RED, title)
    rule(d, 106, 46, refined)
    rule(d, 313, 46, refined)
    lines = [
        "A magia começa por uma pergunta.",
        "Onde nasce a corrente? O que a",
        "impede de se perder?",
        "",
        "AER desperta a essência. KAR dá",
        "um limite ao que nasceu.",
    ]
    y = 54
    for line in lines:
        text(d, line, (31, y), BROWN, f)
        y += 13
    for i in range(6):
        blit(page, a["ink"] / f"r{i}.png", (46 + i * 24, 168), (21, 21))
    text(d, "Observe as figuras e altere", (238, 54), BROWN, f)
    text(d, "uma condição. A tinta registra", (238, 67), BROWN, f)
    text(d, "o que você demonstrar.", (238, 80), BROWN, f)
    text(d, "‹ Voltar", (28, 223), RED, f)
    text(d, "Índice", (146, 223), RED, f)
    center(d, "3", 106, 223, BROWN, f)
    center(d, "4", 312, 223, BROWN, f)
    text(d, "Avançar ›", (346, 223), RED, f)
    page.resize((840, 520), Image.NEAREST).save(OUT / f"{tag}_leitura.png")

    study, d, a = book(tag, refined)
    center(d, "KAR  ·  Limite", 106, 31, RED, title)
    text(d, "KAR fecha o que AER abriu.", (29, 56), BROWN, f)
    text(d, "Sem borda, a corrente escapa.", (29, 69), BROWN, f)
    blit(study, LIVE / "codex/r1.png", (90, 118), (32, 32))
    center(d, "Desconhecida", 106, 202, RED, f)
    center(d, "Ofício da pena", 313, 31, RED, title)
    text(d, "Apoie a pena na luz. Siga cada", (235, 58), BROWN, f)
    text(d, "traço e descubra o que desperta.", (235, 71), BROWN, f)
    button(d, "Iniciar estudo", 242, 174, 142, refined=refined)
    center(d, "Assistência   não", 313, 201, BROWN, f)
    text(d, "‹ Voltar", (28, 223), RED, f)
    text(d, "Índice", (146, 223), RED, f)
    study.resize((840, 520), Image.NEAREST).save(OUT / f"{tag}_estudo.png")

    strip = Image.new("RGBA", (420, 280), (18, 12, 10, 255))
    blit(strip, a["cover"], (16, 10))
    blit(strip, a["item"], (260, 40), (128, 128))
    blit(strip, a["ribbon"], (300, 190), (24, 64))
    strip.resize((840, 560), Image.NEAREST).save(OUT / f"{tag}_capa_item.png")


def sheet(name):
    before = Image.open(OUT / f"antes_{name}.png").convert("RGBA")
    after = Image.open(OUT / f"depois_{name}.png").convert("RGBA")
    w, h = before.size
    canvas = Image.new("RGBA", (w * 2 + 24, h + 36), (18, 12, 10, 255))
    canvas.paste(before, (8, 28))
    canvas.paste(after, (w + 16, 28))
    d = ImageDraw.Draw(canvas)
    f = font(16)
    d.text((8, 6), "ANTES", fill=(220, 200, 170, 255), font=f)
    d.text((w + 16, 6), "DEPOIS", fill=(220, 200, 170, 255), font=f)
    canvas.save(OUT / f"comparacao_{name}.png")


if __name__ == "__main__":
    import sys
    if len(sys.argv) > 1 and sys.argv[1] == "comparar":
        render("antes", refined=False)
        render("depois", refined=True)
        for name in ("indice", "leitura", "estudo", "capa_item"):
            sheet(name)
        print("compared")
    else:
        render(sys.argv[1], refined=len(sys.argv) > 2 and sys.argv[2] == "refined")
        print("rendered", sys.argv[1])
