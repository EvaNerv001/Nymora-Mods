"""Três Grimórios 32x32 desenhados pixel a pixel. Não substitui o asset do mod."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent
T = (0, 0, 0, 0)

# Paleta limitada, no intervalo de um item nativo.
PAL = {
    ".": T,
    "K": (28, 14, 14, 255),
    "D": (62, 22, 26, 255),
    "S": (84, 30, 34, 255),
    "M": (108, 40, 44, 255),
    "L": (128, 52, 54, 255),
    "H": (146, 64, 64, 255),
    "G": (108, 78, 28, 255),
    "g": (156, 116, 42, 255),
    "Y": (196, 154, 64, 255),
    "W": (228, 196, 96, 255),
    "P": (156, 136, 104, 255),
    "p": (198, 180, 142, 255),
    "I": (226, 212, 176, 255),
    "R": (88, 18, 24, 255),
    "r": (128, 28, 34, 255),
    "C": (162, 42, 46, 255),
    "A": (74, 26, 30, 255),
}

# A — Livro nativo: silhueta inclinada dos livros do Minecraft.
A = [
    "................................",
    "..................KKK...........",
    "................KKLHLKK.........",
    "..............KKLHHHHMKK........",
    "............KKLHHHHHHHHMKK......",
    "..........KKLHHYgHHHHHHHMKK.....",
    "........KKLHgHHHHHHHHHHHMMKK....",
    "......KKLHHHHHHggggHHHHHMMSSK...",
    "....KKLHHHHHHHggYYggHHHHMMSSK...",
    "...KLHHHHHHHHHggYWWYggHHHMMSSK..",
    "..KLHHHHHHHHHggYYWWYYggHHMMSSK..",
    ".KLgHHHHHHHHHHHggYWWYggHHHMgSK..",
    ".KSHgHHHHHHHHHHHggYYggHHHHgSSK..",
    ".KDSHHHHHHHHHHHHggggHHHHMMSSDK..",
    "..KDSHHHHHHHHHHHHHHHHHHMMSSDK...",
    "...KDSHHHHHHHHHHHHHHHHMMSSYDK...",
    "....KDSHHHHHHHHHHHHHMMSSYgDK....",
    ".....KDDgSSMMMMMMMMMMSSSDK......",
    "......KDppIIIIIIIIIIIpSDK.......",
    ".......KpIIIIIIIIIIIIIpK........",
    "........KIIIIIIIIIIIIIKRK.......",
    ".........KpIIIIIIIIIIpKrK.......",
    "..........KIIIIIIIIIIDRrK.......",
    "...........KpIIIIIIIpKRCrK......",
    "............KDIIIIIDKRrK........",
    ".............KDppIDKRrK.........",
    "..............KDDDDKRK..........",
    "...............KKKKRK...........",
    "..................K.............",
    "................................",
    "................................",
    "................................",
]

# B — Tomo frontal: silhueta reta, emblema grande, leitura imediata no slot.
B = [
    "................................",
    "..KKKKKKKKKKKKKKKKKKKKKKKKK.....",
    ".KYYgKHHHHHHHHHHHHHHHHHHgYYK....",
    ".KgYSKHHHHHHHHHHHHHHHHHHSYgK....",
    ".KGASKHHHHHHHHHHHHHHHHHHSAGK....",
    ".KDAgKHHHHHHHHHHHHHHHHHHSADK....",
    ".KDASKHHHHHHHHHHHHHHHHHHSADK....",
    ".KDASKHHHHHHHggggHHHHHHHSADK....",
    ".KDASKHHHHHHggYYggHHHHHHSADK....",
    ".KDASKHHHHHggYWWYggHHHHHSADK....",
    ".KDASKHHHHggYYWWYYggHHHHSADK....",
    ".KDASKHHHHHggYWWYggHHHHHSADK....",
    ".KDASKHHHHHHggYYggHHHHHHSADK....",
    ".KDASKHHHHHHHggggHHHHHHHSADK....",
    ".KDASKHHHHHHHHHHHHHHHHHHSADK....",
    ".KDASKHHHHHHHHHHHHHHHHHHSADK....",
    ".KDASKHHHHHHHHHHHHHHHHHHSADK....",
    ".KGASKHHHHHHHHHHHHHHHHHHSAGK....",
    ".KgYSKHHHHHHHHHHHHHHHHHHSYgK....",
    ".KYYgKHHHHHHHHHHHHHHHHHHgYYK....",
    ".KIIIIIIIIIIIIIIIIIIIIIIIIK.....",
    ".KpIIIIIIIIIIIIIIIIIIIIIIpK.....",
    ".KPPPPPPPPPPPPPPPPPPPPPPPPK.....",
    ".KKKKKKKKKKKrrKKKKKKKKKKKK......",
    "............KrCrK...............",
    "............KrCrK...............",
    "............KRrRK...............",
    ".............KrK................",
    ".............KRK................",
    "..............K.................",
    "................................",
    "................................",
]

# C — Três quartos: lombada visível, páginas laterais, marcador carmesim.
C = [
    "................................",
    "................................",
    "........KKKKKKKKKKKKKKKK........",
    "......KKYYgHHHHHHHHHHgYYKK......",
    "....KKLHHYSHHHHHHHHHHSYgMLKK....",
    "...KASSHHHHHHHHHHHHHHHHHSAIPpK..",
    "..KDASSHHHHHHHHHHHHHHHHHSApIPpK.",
    "..KDASSHHHHHHggggHHHHHHHSApIPpK.",
    "..KDASSHHHHHHggYYggHHHHHSApIPpK.",
    "..KDASSHHHHHggYWWYggHHHHSApIPpK.",
    "..KDASSHHHHggYYWWYYggHHHSApIPpK.",
    "..KDASSHHHHHHggYWWYggHHHSApIPpK.",
    "..KDASSHHHHHHHggYYggHHHHSApIPpK.",
    "..KDASSHHHHHHHHggggHHHHHSApIPpK.",
    "..KDASSHHHHHHHHHHHHHHHHHSApIPpK.",
    "..KDASSHHHHHHHHHHHHHHHHHSApIPpK.",
    "..KDASSHHHHHHHHHHHHHHHHHSApIPpK.",
    "..KDASSHHHHHHHHHHHHHHHHHSApIPpK.",
    "...KDASSHHHHHHHHHHHHHHHHSApIPpK.",
    "....KDgYSHHHHHHHHHHHHHSYgAIPpK..",
    ".....KDYYIIIIIIIIIIIIIIYYIPDK...",
    "......KDpIIIIIIIIIIIIIIpPDK.....",
    ".......KDIIIIIIIIIIIIIIIDK......",
    "........KKKKKKKrrKKKKKKKK.......",
    "..............KrCrK.............",
    "..............KrCrK.............",
    "..............KRrRK.............",
    "...............KrK..............",
    "...............KRK..............",
    "................K...............",
    "................................",
    "................................",
]


def validate(name, rows):
    if len(rows) != 32:
        raise SystemExit(f"{name}: {len(rows)} linhas")
    for i, row in enumerate(rows):
        if len(row) != 32:
            raise SystemExit(f"{name} linha {i}: {len(row)} colunas")
        bad = set(row) - set(PAL)
        if bad:
            raise SystemExit(f"{name} linha {i}: chars {bad}")


def paint(rows):
    im = Image.new("RGBA", (32, 32), T)
    px = im.load()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            px[x, y] = PAL[ch]
    return im


def colors_used(im):
    return sorted({im.getpixel((x, y)) for y in range(32) for x in range(32) if im.getpixel((x, y))[3]})


def inventory_slot(icon16):
    slot = Image.new("RGBA", (18, 18), (139, 139, 139, 255))
    d = ImageDraw.Draw(slot)
    d.rectangle((0, 0, 17, 17), outline=(55, 55, 55, 255))
    d.rectangle((1, 1, 16, 16), outline=(255, 255, 255, 255))
    slot.paste(icon16, (1, 1), icon16)
    return slot


def main():
    items = [("a_nativo", A), ("b_frontal", B), ("c_tres_quartos", C)]
    rendered = []
    for name, rows in items:
        validate(name, rows)
        im = paint(rows)
        im.save(OUT / f"{name}.png")
        im.resize((32, 32), Image.Resampling.NEAREST).save(OUT / f"{name}_real.png")
        im.resize((256, 256), Image.Resampling.NEAREST).save(OUT / f"{name}_x8.png")
        im.resize((512, 512), Image.Resampling.NEAREST).save(OUT / f"{name}_x16.png")
        inv = im.resize((16, 16), Image.Resampling.NEAREST)
        inv.save(OUT / f"{name}_inventario_16.png")
        inv.resize((128, 128), Image.Resampling.NEAREST).save(OUT / f"{name}_inventario_16_x8.png")
        inventory_slot(inv).resize((144, 144), Image.Resampling.NEAREST).save(OUT / f"{name}_slot.png")
        print(name, "cores", len(colors_used(im)), "opacos", sum(1 for y in range(32) for x in range(32) if im.getpixel((x, y))[3]))
        rendered.append((name, im, inv))

    font = ImageFont.load_default()
    sheet = Image.new("RGBA", (1080, 860), (18, 14, 12, 255))
    d = ImageDraw.Draw(sheet)
    titles = ["A  Livro nativo", "B  Tomo frontal", "C  Tres quartos"]
    for i, ((name, im, inv), title) in enumerate(zip(rendered, titles)):
        x = 36 + i * 350
        d.text((x, 16), title, fill=(230, 220, 200, 255), font=font)
        d.text((x, 36), "ampliado x8 nearest", fill=(180, 168, 148, 255), font=font)
        sheet.alpha_composite(im.resize((256, 256), Image.Resampling.NEAREST), (x, 56))
        d.text((x, 324), "tamanho real 32x32", fill=(180, 168, 148, 255), font=font)
        sheet.alpha_composite(im, (x, 344))
        d.text((x + 56, 324), "inventario 16x16", fill=(180, 168, 148, 255), font=font)
        sheet.alpha_composite(inv.resize((96, 96), Image.Resampling.NEAREST), (x + 56, 344))
        sheet.alpha_composite(inventory_slot(inv).resize((72, 72), Image.Resampling.NEAREST), (x + 176, 356))
        d.text((x, 456), "slot", fill=(180, 168, 148, 255), font=font)
    # faixa inferior com as tres em tamanho real, lado a lado
    d.text((36, 500), "Tamanho real 32x32", fill=(230, 220, 200, 255), font=font)
    for i, (_, im, _) in enumerate(rendered):
        sheet.alpha_composite(im, (36 + i * 80, 524))
    d.text((36, 572), "Inventario 16x16, ampliado nearest", fill=(230, 220, 200, 255), font=font)
    for i, (_, _, inv) in enumerate(rendered):
        sheet.alpha_composite(inv.resize((128, 128), Image.Resampling.NEAREST), (36 + i * 160, 596))
    sheet.save(OUT / "comparacao_alternativas.png")
    print("ok", OUT)


if __name__ == "__main__":
    main()
