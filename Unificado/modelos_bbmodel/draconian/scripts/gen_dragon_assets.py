#!/usr/bin/env python3
"""Gera os modelos do DRACONATO (modelos_bbmodel/draconian/) a partir dos dois modelos originais em tools/fontes/draconian/:

  draconian.bbmodel               modelo UNICO de ACESSORIOS (a skin do jogador nunca e trocada, como no Felino e no Oni), 2 variantes:
                                    estilo 1 (grupos ears1_* / tail1_*) = Dragon_style_1: 2 chifres curvos + cauda longa de 8 segmentos com nadadeira
                                    estilo 2 (grupos ears2_* / tail2_*) = Dragon_style_2: chifres com anel, crista, espinhos das costas e laterais da cauda
                                  O estilo escolhido na criacao liga so os grupos dele (igual ao Felino: RaceTraits.STYLE_MODEL).
                                  Corpo/cabeca/bracos/pernas dos arquivos originais (a "steve.png" de referencia) NAO entram: sao a skin do jogador.
  Draconian_Skill_Animations.bbmodel  ESCAMAS 3D da Armadura de Escamas (modelo de efeito: o nome tem "skill"): escamas 3D (placa + nervura) NASCENDO da pele,
                                  nos bracos (da mao para o ombro) e nas bochechas, cada uma com a sua animacao de crescimento, uma por uma.
                                  (por padrao o script gera SO este arquivo; o draconian.bbmodel so e regerado com a opcao --main)

TEXTURAS CLARAS (a cor escolhida na criacao e MULTIPLICADA pela textura, entao a textura tem que ser clara):
  - nome do cubo comeca com  skin_  -> cor das ESCAMAS (aba "Cor das escamas")  : corpo, ventre e membrana da cauda, escamas 3D
  - nome do cubo comeca com  horn_  -> cor dos CHIFRES (aba "Cor dos chifres")  : chifres, espinhos, crista, varetas da nadadeira
  - nome do cubo comeca com  ring_  -> SEM cor (fixa): o anel LARANJA do chifre do estilo 2 e um adereco
  - glow_*                          -> brilha e nao tinge (boca aberta do sopro de fogo)
Uso: python3 modelos_bbmodel/draconian/scripts/gen_dragon_assets.py     (Pillow + numpy)
"""
import base64, io, json, math, os, random, re, uuid
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, "..", "..", "..", "tools", "fontes", "draconian")   # Dragon_style_1/2.bbmodel (fontes; t1/t2/h1/h2.png são extraídos sozinhos daqui)
OUT = os.path.join(HERE, "..")                                                # modelos_bbmodel/draconian/
nu = lambda: str(uuid.uuid4())
r3 = lambda v: round(float(v), 4)

# ============================================================== texturas
def png64(img):
    b = io.BytesIO(); img.convert("RGBA").save(b, "PNG", optimize=True)
    return "data:image/png;base64," + base64.b64encode(b.getvalue()).decode()

def norm_quadrant(g, mean_out, spread, lo, hi):
    """Pega o padrao (luminancia) de um quadrante e o reescreve CLARO: media mean_out, variacao spread (o detalhe das escamas fica)."""
    z = (g - g.mean()) / max(1e-6, g.std())
    return np.clip(mean_out + spread * z, lo, hi)

def light_tail(path, size=512):
    """Textura de corpo/cauda 1024x1024 (4 quadrantes: escamas | ventre / membrana | espinhos) -> versao CLARA em tons de cinza, size x size."""
    g = np.asarray(Image.open(path).convert("L"), dtype=np.float64)
    h = g.shape[0] // 2
    q = {"LT": g[:h, :h], "RT": g[:h, h:], "LB": g[h:, :h], "RB": g[h:, h:]}
    # escamas mais escuras que o ventre: ventre claro = a cor escolhida "cheia", escamas um pouco mais fundas (o relevo continua)
    out = np.zeros_like(g)
    out[:h, :h] = norm_quadrant(q["LT"], 0.74, 0.15, 0.30, 1.00)
    out[:h, h:] = norm_quadrant(q["RT"], 0.96, 0.09, 0.55, 1.00)
    out[h:, :h] = norm_quadrant(q["LB"], 0.88, 0.10, 0.50, 1.00)
    out[h:, h:] = norm_quadrant(q["RB"], 0.80, 0.12, 0.40, 1.00)
    im = Image.fromarray((out * 255).astype(np.uint8), "L").convert("RGBA")
    return im.resize((size, size), Image.LANCZOS)

