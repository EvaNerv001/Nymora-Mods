"""Interacoes do menu (Carinho=pet, Brincar=play, Assustar=scare) do Diabrete Original e das Sombras. So animacoes; o Cute Imp usa happy/hop+flutter/scared ja existentes."""
import json, uuid, math, pathlib
D = pathlib.Path(__file__).resolve().parent.parent; U = lambda: str(uuid.uuid4()); TAU = math.tau
def sm(u): u = min(1, max(0, u)); return u*u*u*(u*(6*u-15)+10)
V = lambda *v: tuple(v)+(0,)*(3-len(v))
def K(keys, dt=.04):
    T = keys[-1][0]; out = []
    for t in sorted({round(k[0], 4) for k in keys} | {round(i*dt, 4) for i in range(int(T/dt)+1)}):
        for a, b in zip(keys, keys[1:]):
            if a[0] <= t <= b[0]: u = sm((t-a[0])/(b[0]-a[0])); out.append((t, *[a[1][i]+(b[1][i]-a[1][i])*u for i in range(3)])); break
    return out
def sh(r, d):
    if d <= 0: return r
    E = r[-1][0]; return [(0, *r[0][1:])]+[(round(d+x[0]*(E-d)/E, 4), *x[1:]) for x in r[1:]]
def LR(b, ch, r): return {f'right_{b}': {ch: r}, f'left_{b}': {ch: [(t, x, -y, -z) for t, x, y, z in r]}}
def merge(*ds):
    o = {}
    for d in ds:
        for b, ch in d.items(): o.setdefault(b, {}).update(ch)
    return o
