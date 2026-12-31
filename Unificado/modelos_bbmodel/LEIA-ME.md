# Modelos .bbmodel das raças

## Scripts (.py) de cada raça: `modelos_bbmodel/<raça>/scripts/`
Cada raça tem a sua pasta `scripts/` com os `.py` que geram/ajustam os arquivos dela. O jogo e o build só leem `.bbmodel` e `.png`, então os `.py` não entram no jar nem atrapalham o carregamento. Todos funcionam de qualquer pasta (o caminho é calculado a partir do próprio arquivo).
- Fontes que os geradores precisam (`.bbmodel` de origem) ficam em **`tools/fontes/<raça>/`**, FORA de `modelos_bbmodel/`: um `.bbmodel` dentro da pasta da raça seria lido pelo jogo como se fosse modelo (e iria para o jar).
- `tools/icones_base.py` = paleta e helpers de desenho compartilhados pelos `icones_<raça>.py`.

| Raça | Scripts em `scripts/` |
|---|---|
| `draconian` | `gen_dragon_assets.py` (escamas 3D; `--main` regera o `draconian.bbmodel`) · `gerar_animacoes_dragao_bbmodel.py` (poses de referência) · `icones_draconian.py` |
| `elf` | `gerar_elfo.py` (as 4 variantes de orelha) · `icones_elf.py` |
| `feline` | `gen_feline_assets.py` (garras do bote + corte `pounce_slash.png`) · `icones_feline.py` |
| `oni` | ver `oni/scripts/LEIA-ME.md` (pipeline da máscara, corda, colar, chifres, rachadura) · `icones_oni.py` |
| `demon` | `gerar_hell_chains.py` (Correntes do Inferno: `hell_chains.bbmodel/.png`; sobrescreve os 2) · `gerar_unholy.py` (Portal Profano: `unholy_portal.bbmodel/.png` + `unholy_summon.bbmodel/.png`, com animações; regera os 4 arquivos) · `icones_demon.py` |
| `elf` (flecha) | `elf/scripts/gerar_flecha_astral.py` (Flecha Astral: `elf/astral_arrow.bbmodel/.png` + `astral_arrow_glow.png`) |
| demais raças | `icones_<raça>.py` (ícones de habilidade) |

**Segurança (leia antes de rodar):**
- **Draconato e Elfo:** testado, os scripts regeram arquivos IDÊNTICOS aos atuais (escamas, `draconian.bbmodel`, `elf.bbmodel`): seguro regerar.
- **Oni e Felino (garras):** os arquivos atuais têm ajustes manuais que os scripts NÃO reproduzem (o `Feline_Pounce.bbmodel` atual tem 6 cubos de garra e o script gera 24; `oni.bbmodel`/`Oni_Skill_Mask.bbmodel` diferem em alguns cubos). Rodar esses scripts SOBRESCREVE o seu arquivo: faça cópia antes.
- **Ícones (`icones_<raça>.py`):** os ícones que estão no mod (`textures/skill/*.png`) NÃO foram feitos por estes scripts (a arte é outra). Por isso eles gravam em `saidas_scripts/<raça>/icones/` (na raiz do projeto, fora desta pasta) e nunca em `textures/skill`.
- **Por que as saídas ficam fora daqui:** o jogo lê todo `.png` e `.bbmodel` dentro de `modelos_bbmodel/<raça>/` (inclusive subpastas) e o build copia tudo para o jar. Prévias e ícones de teste não podem ficar nesta pasta.

## Pastas = ids das raças
`elf` `human` `kitsune` `draconian` `fairy` `oni` `orc` `feline` `slime` `unicorn` `celestial` `vampire` `merling` (Tritão) `naga` `satyr` `demon` `dwarf` (ou o nome no jogo: Elfo, Tritão...).

## Checklist para o modelo ficar 100% no jogo
1. Grupos com os nomes certos: `head`, `right_arm`, `left_arm`, `right_leg`, `left_leg` (head2, skin_head etc. também valem). Todo o resto (corpo, cauda, roupa) vira corpo.
2. Cabeça, cabelo, orelhas, olhos, focinho e camada de chapéu **dentro** do grupo da cabeça. Camadas (Layer) ficam no mesmo grupo da peça que cobrem.
3. Pivôs: cabeça `[0,24,0]`, braços `[±5,22,0]`, pernas `[±1.9,12,0]`, cauda na base (ex.: `[0,11,2]`). Cada segmento da cauda tem o pivô na junta dele.
4. Lado: o mod usa o padrão do Minecraft (direita = X negativo). Se o seu modelo veio do Blockbench com direita em X positivo, o mod troca sozinho pelo pivô e avisa no `/racas_modelos`.
5. Só cubos, Texture Size certo, nomes de tingimento (`skin`, `hair1`, `tail1`...) como na tabela abaixo.
6. Salvou? F3+T e `/racas_modelos`: zero avisos = pronto.

