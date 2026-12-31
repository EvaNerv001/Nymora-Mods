"""Prévia estática das páginas corrigidas. Não substitui o teste no Minecraft."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
ASSETS = ROOT / "src/main/resources/assets/nymora_runas/textures"
OUT = Path(__file__).resolve().parent
SCALE = 2


def font(size):
    try:
        return ImageFont.truetype(r"C:\Windows\Fonts\georgia.ttf", size)
    except OSError:
        return ImageFont.load_default()


def load(rel):
    return Image.open(ASSETS / rel).convert("RGBA")


def blit(dst, src, x, y, w, h):
    dst.alpha_composite(src.resize((w, h), Image.NEAREST), (x, y))


def page(title_left, title_right, draw_left, draw_right=None):
    folio = load("gui/folio.png")
    canvas = folio.copy()
    d = ImageDraw.Draw(canvas)
    face = font(11)
    d.text((48, 28), title_left, fill=(141, 48, 37, 255), font=face)
    d.text((250, 28), title_right, fill=(141, 48, 37, 255), font=face)
    draw_left(canvas, d)
    if draw_right:
        draw_right(canvas, d)
    d.text((96, 224), "‹  Índice", fill=(141, 48, 37, 255), font=face)
    d.text((346, 224), "Avançar ›", fill=(141, 48, 37, 255), font=face)
    return canvas.resize((canvas.width * SCALE, canvas.height * SCALE), Image.NEAREST)


def wrap(draw, text, x, y, width, fill):
    face = font(10)
    words = text.split()
    line = ""
    for word in words:
        trial = (line + " " + word).strip()
        if draw.textlength(trial, font=face) <= width:
            line = trial
        else:
            draw.text((x, y), line, fill=fill, font=face)
            y += 13
            line = word
    if line:
        draw.text((x, y), line, fill=fill, font=face)
        y += 13
    return y


def essence(canvas, cx, cy, radius):
    d = ImageDraw.Draw(canvas)
    for i in range(18):
        a = i * 3.1415 / 9
        x = cx + int(radius * 0.55 * __import__("math").cos(a))
        y = cy + int(radius * 0.32 * __import__("math").sin(a * 1.3))
        d.rectangle((x, y, x + 2, y + 2), fill=(255, 207, 104, 255) if i % 2 == 0 else (166, 120, 80, 255))
    d.ellipse((cx - 3, cy - 3, cx + 3, cy + 3), fill=(255, 207, 104, 255))


def main():
    OUT.mkdir(exist_ok=True)
    pen = load("item/cinzel.png")
    collar = load("codex/necklace.png")
    circle = load("codex/ink/v5.png")
    letters = "ABCDEHIMNORSUV"

    def index_left(c, d):
        essence(c, 106, 101, 46)
        d.text((78, 158), "N Y M O R A", fill=(57, 41, 30, 255), font=font(10))
        wrap(d, "Sob a cinza das eras, uma escrita ainda respira.", 29, 176, 158, (57, 41, 30, 255))

    page("G R I M Ó R I O", "Índice", index_left).save(OUT / "pagina_indice.png")

    def cap1(c, d):
        wrap(d, "A magia começa por uma pergunta. Onde nasce a corrente? O que a impede de se perder?", 31, 54, 150, (57, 41, 30, 255))

    def cap1b(c, d):
        essence(c, 313, 92, 34)

    page("Capítulo I", "Fundamentos da Magia", cap1, cap1b).save(OUT / "pagina_capitulo_i.png")

    def alpha(c, d, offset, origin):
        for i in range(7):
            ch = letters[i + offset]
            glyph = load(f"codex/ink/letter_{ch.lower()}.png")
            cx, cy = origin + 24 + (i % 3) * 51, 54 + 17 + (i // 3) * 50
            blit(c, glyph, cx - 18, cy - 18, 36, 36)
            d.text((cx - 4, cy + 18), ch, fill=(141, 48, 37, 255), font=font(10))

    page("Capítulo II", "Alfabeto Ancestral", lambda c, d: alpha(c, d, 0, 31), lambda c, d: alpha(c, d, 7, 238)).save(OUT / "pagina_capitulo_ii.png")

    def oficio_text(c, d):
        wrap(d, "Letras formam palavras. Os fundamentos governam a energia. Cada traço tem direção e ordem.", 31, 54, 150, (57, 41, 30, 255))

    def oficio_fig(c, d):
        blit(c, pen, 238 + 18, 54 + 8, 56, 56)
        essence(c, 238 + 112, 54 + 40, 18)

    page("Capítulo III", "Aprendizado Rúnico", oficio_text, oficio_fig).save(OUT / "pagina_capitulo_iii.png")

    def insc_fig(c, d):
        blit(c, pen, 31 + 16, 54 + 10, 56, 56)
        essence(c, 31 + 122, 54 + 40, 22)

    def insc_text(c, d):
        wrap(d, "O pincel conduz a tinta. A ordem dos traços vem da fórmula que você descobriu.", 238, 54, 150, (57, 41, 30, 255))

    page("Capítulo V", "Instrumentos de Inscrição", insc_fig, insc_text).save(OUT / "pagina_capitulo_v.png")

    def circ(c, d):
        blit(c, circle, 31, 54, 150, 150)

    def circ_text(c, d):
        wrap(d, "A borda guarda a origem. O segundo anel conduz a memória.", 238, 54, 150, (57, 41, 30, 255))
        d.text((238, 120), "NOVE CAUDAS ABREM O CAMINHO", fill=(141, 48, 37, 255), font=font(9))

    page("Capítulo VI", "Círculo da Travessia", circ, circ_text).save(OUT / "pagina_capitulo_vi.png")

    def colar(c, d):
        blit(c, collar, 31 + 27, 54, 96, 96)

    def colar_text(c, d):
        wrap(d, "O Colar da Permanência conserva a memória da forma de seu portador.", 238, 54, 150, (57, 41, 30, 255))

    page("Capítulo VIII", "Colar da Permanência", colar, colar_text).save(OUT / "pagina_capitulo_viii.png")

    def diss_text(c, d):
        wrap(d, "Veja como as marcas deixam seus lugares. Nenhum fragmento se perdeu. Foi a ordem que mudou.", 31, 54, 150, (57, 41, 30, 255))

    def diss_fig(c, d):
        d.ellipse((238 + 47, 54 + 8, 238 + 103, 54 + 64), outline=(166, 120, 80, 255))
        for i in range(6):
            rune = load(f"codex/ink/r{i}.png")
            blit(c, rune, 238 + 18 + i * 22 - 8, 54 + 28, 16, 16)

    page("Capítulo X", "Dissonância Corporal", diss_text, diss_fig).save(OUT / "pagina_capitulo_x.png")
    print("wrote", OUT)


if __name__ == "__main__":
    main()
