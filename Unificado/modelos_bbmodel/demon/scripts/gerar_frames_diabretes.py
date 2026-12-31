"""Rode: python gerar_frames_diabretes.py [0|1|2]   (precisa de Pillow, numpy, scipy)
Anima, QUADRO A QUADRO, as imagens de referencia de cada diabrete (../ref/imp_ref_N.png), mantendo a aparencia delas.
Saida: textures/gui/imp_anim_0..2.png = sprite sheet 8 colunas x 5 linhas de 256x256:
  quadros 0-23  = idle em loop (respira, cabeca balanca, asas e cauda mexem)
  quadros 24-39 = reacao ao ser escolhido (agacha, pula/ruge, pousa) - cada diabrete tem a sua.
Tecnica: deformacao por regioes com mascaras suaves (cabeca, asas, cauda) + transformacao global (squash & stretch)."""
import math, pathlib, numpy as np
from PIL import Image
import scipy.ndimage as ndi
HERE = pathlib.Path(__file__).resolve().parent; REF = HERE.parent / 'ref'
OUT = HERE.parent.parent.parent / 'src/main/resources/assets/etherealms_races/textures/gui'
FR, COLS, N_IDLE, N_SEL = 256, 8, 24, 16

# regioes em fracoes (x0,y0,x1,y1) da imagem recortada + pivo (px,py); wings: lista de (regiao, pivo, sinal)
SPEC = [
 dict(head=((.15, .0, .85, .42), (.5, .43)), wings=[((.0, .38, .27, .73), (.27, .52), 1), ((.73, .36, 1., .76), (.73, .52), -1)], tail=((.82, .72, .98, .90), (.80, .80)),
      sel=dict(hop=.055, wing=16, squash=.05, head=-5, wob=0, hops=1)),
 dict(head=((.08, .0, .92, .50), (.45, .52)), wings=[((.0, .50, .20, .72), (.21, .58), 1), ((.64, .36, 1., .68), (.65, .50), -1)], tail=((.60, .76, .96, .94), (.62, .88)),
      sel=dict(hop=.075, wing=14, squash=.07, head=-2, wob=4, hops=2)),
 dict(head=((.20, .0, .64, .31), (.42, .32)), wings=[((.02, .18, .30, .66), (.30, .34), 1), ((.58, .06, 1., .62), (.58, .30), -1)], tail=((.58, .50, .82, .74), (.58, .62)),
      sel=dict(hop=.035, wing=12, squash=.04, head=-7, wob=0, hops=1)),
]

def soft_mask(box, shape, s):
    h, w = shape; m = np.zeros(shape, np.float32); x0, y0, x1, y1 = box
    m[int(y0 * h):int(y1 * h), int(x0 * w):int(x1 * w)] = 1; return np.clip(ndi.gaussian_filter(m, s), 0, 1)

def rot_disp(X, Y, piv, ang, tx=0.0, ty=0.0):
    """deslocamento (backward) de uma rotacao 'ang' (graus) em torno de 'piv' + translacao: devolve (dx,dy)."""
    a = math.radians(-ang); c, s = math.cos(a), math.sin(a); dx, dy = X - piv[0], Y - piv[1]
    return piv[0] + c * dx - s * dy - tx - X, piv[1] + s * dx + c * dy - ty - Y

def smooth(x): return x * x * (3 - 2 * x)
def keys(k, table):                                                    # interpola uma tabela de (quadro, valor)
    return float(np.interp(k, [a for a, b in table], [b for a, b in table]))

def params(idx, kind, k):
    """parametros do quadro: translacao y (fracao de L), sx, sy, rotacao global (graus), angulo das asas, rotacao/translacao da cabeca, rabo, brilho."""
    S = SPEC[idx]['sel']
    if kind == 'idle':
        ph = 2 * math.pi * k / N_IDLE
        return dict(ty=-.004 * math.sin(ph), sx=1 - .006 * math.sin(ph), sy=1 + .012 * math.sin(ph), rot=0, wing=4.5 * math.sin(ph + .4), head=1.0 * math.sin(ph + 1.0), hdy=-.004 * math.sin(ph + .6), tail=6 * math.sin(2 * ph), flash=0)
    hop, sq, wg = S['hop'], S['squash'], S['wing']
    if S['hops'] == 2: ty = [(0, 0), (2, .004), (4, -hop), (6, 0), (7, .004), (9, -hop * .8), (11, 0), (12, .0), (15, 0)]; sy = [(0, 1), (2, 1 - sq), (4, 1 + sq * .8), (6, 1 - sq * .8), (7, 1 - sq * .6), (9, 1 + sq * .6), (11, 1 - sq * .7), (13, 1 + sq * .2), (15, 1)]
    else: ty = [(0, 0), (3, .004), (5, -hop * .6), (7, -hop), (9, -hop * .7), (11, 0), (12, .006), (14, 0), (15, 0)]; sy = [(0, 1), (3, 1 - sq), (5, 1 + sq * 1.1), (8, 1 + sq * .5), (11, 1 - sq * 1.1), (13, 1 + sq * .3), (15, 1)]
    ty_ = keys(k, ty); sy_ = keys(k, sy)
    return dict(ty=ty_, sx=1 / math.sqrt(max(.5, sy_)), sy=sy_, rot=S['wob'] * math.sin(k / 15 * 2 * math.pi * S['hops']) * (1 - k / 15 * .4),
                wing=keys(k, [(0, 0), (3, 10), (5, -wg * .9), (7, -wg), (9, -wg * .35), (11, 12), (13, -3), (15, 0)]) if S['hops'] == 1 else keys(k, [(0, 0), (2, 10), (4, -wg), (6, 8), (7, 10), (9, -wg), (11, 8), (13, -2), (15, 0)]),
                head=keys(k, [(0, 0), (3, 3), (6, S['head']), (9, S['head'] * .6), (11, 4), (15, 0)]), hdy=keys(k, [(0, 0), (3, .006), (6, -.012), (10, -.004), (12, .008), (15, 0)]),
                tail=keys(k, [(0, 0), (5, 12), (9, -10), (13, 6), (15, 0)]), flash=0)