## Personalização no modelo (é só nome de grupo, não precisa de código)
O código já lê tudo pelo nome do grupo (vale para os filhos dele):
- `fur_...` ou `skin_...` = pinta com a cor de pele/pelagem escolhida (a textura dessa peça precisa ser CLARA, a cor é multiplicada).
- `eye_...` = cor dos olhos · `hair1`, `hair2` = cabelo (o estilo escolhido; `hair0` = careca) · `ears`, `ears1`… = orelhas · `tail`, `tail1`, `tail2`, `tail3` = rabo (0 = sem rabo) · `fem_...`/`masc_...` = só nesse gênero.
- Peça com cor fixa (nariz, roupa, pupila) fica SEM prefixo e com a cor real na textura.
- Um modelo só aparece nas opções que ele tem: sem grupo `hair*` a opção de cabelo não muda nada.
- Cauda parada: não precisa de animação (balança sozinha pela base). Se você animar os segmentos no Blockbench, a animação manda.

## Por que o modelo saía quebrado (Blockbench 4.9+/5)
Versões novas do Blockbench gravam no `outliner` só `{uuid, children}`; nome, pivô e rotação dos grupos ficam na lista separada `groups`. O leitor antigo ignorava essa lista, então todo grupo ficava sem nome, com pivô 0,0,0 e sem rotação: a cabeça não era reconhecida, as camadas não acompanhavam, a cauda perdia a inclinação e as animações giravam em torno do chão. Agora o leitor junta `groups` ao `outliner`.

## Fluxo rápido (sem rebuild)
1. Salve o modelo do Blockbench como `.bbmodel` em `modelos_bbmodel/<raça>/` (ex.: `modelos_bbmodel/feline/feline.bbmodel`). A textura pode estar **embutida** (padrão do Blockbench) ou ser um `.png` na mesma pasta (qualquer subpasta serve).
2. Com o jogo aberto pelo IntelliJ (`runClient`): aperte **F3+T** (ou digite **`/racas_recarregar`**). O modelo é lido **direto da pasta do projeto**, sem build.
3. Digite **`/racas_modelos`**: mostra, por raça, se carregou, de onde veio e **avisos** (pivô esquecido, UV fora da textura, malha ignorada, parte sem animação...). Os mesmos avisos vão para o `latest.log` com `[etherealms_races]`.

**De onde o mod lê** (o de baixo vence, por raça): ① dentro do jar (copiado no build) → ② `<projeto>/modelos_bbmodel/` (só no IntelliJ) → ③ `<pasta do jogo>/etherealms_modelos/<raça>/` (serve também para testar um jar sem rebuild, ou num servidor/cliente comum).
O nome da pasta pode ser o **id** da raça (`feline`) ou o **nome no jogo** (`Felino`), sem diferença de maiúsculas, acentos ou espaços. Raça sem arquivo usa a skin normal do jogador.

## Como o modelo fica sincronizado com o jogador
O modelo **copia o esqueleto do próprio Minecraft** a cada quadro (cabeça, corpo, braços, pernas). Por isso **agachar, nadar, engatinhar, montar, voar de elytra, atacar, usar item, dormir e o balanço ao andar** ficam idênticos aos do jogador, sem animação para fazer. O que você controla é só o **nome dos grupos**:

| Grupo (nome) | Segue |
|---|---|
| `head` (também `skin_head`, `fur_head`) | cabeça: olha para onde o jogador olha, desce ao agachar |
| `right_arm` `left_arm` `right_leg` `left_leg` (aceita `skin_`/`cloth_` na frente, `RightArm`, `arm_right`, `arm_r`) | braço/perna correspondente |
| qualquer outra coisa (corpo, saia, roupa, cauda, cubos soltos) | **o corpo**: inclina e desce junto ao agachar |
| `tail*` | corpo + balança sozinha |

Regras importantes:
- **Pivô na articulação**: cabeça `[0,24,0]` · braços `[±5,22,0]` · pernas `[±1.9,12,0]`. Se o pivô ficar em `0,0,0` (esquecido) o mod usa esses valores e avisa.
- **Não ponha braço/perna/cabeça dentro do grupo do corpo** (ou de outro grupo animado): o movimento dobraria. Grupos de organização (ex.: um grupo "modelo" que contém tudo) podem, desde que não tenham rotação.
- **Cabelo, orelhas e chifres que devem girar com a cabeça ficam DENTRO do grupo `head`.** Fora dele, andam com o corpo.
- Rotação própria do grupo em repouso é respeitada (soma por cima da pose do jogador).

## Cores e variantes pelo nome (grupo ou cubo; vale para os filhos)
| Nome começa com | O que faz |
|---|---|
| `skin` ou `fur` | pinta com a cor de pele/pelagem |
| `hair` | cor do cabelo (`hair1` só no estilo 1, `hair2` só no 2; `hair0` = careca; `hair` sozinho = qualquer estilo menos careca) |
| `eye` | cor dos olhos |
| `tail`, `tail1`, `tail2`… | aparece só com aquele rabo (0 = nenhum) |
| `ears`, `ears1`… | idem para orelhas/chifres |
| `fem` / `masc` | só nesse gênero |

