# Uses the existing offline Vorbis writer. No runtime dependency.
from pathlib import Path
exec(Path('tools/ritual_audio.py').read_text().split("render('touch',")[0])
folder=root/'permanence'
folder.mkdir(exist_ok=True)
def swell(start,duration,hz,attack,gain=1,slide=.87):
    return [tone(start+i*.005,hz*r,duration-.03,v*gain,attack,hz*r*slide)
            for i,(r,v) in enumerate([(1,1),(1.009,.36),(1.5,.36),(2.003,.36),(3.001,.17),(4.01,.075)])]
def wind(t,l,g):
    return [dust(t,290,1230,l,g*2,.51*l),dust(t+.02,810,370,l,g,.33*l)]
render('prepare',.89,wind(0,.74,1)+swell(0,.74,123,.21,.24))
render('touch',.44,[dust(0,1680,360,.31,2,.009)]+swell(0,.35,137,.012,.38,.61))
render('stroke',.78,[dust(.01,690,2450,.43,1,.1),dust(.21,1800,410,.46,1,.1)],.074)
render('seal',.72,swell(0,.59,121,.05,.65)+wind(0,.55,.7))
render('finish',1.96,swell(.11,1.81,98,.135,1,.64)+swell(.21,1.55,147,.24,.43,.67)+wind(.11,1.41,.93),.123)
render('activate',2.4,wind(0,2.24,1.3)+swell(0,2.26,65,1.71,.68,1.59)+swell(.5,1.78,99,1.24,.36,1.51))
for key,duration in [('absorb',5.54),('search',5.54),('absorb_short',1.18),('search_short',1.18)]:
    l=duration*.93
    if key.startswith('absorb'):
        score=wind(0,l,1.05)+swell(0,l,74,.8*l,.52,1.86)+[dust(0,150,1470,l,1.7,.82*l)]
    else:
        score=swell(0,l*.44,109,l*.092,.78,.57)+swell(l*.38,l*.37,102,l*.075,.56,.49)+wind(l*.54,l*.43,1.1)
    render(key,duration,score,.104)
render('core',.85,swell(0,.76,114,.048,.9,.53)+wind(0,.55,.68))