def make_frame(src, spec, kind, k, L, ox, oy, feet):
    P = params(SPEC.index(spec), kind, k); h, w = src.shape[:2]
    Yg, Xg = np.mgrid[0:L, 0:L].astype(np.float32)
    # 1) inverso da transformacao global (squash/stretch em torno dos pes + salto + giro)
    fx, fy = ox + w / 2, oy + feet                                          # pes no canvas
    ct, st = math.cos(math.radians(-P['rot'])), math.sin(math.radians(-P['rot']))
    dx, dy = (Xg - fx), (Yg - fy - P['ty'] * L)
    qx = fx + (ct * dx - st * dy) / P['sx']; qy = fy + (st * dx + ct * dy) / P['sy']
    # 2) coordenadas na imagem de origem
    sx_, sy_ = qx - ox, qy - oy
    DX = np.zeros_like(sx_); DY = np.zeros_like(sy_)
    def add(box, piv, ang, tx=0.0, ty=0.0, sig=.025):
        nonlocal DX, DY
        m = soft_mask(box, (h, w), sig * max(h, w)); mm = ndi.map_coordinates(m, [np.clip(sy_, 0, h - 1), np.clip(sx_, 0, w - 1)], order=1)
        ddx, ddy = rot_disp(sx_, sy_, (piv[0] * w, piv[1] * h), ang, tx, ty); DX += mm * ddx; DY += mm * ddy
    add(*spec['head'][:1], spec['head'][1], P['head'], 0, P['hdy'] * L)
    for box, piv, sgn in spec['wings']: add(box, piv, P['wing'] * sgn)
    add(spec['tail'][0], spec['tail'][1], P['tail'])
    cx_, cy_ = sx_ + DX, sy_ + DY
    pm = src.astype(np.float32); pm[..., :3] *= pm[..., 3:4] / 255.0                          # pre-multiplicado: sem franja ao interpolar
    ch = [ndi.map_coordinates(pm[..., c], [cy_, cx_], order=1, mode='constant', cval=0) for c in range(4)]
    a = np.clip(ch[3], 0, 255); rgb = np.stack(ch[:3], -1); rgb = np.where(a[..., None] > 1, rgb / np.maximum(a[..., None], 1) * 255, 0)
    if P['flash'] > 0: rgb = rgb + (255 - rgb) * P['flash']
    return np.dstack([np.clip(rgb, 0, 255), a]).astype(np.uint8)

def finish(frame, L):
    im = Image.fromarray(frame, 'RGBA'); a = np.array(im)[..., 3]
    out = im.resize((FR, FR), Image.LANCZOS); o = np.array(out); o[..., 3][o[..., 3] < 26] = 0
    solid = o[..., 3] > 200
    if solid.any():
        idx = ndi.distance_transform_edt(~solid, return_distances=False, return_indices=True); o[..., :3] = o[..., :3][idx[0], idx[1]]
    return Image.fromarray(o, 'RGBA')

if __name__ == '__main__':
    import sys
    only = [int(x) for x in sys.argv[1:]] or [0, 1, 2]; OUT.mkdir(parents=True, exist_ok=True)
    for i in only:
        src = np.array(Image.open(REF / f'imp_ref_{i}.png').convert('RGBA')); h, w = src.shape[:2]
        L = int(max(h * 1.16, w * 1.10)); ox = (L - w) // 2; oy = L - h - int(L * .035); feet = h - 2
        ys = np.where(src[..., 3] > 0)[0]; feet = ys.max()
        sheet = Image.new('RGBA', (FR * COLS, FR * 5), (0, 0, 0, 0))
        tl = [('idle', k) for k in range(N_IDLE)] + [('sel', k) for k in range(N_SEL)]
        for n, (kind, k) in enumerate(tl):
            fr = finish(make_frame(src, SPEC[i], kind, k, L, ox, oy, feet), L); sheet.paste(fr, ((n % COLS) * FR, (n // COLS) * FR))
        sheet.save(OUT / f'imp_anim_{i}.png', optimize=True); print('ok', i, sheet.size)
