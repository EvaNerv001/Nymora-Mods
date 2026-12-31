# Limpeza e organização (v108)

## Onde ficou cada coisa
- `modelos_bbmodel/<raça>/scripts/` = os `.py` de cada raça (modelos, texturas e ícones daquela raça). Detalhes e avisos: `modelos_bbmodel/LEIA-ME.md` (seção "Scripts") e `modelos_bbmodel/oni/scripts/LEIA-ME.md`.
- `tools/fontes/<raça>/` = `.bbmodel` de ORIGEM que os geradores leem (Dragon_style_1/2, elfo_style_1/2...). Ficam fora de `modelos_bbmodel/` porque o jogo lê todo `.bbmodel`/`.png` dali (e o build copia para o jar).
- `tools/icones_base.py` = paleta e helpers de desenho dos ícones, usados por todos os `icones_<raça>.py`.
- `saidas_scripts/` (criada só quando você roda um script de ícones/prévias; está no `.gitignore`).

## Removido (e por quê)
| Item | Motivo |
|---|---|
| `tools/gen_skill_icons.py` (v1) | Gerava ícones 32x32; o mod usa 128x128. Rodar sobrescreveria os ícones com versões minúsculas. |
| `tools/gen_skill_icons_v2.py` | Substituído por `tools/icones_base.py` + `icones_<raça>.py` (testado: os 34 ícones saem IDÊNTICOS pixel a pixel). |
| `tools/antigos/gerar_cabelo_colar_oni.py` | Cabelo da máscara foi retirado de propósito e o colar novo (`gerar_colar_oni.py`) o substitui. |
| `tools/fonte_dragao/{t1,t2,h1,h2}.png` | Cache: o script extrai de novo dos `.bbmodel` (verificado: eram idênticos). |
| `tools/fonte_elfo/`, `tools/fonte_dragao/` (pastas) | Esvaziadas; os `.bbmodel` foram para `tools/fontes/`. |
| `modelos_bbmodel/feline/night_eyes.png`, `pounce_slash.png` | Cópias idênticas (hash) das de `textures/effect/`, que são as que o jogo usa; os `.bbmodel` têm textura embutida. O `gen_feline_assets.py` deixou de gravar a cópia. |
| `.gitkeep` das pastas de raça | Redundantes agora que cada pasta tem arquivos. |

## Verificado e mantido
- Java: nenhuma classe sem uso (as 3 "sem referência" são registradas por `@EventBusSubscriber`/`mixins.json`). Só comentários foram atualizados (`ScaleState`, `docs/RACAS.md`).
- Pares que parecem duplicados mas NÃO são: `gerar_chifres_oni` (cria a forma) + `gerar_chifre_oni` (textura e anéis); `olho_vermelho_oni` + `olho_fix_oni` (o segundo ajusta o resultado do primeiro).
- Os `.png` soltos de `oni/` (`oni_mask_pixel.png` é entrada de scripts), `human.png`, `kitsune.png`: mantidos (referência/entrada; o jogo usa as texturas embutidas).
- `.idea/`: é estado local do IntelliJ (já no `.gitignore`); não mexi.
