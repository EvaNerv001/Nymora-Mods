#!/usr/bin/env python3
"""Kitsune: TAMANHO das orelhas em kitsune.bbmodel (grupos Kitsune_Left_Ear / Kitsune_Right_Ear e tudo dentro deles).

Cada orelha e redimensionada a partir da SUA PROPRIA BASE (o pivo do grupo da orelha), entao ela continua no mesmo ponto da cabeca, so fica menor.
Muda so a geometria (from/to/origin dos cubos e origin dos grupos); UVs, texturas, rotacoes e a animacao das orelhas ficam intactas.
Idempotente: sempre parte da copia no tamanho original  <projeto>/saidas_scripts/kitsune/kitsune_antes_das_orelhas.bbmodel.bak  (criada na 1a vez),
entao rodar de novo com outro ESCALA nao acumula. Se voce mexer nas orelhas no Blockbench, apague essa copia antes de rodar (ou aceite que sera refeito do original).
"""
import json, pathlib, shutil

HERE = pathlib.Path(__file__).resolve().parent
MODEL = HERE.parent / 'kitsune.bbmodel'
BACKUP = HERE.parents[2] / 'saidas_scripts' / 'kitsune' / 'kitsune_antes_das_orelhas.bbmodel.bak'

ESCALA = 0.65      # 1.0 = tamanho original (~7 px de altura); 0.65 = ~4,6 px.  Menor = orelha menor.


def sub(n, els, grs, E, G):
    if isinstance(n, str):
        els.append(E[n]); return
    grs.append(G[n['uuid']])
    for c in n['children']:
        sub(c, els, grs, E, G)


def find(nodes, G, name):
    for n in nodes:
        if isinstance(n, str):
            continue
        if G[n['uuid']]['name'] == name:
            return n
        r = find(n['children'], G, name)
        if r:
            return r


def main():
    if not BACKUP.exists():
        BACKUP.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(MODEL, BACKUP)
        print('copia do tamanho original:', BACKUP)
    orig = json.loads(BACKUP.read_text(encoding='utf-8'))
    cur = json.loads(MODEL.read_text(encoding='utf-8'))
    Eo = {e['uuid']: e for e in orig['elements']}; Go = {g['uuid']: g for g in orig['groups']}
    Ec = {e['uuid']: e for e in cur['elements']}; Gc = {g['uuid']: g for g in cur['groups']}
    for side in ('Left', 'Right'):
        nd = find(orig['outliner'], Go, f'Kitsune_{side}_Ear')
        if not nd:
            raise SystemExit(f'grupo Kitsune_{side}_Ear nao encontrado')
        els, grs = [], []
        sub(nd, els, grs, Eo, Go)
        C = Go[nd['uuid']]['origin']
        f = lambda p: [round(C[i] + ESCALA * (p[i] - C[i]), 4) for i in range(3)]
        for e in els:
            c = Ec[e['uuid']]
            c['from'] = f(e['from']); c['to'] = f(e['to'])
            if 'origin' in e:
                c['origin'] = f(e['origin'])
        for g in grs:
            Gc[g['uuid']]['origin'] = f(g['origin'])
    MODEL.write_text(json.dumps(cur, ensure_ascii=False, separators=(',', ':')), encoding='utf-8')
    print(f'ok: orelhas em {int(ESCALA * 100)}% do tamanho original')


if __name__ == '__main__':
    main()
