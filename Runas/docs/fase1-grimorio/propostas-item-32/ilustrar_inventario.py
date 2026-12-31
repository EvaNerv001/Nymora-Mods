"""Ilustra as alternativas 32x32 no inventário do Minecraft. Não altera o mod."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
VANILLA = ROOT / "vanilla"
ITEM = Path(__file__).resolve().parents[3] / "src/main/resources/assets/nymora_runas/textures/item"
T = (0, 0, 0, 0)


def load(path):
    return Image.open(path).convert("RGBA")


def to_slot(im):
    if im.size == (16, 16):
        return im
    return im.resize((16, 16), Image.Resampling.NEAREST)


def paste_item(inv, item, col, row, hotbar=False):
    x = 8 + col * 18
    y = 142 if hotbar else 84 + row * 18
    icon = to_slot(item)
    inv.alpha_composite(icon, (x + 1, y + 1))


def make_inventory(grimoire):
    inv = load(VANILLA / "inventory.png").crop((0, 0, 176, 166))
    items = {
        "cinzel": load(ITEM / "cinzel.png"),
        "vinculo": load(ITEM / "vinculo.png"),
        "colar": load(ITEM / "permanence_necklace.png"),
        "book": load(VANILLA / "book.png"),
        "enchanted": load(VANILLA / "enchanted_book.png"),
        "writable": load(VANILLA / "writable_book.png"),
        "bread": load(VANILLA / "bread.png"),
        "sword": load(VANILLA / "diamond_sword.png"),
        "compass": load(VANILLA / "compass.png"),
        "pearl": load(VANILLA / "ender_pearl.png"),
        "map": load(VANILLA / "map.png"),
        "grimorio": grimoire,
    }
    paste_item(inv, items["cinzel"], 0, 0, hotbar=True)
    paste_item(inv, items["grimorio"], 1, 0, hotbar=True)
    paste_item(inv, items["vinculo"], 2, 0, hotbar=True)
    paste_item(inv, items["colar"], 3, 0, hotbar=True)
    paste_item(inv, items["book"], 4, 0, hotbar=True)
    paste_item(inv, items["bread"], 5, 0, hotbar=True)
    paste_item(inv, items["sword"], 6, 0, hotbar=True)
    paste_item(inv, items["compass"], 7, 0, hotbar=True)
    paste_item(inv, items["pearl"], 8, 0, hotbar=True)

    paste_item(inv, items["grimorio"], 0, 0)
    paste_item(inv, items["enchanted"], 1, 0)
    paste_item(inv, items["writable"], 2, 0)
    paste_item(inv, items["map"], 3, 0)
    paste_item(inv, items["book"], 4, 0)
    paste_item(inv, items["cinzel"], 0, 1)
    paste_item(inv, items["vinculo"], 1, 1)
    paste_item(inv, items["colar"], 2, 1)
    return inv


def main():
    font = ImageFont.load_default()
    current = load(ITEM / "grimorio.png")
    alts = [
        ("Atual 64x64", current),
        ("A  Livro nativo", load(ROOT / "a_nativo.png")),
        ("B  Tomo frontal", load(ROOT / "b_frontal.png")),
        ("C  Tres quartos", load(ROOT / "c_tres_quartos.png")),
    ]

    scale = 3
    inv_w, inv_h = 176 * scale, 166 * scale
    sheet = Image.new("RGBA", (inv_w * 2 + 48, inv_h * 2 + 86), (24, 20, 18, 255))
    d = ImageDraw.Draw(sheet)
    d.text((16, 12), "Ilustracao no inventario  ·  escala de GUI 3  ·  nearest", fill=(230, 220, 200, 255), font=font)

    positions = [(16, 36), (32 + inv_w, 36), (16, 52 + inv_h), (32 + inv_w, 52 + inv_h)]
    for (title, tex), (x, y) in zip(alts, positions):
        inv = make_inventory(tex).resize((inv_w, inv_h), Image.Resampling.NEAREST)
        sheet.alpha_composite(inv, (x, y))
        d.text((x, y - 14), title, fill=(230, 220, 200, 255), font=font)
        inv.save(ROOT / f"inventario_{title.split()[0].lower().replace('ã','a')}.png")

    sheet.save(ROOT / "ilustracao_inventario.png")

    # close-up dos slots da hotbar
    close = Image.new("RGBA", (720, 220), (24, 20, 18, 255))
    cd = ImageDraw.Draw(close)
    cd.text((16, 12), "Hotbar em escala de GUI 3", fill=(230, 220, 200, 255), font=font)
    for i, (title, tex) in enumerate(alts):
        inv = make_inventory(tex)
        hotbar = inv.crop((0, 134, 176, 166)).resize((176 * 3, 32 * 3), Image.Resampling.NEAREST)
        # crop just the grimoire slot area plus neighbors
        slot = inv.crop((8 + 18, 142, 8 + 18 + 18, 142 + 18)).resize((18 * 6, 18 * 6), Image.Resampling.NEAREST)
        x = 16 + i * 176
        close.alpha_composite(slot, (x, 40))
        cd.text((x, 156), title, fill=(230, 220, 200, 255), font=font)
        slot.save(ROOT / f"slot_close_{i}.png")
    close.save(ROOT / "ilustracao_slots.png")
    print("saved", ROOT / "ilustracao_inventario.png")


if __name__ == "__main__":
    main()
