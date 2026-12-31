# Offline source for the original mono ritual cues. Pass a libsndfile DLL as argument.
import ctypes as c, os, sys, random
from math import sin, cos, exp, pi, sqrt
from pathlib import Path
dll=Path(sys.argv[1]).resolve()
with os.add_dll_directory(str(dll.parent)):
    lib=c.CDLL(str(dll))
class Info(c.Structure):
    _fields_=[('frames',c.c_longlong)]+[(k,c.c_int) for k in ('rate','channels','format','sections','seekable')]
lib.sf_open.restype=c.c_void_p
lib.sf_open.argtypes=[c.c_char_p,c.c_int,c.POINTER(Info)]
lib.sf_close.argtypes=[c.c_void_p]
for fn in (lib.sf_readf_float,lib.sf_writef_float):
    fn.argtypes=[c.c_void_p,c.POINTER(c.c_float),c.c_longlong]
    fn.restype=c.c_longlong
root=Path('src/main/resources/assets/nymora_runas/sounds')
def inspect(p):
    meta=Info()
    f=lib.sf_open(os.fsencode(p),16,c.byref(meta))
    assert f and meta.frames and meta.channels==1 and meta.format==0x200060,p
    a=(c.c_float*meta.frames)()
    assert lib.sf_readf_float(f,a,len(a))==len(a)
    lib.sf_close(f)
    peak=max(map(abs,a))
    rms=sqrt(sum(x*x for x in a)/len(a))
    assert 0.001<rms and peak<1.0
    print(p.stem,round(len(a)/meta.rate,2),round(peak,3),round(rms,3))
if '--check' in sys.argv:
    for p in root.rglob('*.ogg'):inspect(p)
    sys.exit()

rate=44100
tau=2*pi
rng=random.Random(1707)
folder=root/'ritual'
folder.mkdir(exist_ok=True)
def render(name,duration,events,level=.115):
    a=[0.0]*round(rate*duration)
    for start,hz,end,length,attack,amp,air in events:
        offset=round(rate*start)
        fast=slow=phase=0.
        for i in range(min(round(rate*length),len(a)-offset)):
            t=i/rate
            u=t/length
            freq=hz*(end/hz)**u
            phase+=tau*freq/rate
            env=sin(.5*pi*min(1,t/attack))**2*exp(-3.7*max(0,t-attack)/length)*min(1,(length-t)/.022)
            if air:
                x=rng.uniform(-1,1)
                fast+=min(.99,tau*freq/rate)*(x-fast)
                slow+=tau*freq*.29/rate*(fast-slow)
                v=(fast-slow)*(1+.22*sin(143*t)+.13*sin(203*t))
            else:
                v=sin(phase)+.23*sin(phase*2.008)+.09*sin(phase*3.11)
            a[offset+i]+=amp*env*v
    # Two soft early reflections and a diffuse tail, baked offline.
    for delay,gain in ((.029,.17),(.053,.13),(.091,.12)):
        j=int(delay*rate)
        for i in range(j,len(a)):a[i]+=gain*a[i-j]
    for i in range(len(a)):a[i]*=min(1,(len(a)-i)/(.035*rate))
    gain=min(.63/max(map(abs,a)),level/sqrt(sum(x*x for x in a)/len(a)))
    buf=(c.c_float*len(a))(*(v*gain for v in a))
    meta=Info(0,rate,1,0x200060)
    handle=lib.sf_open(os.fsencode(folder/(name+'.ogg')),32,c.byref(meta))
    assert handle and lib.sf_writef_float(handle,buf,len(a))==len(a)
    assert lib.sf_close(handle)==0
def tone(t,f,l,g=1,a=.008,end=None):return (t,f,end or f,l,a,g,False)
def dust(t,f,end,l,g=1,a=.012):return (t,f,end,l,a,g,True)
def bronze(t,f,l):
    return [tone(t,f*r,l/(1+i*.32),g,.006+i*.002) for i,(r,g) in enumerate(((1,1),(2.013,.38),(2.76,.21),(4.09,.1)))]
render('touch',.36,[dust(0,4700,1600,.17,2,.002),tone(0,385,.18,.46,.002,157),tone(.01,880,.27,.16)])
for j in range(2):
    render('stroke'+str(j),.75,[dust(.01,1400+400*j,4100,.47,1,.09),dust(.26,3900,1100,.4,.83,.055),tone(.1,640,.45,.024,.12,580)],.079)
render('seal',.61,bronze(0,294,.52)+[dust(0,2200,740,.18)])
render('resonance',1.19,bronze(0,440,1)+bronze(.107,660,.91)+[tone(0,219,.93,.63,.19)])
render('ink_end',.97,[tone(0,146.83,.86),tone(.03,220,.84,.55),dust(0,600,2300,.39,1,.08)]+bronze(.042,587,.69))
render('heartbeat',.59,[tone(0,158,.34,1,.018,79),tone(.164,146,.34,.66,.021,97),tone(.03,587,.49,.22,.047)])
render('gather',1.03,[dust(0,260,2200,.95,2,.57),tone(.01,147,.85,.48,.53,294),tone(.13,220,.76,.28,.47,440)])
render('cross',.83,[dust(0,3800,200,.54,1.8,.023),tone(0,220,.69,.83,.012,54),tone(.03,440,.64,.25,.09,294)])
render('settle',.72,[tone(0,131,.48,.9,.013,110),dust(0,1300,460,.32,1.7)]+bronze(.037,440,.6))
render('fracture',.93,[tone(0,196,.82,.68,.07,168),tone(.04,202,.79,.72,.06,216),dust(.09,800,3500,.53,1.3,.21)])
render('shift',.51,[tone(0,423,.36,.5,.006,118),tone(.02,323,.42,.52,.02,152),dust(0,3500,550,.31,1.7)])
render('soul',1.61,[dust(0,480,3400,1.49,2.1,.52),tone(0,293,1.49,.41,.42,225),tone(.05,295,1.43,.41,.5,247),tone(.2,440,1.24,.13,.55,587)])
render('snap',.29,[dust(0,5600,1600,.1,1.7,.001),tone(0,950,.16,.55,.001,178),tone(.003,620,.24,.38,.003,322)])
render('collapse',1.14,[tone(0,126,.96,.94,.011,48),dust(.002,1000,160,.72,2.3,.013),tone(.044,198,.81,.25,.016,77)])