def wave(T, amp, hz, ph=0, n=60): return [(round(T*i/n, 4), 0, amp*(math.sin(math.pi*i/n)**1.5)*math.sin(TAU*hz*T*i/n-ph), 0) for i in range(n+1)]
tails = lambda f: {f'imp_tail_{c}': {'rotation': f(i)} for i, c in enumerate('abcd')}
lid = lambda ks: {f'lid_{x}': {'scale': sh(K(ks, .02), d)} for x, d in (('right', 0), ('left', .012))}
CF = {'unholy_summon': dict(ts=1.0, hop=3.0, wing=1.0, head=1.0, tail=26, lev=0), 'unholy_summon_shadow': dict(ts=1.35, hop=1.6, wing=1.5, head=.8, tail=20, lev=1)}
for name, P in CF.items():
    path = D/f'{name}.bbmodel'; j = json.load(open(path)); G = {}
    def idx(n):
        if isinstance(n, dict): G[n['name']] = n; [idx(c) for c in n['children']]
    [idx(n) for n in j['outliner']]
    def clip(n, T, tr):
        an = {}
        for b, ch in tr.items():
            if b not in G: continue
            kf = [dict(channel=c, uuid=U(), time=round(r[0], 4), interpolation='catmullrom', data_points=[dict(zip('xyz', [round(v, 3) for v in r[1:]]))]) for c, rows in ch.items() for r in rows]
            an[G[b]['uuid']] = dict(name=b, type='bone', keyframes=kf)
        j['animations'] = [a for a in j['animations'] if a['name'] != n]+[dict(uuid=U(), name=n, length=T, loop='once', animators=an)]
    t = P['ts']; W = P['wing']; H = P['head']
    T = 2.4*t   # CARINHO: encosta na mao (cabeca baixa e inclinada), olhos entrecerrados, ronrona, cauda abana em cascata
    clip('pet', T, merge(
     {'head': {'rotation': K([(0, V()), (.5*t, V(10*H, 6, 14*H)), (1.9*t, V(10*H, 6, 14*H)), (2.4*t, V())])}, 'body': {'rotation': K([(0, V()), (.5*t, V(-4, 0, -2)), (1.9*t, V(-4, 0, -2)), (2.4*t, V())]), 'scale': K([(0, V(1, 1, 1)), (.5*t, V(1, 1.02, 1)), (1.9*t, V(1, 1.02, 1)), (2.4*t, V(1, 1, 1))])}},
     lid([(0, V(1, 1, 1)), (.4*t, V(1, .35, 1)), (1.9*t, V(1, .35, 1)), (2.4*t, V(1, 1, 1))]),
     tails(lambda i: sh(wave(T, P['tail']+4*i, 3.2/t if not P['lev'] else 1.6/t, .8*i), .06*i)),
     LR('wing', 'rotation', K([(0, V()), (.5*t, V(0, 0, -8*W)), (1.2*t, V(0, 0, -3*W)), (1.9*t, V(0, 0, -8*W)), (2.4*t, V())])), LR('arm', 'rotation', K([(0, V()), (.6*t, V(0, 0, 7)), (1.8*t, V(0, 0, 7)), (2.4*t, V())]))))
    T = 2.2*t   # BRINCAR: dois pulinhos (o 2o com giro), asas batem no ar, cauda chicoteia; as Sombras flutuam em vez de saltar
    h = P['hop']; sq = lambda a, b, c: K([(0, V(1, 1, 1)), (a*t, V(1.05, .9, 1.05)), (b*t, V(.97, 1.05, .97)), (c*t, V(1.05, .9, 1.05)), (2.2*t, V(1, 1, 1))])
    clip('play', T, merge(
     {'imp': {'position': K([(0, V()), (.2*t, V()), (.45*t, V(0, h)), (.7*t, V()), (.95*t, V()), (1.3*t, V(0, h*1.4)), (1.65*t, V()), (2.2*t, V())]), 'rotation': K([(0, V()), (.95*t, V()), (1.65*t, V(0, 360*(1-P['lev']*.8)))] + [(2.2*t, V(0, 360*(1-P['lev']*.8)))])},
      'body': {'scale': sq(.2, .45, .7)}, 'head': {'rotation': K([(0, V()), (.45*t, V(-8*H)), (1.3*t, V(-10*H, 0, 10*H)), (2.2*t, V())])}},
     LR('wing', 'rotation', K([(0, V()), (.45*t, V(0, 0, -28*W)), (.8*t, V(0, 0, 6)), (1.3*t, V(0, 0, -34*W)), (1.7*t, V(0, 0, 8)), (2.2*t, V())])), LR('leg', 'rotation', K([(0, V()), (.45*t, V(-18)), (.7*t, V(6)), (1.3*t, V(-22)), (2.2*t, V())])),
     tails(lambda i: sh(K([(0, V()), (.45*t, V(-10, 12, 0)), (.95*t, V(8, -10, 0)), (1.3*t, V(-14, 16, 0)), (2.2*t, V())]), .05*i))))
    T = 1.4*t   # ASSUSTAR: sobressalto (pula para tras), asas abrem de golpe, olhos arregalam, tremor e retorno com overshoot
    clip('scare', T, merge(
     {'imp': {'position': K([(0, V()), (.1*t, V(0, 2.5*P['hop']/3, 2)), (.5*t, V(0, 1.2*P['hop']/3, 1)), (1.4*t, V())])}, 'body': {'rotation': K([(0, V()), (.1*t, V(14)), (.4*t, V(8)), (1.0*t, V(-3)), (1.4*t, V())])},
      'head': {'rotation': K([(0, V()), (.1*t, V(12, 0, 0)), (.25*t, V(12, 7, 0)), (.4*t, V(12, -7, 0)), (.55*t, V(10, 4, 0)), (1.4*t, V())])}},
     lid([(0, V(1, 1, 1)), (.1*t, V(1, 1.25, 1)), (.9*t, V(1, 1.2, 1)), (1.4*t, V(1, 1, 1))]),
     LR('wing', 'rotation', K([(0, V()), (.1*t, V(0, -8, -36*W)), (.7*t, V(0, -6, -30*W)), (1.05*t, V(0, 0, 8)), (1.4*t, V())])), LR('arm', 'rotation', K([(0, V()), (.1*t, V(-40, 0, 15)), (.8*t, V(-22, 0, 10)), (1.4*t, V())])),
     tails(lambda i: sh(K([(0, V()), (.12*t, V(-20, 0, 0)), (.4*t, V(-12, 10, 0)), (.7*t, V(-14, -8, 0)), (1.4*t - .04*i, V())]), .04*i))))
    json.dump(j, open(path, 'w'), separators=(',', ':')); print(name, sorted(a['name'] for a in j['animations'] if a['name'] in ('pet', 'play', 'scare')))