A **variante é o número colado no prefixo** (`hair1`, `tail2_big`). Um número no fim de outro nome (`hair_top2`) **não** é variante. Use cores **claras** nas partes pintadas: a cor escolhida é multiplicada.

## Textura (o que foi consertado)
- A UV vem **do que o Blockbench salvou** em cada face (já com arredondamento, espelho e rotação). Antes o mod recalculava e errava nos cubos de medida fracionária (ex.: 1,3 px), o que deslocava/esticava a textura.
- **Várias texturas** no mesmo modelo funcionam (são juntadas numa só automaticamente). O "Texture Size" do projeto é o que vale para a UV.
- Faces sem textura atribuída não são desenhadas (igual ao Blockbench). Peças com `export` desligado não entram; o olhinho de visibilidade do Blockbench **não** esconde a peça no jogo.
- Cubos que não estão em nenhum grupo aparecem normalmente.
- **Não suportado** (vira aviso): malhas (mesh).

## Preparar um modelo novo
1. Blockbench: formato *Generic Model* ou *Modded Entity*, **só cubos**, Texture Size correto.
2. Eixos: pés em **Y = 0**, Y para cima, **frente = norte (-Z)**, 1 bloco = 16 px (jogador = 32 px: cabeça 24–32, corpo 12–24, pernas 0–12), braço direito em **X negativo**. Use `human/human.bbmodel` como molde.
3. Textura clara/dessaturada onde há tingimento (pele `#F0F0F0`, cabelo `#EEEEEE`). Cor fixa (chifre, roupa, pupila) = nome **sem** prefixo de tingimento, com a cor real pintada.
4. Peças coladas (nariz, orelha) devem **entrar 0,3 px** no corpo, e camadas por cima (roupa, cabelo) usam `inflate` diferente por camada (0,2 / 0,3 / 0,4), senão duas faces no mesmo plano "brigam" (z-fighting).
5. O tamanho vem do próprio modelo (não há escala): no jogo vale o tamanho real; no menu ele é encaixado na altura de um jogador.
6. F3+T → `/racas_modelos` → corrija os avisos.

## Se algo estiver errado
| Sintoma | Causa provável |
|---|---|
| Modelo não aparece, skin normal | `/racas_modelos` mostra o motivo (pasta com nome errado, textura não achada, JSON inválido) |
| Modelo parado (não anda/olha) | sem grupos `head`/`right_arm`... (aviso no `/racas_modelos`) |
| Perna/braço roda em torno de um ponto estranho | pivô do grupo fora da articulação |
| Parte dobra o movimento no agachar | braço/perna/cabeça dentro de outro grupo animado |
| Textura esticada/repetida | "Texture Size" do projeto diferente do real; UV fora da textura (aviso) |
| Listras piscando | z-fighting: duas faces no mesmo plano (passo 4) |
| Mexi no arquivo e nada mudou | F3+T ou `/racas_recarregar`; confira em `/racas_modelos` de qual pasta ele veio (a de baixo vence) |

## Animações do Blockbench (cauda, orelha, asa, capa...)
O mod lê as animações que você cria na aba **Animate** do Blockbench, direto do `.bbmodel` (nada para configurar no código):
1. Aba **Animate** → *New animation*. O **nome** decide quando toca:
   - qualquer nome (ex.: `idle`) = **em loop o tempo todo** (cauda balançando parada, orelha mexendo);
   - o nome contendo uma destas palavras toca **só naquele estado** (com transição suave entre eles): `walk`/`andar`, `run`/`sprint`/`corr`, `jump`/`pular`, `fall`/`queda`/`cair`, `swim`/`nad`, `sneak`/`crouch`/`agach`, `fly`/`elytra`/`voar`/`glide`, `ride`/`mount`/`sentar` (montado), `sleep`/`dorm`.
2. Selecione o **grupo** (ex.: `tail1`) e crie keyframes de **Rotation / Position / Scale**. Marque *Loop* e deixe o último keyframe igual ao primeiro.
3. O movimento é **somado** à rotação de repouso do grupo e girado em torno do **pivô** dele: ponha o pivô na base (ex.: cauda em `[0,11,2]`).
4. Para cauda em segmentos que se dobram, ponha um grupo dentro do outro (`tail1` > `tail1_b`) e anime cada um.
5. Salve, **F3+T** no jogo. `/racas_modelos` lista as animações achadas. A animação aparece também no menu de criação.
Suporta interpolação linear, *catmull-rom* e degrau (bezier vira linear). Fórmulas (Molang) viram 0. Grupo **sem animação** mantém o balanço automático da cauda (`tail*`).
Cabeça: o grupo `head` pode ter outro grupo de cabeça dentro (ex.: `skin_head`); só o de fora recebe a pose (isso estava dobrando a rotação e soltando a cabeça do corpo).

