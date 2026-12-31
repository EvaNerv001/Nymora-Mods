"""Cute Imp v2: SO animacoes (geometria/textura intocadas). Troca idle/walk/run/fly/attack/hurt/blink/flutter e cria os gestos
(blink2, lookaround, headtilt, tailwag, wingtwitch_r/_l, hop, shuffle, stretch). Loops: varios harmonicos com fase diferente por osso
(cabeca/cauda/asas atrasadas em relacao ao corpo = overlapping). Clipes 'once': poses com ease-in/out (smootherstep), saem e voltam ao repouso."""
import json, uuid, math, pathlib
P = pathlib.Path(__file__).resolve().parent.parent/'unholy_summon_cute.bbmodel'
j = json.load(open(P)); U = lambda: str(uuid.uuid4()); G = {}
def idx(n):
    if isinstance(n, dict):
        G[n['name']] = n
        for c in n['children']: idx(c)
[idx(n) for n in j['outliner']]
TAU = math.tau
def clip(name, length, loop, tracks):
    an = {}
    for bone, ch in tracks.items():
        kf = [dict(channel=c, uuid=U(), time=round(r[0], 4), interpolation='catmullrom', data_points=[dict(zip('xyz', [round(v, 3) for v in r[1:]]))]) for c, rows in ch.items() for r in rows]
        an[G[bone]['uuid']] = dict(name=bone, type='bone', keyframes=kf)
    j['animations'] = [a for a in j['animations'] if a['name'] != name] + [dict(uuid=U(), name=name, length=length, loop='loop' if loop else 'once', animators=an)]
def L(T, f, dt=.1):                                  # amostra periodica (f(t) -> tupla)
    n = max(8, round(T / dt)); return [(round(T*i/n, 4), *f(T*i/n)) for i in range(n+1)]
def sm(u): u = min(1, max(0, u)); return u*u*u*(u*(6*u-15)+10)
def K(keys, dt=.04):                                  # poses-chave com ease-in/out entre elas (sem partida/parada seca)
    out = []; T = keys[-1][0]; ts = sorted({round(k[0], 4) for k in keys} | {round(i*dt, 4) for i in range(int(T/dt)+1)})
    for t in ts:
        for a, b in zip(keys, keys[1:]):
            if a[0] <= t <= b[0]:
                u = sm((t-a[0])/(b[0]-a[0])) if b[0] > a[0] else 1; out.append((t, *[a[1][i]+(b[1][i]-a[1][i])*u for i in range(3)])); break
    return out
def V(*v): return tuple(v) + (0,)*(3-len(v))
def sh(rows, d):                                      # atrasa o inicio em d (overlapping) mantendo o fim no mesmo instante
    if d <= 0: return rows
    E = rows[-1][0]; return [(0, *rows[0][1:])] + [(round(d + r[0]*(E-d)/E, 4), *r[1:]) for r in rows[1:]]
def sn(t, T, h, ph=0): return math.sin(TAU*h*t/T+ph)
def mir(r): return lambda *a: None
def LR(bone, ch, rows_r, rows_l=None):               # direita + esquerda (espelho: y e z invertidos)
    rows_l = rows_l or [(t, x, -y, -z) for t, x, y, z in rows_r]
    return {f'right_{bone}': {ch: rows_r}, f'left_{bone}': {ch: rows_l}}
def merge(*ds):
    o = {}
    for d in ds:
        for b, ch in d.items(): o.setdefault(b, {}).update(ch)
    return o
TL = 'abcd'
def tails(f): return {f'imp_tail_{c}': {'rotation': f(i)} for i, c in enumerate(TL)}
def tufts(f): return {'tuft_right': {'rotation': f(1)}, 'tuft_left': {'rotation': f(-1)}}