def is_orange(p):
    return p[3] > 0 and p[0] > 150 and p[0] - p[2] > 80

def light_horn(path, keep_orange):
    """Textura 32x32 dos chifres (cada face do cubo usa 1 pixel) -> cinza claro; os pixels LARANJA (anel) ficam como estao."""
    im = Image.open(path).convert("RGBA"); out = Image.new("RGBA", im.size, (0, 0, 0, 0))
    for y in range(im.size[1]):
        for x in range(im.size[0]):
            p = im.getpixel((x, y))
            if p[3] == 0: continue
            if keep_orange and is_orange(p): out.putpixel((x, y), p); continue
            L = (0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]) / 255.0
            v = float(np.clip(0.80 + (L - 0.26) / 0.26 * 0.9, 0.35, 1.0))
            c = int(v * 255); out.putpixel((x, y), (c, c, c, 255))
    return out

def mouth_tex():
    """Boca aberta de DRAGAO (estilo anime), 48x24: area (0,0)-(39,23) = a boca vista de frente (garganta com fogo, lingua, presas); pixels (40..42, 0) = dente claro, dente na sombra, vermelho escuro."""
    from PIL import ImageDraw
    W, H = 40, 24; im = Image.new("RGBA", (48, 24), (0, 0, 0, 0)); px = im.load()
    OUT = (22, 5, 12, 255)
    def inside(x, y):                                                   # abertura: retangulo bem arredondado (superelipse)
        dx = abs(x + .5 - W / 2) / (W / 2 - .5); dy = abs(y + .5 - H / 2 - .5) / (H / 2 - 1.2)
        return dx ** 2.8 + dy ** 2.4 <= 1
    for y in range(H):
        for x in range(W):
            if not inside(x, y): continue
            t = max(0.0, 1 - math.hypot((x - 20) / 13.0, (y - 13) / 8.0))     # brilho do fogo no fundo da garganta
            r, g, b = 70 + 185 * t, 8 + 120 * t * t, 14 + 30 * t * t * t
            if t > .62: r, g, b = 255, 150 + 100 * (t - .62) / .38, 40 + 160 * (t - .62) / .38     # miolo quase branco-amarelo
            px[x, y] = (int(min(255, r)), int(min(255, g)), int(min(255, b)), 255)
    for y in range(H):                                                   # lingua (embaixo, com um vinco no meio)
        for x in range(W):
            if inside(x, y) and y >= 15 + abs(x - 20) * 0.22 and abs(x - 20) < 11:
                c = (206, 70, 84) if y < 18 else (158, 40, 58)
                if x == 20 and y > 15: c = (112, 24, 42)
                px[x, y] = c + (255,)
    for y in range(H):                                                   # contorno escuro
        for x in range(W):
            if inside(x, y): continue
            if any(0 <= x + i < W and 0 <= y + j < H and inside(x + i, y + j) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))): px[x, y] = OUT
    d = ImageDraw.Draw(im)
    def tooth(cx, top, h, w, up):                                        # dente triangular afiado (ponta para baixo se "up" for False), claro a esquerda e na sombra a direita
        for k in range(h):
            half = max(0.0, w / 2.0 * (1 - k / float(h)) ** 1.7)
            y = top + k if not up else top - k
            for x in range(int(round(cx - half)), int(round(cx + half)) + 1):
                if 0 <= x < W and 0 <= y < H:
                    c = (255, 250, 235) if x <= cx else (222, 212, 196)
                    if x == int(round(cx - half)) or x == int(round(cx + half)) or k == h - 1: c = (96, 70, 66)     # fio escuro ao redor
                    px[x, y] = c + (255,)
    for cx in range(5, 36, 3):                                           # fileira de cima: dentes pequenos...
        if cx not in (8, 32): tooth(cx, 2, 4, 3, False)
    tooth(8, 2, 9, 5, False); tooth(32, 2, 9, 5, False)                  # ...e as PRESAS grandes
    for cx in range(8, 33, 4):                                           # fileira de baixo (menores, apontando para cima)
        if cx not in (12, 28): tooth(cx, H - 3, 3, 3, True)
    tooth(12, H - 3, 6, 4, True); tooth(28, H - 3, 6, 4, True)
    px[40, 0] = (255, 250, 235, 255); px[41, 0] = (222, 212, 196, 255); px[42, 0] = (46, 10, 14, 255)
    return im