## Física automática (sem animar nada)
- **Cabelo em mechas:** cubos chamados `hair_<back|lock|strand|braid|pony>_<segmento>_...` (ex.: `hair_back_a_c_long`, `hair_back_b_c_long`, `hair_back_c_c_long`) formam uma **corrente**: o segmento `a` é o de cima, `b` o do meio, `c` a ponta. Ponha a **origem (pivô) de cada cubo no TOPO dele**. Cada mecha balança como mola: vai para trás ao correr, sobe ao cair, flutua ao nadar/voar, vira ao girar a cabeça, reage a dano e **cai pela gravidade** quando a cabeça olha para cima/baixo.
- `hair_tuft*` (tufos) e `hair_fringe*` (franja) só balançam de leve. `hair_back_short`, `hair_cap_*` e `hair_nape_*` continuam rígidos.
- **Cauda** (`tail*`) sem animação própria: balança sozinha e levanta ao correr.
- A física não usa keyframes. Quem quiser controlar tudo na mão pode animar o grupo e a animação manda no lugar do balanço automático da cauda.
- **Atenção (cauda COM animação própria):** além da animação, ela agora recebe física por cima: correr, andar de lado, pular, pousar e dormir (mais fraca que a das caudas sem animação, para não brigar com a animação; detalhes em "Física de caudas, pulo, pouso e dormir" mais abaixo). A animação continua mandando no movimento principal; se o modelo tiver um clipe próprio de dormir (nome com `sleep`/`dorm`), a física de dormir não soma por cima.

## Felino = modelo de ACESSÓRIOS (skin do jogador preservada)
`feline/Feline.bbmodel` NÃO tem corpo: só orelhas, rabo e pelos. O mod nunca troca a skin do jogador (lista `OVERLAY` em `RaceModels.java`).
Variação = opção "Estilo" da criação (`style` 1 = Gato doméstico, 2 = Lince), que liga os grupos `ears1*/tail1*` ou `ears2*/tail2*`.
Nova variação: grupos `ears3_*`/`tail3_*` em `modelos_bbmodel/feline/scripts/gen_feline_assets.py`, subir `optCount` (estilo) e criar `etherealms.opt.feline.1.2` no lang.
Regerar tudo: `python3 modelos_bbmodel/feline/scripts/gen_feline_assets.py` (Pillow + numpy; **cuidado:** ele recria `Feline_Pounce.bbmodel`/`feline_pounce.png` e `pounce_slash.png` e a versão atual das garras NÃO é igual à que ele gera). Garras: `Feline_Pounce.bbmodel` (grupos `claws_r`/`claws_l`, animação `pounce`).

## Peças que brilham (`glow_`)
Qualquer cubo/malha com nome começando em `glow` é desenhado com luz total (sem sombra, aparece no escuro) e **não** segue a cor da personalização: usa a cor fixa da textura. Exemplo: `glow_iris_*` = íris vermelha da máscara Oni (`modelos_bbmodel/oni/scripts/olho_vermelho_oni.py`).

## Draconato = modelo ÚNICO de ACESSÓRIOS com 2 variantes (skin do jogador preservada)
`draconian/draconian.bbmodel` junta Dragon_style_1 e Dragon_style_2 (só chifres, cauda, crista e espinhos; o corpo/cabeça/braços dos arquivos originais NÃO entram).
- Variação = opção "Variação" da criação (`style` 1 = Chifres curvos, 2 = Crista e espinhos): liga os grupos `ears1*`/`tail1*` ou `ears2*`/`tail2*` (igual ao Felino; `RaceTraits.STYLE_MODEL`).
- Cores (texturas CLARAS; a cor é multiplicada): cubo `skin_*` = **Cor das escamas** (corpo, ventre, membrana) · cubo `horn_*` = **Cor dos chifres e espinhos** · cubo `ring_*` = SEM cor (o anel laranja do chifre é adereço fixo) · `glow_*` = brilha.
- `breathon_mouth` (grupo): boca aberta com fogo, só aparece durante o Sopro de Fogo (`BbModel.breathOn`).
- **Armadura de Escamas = `Draconian_Skill_Animations.bbmodel`** (modelo de efeito: o nome tem "skill"). São **escamas 3D editáveis no Blockbench**, NASCENDO da pele (nos braços, da mão ao ombro, na ponta da mão e nas bochechas). Cada escama é UM GRUPO `scale_<lado>_<fileira>_<face><n>` com o pivô na dobradiça (topo da escama, ENTERRADO na pele) e rotação em UM eixo só (X nas frentes/costas, Z nos lados), com 2 cubos 3D: `skin_plate_*` (placa em formato de escama, textura própria 32x32 `dragon_scale_plate`) e `skin_ridge_*` (nervura em relevo). A ponta livre se levanta ~30° para fora, como telhado de escamas. Tingida pela "Cor das escamas" (cubos `skin_*`). Animação `dragon_scales` (2,4 s): onda em espiral da mão ao ombro, cada escama brota da pele. Para mais/menos relevo mude a rotação do grupo; para afastar/aproximar da pele mexa no pivô e nos cubos. Salve e aperte F3+T. O `gen_dragon_assets.py` (em `draconian/scripts/`) só serve para regerar tudo do zero (`TILT`, `GAP`, `T`, `L`, `RH` em `build_scales()`): se você editou no Blockbench, NÃO rode o script, ele sobrescreve o arquivo.
- Fontes do gerador: `tools/fontes/draconian/` (`Dragon_style_1/2.bbmodel`). `python3 modelos_bbmodel/draconian/scripts/gen_dragon_assets.py` regera só as escamas; com `--main` regera também o `draconian.bbmodel` (testado: o resultado é idêntico ao arquivo atual).

