#!/usr/bin/env python3
"""
Gera modelos_bbmodel/elf/elf.bbmodel: o Elfo com 6 variantes no menu de criação ("Variação"):

    1 = Orelhas élficas      orelha lisa, sem adereço
    2 = Orelhas rasgadas     a mesma orelha como ferida de luta, SÓ NUMA das orelhas (TORN_EAR): ponta decepada na diagonal (CLIP) + uma mordida na borda de trás (BITES) (só o molde muda; o desenho da orelha é o mesmo)
    3 = Brincos de folha     orelha + brinco de FOLHA de ouro com bolinha embaixo (balança) + presilha "M" de ouro em cima
    4 = Coroa de flores      a mesma orelha + a coroa de flores
    5 = Brincos de cristal   orelha + gota de CRISTAL azul numa correntinha embaixo (balança) + 3 pinos de ouro com gema em cima
    6 = Brincos de pena      orelha + PENA (creme e turquesa) com pérola embaixo (balança) + 3 espinhos de ouro em cima

(as variantes 5 e 6 ficam no fim para não mudar o número das já criadas: quem escolheu a coroa continua com a coroa)

A orelha vem de tools/fontes/elf/elfo_style_1.bbmodel (grupos Right_Ear / Left_Ear) e é COPIADA para as 4 variantes.
A coroa vem de tools/fontes/elf/elfo_style_2_coroa_de_flores.bbmodel (grupo Coroa_de_Flores).

Mesmo esquema do Draconato/Felino (modelo de ACESSÓRIOS: a skin do jogador NÃO é trocada):
  * grupo `head` > `ears1` .. `ears4`: o mod mostra só o da variação escolhida (RaceTraits.STYLE_MODEL: style N liga earsN)
  * orelhas = grupos `skin_ear_*`: pintam com a "Cor das orelhas". A textura foi CLAREADA para isso: digitar #ECC4A2 no hex
    devolve exatamente a pintura original.
  * brincos e presilha = grupos `gold_*` (cor fixa de ouro, sem tingimento), no mesmo pivô/rotação da orelha, então acompanham ela.
    Embaixo: brinco de FOLHA com bolinha = pino de ouro fixo na borda + [elo + 2 folhas cruzadas + bolinha] num grupo `dangle_low` com o PIVÔ no pino:
    o mod balança esses grupos como pêndulo (física: BbModel.node + RaceLayer.animOf). Nome novo "dangle_qualquer_coisa" = ganha física.
  * a coroa tem cor fixa (textura coroa_flores.png).

Ajustes rápidos no topo (EAR_DY = altura das orelhas, BITES = rasgos, LEAF = folha/bolinha de baixo, CUFF = presilha "M" de cima). Uso:  python3 modelos_bbmodel/elf/scripts/gerar_elfo.py  (precisa de Pillow)
Depois: F3+T no jogo e /racas_modelos.
"""
import base64, copy, io, json, math, re
from pathlib import Path
from PIL import Image
import uuid

ROOT = Path(__file__).resolve().parents[3]   # raiz do projeto (scripts -> elf -> modelos_bbmodel -> raiz)
SRC = ROOT / "tools/fontes/elf/elfo_style_1.bbmodel"                    # orelha
SRC_CROWN = ROOT / "tools/fontes/elf/elfo_style_2_coroa_de_flores.bbmodel"   # coroa de flores
OUT = ROOT / "modelos_bbmodel/elf/elf.bbmodel"
NS = uuid.UUID("5d1c1b9e-7a53-4f0e-9a43-0e1f00e1f001")   # uuids estáveis: rodar de novo gera o mesmo arquivo

# ---- posição vertical das orelhas ----
EAR_DY = -1.5            # desloca TODAS as orelhas e brincos (4 variantes) neste valor em Y no fim da geração (a coroa e a cabeça ficam no lugar).
                         # Foi o ajuste feito no Blockbench na v99: as orelhas desceram 1.5. Zero = posição original dos arquivos-fonte.

# ---- rasgos da variação 2: (posição na borda de trás: 0 = base, 1 = ponta ; raio da mordida em unidades do modelo) ----
# FERIDA DE LUTA (variação 2, só na orelha TORN_EAR): a ponta foi decepada na diagonal + uma mordida funda na borda de trás, mais abaixo.
# CLIP = reta de corte que vai de um ponto da borda de CIMA (0 = base, 1 = ponta) a um ponto da borda de TRÁS; tudo do lado da ponta some.
# Reta inclinada (mais perto da base em cima que atrás) = corte de lâmina, não reto como régua.
CLIP = dict(top=0.82, back=0.93)
BITES = [(0.40, 0.26)]   # mordida funda na borda de trás (só na parte VISÍVEL, ver HAT_X)
LEAF_EAR = "Right_Ear"  # variação 3 (brincos de folha): só ESTA orelha leva brinco (a outra fica lisa). "Right_Ear" = direita do personagem, "Left_Ear" = esquerda; None = as duas
TORN_EAR = "Right_Ear"   # variação 2: só ESTA orelha é rasgada (a outra fica lisa). "Right_Ear" = orelha direita do personagem, "Left_Ear" = esquerda; None = as duas
BITE_OUT = 0.30          # centro da mordida deslocado para fora da borda (fração do raio): menor = mordida mais funda
MIN_PIECE = 0.12         # pedaços de miolo mais finos que isso são descartados (sem lascas soltas)

