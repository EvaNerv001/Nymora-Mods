"""Diabrete Original e Diabrete das Sombras: SO animacoes (geometria/textura/proporcoes intocadas; os olhos so ganham um grupo lid_* para piscar).
Cria idle, blink, blink2, walk, run, fly, land (sobrepoe attack/hurt/emerge/death originais, que ficam como estao). Parametros por anatomia."""
import json, uuid, math, pathlib
D = pathlib.Path(__file__).resolve().parent.parent; TAU = math.tau; U = lambda: str(uuid.uuid4())
# Original = chibi ágil (rápido, asas pequenas e nervosas); Sombras = alto e esguio (lento, passos longos, asas largas e majestosas, cauda comprida)
CFG = {'unholy_summon': dict(idleT=4.8, br=.9, hd=1.0, gaitA=1.0, wT=.8, rT=.5, flyT=.5, flyAmp=1.0, pos=1.0, tail=[7, 10, 13, 16], tdelay=.8, wing=1.0, landT=.5),
       'unholy_summon_shadow': dict(idleT=7.2, br=.7, hd=.8, gaitA=.8, wT=1.1, rT=.62, flyT=.9, flyAmp=1.25, pos=2.0, tail=[6, 9, 13, 18], tdelay=1.0, wing=1.3, landT=.7)}
def sm(u): u = min(1, max(0, u)); return u*u*u*(u*(6*u-15)+10)
def V(*v): return tuple(v) + (0,)*(3-len(v))
def K(keys, dt=.04):
    T = keys[-1][0]; out = []
    for t in sorted({round(k[0], 4) for k in keys} | {round(i*dt, 4) for i in range(int(T/dt)+1)}):
        for a, b in zip(keys, keys[1:]):
            if a[0] <= t <= b[0]:
                u = sm((t-a[0])/(b[0]-a[0])); out.append((t, *[a[1][i]+(b[1][i]-a[1][i])*u for i in range(3)])); break
    return out
def sh(rows, d):
    if d <= 0: return rows
    E = rows[-1][0]; return [(0, *rows[0][1:])] + [(round(d+r[0]*(E-d)/E, 4), *r[1:]) for r in rows[1:]]
def L(T, f, dt=.1):
    n = max(8, round(T/dt)); return [(round(T*i/n, 4), *f(T*i/n)) for i in range(n+1)]
def LR(b, ch, r, l=None): return {f'right_{b}': {ch: r}, f'left_{b}': {ch: l or [(t, x, -y, -z) for t, x, y, z in r]}}
def merge(*ds):
    o = {}
    for d in ds:
        for b, ch in d.items(): o.setdefault(b, {}).update(ch)
    return o