## Oni: corda bordada da máscara e colar de contas
- **Sem cabelo na máscara**: o cabelo (`maskhair`) e a opção "Cabelo da máscara" foram retirados; a categoria 1 não existe mais para o Oni (personagens antigos com `style` 1/2 continuam válidos, só não muda nada).
- **Corda** (`modelos_bbmodel/oni/scripts/gerar_corda_oni.py`): grupos `cordon_1`/`cordon_2` (irmãos de `maskon_N`, com regra própria `cordon*` em `BbModel.cordOn`). A faixa sai das laterais da máscara, dá a volta na cabeça por fora da camada "hat" (x/z ±4,52 a ±4,78, altura 27,2–28,6; antes ±4,55 a ±4,95: agora mais fina e rente à cabeça, e a ligação com a borda da máscara ficou mais curta). Ajuste fino: `IN`, `OUT`, `ZF` e `CT` no topo de `tools/gerar_corda_oni.py`, amarra num **nó** atrás com **duas pontas** e **borlas douradas**. `MaskState.cordShown`: aparece 1,45 s depois do início do vestir (a corda envolve a cabeça ANTES da máscara chegar ao rosto) e some 1,0 s depois do início de tirar.
- **Textura da corda** (`oni_corda.png`, 128x128, uv 64): trança torcida em cinza claro (mesmo tom da `oni_mask_tint`, então a faixa pega a **cor do chifre** como a borda da máscara), debrum escuro, trança vertical nas pontas e espiral no nó. O bordado usa fios FIXOS nas cores da máscara: creme (olhos/dentes), vermelho (borda) e dourado (chifres), em cubos `corda_bordado_*`: losangos creme com miolo dourado, duas linhas vermelhas nas bordas e pontinhos nas pontas.
- **Máscara na mão** (`Oni_Skill_Mask.bbmodel`): as tiras `corda_held_d/e` ficam DENTRO de `held_mask` (crescem e somem com a máscara) e balançam na animação `donmask` (agora com 4,6 s: 0–3,4 vestir, 3,4–4,6 tirar). Na animação de tirar a máscara reaparece na mão quando sai do rosto (3,96–4,0 s), diminui e some na lateral da cabeça (4,5 s).
- **Vestir** (3,4 s, `MaskMotion`/`MaskFirstPerson`): puxa a máscara · apresenta · 1,45 a corda se estica em volta da cabeça (som de corda) · 1,64 encaixa · **1,64–1,95 as duas mãos sobem para trás da cabeça e puxam a corda duas vezes para apertar o nó** (som no puxão de 1,80) · 2,00 grito.
- **Tirar** (1,2 s, antes 0,9): 0–0,28 as mãos sobem para trás da cabeça · 0,28–0,45 puxões para desamarrar (som de nó soltando em 0,30) · 0,45–0,60 a direita desce ao rosto e a máscara sai (0,60) · 0,60–0,98 leva a máscara à lateral da cabeça · 1,00 a corda some. Constantes em `MaskState` (`OFF`, `OFF_CUT`, `CORD`, `CORD_OFF`).
- **Colar** (`modelos_bbmodel/oni/scripts/gerar_colar_oni.py`): grupo `necklace` na raiz de `oni.bbmodel`, 10 contas de marfim com separador escuro, em U. Textura própria `oni_colar.png`. O script só troca o colar e não mexe na corda.
- (O script antigo do cabelo da máscara/colar de 14 contas foi removido na limpeza da v108: o cabelo foi retirado de propósito e o colar novo o substitui.)

## Oni: chifres (textura nova + anéis)
- `modelos_bbmodel/oni/scripts/gerar_chifre_oni.py` refaz só a TEXTURA e acrescenta anéis: os 6 cubos de cada chifre (`horn_1_l_*`, `horn_1_r_*`, `horn_2_*`) mantêm exatamente a posição, o tamanho e a rotação de antes.
- `oni_horn_light.png` (128x128, uv 64): uma faixa por segmento (base -> ponta) com estrias de queratina no sentido do comprimento, tom escuro na base e claro na ponta. É uma textura CLARA: a cor escolhida em "Cor do chifre" multiplica por cima (antes cada face era um pixel cinza aleatório). Os valores de tom ficam em `TONE` no topo do script.
- +4 cubos por chifre (`horn_*_ring_base/seg1/seg2/seg3`): anéis de relevo com chanfro, com a mesma rotação/pivô do segmento. Para tirar os anéis, apague `RINGS` no script (`RINGS = ()`) e rode de novo.