def plate_tex():
    """32x32 das escamas 3D: quadro (0,0)-(8,8) = a face da escama (formato de escama, ponta para baixo, em tons de cinza: a cor tinge);
    pixel (9,0) = lateral escura, pixel (10,0) = crista clara."""
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    rows = [(0, 7), (0, 7), (0, 7), (0, 7), (1, 6), (1, 6), (2, 5), (3, 4)]          # silhueta: topo reto, afina ate a ponta
    shade = [0.52, 0.66, 0.84, 0.88, 0.90, 0.86, 0.80, 0.72]                         # de cima (sob a escama de cima) para a ponta
    for y, (a, b) in enumerate(rows):
        for x in range(a, b + 1):
            v = shade[y]
            if x in (a, b) and y > 1: v *= 0.74                                      # contorno escuro dos lados
            if y >= 2 and x in (3, 4) and y < 7: v = min(1.0, v + 0.14)              # fio de luz no meio (relevo)
            if (x + y) % 2 == 0 and 2 <= y <= 5: v *= 0.96                           # granulado
            c = int(max(0, min(1, v)) * 255); im.putpixel((x, y), (c, c, c, 255))
    im.putpixel((9, 0), (112, 112, 112, 255)); im.putpixel((10, 0), (248, 248, 248, 255))
    return im

# ============================================================== leitura dos modelos originais
def load_src(n):
    j = json.load(open(os.path.join(SRC, "Dragon_style_%d.bbmodel" % n), encoding="utf-8"))
    els = {e["uuid"]: e for e in j["elements"]}
    grp = {g["uuid"]: g for g in j["groups"]}
    def tree(o):
        g = grp[o["uuid"]]
        node = dict(name=g["name"], origin=g.get("origin", [0, 0, 0]), rotation=g.get("rotation", [0, 0, 0]), uuid=o["uuid"], cubes=[], kids=[])
        for c in o.get("children", []):
            if isinstance(c, str): node["cubes"].append(els[c])
            else: node["kids"].append(tree(c))
        return node
    return j, [tree(o) for o in j["outliner"]]

def find(nodes, name):
    for n in nodes:
        if n["name"] == name: return n
        r = find(n["kids"], name)
        if r: return r
    return None

def slug(s): return re.sub(r"[^a-z0-9]+", "_", s.lower()).strip("_")

def tex_info(e, tail_tex):
    """Qual textura/quadrante os rostos do cubo usam: devolve ('horn',) | ('tail', quadrante dominante)."""
    from collections import Counter
    c = Counter(); q = Counter()
    for f in e["faces"].values():
        t = f.get("texture"); c[t] += 1
        if t == tail_tex:
            u = f["uv"]; cx, cy = (u[0] + u[2]) / 2, (u[1] + u[3]) / 2
            q[("R" if cx >= 32 else "L") + ("B" if cy >= 32 else "T")] += 1
    return c, q

# ============================================================== construcao do modelo principal
class Builder:
    def __init__(self):
        self.elements = []; self.used = set()
    def name(self, base):
        n = base; i = 2
        while n in self.used: n = "%s_%d" % (base, i); i += 1
        self.used.add(n); return n
    def add_cube(self, src, new_name, tex_map):
        e = {k: v for k, v in src.items() if k in ("from", "to", "origin", "rotation", "inflate")}
        e.update(name=new_name, box_uv=False, render_order="default", locked=False, export=True, scope=0, type="cube", uuid=nu(), autouv=0, color=0)
        e["faces"] = {fn: {"uv": [r3(x) for x in f["uv"]], "texture": tex_map[f.get("texture")]} for fn, f in src["faces"].items()}
        self.elements.append(e); return e["uuid"]