# ---- brincos da variação 3 (no sistema de coordenadas da orelha direita; a esquerda é espelhada) ----
# EMBAIXO: brinco de FOLHA com bolinha pendurada (duas folhas cruzadas, para aparecer de frente e de lado), pendurado num pino da borda de trás.
# EM CIMA: presilha de ouro em formato de "M" (duas pontas) presa na borda de cima da orelha.
# A cabeça tem a camada de cabelo/chapéu (hat layer) que vai até x = ±4.5, e a orelha é girada em Y: a parte da frente fica embutida nela.
# Por isso os brincos ficam só onde a peça INTEIRA aparece (VIS_X): a posição no mundo é calculada e conferida aqui.
HAT_X = 4.5                      # meia largura da cabeça com a camada de cabelo
VIS_X = 4.62                     # toda peça solta (folha, bolinha, pontas do M) precisa ficar além disso (x no mundo) para aparecer inteira
RING_X = 4.0                     # x local do centro do contorno da orelha (x 3.8..4.2); as peças são empurradas para fora o quanto precisar para passar de VIS_X
LEAF = dict(at=0.30,             # onde pende na borda de trás (0 = base, 1 = ponta)
            link=0.14,           # elo curto entre o pino e a folha
            rows=(0.18, 0.36, 0.52, 0.52, 0.36, 0.18), row_h=0.16,   # largura de cada fileira da folha, de cima para baixo (pontuda nas duas pontas)
            thick=0.18,          # espessura da folha
            bead=0.30)           # bolinha pendurada embaixo da folha
CUFF = dict(at=0.62,             # onde fica na borda de cima (0 = base, 1 = ponta)
            half=0.52,           # meio comprimento da presilha ao longo da borda
            band=(-0.15, 0.16),  # faixa que abraça a borda (altura em relação ao centro do contorno, para fora)
            peaks=(-0.33, 0.33), # posição das 2 pontas do "M" ao longo da borda
            peak_w=(0.26, 0.14), peak_h=(0.36, 0.54),                  # largura e altura (topo) de cada degrau da ponta
            valley_h=0.26)       # altura do vale do meio do "M"
LINK = 0.16                      # largura do elo de ouro
BEAD = 0.30                      # tamanho do pino de ouro na borda
GOLD = [(255, 236, 128), (245, 196, 48), (214, 156, 24), (150, 100, 10)]        # brilho, base, meio, sombra
GEM = [(190, 240, 255), (90, 180, 240), (45, 115, 205), (22, 60, 140)]           # gema azul
TEAL = [(170, 240, 225), (80, 190, 180), (40, 140, 150), (20, 90, 110)]          # pena turquesa
CREAM = [(255, 252, 240), (245, 238, 220), (220, 210, 190), (170, 160, 140)]     # pena creme / pérola
# linhas da textura gold.png (cada linha = 4 tons de 4x4 px): 0 ouro, 1 gema, 2 turquesa, 3 creme/pérola
ROW_GOLD, ROW_GEM, ROW_TEAL, ROW_CREAM = 0, 1, 2, 3

# ---- variação 5: brincos de CRISTAL ----
CRYSTAL = dict(at=0.30, chain=3, link=0.15,                      # onde pende na borda de trás; correntinha de 3 elos
               rows=(0.18, 0.34, 0.46, 0.34, 0.18), row_h=0.16,  # gota em losango: largura de cada fileira, de cima para baixo
               thick=0.16)
CRYSTAL_UP = dict(at=(0.42, 0.58, 0.74), size=(0.28, 0.24, 0.20))  # 3 pinos de ouro com gema na borda de cima (posição e tamanho)

# ---- variação 6: brincos de PENA ----
FEATHER = dict(at=0.30, hook=0.20, pearl=0.20,                   # gancho de ouro + pérola
               rows=(0.10, 0.18, 0.26, 0.32, 0.36, 0.36, 0.32, 0.28, 0.22, 0.16, 0.10), row_h=0.14,   # pena: largura de cada fileira
               cream_rows=4, thick=0.14)                         # as primeiras fileiras são creme, o resto turquesa
SPIKES = dict(at=(0.44, 0.58, 0.72), lean=0.6,                   # 3 espinhos de ouro na borda de cima, inclinados (rad) para a ponta da orelha
              steps=((-0.08, 0.14, 0.24), (0.14, 0.30, 0.17), (0.30, 0.44, 0.10)))   # (de, até, largura) ao longo do espinho


def load(p):
    d = json.loads(Path(p).read_text(encoding="utf-8"))
    d["_els"] = {e["uuid"]: e for e in d["elements"]}
    d["_grp"] = {g["uuid"]: g for g in d.get("groups", [])}
    return d


def find_group(d, name):
    def walk(n):
        if isinstance(n, str):
            return None
        if d["_grp"].get(n["uuid"], n).get("name") == name:
            return n
        for c in n["children"]:
            r = walk(c)
            if r:
                return r
    for n in d["outliner"]:
        r = walk(n)
        if r:
            return r
    raise SystemExit(f"grupo '{name}' não encontrado")


def flat_cubes(n):
    if isinstance(n, str):
        yield n
    else:
        for c in n["children"]:
            yield from flat_cubes(c)


def flat_groups(n):
    if not isinstance(n, str):
        yield n["uuid"]
        for c in n["children"]:
            yield from flat_groups(c)

def png(source): return Image.open(io.BytesIO(base64.b64decode(source.split(",", 1)[1]))).convert("RGBA")

def data_uri(img):
    b = io.BytesIO(); img.save(b, "PNG", optimize=True)
    return "data:image/png;base64," + base64.b64encode(b.getvalue()).decode()

def lightest(img):
    best, lum = None, -1
    for _, (r, g, b, a) in img.getcolors(maxcolors=1 << 24):
        if a and 0.299 * r + 0.587 * g + 0.114 * b > lum:
            best, lum = (r, g, b), 0.299 * r + 0.587 * g + 0.114 * b
    return best