## Rabo animado reage ao giro
- Rabos COM animação própria (ex.: `tail_wave` do Draconato) ganham, por cima da animação, a reação ao giro da câmera: virar para a direita joga o rabo para a esquerda e vice-versa, com inércia, e cada junta (`tail1_a` → `tail1_h`) repete o movimento um pouco depois (onda da base até a ponta). Rabos SEM animação continuam com o balanço automático de antes. Ajustes em `RaceLayer.animOf` (ganho `0.0045`, mola `70`/`7`, atraso `0.045` s e `0.13` por junta).

## Oni: rachadura do Z (Esmagar o Chão)
- `textures/effect/smash_crack.png` agora tem 80x80 (≈17 px por bloco, como o resto do mundo) e é gerada por `modelos_bbmodel/oni/scripts/gerar_rachadura_oni.py`. O efeito continua desenhando um quadrado de 4,8 blocos (`SmashFxRenderer.crack`).

## Física de caudas, pulo, pouso e dormir (vale para TODOS os modelos, existentes e futuros)
Tudo é automático por NOME de grupo, sem configurar nada no Java (`BbModel.node` + `RaceLayer.animOf`):
- **Cauda = grupo cujo nome começa com `tail`** (`tail`, `tail1`, `tail2_a`, `tail_big`...). Cauda de VÁRIAS juntas: aninhe uma dentro da outra (`tail1_a > tail1_b > tail1_c`) com o pivô de cada junta na base dela; o balanço é dividido pelo tamanho da cadeia e viaja da base até a ponta. **Vários rabos** (ex.: kitsune): cada `tail1`, `tail2`... balança com fase própria (não em uníssono). Pivô da cauda sem animação: na base (ex.: `[0,11,2]`); o mod avisa se estiver alto demais.
- **Com ou sem animação do Blockbench:** cauda sem animação balança sozinha. Cauda COM animação (ex.: `tail_wave` do Draconato, `idle` do Felino) agora também reage por cima: ao correr/andar de lado/virar a cabeça (mais fraco, para não brigar com a animação) e ao pular/pousar/dormir.
- **Pulo, queda e pouso** (`ph.jb` em `RaceLayer`: mola vertical ~1,5 Hz): a cada tick em que a velocidade vertical muda dá um tranco. Na subida a ponta do rabo fica para trás, em queda livre ele flutua, e no pouso ele chicoteia e assenta quicando. Também mexe de leve no cabelo (mechas e `flutter`) e dá um tranco nos brincos.
- **Dormir** (jogador deitado de costas na cama): o rabo não pode furar a cama, então **enrola para o lado** do seu pivô (x do pivô decide) e levanta um pouco; vento e passada zeram; os brincos (`dangle_*`) deixam de se alinhar com a cabeça e **caem para trás**, para a cama. Se o modelo tiver um clipe próprio com "sleep"/"dorm" no nome, o rabo usa o clipe e a física de dormir NÃO soma por cima.
- **Dar física a qualquer coisa:** nomeie o grupo `dangle_qualquer_coisa` e ponha o pivô no ponto de fixação (brinco, pingente, fita, sino...). Aceita aninhar dentro do grupo de uma variante (`ears3`, `hair2`...). O lado vem do sinal do x do pivô.
- Não implementado (orelhas rígidas de propósito): orelhas de felino/elfo não balançam. Se quiser, ponha um grupo `dangle_*` dentro do grupo da orelha, com o pivô na base dela.

