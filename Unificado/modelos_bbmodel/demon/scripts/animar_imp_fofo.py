"""Animacoes do Cute Imp. NAO muda geometria/textura: agrupa olhos (lid_*) e orelhinhas (tuft_*) e grava as animacoes."""
import json, uuid, math, pathlib
P = pathlib.Path(__file__).resolve().parent.parent/'unholy_summon_cute.bbmodel'
j = json.load(open(P)); U = lambda: str(uuid.uuid4())
els = {e['uuid']: e for e in j['elements']}; G = {}
def idx(n):
    if isinstance(n, dict):
        G[n['name']] = n
        for c in n['children']: idx(c)
for n in j['outliner']: idx(n)
for side in ('right','left'):
    for new, match in ((f'lid_{side}', (f'glow_eye_{side}',)), (f'tuft_{side}', (f'tuft_{side}', f'tuft_tip_{side}'))):
        if new in G: continue
        ids = [c for c in G['head']['children'] if isinstance(c,str) and els[c]['name'] in match]
        a = [min(els[c]['from'][i] for c in ids) for i in range(3)]; b = [max(els[c]['to'][i] for c in ids) for i in range(3)]
        piv = [(a[i]+b[i])/2 for i in range(3)]
        if new.startswith('tuft'): piv[0] = b[0] if side == 'right' else a[0]
        g = dict(name=new, uuid=U(), origin=piv, rotation=[0,0,0], children=ids, isOpen=False)
        G['head']['children'] = [c for c in G['head']['children'] if not (isinstance(c,str) and c in ids)] + [g]; G[new] = g
def clip(name, length, loop, tracks):
    an = {}
    for bone, ch in tracks.items():
        kf = [dict(channel=c, uuid=U(), time=t, interpolation='catmullrom', data_points=[dict(zip('xyz', v))]) for c, ks in ch.items() for t, *v in ks]
        an[G[bone]['uuid']] = dict(name=bone, type='bone', keyframes=kf)
    j['animations'] = [a for a in j['animations'] if a['name'] != name] + [dict(uuid=U(), name=name, length=length, loop='loop' if loop else 'once', animators=an)]
rot = lambda *k: {'rotation': list(k)}
pos = lambda *k: {'position': list(k)}
scl = lambda *k: {'scale': list(k)}
def wave(T, amp, axis, phase=0, base=0, n=8):
    return [(round(T*i/n,3), *[round(base+amp*math.sin(math.tau*i/n+phase),2) if a == axis else 0 for a in range(3)]) for i in range(n+1)]
def tail(T, sway, droop=0):
    return {f'imp_tail_{c}': {'rotation': [(t, droop, v[1], 0) for t, *v in wave(T, sway, 1, -i*.8)]} for i, c in enumerate('abcd')}
def pair(bone, *k):                       # esquerda = espelho da direita (y e z invertidos)
    return {f'right_{bone}': rot(*k), f'left_{bone}': rot(*[(t,x,-y,-z) for t,x,y,z in k])}
def tufts(*k): return {'tuft_right': rot(*[(t,0,0,a) for t,a in k]), 'tuft_left': rot(*[(t,0,0,-a) for t,a in k])}
lids = lambda *k: {f'lid_{s}': scl(*[(t,1,v,1) for t,v in k]) for s in ('right','left')}

# etapa 2
clip('idle', 3.2, True, {'body': pos(*wave(3.2,.22,1)), 'head': rot((0,0,0,0),(.8,1.5,5,2),(1.6,0,0,0),(2.4,1.5,-5,-2),(3.2,0,0,0)), **tail(3.2,10)})
clip('blink', .2, False, lids((0,1),(.07,.08),(.12,.08),(.2,1)))
clip('walk', .9, True, {'right_arm': rot(*wave(.9,20,0)), 'left_arm': rot(*wave(.9,20,0,math.pi)), 'right_leg': rot(*wave(.9,18,0,math.pi)), 'left_leg': rot(*wave(.9,18,0)),
    'imp': pos(*[(round(.9*i/8,3),0,round(.5*abs(math.sin(math.tau*i/8)),2),0) for i in range(9)]), 'head': rot(*wave(.9,2.5,2)), **tail(.9,14)})
# etapa 3
clip('curiosity', 2.5, False, {'head': rot((0,0,0,0),(.5,3,6,14),(1.2,3,6,14),(1.7,2,-6,-12),(2.1,2,-6,-12),(2.5,0,0,0)),
    **tufts((0,0),(.4,18),(.6,-4),(.8,16),(1.4,0),(1.8,18),(2.0,-4),(2.5,0)), **tail(2.5,7)})