def group(name, origin, rotation=(0, 0, 0)):
    return dict(name=name, origin=[r3(v) for v in origin], rotation=[r3(v) for v in rotation], uuid=nu(), children=[], color=0, export=True, isOpen=True, locked=False, visibility=True, autouv=0, mirror_uv=False, shade=True)

def build_main():
    b = Builder(); anims = {}
    textures = []
    def tex(name, img, uvw, uvh):
        textures.append({"path": "", "name": name, "folder": "", "namespace": "", "id": str(len(textures)), "width": img.size[0], "height": img.size[1], "uv_width": uvw, "uv_height": uvh,
                         "particle": False, "use_as_default": False, "layers_enabled": False, "sync_to_project": "", "render_mode": "default", "render_sides": "auto",
                         "frame_time": 1, "frame_order_type": "loop", "frame_order": "", "frame_interpolate": False, "visible": True, "internal": True, "saved": True,
                         "uuid": nu(), "source": png64(img)})
        return len(textures) - 1
    T_TAIL = {1: tex("dragon_scales_1", light_tail(os.path.join(SRC, "t1.png")), 64, 64), 2: tex("dragon_scales_2", light_tail(os.path.join(SRC, "t2.png")), 64, 64)}
    T_HORN = {1: tex("dragon_horn_1", light_horn(os.path.join(SRC, "h1.png"), False), 32, 32), 2: tex("dragon_horn_2", light_horn(os.path.join(SRC, "h2.png"), True), 32, 32)}
    T_MOUTH = tex("dragon_mouth", mouth_tex(), 48, 24)

    roots = []
    head = group("head", [0, 24, 0]); roots_after = []
    for st in (1, 2):
        j, nodes = load_src(st)
        tmap = {1: T_TAIL[st], 2: T_HORN[st], 0: T_TAIL[st]}
        def cubes_into(dst, node, force_prefix=None, ring_names=()):
            for e in node["cubes"]:
                if e["name"] in ("Head", "Hat Layer", "Body", "Body Layer") or "Layer" in e["name"]: continue   # a skin do jogador
                c, q = tex_info(e, 1)
                if c.get(0) and not c.get(1) and not c.get(2): continue                                     # so a textura de referencia (steve.png): nao entra
                horn_tex = bool(c.get(2))
                if any(rn in e["name"] for rn in ring_names): pre = "ring"
                elif horn_tex: pre = "horn"
                else:
                    top = q.most_common(1)[0][0] if q else "LT"
                    pre = "horn" if top == "RB" else "skin"                                                  # espinhos/crista/varetas = cor dos chifres; escamas, ventre e membrana = cor das escamas
                if force_prefix: pre = force_prefix
                nm = b.name("%s_%s" % (pre, slug(e["name"]) + "_s%d" % st))
                dst["children"].append(b.add_cube(e, nm, tmap))
        # ---- cauda: Tail 1 > Tail 2 ... Tail 8 > nadadeira esq/dir
        def convert_tail(node, depth):
            letter = "abcdefgh"[depth] if node["name"].startswith("Tail ") and node["name"][5:].isdigit() else None
            if node["name"].startswith("Tail Fin"):
                gname = "tail%d_fin_%s" % (st, "l" if node["name"].endswith("Left") else "r")
            else:
                gname = "tail%d_%s" % (st, letter)
            g = group(gname, node["origin"], node["rotation"])
            g["_src"] = node["uuid"]
            cubes_into(g, node)
            for k in node["kids"]: g["children"].append(convert_tail(k, depth + 1))
            return g
        tail1 = find(nodes, "Tail 1")
        troot = convert_tail(tail1, 0); roots_after.append(troot)
        # ---- animacao tail_wave (rotacao dos segmentos): copia para os novos grupos
        def collect(g, out):
            out.append(g)
            for k in g["children"]:
                if isinstance(k, dict): collect(k, out)
            return out
        newg = collect(troot, [])
        for a in j["animations"]:
            if a["name"] != "tail_wave": continue
            for g in newg:
                an = a["animators"].get(g["_src"])
                if not an or not an.get("keyframes"): continue
                kfs = []
                for kf in an["keyframes"]:
                    d = kf["data_points"][0]
                    kfs.append({"channel": kf["channel"], "data_points": [{"x": float(d["x"]), "y": float(d["y"]), "z": float(d["z"])}], "uuid": nu(), "time": kf["time"], "color": -1, "interpolation": kf.get("interpolation", "linear")})
                anims.setdefault("tail_wave", {"uuid": nu(), "name": "tail_wave", "loop": "loop", "override": False, "length": a["length"], "snapping": 24, "selected": False, "anim_time_update": "", "blend_weight": "", "start_delay": "", "loop_delay": "", "animators": {}})["animators"][g["uuid"]] = {"name": g["name"], "type": "bone", "keyframes": kfs}
        # ---- cabeca: chifres, crista
        e1 = group("ears%d_horns" % st, [0, 24, 0]); head["children"].append(e1)
        if st == 1:
            for srcname, gn in (("Left_Horn3", "horn_a"), ("Left_Horn4", "horn_b")):
                n = find(nodes, srcname); g = group(gn, n["origin"], n["rotation"]); cubes_into(g, n, force_prefix="horn"); e1["children"].append(g)
        else:
            for side, hn in (("L", "horn_l"), ("R", "horn_r")):
                n = find(nodes, "Horn2 " + side)
                gh = group(hn, n["origin"], n["rotation"])
                for e in n["cubes"]:
                    if "ring" in e["name"]: continue
                    nm = b.name("horn_%s_s2" % slug(e["name"])); gh["children"].append(b.add_cube(e, nm, tmap))
                gr = group("ring_" + side.lower(), n["origin"], n["rotation"])                                # anel laranja: grupo SEM cor (fixo)
                for e in n["cubes"]:
                    if "ring" in e["name"]: gr["children"].append(b.add_cube(e, b.name("ring_%s_s2" % slug(e["name"])), tmap))
                e1["children"].append(gh); e1["children"].append(gr)
            cr = find(nodes, "Head crest"); g = group("horn_crest", cr["origin"], cr["rotation"]); cubes_into(g, cr, force_prefix="horn"); e1["children"].append(g)
            back = find(nodes, "Back spikes"); gb = group("ears2_back", back["origin"], back["rotation"]); cubes_into(gb, back); roots_after.append(gb)
    # ---- boca aberta (sopro de fogo): so aparece enquanto o Draconato sopra (BbModel.breathOn)
    gm = group("breathon_mouth", [0, 24, 0])
    def box(name, f, t, un, uo):
        e = {"name": name, "box_uv": False, "render_order": "default", "locked": False, "export": True, "scope": 0, "type": "cube", "uuid": nu(), "autouv": 0, "color": 0,
             "from": f, "to": t, "origin": [0, 24, 0], "rotation": [0, 0, 0], "faces": {fn: {"uv": (un if fn == "north" else uo), "texture": T_MOUTH} for fn in ("north", "south", "east", "west", "up", "down")}}
        b.elements.append(e); gm["children"].append(e["uuid"])
    TOOTH, SHADE = [40, 0, 41, 1], [41, 0, 42, 1]
    box("glow_mouth_art", [-2.2, 23.95, -4.68], [2.2, 26.65, -4.62], [0, 0, 40, 24], [42, 0, 43, 1])         # a boca aberta (arte), brilha: o fogo está dentro
    for sx in (-1, 1):                                                                                        # duas PRESAS em 3D (2 cubos cada: base larga + ponta fina) saindo à frente da boca
        cx = sx * 1.42
        box("fang_base_%d" % sx, [cx - .24, 25.55, -4.98], [cx + .24, 26.45, -4.62], TOOTH, SHADE)
        box("fang_tip_%d" % sx, [cx - .13, 24.95, -4.90], [cx + .13, 25.55, -4.68], TOOTH, SHADE)
    head["children"].append(gm)

    outliner = [head] + roots_after
    return dict(model(textures, b.elements, outliner, list(anims.values()), "Draconian", 64, 64), _name="draconian.bbmodel")