## Elfo = modelo ÚNICO de ACESSÓRIOS com 6 variantes (skin do jogador preservada)
`elf/elf.bbmodel` tem as mesmas orelhas copiadas 6 vezes, uma por variação (opção "Variação" da criação; `style` 1..6 liga o grupo `ears1`..`ears6` dentro de `head`, igual ao Draconato/Felino; `RaceTraits.STYLE_MODEL` e `RaceTraits.styleCount`):
1. **Orelhas élficas** (`ears1`): orelha lisa, sem adereço.
2. **Orelhas rasgadas** (`ears2`): **só a orelha direita é rasgada** (a esquerda fica lisa; troque em `TORN_EAR` no `modelos_bbmodel/elf/scripts/gerar_elfo.py`), como ferida de luta: a **ponta decepada na diagonal** + **uma mordida** na borda de trás, mais abaixo. Só molda o modelo (contorno e miolo recortados). Ajustes no `gerar_elfo.py`: `CLIP` (onde corta a ponta: quanto menor, mais ponta perdida), `BITES` (posição/tamanho da mordida).
3. **Brincos de folha** (`ears3`): embaixo um **brinco de folha com bolinha** pendurado na borda de trás (pino fixo + elo + duas folhas cruzadas, para aparecer de frente e de lado, + a bolinha), e em cima uma **presilha de ouro em "M"** (duas pontas e um vale no meio) presa na borda de cima. Grupos `gold_right` / `gold_left`, no mesmo pivô e rotação da orelha. O brinco de baixo tem **física** (ver abaixo); a presilha é fixa.
4. **Coroa de flores** (`ears4`): a mesma orelha + a coroa (grupo `Coroa_de_Flores`, 529 cubos).
5. **Brincos de cristal** (`ears5`): embaixo uma **gota de cristal azul** (losango de duas folhas cruzadas, com capinha e pontinha de ouro) numa **correntinha de 3 elos alternados**; em cima **3 pinos de ouro com gema azul** na borda. O de baixo balança (`dangle_low`); os pinos são fixos.
6. **Brincos de pena** (`ears6`): embaixo uma **pena** (creme em cima, turquesa embaixo, nervura de ouro) com **pérola** num gancho de ouro; em cima **3 espinhos de ouro** inclinados para a ponta da orelha. A pena balança (`dangle_low`); os espinhos são fixos.
(5 e 6 ficam no fim de propósito: assim o número das variações já criadas não muda e quem escolheu a coroa continua com a coroa. Para agrupar os brincos no menu é só reordenar os grupos e os textos do lang, mas aí personagens já criados trocam de variação.)
- **Física dos brincos (grupos `dangle_*`):** o brinco de folha é o grupo `dangle_low` (elo + folhas + bolinha) com o **pivô no pino**, que fica fixo na orelha. O mod balança todo grupo cujo nome começa com `dangle` como um pêndulo pelo pivô (`BbModel.node`): (0) **pulo/pouso** dá um tranco para trás e **dormindo** o brinco cai para trás (para a cama), ver "Física de pulo, pouso e dormir" acima; (1) **gravidade**, o brinco continua pendurado na vertical quando a cabeça olha para cima/baixo; (2) **frente/trás**, vai para trás ao correr/cair e para a frente ao parar ou pular, com uma mola própria bem solta e saltitante (`RaceLayer.animOf`: rigidez 140, amortecimento 5, ~1,9 Hz; a do cabelo/cauda é 55/6,5); (3) **para os lados**, vai para FORA da cabeça ao virar a cabeça ou andar de lado (para dentro quase não vai: a cabeça/cabelo bloqueia); (4) balanço de repouso e leve balanço na passada, com fase diferente em cada brinco; (5) dano dá um tranco. No menu de criação só o balanço de repouso (sem movimento do jogador). Para dar física a outro adereço, nomeie o grupo `dangle_qualquer_coisa` e ponha o pivô no ponto de fixação (o lado vem do sinal do x do pivô).
- **Altura das orelhas:** o `modelos_bbmodel/elf/scripts/gerar_elfo.py` tem `EAR_DY = -1.5`, que desce TODAS as orelhas e brincos (todas as variantes) no fim da geração; a coroa e a cabeça ficam no lugar. É o ajuste feito no Blockbench na v99, guardado no script para não se perder se o `elf.bbmodel` for gerado de novo (0 = posição original das fontes).
- **Camada de cabelo:** a cabeça do jogador tem a camada "hat" que vai até x = ±4.5, e a orelha é girada 21.5° em Y, então a parte da FRENTE da orelha fica embutida nela e só a de trás aparece. Rasgos e brincos ficam só na parte visível; o gerador calcula a posição real no mundo (`Frame`, `HAT_X`, `VIS_X`) e para com erro se uma peça do brinco (folha, bolinha ou pontas do "M") ficar embutida.
- Cor: os grupos `skin_ear_*` pintam com a opção **Cor das orelhas**. A textura das orelhas foi CLAREADA para isso: digitar **#ECC4A2** no hex dá exatamente a pintura original. O ouro (textura `gold.png`) e a coroa têm cor fixa.
- Tudo é gerado por `python3 modelos_bbmodel/elf/scripts/gerar_elfo.py` (Pillow) a partir de `tools/fontes/elf/` (`elfo_style_1.bbmodel` = orelha, `elfo_style_2_coroa_de_flores.bbmodel` = coroa). No topo do script ficam os ajustes: `BITES` (posição/tamanho dos rasgos), `LEAF` (folha e bolinha de baixo), `CUFF` (presilha "M" de cima), `VIS_X`. Brincos: `LEAF` + `CUFF` (folha e presilha "M"), `CRYSTAL` + `CRYSTAL_UP` (cristal e pinos com gema), `FEATHER` + `SPIKES` (pena e espinhos). A textura `gold.png` tem 4 linhas de tons: ouro, gema azul, turquesa, creme/pérola.
- O servidor só aceita `style`/`ears` até 6 (`Customization.valid`) e `tail` até `TAILS - 1` (a tela manda `min(st, TAILS - 1)`: o Elfo não tem cauda). Uma 7ª variação pede: grupo `ears7`, subir `Customization.valid` para `< 8`, `RaceTraits.styleCount` e criar `etherealms.opt.elf.1.6` no lang.
- Personagens de Elfo criados ANTES deste modelo não têm orelhas salvas: precisam refazer a aparência (Cristal de Renascimento ou `/raca resetar <jogador>`).


