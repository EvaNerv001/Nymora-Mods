"""Gera unholy_summon_cute.bbmodel e unholy_summon_shadow.bbmodel a partir de unholy_summon.bbmodel (o original NÃO é alterado).
Mesmos ossos e animações; muda proporções (escala por osso, os filhos acompanham) e a textura. Rode: python gerar_imp_variantes.py"""
import json, base64, io, os, colorsys
from PIL import Image
D = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
src = json.load(open(os.path.join(D, "unholy_summon.bbmodel")))
tex = Image.open(os.path.join(D, "unholy_summon.png")).convert("RGBA")

# osso -> (escala xyz em torno do pivô, deslocamento xyz). Ossos não listados = 1.
VARIANTS = {
 "cute": dict(
  bones={"imp": ((.72, .72, .72), (0, 0, 0)), "body": ((1.3, 1.05, 1.3), (0, 0, 0)),
         "head": ((1.55, 1.5, 1.55), (0, 0, 0)), "jaw": ((1.5, 1.5, 1.5), (0, 0, 0)),
         "horn_right": ((.9, .75, .9), (0, 0, 0)), "horn_left": ((.9, .75, .9), (0, 0, 0)),
         "right_arm": ((1.25, .65, 1.25), (0, 0, 0)), "left_arm": ((1.25, .65, 1.25), (0, 0, 0)),
         "right_forearm": ((1.2, .7, 1.2), (0, 0, 0)), "left_forearm": ((1.2, .7, 1.2), (0, 0, 0)),
         "right_leg": ((1.35, .62, 1.35), (0, 0, 0)), "left_leg": ((1.35, .62, 1.35), (0, 0, 0)),
         "right_wing": ((.9, .9, .9), (0, 0, 0)), "left_wing": ((.9, .9, .9), (0, 0, 0)),
         "imp_tail_a": ((1.2, 1.2, .75), (0, 0, 0))},
  color=lambda h, s, v: (0.995 if h > .9 or h < .05 else h, min(1, s * 1.15), min(1, v * 2.4 + .05))),
 "shadow": dict(
  bones={"imp": ((.8, .8, .8), (0, 0, 0)), "body": ((.8, 1.3, .8), (0, 0, 0)),
         "head": ((.9, 1.0, .95), (0, 0, 0)), "jaw": ((.9, 1, .95), (0, 0, 0)),
         "horn_right": ((1.0, 2.0, 1.0), (0, 0, 0)), "horn_left": ((1.35, .7, 1.35), (0, 0, 0)),
         "right_arm": ((.75, 1.7, .75), (0, 0, 0)), "left_arm": ((.75, 1.7, .75), (0, 0, 0)),
         "right_forearm": ((.75, 1.5, .75), (0, 0, 0)), "left_forearm": ((.75, 1.5, .75), (0, 0, 0)),
         "right_leg": ((.8, 1.55, .8), (0, 0, 0)), "left_leg": ((.8, 1.55, .8), (0, 0, 0)),
         "right_wing": ((1.3, 1.3, 1.0), (0, 0, 0)), "left_wing": ((1.3, 1.3, 1.0), (0, 0, 0)),
         "imp_tail_a": ((.8, .8, 1.5), (0, 0, 0)), "imp_tail_b": ((.8, .8, 1.5), (0, 0, 0)),
         "imp_tail_c": ((.8, .8, 1.5), (0, 0, 0)), "imp_tail_d": ((.8, .8, 1.5), (0, 0, 0))},
  color=lambda h, s, v: (0.12, 0.9, 1.0) if (s > .55 and v > .55) else (0.03, s * .5, min(1, v * 1.25 + .03))),
}

def build(name, cfg):
    d = json.loads(json.dumps(src))
    els = {e["uuid"]: e for e in d["elements"]}
    def walk(node, parent_map):
        if not isinstance(node, dict): return
        piv = node.get("origin", [0, 0, 0])
        s, t = cfg["bones"].get(node["name"], ((1, 1, 1), (0, 0, 0)))
        newp = parent_map(piv)
        m = lambda q: [newp[i] + s[i] * (q[i] - piv[i]) + t[i] for i in range(3)]
        # pivô do osso = ponto base (sem t extra nos filhos além do já embutido em m)
        node["origin"] = [round(x, 4) for x in newp]
        for c in node.get("children", []):
            if isinstance(c, str):
                e = els[c]
                for k in ("from", "to", "origin"):
                    e[k] = [round(x, 4) for x in m(e[k])]
            else:
                walk(c, m)
        # t do osso desloca o próprio osso e tudo abaixo dele
        node["origin"] = [round(x, 4) for x in m(piv)]
    for g in d["outliner"]: walk(g, lambda q: q)
    low = min(e["from"][1] for e in d["elements"])      # pés exatamente no chão (y=0)
    for e in d["elements"]:
        e["from"][1] -= low; e["to"][1] -= low; e["origin"][1] -= low
    def drop(n):
        n["origin"][1] -= low
        for c in n.get("children", []):
            if isinstance(c, dict): drop(c)
    for g in d["outliner"]: drop(g)
    im = tex.copy(); px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if a == 0: continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            h, s, v = cfg["color"](h, s, v)
            r, g, b = colorsys.hsv_to_rgb(h % 1, min(1, max(0, s)), min(1, max(0, v)))
            px[x, y] = (int(r * 255), int(g * 255), int(b * 255), a)
    out = f"unholy_summon_{name}"
    im.save(os.path.join(D, out + ".png"))
    buf = io.BytesIO(); im.save(buf, "PNG")
    d["textures"][0]["source"] = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()
    d["textures"][0]["name"] = out + ".png"
    d["name"] = out
    json.dump(d, open(os.path.join(D, out + ".bbmodel"), "w"), separators=(",", ":"))
# OBSOLETO: use gerar_imp_fofo.py e gerar_imp_shadow.py