def tintable(img, ref):
    """Cada cor / cor mais clara da pintura: o mod multiplica pela cor escolhida, então ref -> pintura original."""
    out = img.copy(); px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = (min(255, round(r * 255 / ref[0])), min(255, round(g * 255 / ref[1])), min(255, round(b * 255 / ref[2])), a)
    return out

def gold_texture():
    """16x16: 4 linhas (ouro, gema, turquesa, creme) x 4 tons de 4x4 px. Cada face de cubo aponta para um tom (cor chapada, sem tingimento)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for row, tones in enumerate((GOLD, GEM, TEAL, CREAM)):
        for k, c in enumerate(tones):
            for y in range(4):
                for x in range(4):
                    img.putpixel((4 * k + x, 4 * row + y), c + (255,))
    return img


# ---------------- geometria 2D da orelha (plano lateral: z na horizontal, y na vertical; os cubos giram em torno de X) ----------------
def quad(e):
    f, t, o = e["from"], e["to"], e["origin"]; rx = math.radians((e.get("rotation") or [0, 0, 0])[0]); pts = []
    for (y, z) in [(f[1], f[2]), (f[1], t[2]), (t[1], t[2]), (t[1], f[2])]:
        dy, dz = y - o[1], z - o[2]
        pts.append((o[2] + dy * math.sin(rx) + dz * math.cos(rx), o[1] + dy * math.cos(rx) - dz * math.sin(rx)))
    return pts

def centroid(e):
    q = quad(e); return (sum(p[0] for p in q) / 4, sum(p[1] for p in q) / 4)    # (z, y)

def kind(name):
    for k in ("Rim", "Canal", "Concha", "Plate", "Helix", "Tip"):
        if k in name:
            return k

def edge_points(cubes, lo, hi, which):
    """Centros dos segmentos Rim_lo..Rim_hi (a borda), ordenados da base para a ponta."""
    rim = [e for e in cubes if "_Rim_" in e["name"] and lo <= int(e["name"].split("_")[-1]) <= hi]
    return [centroid(e) for e in sorted(rim, key=lambda e: int(e["name"].split("_")[-1]))]

def at(pts, frac):
    L = [0.0]
    for a, b in zip(pts, pts[1:]): L.append(L[-1] + math.dist(a, b))
    s = frac * L[-1]
    for i in range(len(L) - 1):
        if s <= L[i + 1]:
            t = (s - L[i]) / (L[i + 1] - L[i]); a, b = pts[i], pts[i + 1]
            n = math.dist(a, b); tg = ((b[0] - a[0]) / n, (b[1] - a[1]) / n)
            return (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t), tg

def outward(p, tg, interior):
    n = (-tg[1], tg[0])
    return n if math.dist((p[0] + n[0], p[1] + n[1]), interior) > math.dist(p, interior) else (-n[0], -n[1])


def clip_tip(cubes, A, B):
    """Decepa a ponta: remove o que está do lado da ponta da reta A-B (pontos (z, y)). Contorno/ponta pelo centro; miolo (fileiras) cortado na reta."""
    dx, dy = B[0] - A[0], B[1] - A[1]
    f = lambda z, y: dx * (y - A[1]) - dy * (z - A[0])
    tip = [centroid(e) for e in cubes if kind(e["name"]) == "Tip"][0]
    sg = 1 if f(*tip) > 0 else -1
    out = []
    for e in cubes:
        k = kind(e["name"])
        if k in ("Rim", "Helix", "Tip"):
            if f(*centroid(e)) * sg <= 0: out.append(e)
        else:
            assert not any(e.get("rotation") or [0]), f"miolo girado: {e['name']}"
            yc = (e["from"][1] + e["to"][1]) / 2; a, b = e["from"][2], e["to"][2]
            z0 = A[0] + dx * (yc - A[1]) / dy                       # onde a reta cruza esta fileira
            cuts = sorted({a, b} | ({z0} if a < z0 < b else set()))
            parts = [(u, v) for u, v in zip(cuts, cuts[1:]) if f((u + v) / 2, yc) * sg <= 0 and v - u >= 2 * MIN_PIECE]
            for i, (u, v) in enumerate(parts):
                n = copy.deepcopy(e); n["from"][2], n["to"][2] = u, v
                n["_k"] = "" if (u, v) == (a, b) else f"c{i}"
                out.append(n)
    return out


def tear(cubes, circles):
    """Aplica as mordidas (círculos no plano da orelha): remove contorno dentro delas e recorta o miolo (fileiras horizontais)."""
    # contorno: tira o que cai dentro das mordidas e depois os fragmentos soltos (sem vizinho) que sobrariam boiando entre elas
    rims = [e for e in cubes if kind(e["name"]) == "Rim" and not any(math.dist(centroid(e), (cz, cy)) <= r + 0.05 for cz, cy, r in circles)]
    anchors = [centroid(e) for e in cubes if kind(e["name"]) == "Tip"]
    while True:
        pts = [centroid(e) for e in rims] + anchors
        solo = [e for e in rims if not any(math.dist(centroid(e), q) < 0.5 and q != centroid(e) for q in pts)]
        if not solo: break
        rims = [e for e in rims if e not in solo]
    rim_pts = [centroid(e) for e in rims]
    out = []
    for e in cubes:
        k = kind(e["name"])
        if k == "Rim":
            if e in rims: out.append(e)
        elif k == "Helix":
            if any(math.dist(centroid(e), q) < 0.3 for q in rim_pts): out.append(e)      # o lábulo de fora só fica onde o contorno ficou
        elif k in ("Concha", "Plate", "Canal"):
            assert not any(e.get("rotation") or [0]), f"miolo girado: {e['name']}"
            yc = (e["from"][1] + e["to"][1]) / 2
            segs = [(e["from"][2], e["to"][2])]
            for cz, cy, r in circles:
                if abs(yc - cy) < r:
                    w = math.sqrt(r * r - (yc - cy) ** 2); lo, hi = cz - w, cz + w; ns = []
                    for a, b in segs:
                        if hi <= a or lo >= b: ns.append((a, b)); continue
                        if lo > a: ns.append((a, lo))
                        if hi < b: ns.append((hi, b))
                    segs = ns
            parts = [(a, b) for a, b in segs if b - a >= MIN_PIECE]
            for i, (a, b) in enumerate(parts):
                n = copy.deepcopy(e); n["from"][2], n["to"][2] = a, b
                n["_k"] = "" if len(parts) == 1 and (a, b) == (e["from"][2], e["to"][2]) else f"p{i}"
                out.append(n)
        else:
            out.append(e)
    return out


# ---------------- construção ----------------
class Builder:
    def __init__(self): self.elements, self.groups = [], []

    def uid(self, tag, old): return str(uuid.uuid5(NS, f"{tag}:{old}"))

    def add_cube(self, tag, e, texmap=None):
        e = copy.deepcopy(e); key = e.pop("_k", "")
        e["uuid"] = self.uid(tag, e["uuid"] + key)
        if texmap:
            for f in e["faces"].values():
                if f.get("texture") is not None: f["texture"] = texmap[f["texture"]]
        self.elements.append(e)
        return e["uuid"]

    def clone_tree(self, d, node, tag, texmap):
        """Copia um grupo inteiro (com subgrupos) de outro arquivo, com uuids novos e texturas remapeadas."""
        if isinstance(node, str):
            return self.add_cube(tag, d["_els"][node], texmap)
        g = copy.deepcopy(d["_grp"][node["uuid"]]); g["uuid"] = self.uid(tag, node["uuid"]); g["children"] = []
        self.groups.append(g)
        return {"uuid": g["uuid"], "children": [self.clone_tree(d, c, tag, texmap) for c in node["children"]]}

    def group(self, tag, name, template, children, origin=None, rotation=None):
        g = copy.deepcopy(template)
        g.update(name=name, uuid=self.uid(tag, name), children=[])
        if origin is not None: g["origin"] = origin
        if rotation is not None: g["rotation"] = rotation
        self.groups.append(g)
        return {"uuid": g["uuid"], "children": children}


def gold_cube(name, frm, to, rx, mirror, uid_seed, row=0, flat=None):
    """Cubo de ouro no sistema da orelha direita; mirror=True espelha em X (orelha esquerda). rx = giro em torno de X (plano da orelha)."""
    cx, cy, cz = [(frm[i] + to[i]) / 2 for i in range(3)]
    f, t = list(frm), list(to); o = [cx, cy, cz]
    outer, inner = ("east", "west")
    if mirror:
        f[0], t[0] = -to[0], -frm[0]; o[0] = -cx; outer, inner = inner, outer
    tone = lambda k: {"uv": [4 * (k if flat is None else flat), 4 * row, 4 * (k if flat is None else flat) + 4, 4 * row + 4], "texture": 1}   # row = linha da textura; flat = todas as faces no mesmo tom
    return {"name": name, "box_uv": False, "render_order": "default", "locked": False, "export": True, "scope": 0,
            "allow_mirror_modeling": True, "from": f, "to": t, "autouv": 0, "color": 3, "rotation": [round(rx, 3), 0, 0], "origin": o,
            "faces": {"north": tone(1), "south": tone(1), outer: tone(0), inner: tone(2), "up": tone(0), "down": tone(3)},
            "type": "cube", "uuid": str(uuid.uuid5(NS, "gold:" + uid_seed))}


def bead(prefix, y, z, mirror):
    """Pino de ouro: atravessa a espessura da borda e sai um pouco dos dois lados."""
    return gold_cube(prefix, [3.72, y - BEAD / 2, z - BEAD / 2], [4.32, y + BEAD / 2, z + BEAD / 2], 0, mirror, f"{prefix}:{mirror}")

class Frame:
    """Transformação do grupo da orelha (Rz*Ry*Rx em torno do pivô): leva um ponto local da orelha para o mundo."""
    def __init__(self, g): self.o, self.r = g["origin"], [math.radians(v) for v in g["rotation"]]
    def __call__(self, x, y, z):
        a, b, _ = self.r; x, y, z = x - self.o[0], y - self.o[1], z - self.o[2]
        y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
        x, z = x * math.cos(b) + z * math.sin(b), -x * math.sin(b) + z * math.cos(b)
        return x + self.o[0], y + self.o[1], z + self.o[2]

def min_world_x(cubes, frame):
    """Menor x (no mundo, orelha direita) entre os cantos de uma lista de cubos de ouro (já com a rotação própria de cada cubo)."""
    m = 99.0
    for e in cubes:
        rx = math.radians(e["rotation"][0]); o = e["origin"]
        for x in (e["from"][0], e["to"][0]):
            for y in (e["from"][1], e["to"][1]):
                for z in (e["from"][2], e["to"][2]):
                    dy, dz = y - o[1], z - o[2]
                    m = min(m, frame(x, o[1] + dy * math.cos(rx) - dz * math.sin(rx), o[2] + dy * math.sin(rx) + dz * math.cos(rx))[0])
    return m

def box(name, p, d, s0, s1, w, x0, x1, mirror, seed, row=0, flat=None):
    """Caixa de ouro alinhada ao eixo d=(z,y) que sai do ponto p=(z,y) (borda da orelha): vai de s0 a s1 ao longo de d, tem largura w no plano da
    orelha (perpendicular a d) e ocupa x0..x1. O giro em torno de X deixa o eixo local y apontando para d."""
    sm = (s0 + s1) / 2; cz, cy = p[0] + d[0] * sm, p[1] + d[1] * sm
    return gold_cube(name, [x0, cy - (s1 - s0) / 2, cz - w / 2], [x1, cy + (s1 - s0) / 2, cz + w / 2], math.degrees(math.atan2(d[0], d[1])), mirror, f"{seed}:{mirror}", row, flat)

def leaf_drop(prefix, p, d, frame, mirror):
    """Brinco de folha: pino na borda (fixo) + [elo + duas folhas cruzadas + bolinha] pendurados em d. Devolve (pino, peças que balançam, pivô).
    As peças são empurradas para fora (em x) o quanto precisar para ficarem todas fora da camada de cabelo da cabeça."""
    L = LEAF
    def build(cx, mir):
        out = [box(prefix + "_link", p, d, 0.0, L["link"] + 0.02, LINK, RING_X - 0.08, cx + 0.08, mir, prefix + "_link")]
        s = L["link"]
        for i, w in enumerate(L["rows"]):
            s0, s1 = s + i * L["row_h"], s + (i + 1) * L["row_h"] + 0.01
            out.append(box(f"{prefix}_leafA_{i + 1}", p, d, s0, s1, w, cx - L["thick"] / 2, cx + L["thick"] / 2, mir, f"{prefix}_A{i}"))    # folha no plano da orelha (vista de lado)
            out.append(box(f"{prefix}_leafB_{i + 1}", p, d, s0, s1, L["thick"], cx - w / 2, cx + w / 2, mir, f"{prefix}_B{i}"))              # folha cruzada (vista de frente)
        end = s + len(L["rows"]) * L["row_h"]
        out.append(box(prefix + "_bead", p, d, end - 0.04, end - 0.04 + L["bead"], L["bead"], cx - L["bead"] / 2, cx + L["bead"] / 2, mir, prefix + "_bead"))
        return out
    cx = RING_X
    for _ in range(4):
        parts = build(cx, False)
        m = min_world_x(parts[1:], frame)                            # o elo nasce no pino (dentro da borda): confere só folha e bolinha
        if m >= VIS_X - 1e-3: break
        cx += (VIS_X - m) / math.cos(frame.r[1])
    assert min_world_x(build(cx, False)[1:], frame) >= VIS_X - 0.02, f"{prefix}: ainda embutido na camada de cabelo"
    pivot = [-RING_X if mirror else RING_X, p[1], p[0]]               # em torno do pino é que balança
    return bead(prefix + "_pin", p[1], p[0], mirror), build(cx, mirror), pivot

def cuff(prefix, p, n, frame, mirror):
    """Presilha "M" presa na borda de cima: faixa que abraça o contorno (aparece dos dois lados) + 2 pontas em degraus + vale baixo no meio.
    p = ponto do contorno, n = direção para fora da orelha. Fixa (sem física). As pontas são empurradas para fora até passarem de VIS_X."""
    C = CUFF; u = (n[1], -n[0])                                       # eixo "ao longo da borda" (z local do cubo girado)
    def build(cx, mir):
        out = [box(prefix + "_band", p, n, C["band"][0], C["band"][1], 2 * C["half"], 3.70, 4.34, mir, prefix + "_band")]
        for k, sh in enumerate(C["peaks"]):
            q = (p[0] + u[0] * sh, p[1] + u[1] * sh)
            lo = C["band"][1]
            for j, (w, h) in enumerate(zip(C["peak_w"], C["peak_h"])):
                out.append(box(f"{prefix}_peak{k + 1}_{j + 1}", q, n, lo - 0.01, h, w, cx - 0.10, cx + 0.10, mir, f"{prefix}_P{k}{j}"))
                lo = h
        out.append(box(prefix + "_valley", p, n, C["band"][1] - 0.01, C["valley_h"], C["peak_w"][1], cx - 0.10, cx + 0.10, mir, prefix + "_V"))
        return out
    cx = RING_X
    for _ in range(4):
        m = min_world_x(build(cx, False)[1:], frame)                 # a faixa [0] fica junto do contorno; confere as pontas
        if m >= VIS_X - 1e-3: break
        cx += (VIS_X - m) / math.cos(frame.r[1])
    assert min_world_x(build(cx, False)[1:], frame) >= VIS_X - 0.02, f"{prefix}: pontas ainda embutidas na camada de cabelo"
    return build(cx, mirror)

def place(prefix, build, frame, mirror):
    """Monta um brinco com build(cx, mirror) -> (fixas, soltas) e empurra o conjunto para fora (em x) até as peças SOLTAS ficarem fora da camada de cabelo."""
    cx = RING_X
    for _ in range(4):
        _, moved = build(cx, False)
        m = min_world_x(moved, frame)
        if m >= VIS_X - 1e-3: break
        cx += (VIS_X - m) / math.cos(frame.r[1])
    assert min_world_x(build(cx, False)[1], frame) >= VIS_X - 0.02, f"{prefix}: ainda embutido na camada de cabelo"
    fixed, moved = build(cx, mirror)
    return fixed + moved


def crystal_drop(prefix, p, d, frame, mirror):
    """Gota de cristal azul (losango de duas folhas cruzadas, com capinha de ouro e pontinha) pendurada numa correntinha de elos alternados."""
    C = CRYSTAL
    def build(cx, mir):
        first = box(prefix + "_chain1", p, d, 0.0, C["link"] + 0.02, 0.10, RING_X - 0.07, cx + 0.07, mir, prefix + "_chain1")
        moved = []
        for i in range(1, C["chain"]):                                    # elos alternados: um de frente, um de lado (corrente de verdade)
            w, hx = (0.10, 0.035) if i % 2 == 0 else (0.07, 0.10)
            moved.append(box(f"{prefix}_chain{i + 1}", p, d, i * C["link"] - 0.01, (i + 1) * C["link"] + 0.02, w, cx - hx, cx + hx, mir, f"{prefix}_chain{i + 1}"))
        top = C["chain"] * C["link"] - 0.02
        moved.append(box(prefix + "_cap", p, d, top, top + 0.14, 0.24, cx - 0.12, cx + 0.12, mir, prefix + "_cap"))          # capinha de ouro
        g0 = top + 0.12
        for i, w in enumerate(C["rows"]):
            s0, s1 = g0 + i * C["row_h"], g0 + (i + 1) * C["row_h"] + 0.01
            moved.append(box(f"{prefix}_gemA_{i + 1}", p, d, s0, s1, w, cx - C["thick"] / 2, cx + C["thick"] / 2, mir, f"{prefix}_gA{i}", ROW_GEM))   # no plano da orelha
            moved.append(box(f"{prefix}_gemB_{i + 1}", p, d, s0, s1, C["thick"], cx - w / 2, cx + w / 2, mir, f"{prefix}_gB{i}", ROW_GEM))             # cruzada (de frente)
        end = g0 + len(C["rows"]) * C["row_h"]
        moved.append(box(prefix + "_tip", p, d, end - 0.02, end + 0.10, 0.10, cx - 0.05, cx + 0.05, mir, prefix + "_tip"))   # pontinha de ouro
        return [first], moved
    return place(prefix, build, frame, mirror)


def stud(prefix, p, n, size, frame, mirror):
    """Pino de ouro que atravessa o contorno (aparece dos dois lados) com uma gema azul na frente."""
    base = box(prefix + "_base", p, n, -size / 2, size / 2, size, 3.72, 4.32, mirror, prefix + "_base")
    gem = box(prefix + "_gem", p, n, -size * 0.3, size * 0.3, size * 0.6, 4.28, 4.40, mirror, prefix + "_gem", ROW_GEM)
    assert min_world_x([box(prefix + "_g", p, n, -size * 0.3, size * 0.3, size * 0.6, 4.28, 4.40, False, prefix + "_chk", ROW_GEM)], frame) >= VIS_X - 0.05, f"{prefix}: gema embutida"
    return [base, gem]


def crystal_set(mirror, back_pts, upper_pts, interior, frame):
    """Variação 5: gota de cristal na correntinha (balança) + 3 pinos de ouro com gema na borda de cima (fixos)."""
    a = frame.r[0]; down = (math.sin(a), -math.cos(a))
    p = at(back_pts, CRYSTAL["at"])[0]
    swing = crystal_drop("gold_cry", p, down, frame, mirror)
    pivot = [-RING_X if mirror else RING_X, p[1], p[0]]
    statics = []
    for j, (fr, size) in enumerate(zip(CRYSTAL_UP["at"], CRYSTAL_UP["size"])):
        q, tg = at(upper_pts, fr)
        statics += stud(f"gold_cry_up{j + 1}", q, outward(q, tg, interior), size, frame, mirror)
    return [bead("gold_cry_pin", p[1], p[0], mirror)], [("dangle_low", pivot, swing)], statics


def feather_drop(prefix, p, d, frame, mirror):
    """Pena (creme em cima, turquesa embaixo, com nervura de ouro) pendurada num gancho de ouro com uma pérola."""
    F = FEATHER
    def build(cx, mir):
        first = box(prefix + "_hook", p, d, 0.0, F["hook"] + 0.02, 0.12, RING_X - 0.07, cx + 0.07, mir, prefix + "_hook")
        moved = [box(prefix + "_pearl", p, d, F["hook"] - 0.02, F["hook"] - 0.02 + F["pearl"], F["pearl"], cx - F["pearl"] / 2, cx + F["pearl"] / 2, mir, prefix + "_pearl", ROW_CREAM)]
        f0 = F["hook"] + F["pearl"] - 0.02
        for i, w in enumerate(F["rows"]):
            s0, s1 = f0 + i * F["row_h"], f0 + (i + 1) * F["row_h"] + 0.01
            row = ROW_CREAM if i < F["cream_rows"] else ROW_TEAL
            moved.append(box(f"{prefix}_vaneA_{i + 1}", p, d, s0, s1, w, cx - F["thick"] / 2, cx + F["thick"] / 2, mir, f"{prefix}_vA{i}", row))      # pena no plano da orelha
            moved.append(box(f"{prefix}_vaneB_{i + 1}", p, d, s0, s1, F["thick"], cx - w * 0.28, cx + w * 0.28, mir, f"{prefix}_vB{i}", row))        # cruzada, mais fina (de frente)
        moved.append(box(prefix + "_quill", p, d, f0, f0 + len(F["rows"]) * F["row_h"] + 0.04, 0.05, cx - 0.09, cx + 0.09, mir, prefix + "_quill", ROW_GOLD, 2))   # nervura de ouro
        return [first], moved
    return place(prefix, build, frame, mirror)


def spikes(prefix, p, tg, n, frame, mirror):
    """Espinho de ouro (3 degraus) inclinado para a ponta da orelha, saindo da borda de cima. Base fixa no contorno; o resto empurrado para fora da camada de cabelo."""
    S = SPIKES; l = S["lean"]
    d = (n[0] * math.cos(l) + tg[0] * math.sin(l), n[1] * math.cos(l) + tg[1] * math.sin(l))
    def build(cx, mir):
        fixed = [box(prefix + "_base", p, n, -0.12, 0.10, 0.26, 3.72, 4.32, mir, prefix + "_base")]
        moved = [box(f"{prefix}_s{i + 1}", p, d, a0, a1, w, cx - 0.11, cx + 0.11, mir, f"{prefix}_s{i}") for i, (a0, a1, w) in enumerate(S["steps"])]
        return fixed, moved
    return place(prefix, build, frame, mirror)


def feather_set(mirror, back_pts, upper_pts, interior, frame):
    """Variação 6: pena com pérola (balança) + 3 espinhos de ouro na borda de cima (fixos)."""
    a = frame.r[0]; down = (math.sin(a), -math.cos(a))
    p = at(back_pts, FEATHER["at"])[0]
    swing = feather_drop("gold_fea", p, down, frame, mirror)
    pivot = [-RING_X if mirror else RING_X, p[1], p[0]]
    statics = []
    for j, fr in enumerate(SPIKES["at"]):
        q, tg = at(upper_pts, fr)
        statics += spikes(f"gold_fea_up{j + 1}", q, tg, outward(q, tg, interior), frame, mirror)
    return [bead("gold_fea_pin", p[1], p[0], mirror)], [("dangle_low", pivot, swing)], statics


def leaf_set(mirror, back_pts, upper_pts, interior, frame):
    """Devolve (pinos, brincos, fixos): pinos e fixos ficam parados na orelha; cada brinco = (nome dangle_*, pivô, cubos) e balança pelo pivô (física no mod)."""
    a = frame.r[0]
    down = (math.sin(a), -math.cos(a))   # pende reto para baixo no MUNDO (a orelha é inclinada 24° em X, então o "baixo" local é girado de volta)
    pin, swing, pivot = leaf_drop("gold_low", at(back_pts, LEAF["at"])[0], down, frame, mirror)
    p, tg = at(upper_pts, CUFF["at"])
    return [pin], [("dangle_low", pivot, swing)], cuff("gold_m", p, outward(p, tg, interior), frame, mirror)


# ---------------- regras do mod (BbModel.Tag), só para conferir os nomes aqui ----------------
def norm(s): return s.lower().replace("_", "").replace(" ", "").replace("-", "")

def role_of(raw):
    n = norm(raw)
    if not n: return 0
    if re.fullmatch(r"(skin|fur|cloth|armor)?head\d*", n): return 1
    if n.startswith("tail"): return 6
    side = part = 0
    for tk in re.split(r"[^a-z0-9]+", re.sub(r"([a-z0-9])([A-Z])", r"\1_\2", raw).lower()):
        if tk in ("right", "r"): side = 1
        elif tk in ("left", "l"): side = 2
        elif tk in ("arm", "arms"): part = 1
        elif tk in ("leg", "legs"): part = 2
    if side == 0 or part == 0:
        for key, (s, p) in {"rightarm": (1, 1), "armright": (1, 1), "leftarm": (2, 1), "armleft": (2, 1), "rightleg": (1, 2), "legright": (1, 2), "leftleg": (2, 2), "legleft": (2, 2)}.items():
            if key in n: side, part = s, p; break
    return 0 if side == 0 or part == 0 else part

RULES = ("fem", "masc", "tail", "ears", "hair", "eye", "skin", "fur", "horn", "maskon", "maskoff", "breathon", "maskhair", "glow")
def rule_of(raw):
    n = norm(raw)
    return next((r for r in RULES if n.startswith(r)), "")


def main():
    d, dc = load(SRC), load(SRC_CROWN)
    ear_png, crown_png = png(d["textures"][1]["source"]), png(dc["textures"][2]["source"])
    ref = lightest(ear_png)
    print("cor de referência das orelhas (hex que devolve a pintura original): #%02X%02X%02X" % ref)

    ear_nodes = {n: find_group(d, n) for n in ("Right_Ear", "Left_Ear")}
    ear_cubes = {n: [d["_els"][u] for u in flat_cubes(node)] for n, node in ear_nodes.items()}
    ear_def = {n: d["_grp"][node["uuid"]] for n, node in ear_nodes.items()}
    head_tpl = d["_grp"][find_group(d, "Head")["uuid"]]

    # geometria de referência (orelha direita): borda de trás (Rim 13..25) e de cima (Rim 1..12)
    R = ear_cubes["Right_Ear"]
    interior = tuple(sum(c[i] for c in [centroid(e) for e in R if "Plate" in e["name"]]) / 19 for i in (0, 1))
    back, top = edge_points(R, 13, 25, "back"), edge_points(R, 1, 12, "top")
    circles = []
    for fr, r in BITES:
        p, tg = at(back, fr); nz, ny = outward(p, tg, interior)
        circles.append((p[0] + nz * r * BITE_OUT, p[1] + ny * r * BITE_OUT, r))
    frame = Frame(ear_def["Right_Ear"])
    clipA, clipB = at(top, CLIP["top"])[0], at(back, CLIP["back"])[0]

    def wound(cubes): return tear(clip_tip(cubes, clipA, clipB), circles)   # ponta decepada + mordida

    bd = Builder()
    ear_names = {"Right_Ear": "skin_ear_right", "Left_Ear": "skin_ear_left"}   # skin_* = pinta com a cor escolhida
    gold_names = {"Right_Ear": "gold_right", "Left_Ear": "gold_left"}

    def ear_group(tag, src_name, cubes):
        kids = [bd.add_cube(tag, e, {1: 0}) for e in cubes]
        return bd.group(tag, ear_names[src_name], ear_def[src_name], kids)

    def gold_group(tag, src_name, pins, dangles, statics):
        kids = [bd.add_cube(tag, e) for e in pins + statics]                      # pinos e presilha: fixos na orelha
        for name, pivot, cubes in dangles:                                       # brincos: grupo dangle_* com o pivô no pino (o mod balança por ele)
            t = f"{tag}{src_name}{name}"
            kids.append(bd.group(t, name, ear_def[src_name], [bd.add_cube(t, e) for e in cubes], origin=pivot, rotation=[0, 0, 0]))
        return bd.group(tag, gold_names[src_name], ear_def[src_name], kids)

    def variant(n, kids): return bd.group(f"v{n}", f"ears{n}", head_tpl, kids, origin=[0, 24, 0], rotation=[0, 0, 0])

    v1 = variant(1, [ear_group("v1", n, ear_cubes[n]) for n in ear_nodes])
    v2 = variant(2, [ear_group("v2", n, wound(ear_cubes[n]) if TORN_EAR in (None, n) else ear_cubes[n]) for n in ear_nodes])
    def earring_variant(n, make, only=None):                                   # orelhas lisas + o conjunto de brincos (make) em cada lado (only = nome da única orelha que leva brinco; None = as duas)
        kids = []
        for src, mirror in (("Right_Ear", False), ("Left_Ear", True)):
            kids.append(ear_group(f"v{n}", src, ear_cubes[src]))
            if only in (None, src): kids.append(gold_group(f"v{n}", src, *make(mirror, back, top, interior, frame)))
        return variant(n, kids)
    v3 = earring_variant(3, leaf_set, LEAF_EAR)
    crown_node = bd.clone_tree(dc, find_group(dc, "Coroa_de_Flores"), "v4", {2: 2})
    v5 = earring_variant(5, crystal_set)
    v6 = earring_variant(6, feather_set)
    v4 = variant(4, [ear_group("v4", n, ear_cubes[n]) for n in ear_nodes] + [crown_node])
    head = bd.group("root", "head", head_tpl, [v1, v2, v3, v4, v5, v6], origin=[0, 24, 0], rotation=[0, 0, 0])

    def tex(src, i, new_id, name, img, uv):
        t = copy.deepcopy(src["textures"][i]); t.update(id=str(new_id), name=name, saved=True, source=data_uri(img), width=img.width, height=img.height, uv_width=uv, uv_height=uv)
        t["uuid"] = str(uuid.uuid5(NS, "tex:" + name)); return t
    textures = [tex(d, 1, 0, "elf_ears.png", tintable(ear_png, ref), 64), tex(d, 1, 1, "gold.png", gold_texture(), 16), tex(dc, 2, 2, "coroa_flores.png", crown_png, 64)]
    uvsize = {0: 64, 1: 16, 2: 64}

    # desloca as orelhas/brincos em Y (EAR_DY); a coroa, a cabeça e o grupo ears4 (pivô sem rotação) ficam como estão
    crown_ids = {n for n in flat_groups(crown_node)} | {u for u in flat_cubes(crown_node)}
    shift = lambda v: [v[0], round(v[1] + EAR_DY, 5), v[2]]
    for e in bd.elements:
        if e["uuid"] not in crown_ids and EAR_DY:
            e["from"], e["to"], e["origin"] = shift(e["from"]), shift(e["to"]), shift(e["origin"])
    for g in bd.groups:
        if g["uuid"] not in crown_ids and g["name"] not in ("head", "ears4") and EAR_DY:
            g["origin"] = shift(g["origin"])

    out = {
        "meta": {"format_version": "5.0", "model_format": "free", "box_uv": True},
        "name": "elf", "model_identifier": "", "visible_box": [1, 1, 0], "variable_placeholders": "", "multi_file_ruleset": "",
        "variable_placeholder_buttons": [], "timeline_setups": [], "unhandled_root_fields": {},
        "resolution": {"width": 64, "height": 64},
        "elements": bd.elements, "groups": bd.groups, "outliner": [head], "textures": textures,
    }

    # ---- conferência ----
    names = [g["name"] for g in bd.groups] + [e["name"] for e in bd.elements]
    bad = [n for n in names if role_of(n) and n != "head"]   # só o grupo "head" pode ter papel de esqueleto
    assert not bad, f"nomes que o mod leria como cabeça/braço/perna/cauda: {bad[:5]}"
    rules = {}
    for n in names: rules[rule_of(n)] = rules.get(rule_of(n), 0) + 1
    print("regras por nome:", {k or "(nenhuma)": v for k, v in rules.items()})
    ids = [e["uuid"] for e in bd.elements] + [g["uuid"] for g in bd.groups]
    assert len(ids) == len(set(ids)), "uuid repetido"
    for e in bd.elements:
        assert e.get("export", True) and e["type"] == "cube"
        for k, f in e["faces"].items():
            assert f.get("texture") in uvsize, (e["name"], k)
            assert all(-0.01 <= v <= uvsize[f["texture"]] + 0.01 for v in f["uv"]), f"UV fora da textura: {e['name']} {k} {f['uv']}"
    node = {g["uuid"]: g["name"] for g in bd.groups}
    for v in (v1, v2, v3, v4, v5, v6):
        print(f"  {node[v['uuid']]}: {sum(1 for _ in flat_cubes(v))} cubos")

    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(out, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"OK {OUT.relative_to(ROOT)}: {len(bd.elements)} cubos, {len(bd.groups)} grupos, {len(textures)} texturas, {OUT.stat().st_size/1024:.0f} KB")


if __name__ == "__main__":
    main()