# ---------------- IDLE: 6.4 s, harmonicos 1/2/3 por osso, fases atrasadas (corpo -> cabeca -> orelhas/cauda/asas)
T = 6.4; s = lambda t, h, ph=0: sn(t, T, h, ph)
idle = merge(
 {'body': {'position': L(T, lambda t: (.12*s(t, 1, .4), .14*s(t, 2)+.07*s(t, 1, 1), 0)), 'rotation': L(T, lambda t: (.9*s(t, 2, -.4)+.5*s(t, 3, 1), 1.2*s(t, 1, 2), 1.6*s(t, 1, .9)+.6*s(t, 3)))},
  'head': {'rotation': L(T, lambda t: (2*s(t, 2, -.9)+1.2*s(t, 3, .3), 3.5*s(t, 1, .5)+1.5*s(t, 3, 2), 2.2*s(t, 1, 1.4)+.8*s(t, 2)))}},
 tufts(lambda k: L(T, lambda t: (0, 0, k*(5*s(t, 2, -1.5)+2*s(t, 3, -2.2))))),
 tails(lambda i: L(T, lambda t: (2.2*s(t, 3, -.9*i-.5), [7, 10, 13, 16][i]*s(t, 2, -.9*i)+.4*[7, 10, 13, 16][i]*s(t, 1, -.9*i+1), 0))),
 LR('wing', 'rotation', L(T, lambda t: (0, 1.5*s(t, 2, 1), -1+2.2*s(t, 3, .2)))), LR('wing_tip', 'rotation', L(T, lambda t: (0, 2*s(t, 2, .3), 3*s(t, 3, -.7)))),
 LR('arm', 'rotation', L(T, lambda t: (3*s(t, 2, .9)+1.5*s(t, 3, 2), 0, 1.2*s(t, 1, .4))), L(T, lambda t: (3*s(t, 2, 2.3)+1.5*s(t, 3, .6), 0, -1.2*s(t, 1, 1.9)))),
 LR('forearm', 'rotation', L(T, lambda t: (4*s(t, 2, .3), 0, 0)), L(T, lambda t: (4*s(t, 2, 1.7), 0, 0))),
 {'right_leg': {'rotation': L(T, lambda t: (1.2*s(t, 1, .3), 0, 0))}, 'left_leg': {'rotation': L(T, lambda t: (1.2*s(t, 1, .3+math.pi), 0, 0))}})
clip('idle', T, True, idle)

# ---------------- WALK / RUN (mesmo esqueleto, run = mais amplo, inclinado, rabo/asas/orelhas para tras)
def gait(name, T, A, lean, tailk, droop, sweep):
    f = lambda t: TAU*t/T
    d = merge(
     {'body': {'position': L(T, lambda t: (.25*A*math.sin(f(t)), .28*A-.28*A*math.cos(2*f(t)-.3), 0), T/18),
               'rotation': L(T, lambda t: (lean+.8*A*math.sin(2*f(t)+1), 3*A*math.sin(f(t)+.3), 2.4*A*math.sin(f(t))), T/18),
               'scale': L(T, lambda t: (1-.01*A*math.cos(2*f(t)), 1+.015*A*math.cos(2*f(t)), 1-.01*A*math.cos(2*f(t))), T/18)},
      'head': {'rotation': L(T, lambda t: (-lean*.7+1.8*A*math.sin(2*f(t)-1), -2.4*A*math.sin(f(t)-.2), -1.6*A*math.sin(f(t)-.4)), T/18)}},
     tufts(lambda k: L(T, lambda t: (0, 0, k*(9*A*math.sin(2*f(t)-1.3)-sweep*.5)), T/18)),
     tails(lambda i: L(T, lambda t: (droop+3*A*math.sin(2*f(t)-.6*i-.3), -[10, 15, 19, 23][i]*tailk*math.sin(f(t)-.9*i), 0), T/18)),
     LR('wing', 'rotation', L(T, lambda t: (0, -sweep+2*A*math.sin(f(t)-.5), -1.5+5*A*math.sin(2*f(t)-.8)-sweep*.4), T/18)),
     LR('wing_tip', 'rotation', L(T, lambda t: (0, 0, 7*A*math.sin(2*f(t)-1.6)), T/18)),
     LR('arm', 'rotation', L(T, lambda t: (22*A*math.sin(f(t)), 0, 0), T/18), L(T, lambda t: (22*A*math.sin(f(t)+math.pi), 0, 0), T/18)),
     LR('forearm', 'rotation', L(T, lambda t: (8*A*math.sin(f(t)-.9)+6*A, 0, 0), T/18), L(T, lambda t: (8*A*math.sin(f(t)+math.pi-.9)+6*A, 0, 0), T/18)),
     {'right_leg': {'rotation': L(T, lambda t: (20*A*math.sin(f(t)+math.pi)+4*A*math.sin(2*f(t)+.5), 0, 0), T/18)}, 'left_leg': {'rotation': L(T, lambda t: (20*A*math.sin(f(t))+4*A*math.sin(2*f(t)+.5+math.pi), 0, 0), T/18)}})
    clip(name, T, True, d)
gait('walk', .9, 1, -2, 1, 4, 0); gait('run', .5, 1.5, -9, 1.3, 14, 12)

