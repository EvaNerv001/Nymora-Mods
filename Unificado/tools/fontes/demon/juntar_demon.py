import json,uuid,base64,io,copy,random
from PIL import Image
U='/mnt/user-data/uploads/demon_model_style%d.bbmodel'
S={i:json.load(open(U%i)) for i in (1,2,3,4)}
def nu(): return str(uuid.uuid4())
def idx(d): return {x['uuid']:x for x in d['groups']},{e['uuid']:e for e in d['elements']}
base=copy.deepcopy(S[1])
# ---- texturas ----
def lum(im): return im.convert('L')
def proc_horn(b):
    im=Image.open(io.BytesIO(b)).convert('RGBA'); L=lum(im)
    ref=0.299*181+0.587*56+0.114*44   # luminância do chifre padrão (B5382C): com ele a cor original volta
    g=L.point(lambda v:min(255,int(v/ref*255)))
    o=Image.merge('RGBA',(g,g,g,im.split()[3])); return o
def proc_tail(b):
    im=Image.open(io.BytesIO(b)).convert('RGBA'); L=lum(im)
    h=sorted(L.getdata()); p=h[int(len(h)*0.97)] or 1
    g=L.point(lambda v:min(255,int(v/p*255)))
    return Image.merge('RGBA',(g,g,g,im.split()[3]))
def enc(im):
    bio=io.BytesIO(); im.save(bio,'PNG'); return 'data:image/png;base64,'+base64.b64encode(bio.getvalue()).decode()
for t in base['textures']:
    raw=base64.b64decode(t['source'].split(',',1)[1])
    if t['name']=='horn.png': im=proc_horn(raw); im.save('out/demon_horn_light.png'); t['source']=enc(im)
    if t['name']=='tail.png': im=proc_tail(raw); im.save('out/demon_tail_light.png'); t['source']=enc(im)
# ---- helpers de clonagem de subárvore ----
G=[];E=[];ANIM={}
def clone(d,node,rename=None,skin_cubes=False,anim_src=None):
    """clona nó do outliner (grupo ou elemento) com uuids novos; devolve nó novo"""
    g,els=idx(d)
    if isinstance(node,str):
        e=copy.deepcopy(els[node]); e['uuid']=nu()
        if skin_cubes and not e['name'].lower().startswith('skin'): e['name']='skin_'+e['name'].replace(' ','_')
        E.append(e); return e['uuid']
    go=copy.deepcopy(g[node['uuid']]); new=nu()
    if anim_src is not None and node['uuid'] in anim_src: ANIM[new]=(node['uuid'],go['name'])
    go['uuid']=new; go['children']=[]; go['name']=rename(go['name']) if rename else go['name']
    go['selected']=False; go['primary_selected']=False
    kids=[clone(d,c,rename,skin_cubes,anim_src) for c in node['children']]
    G.append(go); return {'uuid':new,'isOpen':False,'children':kids}
def find(d,name):
    g,_=idx(d)
    def w(n):
        if isinstance(n,dict):
            if g[n['uuid']]['name']==name: return n
            for c in n['children']:
                r=w(c)
                if r: return r
    for n in d['outliner']:
        r=w(n)
        if r: return r
d1=S[1]
out=[]
# corpo achatado (sem Waist), tudo com prefixo skin_ => cor de pele
names={'Head':'skin_head','Body':'skin_body','Right Arm':'skin_right_arm','Left Arm':'skin_left_arm','Right Leg':'skin_right_leg','Left Leg':'skin_left_leg'}
parts={k:clone(d1,find(d1,k),lambda n,k=k:names[k] if n==k else n) for k in names}
# chifres: ears1..4 dentro da cabeça. estilos 1,2 = chifre A (style1) | 3,4 = chifre B (style3)
hn={'Horn_Left':'horn_l','Horn_Right':'horn_r'}
hornsrc={1:S[1],2:S[1],3:S[3],4:S[3]}
head=parts['Head']
for s in (1,2,3,4):
    d=hornsrc[s]; kids=[clone(d,find(d,k),lambda n:hn.get(n,n)) for k in hn]
    gid=nu(); G.append({**copy.deepcopy(next(x for x in d1['groups'] if x['name']=='Head')),'name':f'ears{s}_horns','uuid':gid,'children':[],'origin':[0,24,0],'rotation':[0,0,0],'selected':False,'primary_selected':False})
    head['children'].append({'uuid':gid,'isOpen':False,'children':kids})
# caudas: tail1 (estilo 1) e tail3 (estilo 3), mesma geometria. Cubos com skin_ => cor de pele. Cauda animada original mantida (física soma por cima)
tailnames=['a','b','c','d','e','f']
anim_uuids=set(d1['animations'][0]['animators'].keys())
tails=[]
for s in (1,3):
    cnt=[0]
    def rn(n,s=s):
        if n=='Tail': i=0
        else: i=int(n.split('_')[1])-1
        return f'tail{s}_{tailnames[i]}'
    tails.append(clone(d1,find(d1,'Tail'),rn,True,anim_uuids))
head['children']=[c for c in head['children'] if isinstance(c,dict)]   # cabeça SEM cubos: só os chifres (a skin é a do jogador)
for x in G:
    if x['name']=='skin_head': x['name']='head'
ordered=[head]+tails
# animação
a0=copy.deepcopy(d1['animations'][0]); old=a0['animators']; new={}
for nu_,(ou,nm) in ANIM.items():
    a=copy.deepcopy(old[ou]); a['name']=nm
    for k in a['keyframes']: k['uuid']=nu()
    new[nu_]=a
a0['animators']=new
def refs(n,acc):
    acc.add(n['uuid'] if isinstance(n,dict) else n)
    if isinstance(n,dict):
        for c in n['children']: refs(c,acc)
R=set()
for n in ordered: refs(n,R)
G=[x for x in G if x['uuid'] in R]; E=[x for x in E if x['uuid'] in R]
# textura da skin do corpo não é mais usada: remove e reindexa (horn 1->0, tail 2->1)
base['textures']=[t for t in base['textures'] if t['name']!='skin_template.png']
for i,t in enumerate(base['textures']): t['id']=str(i) if isinstance(t.get('id'),str) else i
for e in E:
    for f in e.get('faces',{}).values():
        if isinstance(f.get('texture'),int): f['texture']-=1
base['groups']=G; base['elements']=E; base['outliner']=ordered; base['animations']=[a0]
base['name']='demon'
json.dump(base,open('out/demon.bbmodel','w'),separators=(',',':'))
print(len(G),len(E))