## Peito feminino (modelos_bbmodel/peito/peito.bbmodel)
O peito de TODAS as raças com gênero (menos Fantasma e Shulk) sai deste arquivo. Abra no Blockbench, mexa, salve e aperte **F3+T** no jogo: sem rebuild.
- Cada lado é uma **cunha** feita de 2 placas inclinadas: `peito_*_cima` (desce do tronco até o ponto mais alto) e `peito_*_baixo` (volta ao tronco). `peito_pele_*` = camada da pele; `peito_blusa_*` = camada da blusa (inflate 0.2, UV 16 px abaixo).
- **Menor/maior:** mexa no `to`/`from` em X (largura) e no `rotation` X das placas (inclinação: `cima` = 22,6°, `baixo` = -32°; quanto menor o ângulo, mais suave). A profundidade é o quanto a placa sai do tronco.
- A textura usada no jogo é a **skin do jogador** (a do arquivo é só guia). A face `north` de cada placa aponta para a faixa do peito da skin (u20..28, v20..32; blusa em v36..48). Mudou o tamanho? Ajuste o UV `north` para cobrir a área certa.
- O grupo se chama `peito`: não renomeie para nomes que começam com head/arm/leg/skin/hair/tail/fem (têm função própria). Ele acompanha o tronco ao agachar, nadar e girar.
- Apagou ou quebrou o arquivo? O mod volta a desenhar a mesma cunha pelo código (`ChestLayer.java`, constantes `W/H/D`).
- **Blockbench 5 e o peito:** se as faces ficarem sem textura atribuída (o arquivo salva sem o campo `texture`), o mod trata como textura 0 só neste arquivo; não precisa mexer. Mudou o Java? Precisa recompilar (F3+T só relê o .bbmodel).
- **Laterais do peito:** o mod refaz sozinho as UVs das faces `east/west/up/down/south` (1 pixel da borda da frente) toda vez que carrega; só a face `north` de cada placa conta. Assim a roupa/decote da skin nunca aparece esticado nas laterais, mesmo se o Blockbench recalcular as UVs.

## Animações de habilidade do Draconato em .bbmodel (para editar no Blockbench)
O arquivo de REFERÊNCIA `tools/fontes/draconian/Draconian_Poses_Reference.bbmodel` (gerado sob demanda pelo script acima; o `Draconian_Skill_Animations_ORIGINAL.bbmodel` da mesma pasta é a versão antiga guardada) tem o esqueleto do jogador (corpo, cabeça, braços, pernas; direita = X negativo) e 2 animações convertidas do código (`DragonMotion.java`):
`dragon_scales` (Armadura de Escamas NOVA "Despertar das Escamas": cruza os braços, explode o peito, relaxa, 2,4 s) e `dragon_breath` (Sopro de Fogo, 3,4 s). O nome tem "skill" para o mod NÃO usá-lo como corpo da raça.
**Atenção:** hoje o jogo ainda usa os números do `DragonMotion.java`; editar o `.bbmodel` NÃO muda o jogo até o mod passar a ler esse arquivo. Para regerar o arquivo a partir do código: `python3 modelos_bbmodel/draconian/scripts/gerar_animacoes_dragao_bbmodel.py` (grava `tools/fontes/draconian/Draconian_Poses_Reference.bbmodel`, fora da pasta de modelos de propósito).
Conversão (a mesma do `BbModel.java`): rotação BB = (-x, +y, -z) graus; posição BB = (dx, -dy, dz). Tremores rápidos e a mistura com a pose do jogo (olhar, agachar) não estão no arquivo.

## Demônio: Portal Profano (X)
`demon/unholy_portal.bbmodel` e `demon/unholy_summon.bbmodel` são carregados pelo NOME do arquivo (`UnholyRenderers.java`): não renomeie os arquivos nem as animações. Arquivos `unholy*` não contam como corpo da raça e não recebem a cor de chifre.
Tempos em `UnholyPortalEntity.java` / `UnholySummonEntity.java`; vida, dano e velocidade em `ModEntities.java`.
Circulo: animações activation/idle/summoning/deactivation. Diabrete: emerge/idle/walk/run/attack/fly/hurt/death. `scripts/gerar_unholy.py` regera (sobrescreve) os 4 arquivos.

## Correntes do Inferno (Z do Demônio)
`demon/hell_chains.bbmodel` é carregado pelo NOME (`HellChainsRenderer.java`): não renomeie o arquivo, os grupos nem as animações `emerge`, `extend`, `wrap`, `idle`, `break`.
- Grupo `templates` (escondido no editor): as peças que o jogo desenha. Edite o formato dos elos aqui.
- Grupos `capture0..3` e `ring_*`: cada osso é um ponto do caminho. O jogo lê posição e escala e distribui os elos sem esticar.
- A animação `break` também usa a rotação de cada osso.
Tempos em `HellChainsEntity.java` (têm que bater com a duração das animações).