# ---------------- FLY: pairada com batida assimetrica (desce rapido), corpo e cabeca compensam atrasados
T = .6; f = lambda t: TAU*t/T
clip('fly', T, True, merge(
 {'body': {'position': L(T, lambda t: (0, .7*math.sin(f(t)-.4), 0), .04), 'rotation': L(T, lambda t: (-16+2*math.sin(2*f(t)), 0, 2*math.sin(f(t))), .04)},
  'head': {'rotation': L(T, lambda t: (12-3*math.sin(f(t)-.8), 2*math.sin(f(t)-1.2), 0), .04)}},
 tufts(lambda k: L(T, lambda t: (0, 0, k*(10*math.sin(f(t)-1.6)+4)), .04)),
 tails(lambda i: L(T, lambda t: (5*math.sin(f(t)-.8*i-.5), [6, 9, 12, 15][i]*math.sin(f(t)-i), 0), .04)),
 LR('wing', 'rotation', L(T, lambda t: (0, -8+4*math.sin(f(t)-.5), -10-38*math.sin(f(t))+6*math.sin(2*f(t)+.6)), .04)), LR('wing_tip', 'rotation', L(T, lambda t: (0, 0, -4-22*math.sin(f(t)-.9)), .04)),
 LR('arm', 'rotation', L(T, lambda t: (25+5*math.sin(f(t)-1), 0, 0), .04)),
 {'right_leg': {'rotation': L(T, lambda t: (-28+4*math.sin(f(t)-.6), 0, 0), .04)}, 'left_leg': {'rotation': L(T, lambda t: (-28+4*math.sin(f(t)-1), 0, 0), .04)}}))

# ---------------- ATTACK 0.9 s: antecipacao -> golpe -> overshoot -> retorno (cauda/asas/orelhas atrasadas)
clip('attack', .9, False, merge(
 {'body': {'rotation': K([(0, V()), (.22, V(10)), (.36, V(-26)), (.5, V(-6)), (.9, V())]), 'position': K([(0, V()), (.22, V(0, -.7)), (.36, V(0, .3)), (.9, V())])},
  'imp': {'position': K([(0, V()), (.22, V(0, 0, .8)), (.36, V(0, 0, -1.6)), (.9, V())])},
  'head': {'rotation': K([(0, V()), (.22, V(16)), (.4, V(-14)), (.56, V(5)), (.9, V())])}},
 {'right_arm': {'rotation': K([(0, V()), (.22, V(150, 0, -25)), (.36, V(40, 0, 20)), (.5, V(62, 0, 8)), (.9, V())])}, 'right_forearm': {'rotation': K([(0, V()), (.22, V(-30)), (.38, V(8)), (.9, V())])},
  'left_arm': {'rotation': K([(0, V()), (.22, V(-18, 0, 8)), (.38, V(22)), (.9, V())])},
  'right_leg': {'rotation': K([(0, V()), (.22, V(8)), (.9, V())])}, 'left_leg': {'rotation': K([(0, V()), (.22, V(-6)), (.9, V())])}},
 LR('wing', 'rotation', K([(0, V()), (.22, V(0, 0, -30)), (.46, V(0, 0, 14)), (.9, V())])), LR('wing_tip', 'rotation', sh(K([(0, V()), (.22, V(0, 0, -20)), (.5, V(0, 0, 12)), (.9, V())]), .05)),
 tufts(lambda k: K([(0, V()), (.22, V(0, 0, k*20)), (.4, V(0, 0, -k*14)), (.9, V())])),
 tails(lambda i: sh(K([(0, V()), (.22, V(-6, -10, 0)), (.42, V(8, 18+4*i, 0)), (.64, V(-3, -6, 0)), (.9 - .05*i, V())]), .05*i))))
# ---------------- HURT 0.5 s
clip('hurt', .5, False, merge(
 {'body': {'rotation': K([(0, V()), (.08, V(18, 0, 6)), (.28, V(-4, 0, -3)), (.5, V())])}, 'imp': {'position': K([(0, V()), (.08, V(0, 0, .8)), (.5, V())])},
  'head': {'rotation': sh(K([(0, V()), (.08, V(20, -12, 8)), (.3, V(-3, 3, -2)), (.45, V())]), .03)}},
 LR('arm', 'rotation', K([(0, V()), (.1, V(-20, 0, -6)), (.5, V())])), LR('wing', 'rotation', K([(0, V()), (.08, V(0, 0, -30)), (.24, V(0, 0, 8)), (.5, V())])),
 tufts(lambda k: K([(0, V()), (.08, V(0, 0, k*-22)), (.26, V(0, 0, k*10)), (.5, V())])),
 tails(lambda i: sh(K([(0, V()), (.1, V(-5, 14, 0)), (.24, V(3, -10, 0)), (.38 - .02*i, V())]), .04*i))))