def run(name):
    P = CFG[name]; path = D/f'{name}.bbmodel'; j = json.load(open(path)); els = {e['uuid']: e for e in j['elements']}; G = {}
    def idx(n):
        if isinstance(n, dict):
            G[n['name']] = n; [idx(c) for c in n['children']]
    [idx(n) for n in j['outliner']]
    for side in ('right', 'left'):                                   # grupo de pálpebra: reúne os cubos dos olhos SEM mexer em posição/tamanho
        if f'lid_{side}' in G: continue
        ids = [c for c in G['head']['children'] if isinstance(c, str) and els[c]['name'] in (f'glow_eye_{side}', f'pupil_{side}')]
        a = [min(els[c]['from'][i] for c in ids) for i in range(3)]; b = [max(els[c]['to'][i] for c in ids) for i in range(3)]
        g = dict(name=f'lid_{side}', uuid=U(), origin=[(a[i]+b[i])/2 for i in range(3)], rotation=[0, 0, 0], children=ids, isOpen=False)
        G['head']['children'] = [c for c in G['head']['children'] if c not in ids] + [g]; G[g['name']] = g
    def clip(n, length, loop, tracks):
        an = {}
        for bone, ch in tracks.items():
            if bone not in G: continue
            kf = [dict(channel=c, uuid=U(), time=round(r[0], 4), interpolation='catmullrom', data_points=[dict(zip('xyz', [round(v, 3) for v in r[1:]]))]) for c, rows in ch.items() for r in rows]
            an[G[bone]['uuid']] = dict(name=bone, type='bone', keyframes=kf)
        j['animations'] = [a for a in j['animations'] if a['name'] != n] + [dict(uuid=U(), name=n, length=length, loop='loop' if loop else 'once', animators=an)]
    tails = lambda f: {f'imp_tail_{c}': {'rotation': f(i)} for i, c in enumerate('abcd')}
    TD, TA, W, S = P['tdelay'], P['tail'], P['wing'], P['pos']
    # IDLE: respiração + cabeça/cauda/asas atrasadas em relação ao corpo; harmônicos 1/2/3 com fases diferentes (não repete de forma mecânica)
    T = P['idleT']; s = lambda t, h, ph=0: math.sin(TAU*h*t/T+ph)
    clip('idle', T, True, merge(
     {'body': {'position': L(T, lambda t: (.12*S*s(t, 1, .4), (.14*s(t, 2)+.07*s(t, 1, 1))*S*P['br'], 0)), 'rotation': L(T, lambda t: (P['br']*(.9*s(t, 2, -.4)+.5*s(t, 3, 1)), 1.2*s(t, 1, 2), 1.6*s(t, 1, .9)+.6*s(t, 3)))},
      'head': {'rotation': L(T, lambda t: (P['hd']*(2*s(t, 2, -.9)+1.2*s(t, 3, .3)), P['hd']*(3.5*s(t, 1, .5)+1.5*s(t, 3, 2)), P['hd']*(2.2*s(t, 1, 1.4)+.8*s(t, 2))))},
      'jaw': {'rotation': L(T, lambda t: (.8*s(t, 2, -1.2)+.9, 0, 0))}},
     tails(lambda i: L(T, lambda t: (2.2*s(t, 3, -TD*i-.5), TA[i]*s(t, 2, -TD*i)+.4*TA[i]*s(t, 1, -TD*i+1), 0))),
     LR('wing', 'rotation', L(T, lambda t: (0, W*1.5*s(t, 2, 1), W*(-1+2.2*s(t, 3, .2))))), LR('wing_tip', 'rotation', L(T, lambda t: (0, W*2*s(t, 2, .3), W*3*s(t, 3, -.7)))),
     LR('arm', 'rotation', L(T, lambda t: (3*s(t, 2, .9)+1.5*s(t, 3, 2), 0, 1.2*s(t, 1, .4))), L(T, lambda t: (3*s(t, 2, 2.3)+1.5*s(t, 3, .6), 0, -1.2*s(t, 1, 1.9)))),
     LR('forearm', 'rotation', L(T, lambda t: (4*s(t, 2, .3), 0, 0)), L(T, lambda t: (4*s(t, 2, 1.7), 0, 0))),
     {'right_leg': {'rotation': L(T, lambda t: (1.2*s(t, 1, .3), 0, 0))}, 'left_leg': {'rotation': L(T, lambda t: (1.2*s(t, 1, .3+math.pi), 0, 0))}}))
    lid = lambda ks: {f'lid_{x}': {'scale': sh(K(ks, .02), d)} for x, d in (('right', 0), ('left', .012))}
    clip('blink', .2, False, lid([(0, V(1, 1, 1)), (.06, V(1, .08, 1)), (.1, V(1, .08, 1)), (.2, V(1, 1, 1))]))
    clip('blink2', .55, False, lid([(0, V(1, 1, 1)), (.05, V(1, .1, 1)), (.09, V(1, 1, 1)), (.22, V(1, 1, 1)), (.28, V(1, .1, 1)), (.34, V(1, .1, 1)), (.55, V(1, 1, 1))]))
    def gait(n, T, A, lean, tailk, droop, sweep):                       # andar/correr: pernas+braços opostos, quadril/cabeça/cauda/asas em cascata atrasada
        f = lambda t: TAU*t/T; dt = T/18; A *= P['gaitA']
        clip(n, T, True, merge(
         {'body': {'position': L(T, lambda t: (.25*A*S*math.sin(f(t)), (.28*A-.28*A*math.cos(2*f(t)-.3))*S, 0), dt), 'rotation': L(T, lambda t: (lean+.8*A*math.sin(2*f(t)+1), 3*A*math.sin(f(t)+.3), 2.4*A*math.sin(f(t))), dt),
                   'scale': L(T, lambda t: (1-.01*A*math.cos(2*f(t)), 1+.015*A*math.cos(2*f(t)), 1-.01*A*math.cos(2*f(t))), dt)},
          'head': {'rotation': L(T, lambda t: (-lean*.7+1.8*A*math.sin(2*f(t)-1), -2.4*A*math.sin(f(t)-.2), -1.6*A*math.sin(f(t)-.4)), dt)}},
         tails(lambda i: L(T, lambda t: (droop+3*A*math.sin(2*f(t)-.6*i-.3), -[10, 15, 19, 23][i]*tailk*math.sin(f(t)-TD*i)*P['gaitA'], 0), dt)),
         LR('wing', 'rotation', L(T, lambda t: (0, -sweep+2*A*math.sin(f(t)-.5), W*(-1.5+5*A*math.sin(2*f(t)-.8))-sweep*.4), dt)), LR('wing_tip', 'rotation', L(T, lambda t: (0, 0, W*7*A*math.sin(2*f(t)-1.6)), dt)),
         LR('arm', 'rotation', L(T, lambda t: (22*A*math.sin(f(t)), 0, 0), dt), L(T, lambda t: (22*A*math.sin(f(t)+math.pi), 0, 0), dt)),
         LR('forearm', 'rotation', L(T, lambda t: (8*A*math.sin(f(t)-.9)+6*A, 0, 0), dt), L(T, lambda t: (8*A*math.sin(f(t)+math.pi-.9)+6*A, 0, 0), dt)),
         {'right_leg': {'rotation': L(T, lambda t: (20*A*math.sin(f(t)+math.pi)+4*A*math.sin(2*f(t)+.5), 0, 0), dt)}, 'left_leg': {'rotation': L(T, lambda t: (20*A*math.sin(f(t))+4*A*math.sin(2*f(t)+.5+math.pi), 0, 0), dt)}}))
    gait('walk', P['wT'], 1, -2, 1, 4, 0); gait('run', P['rT'], 1.5, -9, 1.3, 14, 12)
    T = P['flyT']; f = lambda t: TAU*t/T; dt = T/18; F = P['flyAmp']            # VOO: batida assimétrica (desce rápido, sobe devagar), corpo/cabeça/pernas compensam atrasados
    clip('fly', T, True, merge(
     {'body': {'position': L(T, lambda t: (0, .7*S*F*math.sin(f(t)-.4), 0), dt), 'rotation': L(T, lambda t: (-16+2*math.sin(2*f(t)), 0, 2*math.sin(f(t))), dt)}, 'head': {'rotation': L(T, lambda t: (12-3*math.sin(f(t)-.8), 2*math.sin(f(t)-1.2), 0), dt)}},
     tails(lambda i: L(T, lambda t: (5*math.sin(f(t)-.8*i-.5), TA[i]*.9*math.sin(f(t)-TD*i), 0), dt)),
     LR('wing', 'rotation', L(T, lambda t: (0, -8+4*math.sin(f(t)-.5), -10-38*F*math.sin(f(t))+6*math.sin(2*f(t)+.6)), dt)), LR('wing_tip', 'rotation', L(T, lambda t: (0, 0, -4-22*F*math.sin(f(t)-.9)), dt)),
     LR('arm', 'rotation', L(T, lambda t: (25+5*math.sin(f(t)-1), 0, 0), dt)),
     {'right_leg': {'rotation': L(T, lambda t: (-28+4*math.sin(f(t)-.6), 0, 0), dt)}, 'left_leg': {'rotation': L(T, lambda t: (-28+4*math.sin(f(t)-1), 0, 0), dt)}}))
    Tl = P['landT']; k = Tl/.5                                                    # POUSO (camada sobre idle/andar): amortece, achata, asas abrem e dobram, cauda chicoteia
    K2 = lambda ks: K([(t*k, v) for t, v in ks])
    clip('land', Tl, False, merge(
     {'body': {'position': K2([(0, V()), (.1, V(0, -.5*S)), (.26, V(0, .15*S)), (.5, V())]), 'scale': K2([(0, V(1, 1, 1)), (.1, V(1.06, .88, 1.06)), (.26, V(.98, 1.03, .98)), (.5, V(1, 1, 1))]), 'rotation': K2([(0, V()), (.1, V(8)), (.28, V(-3)), (.5, V())])},
      'head': {'rotation': sh(K2([(0, V()), (.1, V(10)), (.3, V(-3)), (.5, V())]), .03*k)}},
     LR('leg', 'rotation', K2([(0, V()), (.1, V(14)), (.28, V(-3)), (.5, V())])), LR('arm', 'rotation', K2([(0, V()), (.1, V(0, 0, 10)), (.3, V(0, 0, -2)), (.5, V())])),
     LR('wing', 'rotation', K2([(0, V()), (.06, V(0, 0, -24*W)), (.22, V(0, 0, 8)), (.5, V())])), LR('wing_tip', 'rotation', sh(K2([(0, V()), (.08, V(0, 0, -18*W)), (.26, V(0, 0, 8)), (.5, V())]), .03*k)),
     tails(lambda i: sh(K2([(0, V()), (.12, V(14, 0, 0)), (.3, V(-6, 0, 0)), (.5 - .02*i, V())]), .04*i*k))))
    json.dump(j, open(path, 'w'), separators=(',', ':')); print(name, sorted(a['name'] for a in j['animations']))
for n in CFG: run(n)