def clean(g):
    """Tira campos internos e deixa so o formato do Blockbench; subgrupos viram objetos, cubos viram uuid."""
    o = {k: v for k, v in g.items() if not k.startswith("_")}
    o["children"] = [clean(c) if isinstance(c, dict) else c for c in g["children"]]
    return o

def model(textures, elements, outliner, animations, name, rw, rh):
    return {"meta": {"format_version": "4.10", "model_format": "free", "box_uv": False}, "name": name, "model_identifier": "", "visible_box": [1, 1, 0], "variable_placeholders": "",
            "variable_placeholder_buttons": [], "timeline_setups": [], "unhandled_root_fields": {}, "resolution": {"width": rw, "height": rh},
            "elements": elements, "outliner": [clean(g) for g in outliner], "textures": textures, "animations": animations}

# ============================================================== escamas 3D (modelo de efeito)
def rot(axis, deg):
    a = math.radians(deg); c, s = math.cos(a), math.sin(a)
    return {"x": np.array([[1, 0, 0], [0, c, -s], [0, s, c]]), "y": np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]]), "z": np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])}[axis]

def euler_zyx(R):
    """Angulos (graus) de x,y,z tais que R = Rz(z) . Ry(y) . Rx(x)  (a ordem do Blockbench e do BbModel)."""
    sb = -R[2][0]; sb = max(-1.0, min(1.0, sb)); b = math.asin(sb)
    if abs(math.cos(b)) > 1e-6: a = math.atan2(R[2][1], R[2][2]); c = math.atan2(R[1][0], R[0][0])
    else: a = 0.0; c = math.atan2(-R[0][1], R[1][1])
    return [math.degrees(a), math.degrees(b), math.degrees(c)]

