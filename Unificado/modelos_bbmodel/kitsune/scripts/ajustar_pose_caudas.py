#!/usr/bin/env python3
"""Kitsune: POSE DE REPOUSO das 9 caudas em kitsune.bbmodel (so as rotacoes dos grupos tail1a..tail1i e seus segmentos).

Por que: a pose antiga apontava as caudas para cima (a central terminava ~57 graus para cima) e as 9 saiam em todas as direcoes, como espinhos.
Agora: leque para tras, a central so levemente erguida, as pontas CAEM em arco (gravidade) e as caudas alternam em duas camadas (altas/baixas)
para nao se atravessarem. A animacao NAO esta aqui: ela e feita em codigo (BbModel.kitsuneSway), por cima desta pose.

Nao muda nomes, pivos, cubos, texturas nem animacao das orelhas. Pode rodar de novo (grava sempre os mesmos valores).
Antes de gravar, guarda uma copia em  <projeto>/saidas_scripts/kitsune/kitsune_antes_da_pose.bbmodel.bak  (so na 1a vez).
Os valores abaixo sao em GRAUS (convencao do Blockbench):  X positivo = ABAIXA a ponta, X negativo = LEVANTA.  Y = abre o leque (repartido entre a raiz e os segmentos por FRAC).
"""
import json, pathlib, shutil

HERE = pathlib.Path(__file__).resolve().parent
MODEL = HERE.parent / 'kitsune.bbmodel'
BACKUP = HERE.parents[2] / 'saidas_scripts' / 'kitsune' / 'kitsune_antes_da_pose.bbmodel.bak'

# ---- AJUSTE AQUI -----------------------------------------------------------------------------------------------------------------
# letra:  a    b    c    d    e(central)  f    g    h    i
PITCH = [-8, 17, -14, 9, -21, 9, -14, 17, -8]        # inclinacao da RAIZ de cada cauda (negativo = sobe). Pares (a,c,e,g,i) = camada alta; impares = baixa
YAW   = [-62, -48, -30, -13, 0, 13, 30, 48, 62]      # abertura TOTAL de cada cauda ate a ponta (graus)
FRAC  = [0.50, 0.30, 0.20, 0.0, 0.0]                 # como a abertura e repartida: raiz, seg1, seg2, seg3, tip (soma 1). Mais peso no fim = bases mais JUNTAS e leque que so abre mais adiante;
                                                     # [1,0,0,0,0] = tudo na raiz (leque aberto desde o corpo, como antes). Quanto mais junto, mais as caudas vizinhas se sobrepoem
CURL_HIGH = [1, 6, 4, 4]   # seg1, seg2, seg3, tip das caudas da camada alta: positivo = a cauda vai CAINDO ate a ponta (arco)
CURL_LOW  = [1, 5, 1, 1]   # idem, camada baixa (ja nascem mais caidas, entao curvam menos)
# ---------------------------------------------------------------------------------------------------------------------------------

LET = 'abcdefghi'
SEG = ['', '_seg1', '_seg2', '_seg3', '_tip']


def main():
    if not BACKUP.exists():
        BACKUP.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(MODEL, BACKUP)
        print('copia de seguranca:', BACKUP)
    m = json.loads(MODEL.read_text(encoding='utf-8'))
    groups = {g['name']: g for g in m['groups']}
    for i, c in enumerate(LET):
        curls = CURL_LOW if abs(i - 4) % 2 else CURL_HIGH
        rots = [[PITCH[i], round(YAW[i] * FRAC[0], 2), 0]] + [[v, round(YAW[i] * FRAC[k + 1], 2), 0] for k, v in enumerate(curls)]
        for suf, rot in zip(SEG, rots):
            name = 'tail1' + c + suf
            if name not in groups:
                raise SystemExit('grupo nao encontrado: ' + name)
            groups[name]['rotation'] = rot
    MODEL.write_text(json.dumps(m, ensure_ascii=False, separators=(',', ':')), encoding='utf-8')
    print('ok: pose das 9 caudas gravada em', MODEL)


if __name__ == '__main__':
    main()