clip('flutter', 1.2, False, {**pair('wing',(0,0,0,0),(.15,0,0,-16),(.3,0,0,6),(.45,0,0,-14),(.6,0,0,5),(.8,0,0,-8),(1.2,0,0,0))})
hop = lambda t0: [(t0,0,0,0),(t0+.2,0,3,0),(t0+.4,0,0,0)]
clip('happy', 2.0, False, {'imp': pos(*hop(0),*hop(.5)[0 if False else 0:],*hop(1.0),(2.0,0,0,0)), 'head': rot((0,0,0,0),(.3,6,0,8),(.8,6,0,-8),(1.3,6,0,8),(2.0,0,0,0)),
    **pair('wing',(0,0,0,0),(.2,0,-12,-24),(.45,0,-6,-8),(.7,0,-12,-24),(.95,0,-6,-8),(1.2,0,-12,-24),(2.0,0,0,0)), **tufts((0,0),(.3,14),(1.5,14),(2,0)),
    'imp_tail_a': rot((0,0,0,0),(.25,-8,24,0),(.5,-8,-24,0),(.75,-8,24,0),(1.0,-8,-24,0),(1.25,-8,24,0),(2,0,0,0)),
    'imp_tail_c': rot((0,0,0,0),(.35,0,18,0),(.6,0,-18,0),(.85,0,18,0),(1.1,0,-18,0),(1.35,0,18,0),(2,0,0,0))})
# etapa 4  (SL = pose deitada)
SL = dict(body=-3.2, head=(-4,-3.6,-1), arm=86, leg=0)
def lying(t0, t1, T):
    k = [(0,0),(t0,1),(t1,1)] if T else []
    return k
def sleeppose(ks, breathe=0):                # ks = [(tempo, quanto deitado 0..1, respiro)]
    f = lambda bone_fn: [(t, *bone_fn(a, b)) for t, a, b in ks]
    return {'body': pos(*f(lambda a,b: (0, SL['body']*a + b, 0))),
        'head': {'rotation': f(lambda a,b: (SL['head'][0]*a, 0, 7*a)), 'position': f(lambda a,b: (0, SL['head'][1]*a + b*.5, SL['head'][2]*a))},
        **{f'{s}_arm': {'rotation': f(lambda a,b: (SL['arm']*a, 0, 0)), 'position': f(lambda a,b, sg=sg: (3.4*sg*a, -5.4*a - b, 0))} for s, sg in (('right',-1),('left',1))},
        'right_wing': {'rotation': f(lambda a,b: (0, 62*a, 20*a))}, 'left_wing': {'rotation': f(lambda a,b: (0, -62*a, -20*a))},
        'tuft_right': rot(*f(lambda a,b: (0,0,-16*a))), 'tuft_left': rot(*f(lambda a,b: (0,0,16*a))),
        'imp_tail_a': rot(*f(lambda a,b: (10*a, 34*a, 0))), 'imp_tail_b': rot(*f(lambda a,b: (6*a, 38*a, 0))),
        'imp_tail_c': rot(*f(lambda a,b: (-14*a, 34*a, 0))), 'imp_tail_d': rot(*f(lambda a,b: (-8*a, 24*a, 0))),
        **{f'lid_{s}': scl(*f(lambda a,b: (1, 1-.92*min(1,a*1.4), 1))) for s in ('right','left')}}
clip('sleep_in', 1.4, False, sleeppose([(0,0,0),(.5,.4,0),(1.0,.85,0),(1.4,1,0)]))
clip('sleep', 4.0, True, sleeppose([(0,1,0),(1,1,.18),(2,1,.35),(3,1,.18),(4,1,0)]))
clip('scared', .8, False, {'imp': pos((0,0,0,0),(.15,0,3,2.5),(.35,0,0,3.5),(.8,0,0,0)), 'body': rot((0,0,0,0),(.15,9,0,0),(.45,5,0,0),(.8,0,0,0)),
    'head': rot((0,0,0,0),(.15,6,0,-5),(.3,6,0,5),(.45,6,0,-4),(.8,0,0,0)), **pair('wing',(0,0,0,0),(.15,0,-6,-18),(.5,0,-4,-12),(.8,0,0,0)),
    **pair('arm',(0,0,0,0),(.15,30,0,0),(.8,0,0,0)), **tufts((0,0),(.15,-18),(.8,0)), **tail(.8,12,-6)})
json.dump(j, open(P,'w'), separators=(',',':'))
print(sorted(a['name'] for a in j['animations']))