def plate_basis(n, f):
    """Escama canonica: largura em x, comprimento para BAIXO (-y), espessura para FORA (-z). Devolve R que leva essa escama para a superficie de normal n,
    com a ponta livre apontando na direcao f:  colunas = [f x n, -f, -n]."""
    n = np.array(n, float); f = np.array(f, float)
    return np.stack([np.cross(f, n), -f, -n], axis=1)

def add_plate(elements, parent, name, O, n, f, w, h, t, tilt, delay, rng, rows_ctx=None):
    """Uma escama (placa + crista) como GRUPO com a animacao de crescimento. O = dobradica (topo da escama, a 'gap' da superficie)."""
    R = plate_basis(n, f) @ rot("x", tilt)
    g = group(name, O, euler_zyx(R))
    def cube(nm, lo, hi, uv_front, uv_side):
        e = {"name": nm, "box_uv": False, "render_order": "default", "locked": False, "export": True, "scope": 0, "type": "cube", "uuid": nu(), "autouv": 0, "color": 0,
             "from": [r3(O[i] + lo[i]) for i in range(3)], "to": [r3(O[i] + hi[i]) for i in range(3)], "origin": [r3(v) for v in O], "rotation": [0, 0, 0],
             "faces": {"north": {"uv": uv_front, "texture": 0}, "south": {"uv": uv_side, "texture": 0}, "east": {"uv": uv_side, "texture": 0}, "west": {"uv": uv_side, "texture": 0},
                       "up": {"uv": uv_side, "texture": 0}, "down": {"uv": uv_side, "texture": 0}}}
        elements.append(e); g["children"].append(e["uuid"])
    cube("skin_plate_" + name, (-w / 2, -h, -t), (w / 2, 0, 0), [0, 0, 8, 8], [9, 0, 10, 1])
    cube("skin_ridge_" + name, (-0.28, -h * 0.84, -t - 0.38), (0.28, -0.25, -t + 0.05), [10, 0, 11, 1], [10, 0, 11, 1])    # nervura central (relevo)
    parent["children"].append(g)
    return g

def grow_keys(delay, pop=0.30, over=1.18):
    mk = lambda tm, v, ip: {"channel": "scale", "data_points": [{"x": v, "y": v, "z": v}], "uuid": nu(), "time": r3(tm), "color": -1, "interpolation": ip}
    return [mk(0, 0.001, "linear"), mk(delay, 0.001, "linear"), mk(delay + pop * 0.6, over, "catmullrom"), mk(delay + pop, 1.0, "catmullrom")]

