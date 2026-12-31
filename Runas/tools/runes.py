"""Export the original proof sheet paths, without importing the legacy Pillow generator."""
from pathlib import Path
import ast
source=ast.parse(Path(__file__).with_name('generate_assets.py').read_text('utf8'))
values={node.targets[0].id:ast.literal_eval(node.value) for node in source.body
        if isinstance(node,ast.Assign) and isinstance(node.targets[0],ast.Name)
        and node.targets[0].id in ('G','words','inner')}
assert ' '.join(values['words'])=='NOVE CAUDAS ABREM O CAMINHO'
assert values['inner']=='A BARREIRA NAO CAI'
letters=set(''.join(values['words'])+values['inner'])-{' '}
assert letters<=values['G'].keys()
with open('build/runes.txt','w',encoding='ascii') as out:
 print(' '.join(values['words']),values['inner'],sep='\n',file=out)
 for ch in sorted(letters):
  paths,dots=values['G'][ch]
  for path in paths:print(ch,'line',*(v for point in path for v in point),file=out)
  for x,y,r,solid in dots:print(ch,'dot' if solid else 'ring',x,y,r,file=out)
print('Verified',len(letters),'original glyphs for both rings.')