# ---------------- GESTOS (camadas aditivas; comecam e terminam no repouso)
lid = lambda ks: {f'lid_{s}': {'scale': sh(K(ks, .02), d)} for s, d in (('right', 0), ('left', .012))}
clip('blink', .2, False, lid([(0, V(1, 1, 1)), (.06, V(1, .08, 1)), (.1, V(1, .08, 1)), (.2, V(1, 1, 1))]))
clip('blink2', .55, False, lid([(0, V(1, 1, 1)), (.05, V(1, .1, 1)), (.09, V(1, 1, 1)), (.22, V(1, 1, 1)), (.28, V(1, .1, 1)), (.34, V(1, .1, 1)), (.55, V(1, 1, 1))]))
clip('lookaround', 2.8, False, merge(
 {'head': {'rotation': K([(0, V()), (.55, V(-3, -22, -2)), (1.1, V(-3, -22, -2)), (1.7, V(-5, 18, 3)), (2.2, V(-5, 18, 3)), (2.8, V())])},
  'body': {'rotation': sh(K([(0, V()), (.55, V(0, -5, 0)), (1.1, V(0, -5, 0)), (1.7, V(0, 4, 1)), (2.2, V(0, 4, 1)), (2.8, V())]), .15)}},
 tufts(lambda k: sh(K([(0, V()), (.55, V(0, 0, k*10)), (.8, V(0, 0, -k*4)), (1.7, V(0, 0, k*10)), (2.0, V(0, 0, -k*4)), (2.8, V())]), .1)),
 tails(lambda i: sh(K([(0, V()), (.6, V(0, 8, 0)), (1.7, V(0, -9, 0)), (2.8, V())]), .08*i))))
clip('headtilt', 1.9, False, merge(
 {'head': {'rotation': K([(0, V()), (.5, V(2, 4, 12)), (1.3, V(2, 4, 12)), (1.9, V())])}, 'body': {'rotation': sh(K([(0, V()), (.5, V(0, 0, -1.5)), (1.3, V(0, 0, -1.5)), (1.9, V())]), .12)}},
 tufts(lambda k: sh(K([(0, V()), (.5, V(0, 0, k*8)), (.6, V(0, 0, k*2)), (1.3, V(0, 0, k*2)), (1.45, V(0, 0, -k*8)), (1.9, V())]), .08)),
 tails(lambda i: sh(K([(0, V()), (.6, V(0, 7, 0)), (1.4, V(0, -5, 0)), (1.9, V())]), .06*i))))
def wag(i): return lambda t: (0, [16, 22, 28, 34][i]*(math.sin(math.pi*t/2.2)**1.5)*math.sin(TAU*t/.55-.9*i), 0)
clip('tailwag', 2.2, False, merge(tails(lambda i: [(round(2.2*n/44, 4), *wag(i)(2.2*n/44)) for n in range(45)]),
 {'body': {'rotation': [(round(2.2*n/44, 4), 0, 2.2*(math.sin(math.pi*2.2*n/44/2.2)**1.5)*math.sin(TAU*2.2*n/44/.55-.5), 0) for n in range(45)]}},
 LR('wing', 'rotation', K([(0, V()), (.4, V(0, 0, -5)), (1.7, V(0, 0, -5)), (2.2, V())]))))
for sd, sg in (('r', 1), ('l', -1)):
    w = {'wing': K([(0, V()), (.12, V(0, 0, -16)), (.3, V(0, 0, 5)), (.45, V(0, 0, -4)), (.7, V())]), 'tip': sh(K([(0, V()), (.12, V(0, 0, -20)), (.34, V(0, 0, 8)), (.7, V())]), .04)}
    full = 'right' if sd == 'r' else 'left'; m = (lambda r: r) if sd == 'r' else (lambda r: [(t, x, -y, -z) for t, x, y, z in r])
    clip('wingtwitch_' + sd, .7, False, {f'{full}_wing': {'rotation': m(w['wing'])}, f'{full}_wing_tip': {'rotation': m(w['tip'])}, f'tuft_{full}': {'rotation': sh(K([(0, V()), (.14, V(0, 0, 12*(1 if sd == 'r' else -1))), (.5, V())]), .05)}})