def build_scales():
    """ARMADURA DE ESCAMAS (Draconian_Skill_Animations.bbmodel), versao LIMPA para editar no Blockbench.
    Cada escama = 1 GRUPO (pivo na dobradica = topo da escama, ENTERRADO na pele) com rotacao em UM eixo so (sem angulos compostos) e 2 cubos 3D:
      skin_plate_*  a placa (formato de escama, textura plate_tex 32x32, recortada) e skin_ridge_*  a nervura central em relevo.
    A ponta livre se levanta TILT graus para fora (telhado de escamas). Fileiras da mao ao ombro; animacao 'dragon_scales' (2,4 s): cada escama brota da pele."""
    rng = random.Random(33)
    elements = []; anim_groups = []
    GROW = 2.4                                                                           # = ScaleState.GROW_LEN (Java)
    textures = [{"path": "", "name": "dragon_scale_plate", "folder": "", "namespace": "", "id": "0", "width": 32, "height": 32, "uv_width": 32, "uv_height": 32, "particle": False,
                 "use_as_default": False, "layers_enabled": False, "sync_to_project": "", "render_mode": "default", "render_sides": "auto", "frame_time": 1, "frame_order_type": "loop",
                 "frame_order": "", "frame_interpolate": False, "visible": True, "internal": True, "saved": True, "uuid": nu(), "source": png64(plate_tex())}]
    GAP, ROWS, Y0, DY, L, T, RH = -0.14, 11, 12.9, 0.98, 1.30, 0.30, 0.30                # GAP<0: base enterrada na pele | T espessura | RH altura da nervura
    TILT = 30.0
    FACE = {"f": "north", "k": "south", "o-": "west", "o+": "east", "h": "down"}         # face de FORA de cada tipo de escama
    def world(kind, O, u, d, h):
        """Coordenada local da escama (u = largura, d = para BAIXO, h = para FORA) -> mundo. Sem rotacao: so troca de eixo."""
        ox, oy, oz = O
        if kind == "f":  return [ox + u, oy - d, oz - h]
        if kind == "k":  return [ox + u, oy - d, oz + h]
        if kind == "o-": return [ox - h, oy - d, oz + u]
        if kind == "o+": return [ox + h, oy - d, oz + u]
        return [ox + u, oy - h, oz + d]                                                   # "h": embaixo da mao (a ponta aponta para +Z)
    def cube(name, kind, O, u0, u1, d0, d1, h0, h1, uv_out):
        a, b = world(kind, O, u0, d0, h0), world(kind, O, u1, d1, h1)
        lo = [min(a[i], b[i]) for i in range(3)]; hi = [max(a[i], b[i]) for i in range(3)]
        side = [9, 0, 10, 1]
        faces = {fn: {"uv": side, "texture": 0} for fn in ("north", "south", "east", "west", "up", "down")}
        faces[FACE[kind]] = {"uv": uv_out, "texture": 0}
        e = {"name": name, "box_uv": False, "render_order": "default", "locked": False, "export": True, "scope": 0, "type": "cube", "uuid": nu(), "autouv": 0, "color": 0,
             "from": [r3(v) for v in lo], "to": [r3(v) for v in hi], "origin": [r3(v) for v in O], "rotation": [0, 0, 0], "faces": faces}
        elements.append(e); return e["uuid"]
    def add_tile(parent, name, kind, O, w, ln, tilt, delay):
        ang = {"f": (tilt, 0, 0), "k": (-tilt, 0, 0), "o-": (0, 0, -tilt), "o+": (0, 0, tilt), "h": (tilt, 0, 0)}[kind]     # UM eixo so; ponta sempre para fora
        g = group(name, O, ang)
        g["children"].append(cube("skin_plate_" + name, kind, O, -w / 2, w / 2, 0, ln, 0, T, [0, 0, 8, 8]))
        g["children"].append(cube("skin_ridge_" + name, kind, O, -0.22, 0.22, ln * 0.10, ln * 0.80, T, T + RH, [10, 0, 11, 1]))
        parent["children"].append(g); anim_groups.append((g, delay))
    outliner = []
    for side, (gname, piv, cx, kout) in {"r": ("right_arm", [-5, 22, 0], -6.0, "o-"), "l": ("left_arm", [5, 22, 0], 6.0, "o+")}.items():
        arm = group(gname, piv); outliner.append(arm)
        sgn = -1.0 if kout == "o-" else 1.0
        for r in range(ROWS):
            ytop = Y0 + DY * r
            offs, w = ((-1.5, -0.5, 0.5, 1.5), 1.12) if r % 2 == 0 else ((-1.0, 0.0, 1.0), 1.5)
            for fi, kind in enumerate(("f", kout, "k")):                                  # frente, lado de FORA, costas (o de dentro encosta no tronco)
                for k, off in enumerate(offs):
                    d = 0.06 + 0.115 * r + 0.03 * fi + 0.02 * k + rng.uniform(0, 0.04)   # onda em ESPIRAL a partir da mao
                    if kind == "f":   O = [cx + off, ytop, -2 - GAP]
                    elif kind == "k": O = [cx - off, ytop, 2 + GAP]
                    else:             O = [cx + sgn * (2 + GAP), ytop, off]
                    add_tile(arm, "scale_%s_%d_%s%d" % (side, r, kind[0], k), kind, O, w, L, TILT + rng.uniform(-5.0, 5.0), d)
        for k, (ox, zs) in enumerate(((-1.0, -2.0), (1.0, -2.0), (-1.0, 0.0), (1.0, 0.0))):      # ponta da mao (base do braco): 4 placas
            add_tile(arm, "scale_%s_end%d" % (side, k), "h", [cx + ox, 12 - GAP, zs], 1.9, 1.95, 20.0 + rng.uniform(-4.0, 4.0), 0.06 + 0.02 * k)
    head = group("head", [0, 24, 0]); outliner.append(head)
    order = [(-2.7, 26.9), (-1.9, 27.9), (-1.1, 28.9), (-1.2, 26.6), (-0.4, 27.6), (0.4, 26.4), (0.2, 28.5), (1.1, 27.3)]       # rosto: bochechas, da mandibula a tempora (discreto)
    for s_, sx, kind in (("r", -1.0, "o-"), ("l", 1.0, "o+")):
        for i, (z, yt) in enumerate(order):
            add_tile(head, "scale_h_%s_%d" % (s_, i), kind, [sx * 4.36, yt, z], 1.05, 1.15, 26.0 + rng.uniform(-4.0, 4.0), 1.35 + 0.07 * i + rng.uniform(0, 0.08))
    def keys(d):
        mk = lambda tm, v, ip: {"channel": "scale", "data_points": [{"x": v, "y": v, "z": v}], "uuid": nu(), "time": r3(tm), "color": -1, "interpolation": ip}
        return [mk(0, 0.001, "linear"), mk(d, 0.001, "linear"), mk(d + 0.09, 1.22, "catmullrom"), mk(d + 0.19, 0.96, "catmullrom"), mk(d + 0.28, 1.0, "catmullrom")]
    animators = {g["uuid"]: {"name": g["name"], "type": "bone", "keyframes": keys(d)} for g, d in anim_groups}
    anim = {"uuid": nu(), "name": "dragon_scales", "loop": "hold", "override": False, "length": GROW, "snapping": 24, "selected": False, "anim_time_update": "", "blend_weight": "", "start_delay": "", "loop_delay": "", "animators": animators}
    return model(textures, elements, outliner, [anim], "Draconian_Skill_Animations", 32, 32)

# ============================================================== main
def prepare_sources():
    """Extrai as texturas embutidas dos arquivos originais (t1/t2 = corpo+cauda 1024, h1/h2 = chifres 32)."""
    for st in (1, 2):
        j = json.load(open(os.path.join(SRC, "Dragon_style_%d.bbmodel" % st), encoding="utf-8"))
        for i, t in enumerate(j["textures"]):
            nm = {1: "t%d.png" % st, 2: "h%d.png" % st}.get(i)
            if nm and not os.path.exists(os.path.join(SRC, nm)):
                open(os.path.join(SRC, nm), "wb").write(base64.b64decode(t["source"].split(",", 1)[1]))

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    prepare_sources()
    for fn, m in ((("draconian.bbmodel", build_main()),) if "--main" in __import__("sys").argv else ()) + (("Draconian_Skill_Animations.bbmodel", build_scales()),):
        m.pop("_name", None)
        json.dump(m, open(os.path.join(OUT, fn), "w", encoding="utf-8"), separators=(",", ":"))
        print(fn, os.path.getsize(os.path.join(OUT, fn)) // 1024, "KB,", len(m["elements"]), "cubos")
