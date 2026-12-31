"""Diabrete das Sombras nivel 1 (unholy_summon_shadow): MAOS FECHADAS (punho) que ABREM ao golpear.
Corrige a versao anterior, que tinha deixado a mao na altura do COTOVELO (y~16) em vez do PULSO (y~10-11).
Mexe so em: grupos/cubos da mao (right_/left_ hand, f0-2, thumb) e nas trilhas de mao do clipe 'attack'.
Textura, UVs, corpo, bracos e os outros clipes ficam intactos. Pode rodar varias vezes (posicoes absolutas).
Cada dedo = 4 gomos: finger (pele) > finger_mid (pele) > claw (garra clara) > clawtip (ponta lilas)."""
import json, uuid, pathlib
D = pathlib.Path(__file__).resolve().parent.parent
PATH = D / 'unholy_summon_shadow.bbmodel'
CURL = +1            # +1 = dedos fecham para a FRENTE (palma para a frente); -1 = para tras
U = lambda: str(uuid.uuid4())

j = json.load(open(PATH))
E = {e['name']: e for e in j['elements']}
G, PARENT = {}, {}
def idx(n, par=None):
    if isinstance(n, dict):
        G[n['name']] = n; PARENT[n['name']] = par
        for c in n['children']: idx(c, n)
for n in j['outliner']: idx(n)

# ---- medidas (lado DIREITO, x negativo; o esquerdo espelha) ---------------------------------------------------
WRIST_Y, PALM_Y0, PALM_Y1 = 11.4, 9.6, 11.6        # pulso do antebraco / palma (mesmo lugar da mao do shadow nivel 3)
PALM_AX, PALM_Z = (5.9, 7.9), (-1.8, -0.2)
FZ = -0.45                                         # z da articulacao dos dedos (borda de tras da palma)
FINGER_AX = (7.52, 6.9, 6.28)                      # dedo 0 = mais externo
LEN = (1.4, 1.2, 0.9, 0.8); WID = (.6, .6, .5, .4) # gomos: pele, pele, garra, ponta
CLOSED = tuple(a * CURL for a in (90, 90, 28, 40)) # rotacao de REPOUSO = punho fechado
OPEN_NET = (8, 8, 4, 2)                            # na hora do golpe sobra so um gancho leve (garra curvada)
TH_AX, TH_TOP, TH_Z = 5.95, 11.3, -1.0
TH_CLOSED = (38 * CURL, 120 * CURL)