clip('flutter', 1.2, False, merge(
 LR('wing', 'rotation', [(round(1.2*n/48, 4), 0, 0, -22*(math.sin(math.pi*n/48)**1.2)*(.5-.5*math.cos(TAU*3*n/48))) for n in range(49)]),
 LR('wing_tip', 'rotation', [(round(1.2*n/48, 4), 0, 0, -26*(math.sin(math.pi*n/48)**1.2)*(.5-.5*math.cos(TAU*3*n/48-.9))) for n in range(49)]),
 {'body': {'position': K([(0, V()), (.5, V(0, .45)), (1.2, V())])}}, tufts(lambda k: sh(K([(0, V()), (.3, V(0, 0, k*9)), (.7, V(0, 0, -k*4)), (1.2, V())]), .06))))
clip('hop', .9, False, merge(
 {'imp': {'position': K([(0, V()), (.15, V()), (.4, V(0, 3.2)), (.65, V()), (.9, V())])},
  'body': {'scale': K([(0, V(1, 1, 1)), (.15, V(1.04, .92, 1.04)), (.4, V(.97, 1.05, .97)), (.65, V(1.05, .9, 1.05)), (.9, V(1, 1, 1))]), 'rotation': K([(0, V()), (.15, V(6)), (.4, V(-8)), (.65, V(4)), (.9, V())])},
  'head': {'rotation': sh(K([(0, V()), (.15, V(10)), (.4, V(-8)), (.65, V(6)), (.9, V())]), .04)}},
 LR('wing', 'rotation', K([(0, V()), (.15, V(0, 0, 6)), (.4, V(0, 0, -26)), (.7, V(0, 0, 8)), (.9, V())])), LR('leg', 'rotation', K([(0, V()), (.4, V(-20)), (.65, V(6)), (.9, V())])),
 tufts(lambda k: sh(K([(0, V()), (.15, V(0, 0, -k*6)), (.4, V(0, 0, k*14)), (.65, V(0, 0, -k*8)), (.9, V())]), .05)),
 tails(lambda i: sh(K([(0, V()), (.15, V(6)), (.4, V(-10)), (.65, V(8)), (.9, V())]), .04*i))))
clip('shuffle', 3.2, False, merge(
 {'body': {'position': K([(0, V()), (1.0, V(.45)), (2.2, V(-.3)), (3.2, V())]), 'rotation': K([(0, V()), (1.0, V(0, 0, 3.5)), (2.2, V(0, 0, -2.5)), (3.2, V())])},
  'head': {'rotation': sh(K([(0, V()), (1.0, V(0, 0, -2.5)), (2.2, V(1, 0, 2)), (3.2, V())]), .15)}},
 {'right_leg': {'rotation': K([(0, V()), (1.0, V(5)), (2.2, V(-3)), (3.2, V())])}, 'left_leg': {'rotation': K([(0, V()), (1.0, V(-4)), (2.2, V(3)), (3.2, V())])}},
 LR('arm', 'rotation', K([(0, V()), (1.1, V(0, 0, 4)), (2.3, V(0, 0, -3)), (3.2, V())])), LR('wing', 'rotation', K([(0, V()), (1.2, V(0, 0, 2)), (2.4, V(0, 0, 4)), (3.2, V())])),
 tails(lambda i: sh(K([(0, V()), (1.0, V(0, -8, 0)), (2.2, V(0, 9, 0)), (3.2, V())]), .1*i))))
clip('stretch', 2.8, False, merge(
 {'body': {'rotation': K([(0, V()), (1.0, V(-8)), (1.6, V(-8)), (2.1, V(2)), (2.8, V())]), 'position': K([(0, V()), (1.1, V(0, .3)), (2.8, V())])},
  'head': {'rotation': sh(K([(0, V()), (1.0, V(-12)), (1.6, V(-12)), (2.1, V(3)), (2.8, V())]), .08)}},
 LR('wing', 'rotation', K([(0, V()), (1.0, V(0, -10, -36)), (1.6, V(0, -10, -36)), (2.1, V(0, 0, 6)), (2.8, V())])), LR('wing_tip', 'rotation', sh(K([(0, V()), (1.0, V(0, 0, -22)), (1.6, V(0, 0, -22)), (2.2, V(0, 0, 8)), (2.8, V())]), .06)),
 LR('arm', 'rotation', K([(0, V()), (1.0, V(-35, 0, -20)), (1.6, V(-35, 0, -20)), (2.2, V(4)), (2.8, V())])),
 tufts(lambda k: K([(0, V()), (1.0, V(0, 0, k*16)), (1.6, V(0, 0, k*16)), (2.1, V(0, 0, -k*5)), (2.8, V())])),
 tails(lambda i: sh(K([(0, V()), (1.0, V(-12)), (1.6, V(-12)), (2.2, V(4)), (2.8, V())]), .05*i))))
json.dump(j, open(P, 'w'), separators=(',', ':'))
print(sorted(a['name'] for a in j['animations']))