def setbox(e, s, ax0, ax1, y0, y1, z0, z1):
    x0, x1 = sorted((s * ax0, s * ax1)); e['from'] = [x0, y0, z0]; e['to'] = [x1, y1, z1]
    e['origin'] = [(x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2]; e['rotation'] = [0, 0, 0]
def setg(g, o, rot): g['origin'] = [round(v, 4) for v in o]; g['rotation'] = rot
def move(uid, src, dst):
    if uid in src['children']: src['children'].remove(uid)
    if uid not in dst['children']: dst['children'].append(uid)

for sd, s in (('right', -1), ('left', 1)):
    hx = s * (PALM_AX[0] + PALM_AX[1]) / 2
    setg(G[f'{sd}_hand'], (hx, WRIST_Y, sum(PALM_Z) / 2), [0, 0, 0])                                       # pivo do pulso
    setbox(E[f'{sd}_hand'], s, *PALM_AX, PALM_Y0, PALM_Y1, *PALM_Z)
    for i, ax in enumerate(FINGER_AX):
        ys = [PALM_Y0]
        for l in LEN: ys.append(ys[-1] - l)
        fa, fb, fc = G[f'{sd}_f{i}'], G[f'{sd}_f{i}b'], G[f'{sd}_f{i}c']
        fd = G.get(f'{sd}_f{i}d')
        if fd is None:                                                                                    # 4o gomo (grupo novo, filho de fc)
            fd = dict(name=f'{sd}_f{i}d', uuid=U(), origin=[0, 0, 0], rotation=[0, 0, 0], children=[], isOpen=False)
            fc['children'].append(fd); G[fd['name']] = fd
        mid = E.get(f'{sd}_finger_mid_{i}')
        if mid is None:                                                                                   # gomo do meio: mesma pele (UV) do dedo
            f0 = E[f'{sd}_finger_{i}']
            mid = json.loads(json.dumps(f0)); mid['name'] = f'{sd}_finger_mid_{i}'; mid['uuid'] = U()
            j['elements'].append(mid); E[mid['name']] = mid
        # hierarquia: fa[finger] > fb[mid] > fc[claw] > fd[clawtip]
        move(E[f'{sd}_finger_{i}']['uuid'], fa, fa); move(mid['uuid'], fa, fb)
        move(E[f'{sd}_claw_{i}']['uuid'], fb, fc); move(E[f'{sd}_clawtip_{i}']['uuid'], fc, fd)
        # filhos-grupo na ordem certa (fb dentro de fa, fc dentro de fb, fd dentro de fc)
        for par, kid in ((fa, fb), (fb, fc), (fc, fd)):
            for p in (fa, fb, fc):
                if p is not par and kid in p['children']: p['children'].remove(kid)
            if kid not in par['children']: par['children'].append(kid)
        fh = G[f'{sd}_hand']
        for k, g in enumerate((fa, fb, fc, fd)): setg(g, (s * ax, ys[k], FZ), [CLOSED[k], 0, 0])
        for k, nm in enumerate((f'{sd}_finger_{i}', f'{sd}_finger_mid_{i}', f'{sd}_claw_{i}', f'{sd}_clawtip_{i}')):
            setbox(E[nm], s, ax - WID[k] / 2, ax + WID[k] / 2, ys[k + 1], ys[k], FZ - WID[k] / 2, FZ + WID[k] / 2)
        if fa not in fh['children']: fh['children'].append(fa)
    t0 = TH_TOP; t1 = t0 - 1.6; t2 = t1 - 1.0
    setg(G[f'{sd}_th'], (s * TH_AX, t0, TH_Z), [TH_CLOSED[0], 0, 0]); setg(G[f'{sd}_thb'], (s * TH_AX, t1, TH_Z), [TH_CLOSED[1], 0, 0])
    setbox(E[f'{sd}_thumb'], s, TH_AX - .3, TH_AX + .3, t1, t0, TH_Z - .3, TH_Z + .3)
    setbox(E[f'{sd}_thumb_claw'], s, TH_AX - .2, TH_AX + .2, t2, t1, TH_Z - .2, TH_Z + .2)

# ---- clipe 'attack': a mao ABRE ao subir o braco, fica aberta no golpe e FECHA de novo -------------------------
atk = [a for a in j['animations'] if a['name'] == 'attack'][0]
def track(bone, rows):
    kf = [dict(channel='rotation', uuid=U(), time=t, interpolation='catmullrom', data_points=[dict(x=x, y=y, z=z)]) for t, x, y, z in rows]
    atk['animators'][G[bone]['uuid']] = dict(name=bone, type='bone', keyframes=kf)
def hand_clip(sd, s, t0, t1, t2, t3):
    """t0 comeca a abrir | t1 aberta | t2 comeca a fechar | t3 fechada de novo (clipe todo = 0,8 s; o golpe pega em ~0,4 s)"""
    for i in range(3):
        spread = (1, 0, -1)[i] * 9 * s                                                                    # leque: dedo externo abre para fora
        for k, seg in enumerate(('', 'b', 'c', 'd')):
            o = OPEN_NET[k] - CLOSED[k]; z = spread if k == 0 else 0
            track(f'{sd}_f{i}{seg}', [(0, 0, 0, 0), (t0, 0, 0, 0), (t1, o, 0, z), (t2, o, 0, z), (t3, 0, 0, 0), (.8, 0, 0, 0)])
    a, b = -TH_CLOSED[0] * .95, -TH_CLOSED[1] * .95
    track(f'{sd}_th',  [(0, 0, 0, 0), (t0, 0, 0, 0), (t1, a, 0, -12 * s), (t2, a, 0, -12 * s), (t3, 0, 0, 0), (.8, 0, 0, 0)])
    track(f'{sd}_thb', [(0, 0, 0, 0), (t0, 0, 0, 0), (t1, b, 0, 0), (t2, b, 0, 0), (t3, 0, 0, 0), (.8, 0, 0, 0)])
    track(f'{sd}_hand', [(0, 0, 0, 0), (t1, -14, 0, 0), ((t1 + t2) / 2 - .02, 22, 0, 0), (t2, 10, 0, 0), (t3, 0, 0, 0), (.8, 0, 0, 0)])   # pulso estala para baixo no golpe
hand_clip('right', -1, .10, .21, .50, .64)
hand_clip('left', 1, .18, .29, .58, .72)

json.dump(j, open(PATH, 'w'), separators=(',', ':'))
print('ok: maos refeitas em', PATH.name)
