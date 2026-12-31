# Celestial — Sobrecarga Crítica (Z): animação de pressão e descarga

Especificação técnica das 5 variantes (uma por armadura do Celestial), já ligada aos ossos que existem em `modelos_bbmodel/celestial/celestial.bbmodel` e à forma como o mod anima hoje (`BbModel.Anim.bone`, poses no `PlayerModel` como em `DragonMotion`).
**Luz, fumaça e vapor: Photon** (2.2.14, já em `run/mods`, chamado por reflexão como em `PhotonFx`).

---

## Implementado (29/12/2026) — segurar o Z

**Atualização:** 
- **Efeitos sem Photon (versão final):** o Photon escondia os efeitos quando havia terreno atrás. Agora a Sobrecarga usa `CelestialVfx` (partículas próprias desenhadas no mundo, texturas em `textures/vfx/` geradas por `tools/gen_vfx_textures.js`). Vapor/fumaça saem de pontos medidos na SUPERFÍCIE de cada armadura (tabela `VENTS`), nunca do meio do corpo. Os arquivos `fx/celestial/*.fx` e o `GenerateCelestialFx` não são mais usados pela Sobrecarga. Câmera de cinema: frente do personagem + zoom na carga + tranco na descarga.
- **Núcleo e impact frame:** a energia se concentra no núcleo (osso lido do modelo a cada quadro pela sonda do `BbModel`): bola brilhante que nasce pequena e cresce, faíscas sugadas em espiral, aros girando. Ao soltar, implode e explode a partir do núcleo. Na explosão, impact frame de ~0,3 s (branco, preto e branco invertido, preto e branco, branco sumindo) via `shaders/post/impact*.json`, para quem está a até 14 blocos.
- **Braços:** não tremem mais; enquanto você segura, abrem e fecham como um fole (1 ciclo a cada 1,2 s).
- **Cotovelo:** as manoplas dobram a partir do cotovelo (peças do antebraço giram em volta da junta; a cotoveleira acompanha pela metade). A armadura 2 não tem manopla, então só a cotoveleira mexe.
- **Luzes:** o núcleo e as peças de cada armadura acendem sozinhos (brilho por osso, `BbModel.Anim.glow`); a armadura inteira só clareia no clarão do quadro 102.
- **Efeitos:** só Photon (31 arquivos em `fx/celestial/`, gerados por `tools/photon/GenerateCelestialFx.java`; ver `tools/photon/README-celestial.txt`). Não há mais partículas vanilla.
- **Ponte do Photon:** `MaskPhotonFx` virou `PhotonFx`.

**Como joga:** apertar Z → 1,5 s de ancoragem (Q1–Q3). **Enquanto segura**, a carga sobe por até 5 s e consome vida, parando em **meio coração** (na carga máxima você está com meio coração). **Soltar** (ou chegar à carga máxima) → impact frame (Q7) e descarga. Se soltar durante a ancoragem, a descarga sai assim que ela termina, com carga 0.
- Descarga: dano **8 → 24** e raio **4,5 → 8 blocos**, conforme a carga. Também empurra, deixa lento e dá náusea. **Não fere quem lança** (`near()` exclui você) e **não quebra blocos** (não é explosão de verdade).
- Depois: superaquecimento (lento e fraco por 4 s), como antes. Não dá para usar de novo enquanto a Sobrecarga não termina.
- Animação: enquanto segura, o corpo fica no ponto crítico (Q6), vibrando em vai-e-vem entre os quadros 85 e 100. Ao soltar, pula para o quadro 102 e segue até 150. Sem segurar, a linha continua sendo a de 5 s da §3.

| Arquivo | O que faz |
|---|---|
| `race/SkillEffects.java` → `criticalOverload` / `overloadStep` / `overloadDischarge` | Servidor: carga, vida, descarga |
| `network/OverloadFxPacket.java` | mode 0 = começou (D1/D2) · mode 1 = soltou (carga 0..100) |
| `client/render/CelestialOverload.java` | Corpo, ossos, brilho, Photon + reserva vanilla, câmera |
| `client/SkillHud.java` | Avisa o servidor quando o Z é solto (mesmo `BreathHoldPacket` do Sopro de Fogo) |

**Diferenças em relação ao resto deste documento:**
- As curvas estão em tabelas Java dentro de `CelestialOverload` (mesmo estilo do `DragonMotion`). O JSON da §6.1 não foi criado; o formato continua valendo se um dia quiserem tirar os números do código.
- **Brilho (§5):** não existe textura de brilho por armadura (os `glow_N.png` são das rachaduras). Por isso a armadura inteira acende com o núcleo: `light()` sobe a luz do modelo até o máximo no impact frame, com strobe no Q6 e flicker na D2. Para acender **só o núcleo**, falta uma textura emissiva por armadura.
- **Photon:** os 28 `.fx` listados na §4 ainda **não existem** (são feitos no editor do Photon, em `assets/etherealms_races/fx/celestial/`). Enquanto não existirem, o código usa as partículas vanilla equivalentes, nenhuma de raio. Os `.fx` "em loop" precisam ter duração própria, porque o código só os dispara no começo da janela. Se o jogador segurar o Z por muito tempo, o efeito do Photon pode acabar antes da descarga.
- Pelvis Z (recuo para trás) ficou de fora. O recuo é feito pelo tronco (−10°) e pelos braços abertos, para a cabeça não se separar do corpo.
- As hastes da Variante B continuam em `Ombreira_D` (ombro direito).

## 0. Antes de implementar — 3 pontos que mudam o plano

1. **Duração x jogabilidade.** 150 quadros a 30 fps = **5,0 s**. Hoje o servidor aplica o dano da Sobrecarga em **0,75 s** (`later(15, ...)` em `SkillEffects.criticalOverload`). Para a descarga visual (Q8, f110 = 3,67 s) bater com o dano, o servidor tem que esperar **73 ticks**. Isso deixa o jogador ~3,7 s carregando. Toda a linha do tempo abaixo está em **porcentagem**, então dá para encolher só mudando `LEN` (ex.: 60 quadros = 2 s, descarga em 1,47 s).
2. **Hastes da Variante B ficam no ombro DIREITO no modelo.** As hastes da arte são os grupos `Espinho0..2`, que estão dentro de `Ombreira_D`. Esta especificação usa o osso que existe (direito). Se precisa ser o esquerdo, mover os 3 grupos para `Ombreira_E` no Blockbench (espelhar X) antes de animar.
3. **O disco roxo das artes não existe na armadura.** No modelo, "disco" são só as engrenagens das orelhas (armadura 1) e dos joelhos (armadura 4). O disco roxo da mão direita das artes B/C/D é item segurado/arte conceitual. Logo: nada a remover na Variante E, e nada a animar nas B/C.

---

## 1. Variante ↔ armadura ↔ ossos reais

`RaceLayer.celestialModel(p)` devolve o estilo 1..5. Os nomes sugeridos na missão viram **apelidos** dos ossos existentes. **Não renomear** os grupos no `.bbmodel`: `CelestialDamage` e `CelestialRepair` dependem desses nomes.

| Variante | Estilo | Núcleo (`chest_core`) | Peças-chave (nome da missão → osso real) |
|---|---|---|---|
| **A** Núcleo a Vapor (prata/dourado, diamante azul) | **2** | `Nucleo_Arcano` › `Nucleo_Pulso` | asas/abas → `Asas_Mecanicas_D/E` › `Lamina0..4_D/E`; penas do elmo → `Pena_Elmo0..3_D/E`; tabardo → `Tabardo_Frente/Costas`; joia → `Joia_Pulso` |
| **B** Magnético (vermelho/cinza) | **3** | `Nucleo_Instavel` › `Nucleo_Instavel_Pulso` | `shoulder_l_rods` → `Espinho0..2` (em `Ombreira_D`, ver §0.2); crista → `Crista0..3`; fragmentos → `Fragmento0..4`; panos → `Pano_Frente/Costas`; `Lamina_Braco_D` |
| **C** Giroscópio/Halo (azul-esverdeado/branco) | **4** | `Anel_Contencao` › `Nucleo_Giro` + `Nucleo_Pulso` | `chest_gyro_ring` → `Aro_Giro` (+ `Grampos_Giro`); `head_halo_ring` → `Halo_Mecanico` › `Halo_Giro`; `Lume_D/E`; `Chamine_D/E`; `Janela_Pulso`; `Painel_Frente/Costas` |
| **D** Veterano Enferrujado (cobre/cinza/teal) | **5** | `Nucleo_Exposto` › `Nucleo_Falha` | `gear_head` → `Engrenagem_Elmo`; `gear_shoulder` → `Engrenagem_Ombro`; `gear_waist` → `Engrenagem_Peito`; `gear_leg` → `Roda_Joelho`; `Chapa_Solta`, `Chamine_Trepida`, `Manometro`, `Pistao_Braco`, `Lente_Falha`, `Elmo_Antena` |
| **E** Exaustão (dourado/cinza) | **1** | `Nucleo_Contencao` › `Nucleo_Pulso` | `crown_arc` → `Crista_Solar` › `Crista_Giro`; `ear_mech_l/r` → `Engrenagem_Elmo_E/D`; `back_cyl_l/r` → `Pistao_E/D` |

Já existe o clipe `acessorios_idle` (4 s, em loop) mexendo nesses ossos. **Durante a Sobrecarga** o idle continua tocando por baixo, e a animação nova **soma** por cima (`an.bone` soma rotação e deslocamento e multiplica a escala).

---

## 2. Regras de integridade → como garantir no código

| Regra | Como fica garantido |
|---|---|
| Zero destruição | Só `rx/ry/rz` (graus) e deslocamento curto (`x/y/z` em px). Nenhuma peça é escondida, solta ou separada. `CelestialDamage` (peças soltas por dano) **não é disparado** por esta habilidade. |
| Sem squash/stretch em placas | Escala é sempre **1** em placas. Escala ≠ 1 só nos ossos de brilho (`*_Pulso`, `Nucleo_Giro`), no máximo **1,15**, igual ao idle de hoje. |
| Limites de deslocamento | Placa/peça: **≤ 1,0 px**. Hastes/pistões/cilindros (peças que deslizam por natureza): **≤ 1,5 px**. Vibração: **1–2 px** ou **1°–3°**, como pede a missão. |
| Fragmentos da Variante B | Já flutuam no idle. Aqui só **se aproximam** do núcleo (≤ 0,6 px) e voltam. Nunca voam para longe. |
| Sem *pop* | Toda curva termina em 0 em f150 com ease-out, e o peso global entra/sai com `smooth` (como em `DragonMotion`). |

### Hierarquia do rig (missão → mod)

```
root        = a entidade (posição/yaw do jogador)
└ pelvis    = "Waist" do bbmodel  → deslocamento Y (agachar) e Z (recuo)
  └ torso   = "Body" / m.body.xRot/yRot  ← ÂNCORA DE PRESSÃO
     ├ chest_core = grupo do núcleo da armadura (tabela §1)
     ├ head       = m.head (soma ao olhar do jogador)
     ├ arm_r / arm_l = m.rightArm / m.leftArm (substitui com peso)
  └ leg_r / leg_l   = m.rightLeg / m.leftLeg (só abertura Z)
```

Convenção do `ModelPart` (já usada em `DragonMotion`): tronco X+ = inclina para frente | cabeça X− = olha para cima | braço X− = para frente | Z+ no braço/perna **direito** = para fora (o esquerdo espelha) | Blockbench: frente = −Z, Y para cima.

### As 4 camadas (separadas, para mexer numa sem reanimar as outras)

| Camada | Onde vive | O que controla |
|---|---|---|
| 1. `geo_armor` | `CelestialOverload.limbs(PlayerModel)` + `CelestialOverload.pose(Anim)` | Corpo (curvas base §3) + ossos da armadura (tabelas §4) |
| 2. `core_emissive` | `CelestialOverload.glow(p)` → nova passada do `glow_N.png` com alfa variável | Intensidade 0..1, *strobe*, *flicker*, cor |
| 3. `vents_particles` | **Photon**: `fx/celestial/<var>_*.fx` | Vapor, fumaça preta, faíscas âmbar, poeira |
| 4. `shockwave_field` | **Photon** + `ViewportEvent.ComputeCameraAngles` / `ComputeFov` | Anéis, cones, tremor de câmera e FOV (só jogadores perto) |

---

## 3. Linha do tempo base (todas as variantes)

`LEN = 150` quadros @ 30 fps (5,0 s = 100 ticks). Quadro do jogo: `f = (tick + pt) * 1.5`.

| Quadro-chave | % | Quadros | Curva |
|---|---|---|---|
| Q1 Ancoragem | 0–10 | f0–15 | ease in/out |
| Q2 Expansão 1 | 10–20 | f15–30 | overlap nas abas (+3 f) |
| Q3 Contração 1 | 20–30 | f30–45 | firme (ease-in forte) |
| Q4 Bomba rápida | 30–42 | f45–63 | 3 ciclos de 6 f, amplitude 50% |
| Q5 Compressão alta | 42–55 | f63–82 | ruído 1–2 px / 1°–3°, 15 Hz |
| Q6 Ponto crítico | 55–68 | f82–102 | *hold*; strobe 6 → 15 Hz |
| Q7 Impact frame | 68–73 | f102–110 | **step** (sem interpolação) |
| Q8 Descarga | 73–84 | f110–126 | impulso exponencial + tremor de câmera |
| Q9 Recuperação | 84–100 | f126–150 | mola amortecida (ζ ≈ 0,5) até 0 |

### 3.1 Corpo base (graus / px; braço = direito, o esquerdo espelha Y e Z)

| f | pelvis Y | pelvis Z | torso X | head X | braço X | braço Z | perna Z | glow |
|---|---|---|---|---|---|---|---|---|
| 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0,20 |
| 15 | −1,0 | 0 | +4 | −2 | −20 | +10 | +6 | 0,30 |
| 30 | −1,0 | 0 | −6 | +3 | −35 | +45 | +6 | 0,40 |
| 45 | −1,0 | 0 | +8 | −4 | −60 | +8 | +6 | 0,55 |
| 45–63 | — | — | ±4 (bomba) | ∓2 | −40↔−60 | +30↔+8 | — | 0,55↔0,70 |
| 82 | −1,5 | 0 | +10 | −5 | −70 | +5 | +7 | 0,80 |
| 82–102 | ruído ±0,3 | — | +10 ±1,5 | ±1 | −70 ±2 | +5 ±2 | — | strobe 0,7↔1,0 |
| 102 | −1,5 | 0 | +12 | −6 | −75 | +4 | +7 | **1,0 branco** |
| 106 | −2,0 | 0 | +14 | +6 | −78 | +3 | +8 | 1,0 |
| 110 | −2,0 | **+1,5** | **−10** | **−12** | −30 | **+70** | +9 | 1,0 → 0,4 |
| 118 | −1,0 | +1,0 | −6 | −6 | −25 | +60 | +8 | 0,35 |
| 135 | −0,3 | +0,3 | +2 | +1 | −8 | +15 | +3 | 0,25 |
| 150 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0,20 |

Peso global: `w = smooth(f/8) * smooth((150−f)/14)`. Braços/pernas **substituem** com `w`; tronco/cabeça **somam**.

---

## 4. Keyframes por variante (somam à base; graus / px)

### Variante A — Núcleo a Vapor (estilo 2)

Árvore e eixos:
```
Body › ears2_set › Armadura_Body
  ├ Nucleo_Arcano (0, 20.55, −3.68) › Nucleo_Pulso   escala XY ≤ 1,15   [emissive]
  ├ Asas_Mecanicas_D (1.5, 20.8, 4.2)  rotY (abre p/ trás-fora)
  │   └ Lamina0..4_D                    rotZ (leque), atraso 1 f cada
  ├ Asas_Mecanicas_E (−1.5, 20.8, 4.2) rotY espelhado
  │   └ Lamina0..4_E
  └ Tabardo › Tabardo_Frente / Tabardo_Costas   rotX (pano)
Head › ears2_set › Elmo_Asas › Pena_Elmo0..3_D/E  rotZ ; Elmo_Coroa › Joia_Pulso [emissive]
```

| f | Asas rotY | Lamina_i rotZ (atraso i f) | Pena rotZ | Tabardo_Frente rotX | Núcleo escala |
|---|---|---|---|---|---|
| 0 | 0 | 0 | 0 | 0 | 1,00 |
| 18 (Q2+3) | +25 | +6 | +5 | +4 | 1,04 |
| 33 (Q3+3) | −5 | −2 | −2 | −3 | 1,02 |
| 45–63 | +15↔−5 (6 f) | +4↔−2 | ±3 | ±3 | 1,04↔1,08 |
| 82–102 | −8 ±1,5 | −3 ±1 | −3 ±1 | −4 | 1,10 |
| 102 | −10 | −4 | −4 | −4 | **1,15** (step) |
| 112 | **+35** | **+10** | +8 | **−25** (soprado) | 1,00 |
| 126 | +12 | +3 | +2 | +8 | 1,00 |
| 150 | 0 | 0 | 0 | 0 (mola) | 1,00 |

Photon:
| Quando | Arquivo | Offset (px, modelo) | Descrição |
|---|---|---|---|
| f15 → f102 (loop) | `fx/celestial/a_vapor_frestas.fx` | (±3, 19, 4) costas + (0, 14, −3) cintura | Fios finos de vapor branco-azulado saindo das frestas; taxa cresce com o glow |
| f63 | `a_aneis_condensados.fx` | (0, 20.6, −5) | 2–3 anéis de vapor condensado em volta do peito, girando devagar |
| f102 | `a_flash_nucleo.fx` | (0, 20.6, −5) | Clarão branco-azulado (1 quadro) |
| f110 | `a_explosao_vapor.fx` | (0, 18, 0) | Esfera + cone frontal de vapor, raio ~5,5 blocos (= raio do dano) |
| f110 | `a_poeira_pes.fx` | (0, 0, 0) | Anel de poeira/neve no chão (recuo dos pés) |
| f126 → f150 | `a_vapor_residual.fx` | (0, 1, 0) | Névoa rasteira dissipando (como o último quadro da arte) |

### Variante B — Magnético (estilo 3) — **sem raios nem relâmpagos**

```
Right Arm › ears3_set › Ombreira_D (5, 22, 0)
  └ Espinho0 (6.3, 25, 0) / Espinho1 (8.1, 25, −1.7) / Espinho2 (8.6, 25, 1.3)
       desliza Y (≤ 1,5 px) + rotZ (inclina p/ fora); atraso 2 f entre elas
Body › ears3_set › Nucleo_Instavel (−0.1, 17.75, −3)
  ├ Nucleo_Instavel_Pulso  [emissive]
  └ Fragmento0..4          deslocamento radial p/ dentro ≤ 0,6 px
Head › ears3_set › Elmo_Crista › Crista0..3   rotX em onda (atraso 2 f)
Saiote › Pano_Frente / Pano_Costas            rotX
Lamina_Braco_D (8.8, 14, 0.7)                 rotZ
```

| f | Espinho Y / rotZ | Fragmentos (radial) | Crista_i rotX | Pano_Frente rotX | Lamina_Braco_D rotZ |
|---|---|---|---|---|---|
| 0 | 0 / 0 | 0 | 0 | 0 | 0 |
| 15 | +0,6 / +8 | 0 | +4 | +3 | +5 |
| 30 | +1,0 / +14 | −0,2 | −3 | −2 | +10 |
| 45–63 | +0,5↔+1,2 / +8↔+16 (sincronizado com os braços) | −0,2↔−0,4 | ±5 em onda | ±3 | +6↔+12 |
| 82–102 | +1,5 ±0,15 / +18 ±2 (vibração) | −0,6 ±0,1 | +6 ±1 | +4 | +14 ±2 |
| 102 | +1,5 / +20 (step) | −0,6 | +8 | +4 | +15 |
| 110 | −0,4 / **−15 (coice)** | **+0,3** | −12 | −20 | −10 |
| 126 | +0,2 / +4 | 0 | +3 | +6 | +2 |
| 150 | 0 / 0 (mola) | 0 | 0 | 0 | 0 |

Photon (paleta ciano → azul-violeta; **proibido**: emissores de linha/feixe, texturas de raio, som de trovão):
| Quando | Arquivo | Offset (px) | Descrição |
|---|---|---|---|
| f15 → f102 | `b_aneis_acumulo.fx` | (0, 18, 0) | Anéis concêntricos finos em volta do tronco, girando em planos diferentes; somam 1 anel por quadro-chave (Q2..Q6) |
| f45 → f102 | `b_campo_hastes.fx` | (7.5, 26, 0) | Halo magnético pequeno pulsando em cima das hastes |
| f102 | `b_flash_nucleo.fx` | (0, 18.7, −4) | Clarão ciano |
| f110 | `b_onda_radial.fx` | (0, 2, 0) | Onda radial **suave** (disco que expande até 5,5 blocos e some) |
| f126 → f150 | `b_residuo.fx` | (0, 18, 0) | Partículas leves orbitando e apagando |

### Variante C — Giroscópio / Halo (estilo 4) — **sem raios nem relâmpagos**

```
Body › ears4_set › Anel_Contencao (0, 19.73, −3.85)
  ├ Aro_Giro (0, 19.4, −3.9)      rotZ (gira no plano do peito); Z (avança ≤ 1 px)
  ├ Grampos_Giro                   rotZ contrário ao Aro_Giro
  ├ Nucleo_Giro / Nucleo_Pulso     [emissive], escala ≤ 1,15
Head › ears4_set › Halo_Mecanico (0, 34.8, 5.7) › Halo_Giro   rotZ contra-rotação; rotX inclina
Ombreira_D/E › Lume_D / Lume_E     [emissive]
Reator_Dorsal › Chamine_D/E, Janela_Pulso [emissive]
Saia › Painel_Frente / Painel_Costas      rotX
```

Velocidade do anel (o giro é **acumulado**: `ang += vel * dt`, não é keyframe de ângulo):

| Fase | Aro_Giro (°/quadro) | Grampos_Giro | Halo_Giro | Aro_Giro Z | Halo rotX | Painel_Frente rotX |
|---|---|---|---|---|---|---|
| Q1 | 0 → 2 | −0,5 × aro | −0,5 × aro | 0 | 0 | 0 |
| Q2–Q3 | 2 → 4 | idem | idem | 0 → −0,3 | +2 | ±2 |
| Q4 | 6 | idem | idem | −0,5 | ±2 | ±3 |
| Q5–Q6 | 12 (+ vibração ±1°) | idem | idem | −0,6 | +3 ±1 | +3 |
| Q7 (f102–110) | **trava** no múltiplo de 45° mais perto (octógono alinhado), step | trava | trava | −0,6 | +4 | +3 |
| Q8 (f110) | 0, e o anel **expande**: Z −1,0 px | — | rotZ +20 (coice) | **−1,0** | **−10** (absorve) | −15 |
| Q9 | 0 | — | mola → 0 | → 0 | mola → 0 | mola → 0 |

Photon:
| Quando | Arquivo | Offset (px) | Descrição |
|---|---|---|---|
| f15 → f102 | `c_campos_camadas.fx` | (0, 19.5, 0) | Campos magnéticos em cascas concêntricas (azul/violeta), 1 camada nova por fase |
| f63 → f102 | `c_halo_brilho.fx` | (0, 31, 6.2) | Brilho girando no halo |
| f102 | `c_flash_nucleo.fx` | (0, 19.4, −5) | Clarão |
| f110 | `c_esfera_campo.fx` | (0, 18, 0) | Esfera de campo que expande até 5,5 blocos (como o 8º quadro da arte) |
| f110 | `c_vapor_chamines.fx` | (±2.3, 25, 4.7) | Sopro curto das chaminés dorsais |
| f126 → f150 | `c_anel_chao.fx` | (0, 0.1, 0) | Anel no chão apagando (recuperação limpa) |

### Variante D — Veterano Enferrujado / Fumaça Preta (estilo 5)

```
Head › ears5_set › Elmo_Estrutura › Engrenagem_Elmo (5, 27.8, 0.1)   rotX (eixo lateral)
                                   › Lente_Falha                         [emissive, flicker]
              Elmo_Antena (−3.45, 33, 1.35)                               rotZ (balanço)
Body › ears5_set › Nucleo_Exposto › Engrenagem_Peito (2.7, 15.7, −2.9)  rotZ (eixo frontal)
                                  › Nucleo_Falha                         [emissive, flicker]
              Cinturao › Chapa_Solta (1.7, 12, −3.2)   rotZ ±3° (TREPIDA, nunca solta)
              Costas › Manometro   rotZ ±2°; Chamine_Trepida   Y ±0,4 px
              Asa_Incompleta       rotY
Right Arm › Ombreira_D › Engrenagem_Ombro (8.7, 22.3, 0)   rotX
            Manopla_D › Pistao_Braco (9.4, 15, 0)            X (≤ 1,2 px)
Right Leg › Joelheira_D › Roda_Joelho (4.5, 6.2, 0)        rotX
```

Engrenagens "sob carga": giram em **degraus** (15° a cada 2 f) + tremor ±1°; as 4 engrenam com sentidos alternados (cabeça +, ombro −, peito +, joelho −).

| Fase | Engrenagens (°/2 f) | Chapa_Solta | Pistao_Braco X | Antena rotZ |
|---|---|---|---|---|
| Q1–Q3 | 15 | ±1 | 0 → +0,6 | ±2 |
| Q4 | 30 | ±2 | +0,3↔+1,0 | ±4 |
| Q5–Q6 | 45 + tremor ±1° | ±3 (15 Hz) | +1,2 ±0,15 | ±5 |
| Q7 | **trava** (step) | +3 | +1,2 | +6 |
| Q8 | gira solto 90° e desacelera | −3 → mola | −0,4 (coice) | −10 → mola |
| Q9 | → 0 | → 0 | → 0 | → 0 |

**Sub-variante D1 — Rotação e Impacto** (soma à base §3.1 e troca os braços no fim):

| f | torso Y | pelvis Y | braço X / Z | Observação |
|---|---|---|---|---|
| 15–45 | ±15 (torção alternada) | −1 | base | |
| 63–82 | ±6 | **−2,0** (agacha curto) | −60 / +8 | |
| 102 | 0 | −0,5 (sobe) | **−150 / +20** (braços altos) | faísca âmbar no peito |
| 110 | 0 | −1,5 | −120 / +60 | fumaça preta **horizontal** |
| 150 | 0 | 0 | 0 / 0 | |

**Sub-variante D2 — Braços contidos + flicker:** braços fixos em **X −10 / Z +3** com peso 1 (ignoram a base). A cabeça carrega a energia:

| f | head Z | head Y | head X | Visor/armadura |
|---|---|---|---|---|
| 45–63 | ±8 alternado (6 f) | 0 | base | flicker 8 Hz |
| 82–102 | ±3 | **±12 em step** (tranco) | −4 | flicker 15 Hz |
| 102–110 | 0 | 0 | +8 (encolhe) | apagado 2 f → 1,0 |
| 110 | +6 | 0 | **−18 (coice)** | 0,4 |
| 150 | 0 | 0 | 0 (mola) | 0,2 |

Escolha D1/D2: **alterna a cada uso** (campo `sub` no estado; ver §6).

Photon:
| Quando | Arquivo | Offset (px) | Descrição |
|---|---|---|---|
| f15 → f102 | `d_fumaca_juntas.fx` | (1.2, 23, 3.8) chaminé + (2.7, 15.7, −3) peito | Fumaça escura em baforadas, ritmo das engrenagens |
| f63 → f102 | `d_faiscas_engrenagens.fx` | nas 4 engrenagens | Faíscas âmbar curtas (não são raios) |
| f102 | `d_faisca_peito.fx` | (0.5, 19.1, −4) | Faísca âmbar forte (1–2 f) |
| f110 | `d1_fumaca_horizontal.fx` **ou** `d2_nuvem_densa.fx` | (0, 16, 0) | D1: anel achatado horizontal. D2: nuvem densa em volta do corpo |
| f126 → f150 | `d_fumaca_chao.fx` | (0, 0.2, 0) | Fumaça preta assentando no chão |

### Variante E — Exaustão dourada (estilo 1)

```
Head › ears1_set › Crista_Solar (0, 34.65, 1.7) › Crista_Giro (0, 30.5, 1.6)   rotZ (já oscila ±11° no idle) ; rotX
                    Elmo_Orelhas › Engrenagem_Elmo_D (5.3, 28, 0) / _E (−5.3, 28, 0)   rotX (giro contínuo)
                    Elmo_Visor [emissive]
Body › ears1_set › Nucleo_Contencao (0, 20.3, −3.83) › Nucleo_Pulso   [emissive], escala ≤ 1,15
                   Costas › Pistao_D (2.2, 19.5, 4.4) / Pistao_E (−2.2, 19.5, 4.4)   Y (bomba, ≤ 1,5 px)
```

| Fase | Engrenagem_Elmo (°/s, acumulado) | Pistao Y | Crista rotX / tremor | Cor dos cilindros (glow extra) |
|---|---|---|---|---|
| Q1 | 90 (igual ao idle) | 0 | 0 | 0 |
| Q2–Q3 | 180 | −0,5 ↔ 0 | +2 | âmbar 0,2 |
| Q4 | 360 | −0,8 ↔ 0 (6 f) | ±2 | 0,4 |
| Q5–Q6 | **720** | −0,8 ±0,1 (vibra) | −8 ±1,5 | 0,7 → 1,0 |
| Q7 | trava (step) | −0,8 | −8 | 1,0 |
| Q8 | 0 com *overshoot* −30° | **+1,0** (estende) | **+12 (coice)** | → 0,3 |
| Q9 | volta a 90 | mola → 0 | mola → 0 | → 0 |

Photon:
| Quando | Arquivo | Offset (px) | Descrição |
|---|---|---|---|
| f30 → f102 | `e_cilindros_calor.fx` | (±2.2, 21, 5) | Brilho âmbar + tremulação de calor nos cilindros |
| f45 → f102 | `e_vapor_engrenagens.fx` | (±5.3, 28, 0) | Fiapos de vapor nas orelhas |
| f102 | `e_flash_dourado.fx` | (0, 20.3, −5) | Clarão dourado-branco |
| f110 | `e_jatos_cilindros.fx` | (±2.2, 22, 5.5) | 2 jatos de vapor pressurizado para trás/cima |
| f110 | `e_cone_vapor.fx` | (0, 18, −3) | Cone de vapor frontal |
| f126 → f150 | `e_vapor_residual.fx` | (0, 1, 0) | Névoa baixa dissipando |

---

## 5. Photon — regras de uso

- **Arquivos:** `src/main/resources/assets/etherealms_races/fx/celestial/<nome>.fx`, criados no editor do Photon (mesmo fluxo dos `fx/oni/*.fx`). Id no código: `celestial/<nome>`.
- **Disparo:** `PhotonFx.play(p, path, offset, look, multi, scale)` (pacote `client.render`; antes se chamava `MaskPhotonFx`).
- **Offset:** a tabela está em **px do modelo** (Blockbench, frente = −Z). Converter: `blocos = px / 16`; girar pelo `yBodyRot` do jogador **no momento do disparo** e usar `AutoRotate.NONE`. `LOOK` incluiria o *pitch* da câmera, e o vapor do peito sairia torto quando o jogador olha para baixo.
- **Efeitos em loop (fN → fM):** disparar com `setForcedDeath(true)` e matar no fim da janela. Se a API do executor não expuser *kill*, fazer o `.fx` com duração igual à janela (ex.: f15→f102 = 87 f = 2,9 s).
- **Sem Photon instalado:** `play` devolve `false` → cair nas partículas vanilla equivalentes (`CLOUD`/`POOF` para vapor, `LARGE_SMOKE`/`CAMPFIRE_COSY_SMOKE` para fumaça preta, `END_ROD` para o clarão). Foi assim que a Máscara Oni ficou: Photon é opcional, carregado de `run/mods` (`compileOnly` no `build.gradle`).
- **"Sem raios" (B, C):** os `.fx` não podem usar emissores de linha/feixe nem texturas de raio. No servidor, trocar `ELECTRIC_SPARK` e o som `LIGHTNING_BOLT_THUNDER` da `criticalOverload` atual (ver §7).

### `core_emissive`
O brilho vem do `glow_N.png` (`textures/celestial/`), desenhado numa passada `entityTranslucentEmissive` com **alfa = glow(f)** da tabela §3.1 (e as colunas de flicker/strobe de cada variante). Strobe: `glow = base + amp * (sin(2π·hz·t) > 0 ? 1 : 0)`, com `hz` subindo de 6 para 15 no Q6. Q7 é **step** direto para 1,0, sem interpolar.

### `shockwave_field` — câmera
Só no cliente, para o próprio jogador e quem estiver a ≤ 8 blocos (força cai com a distância):
- `ViewportEvent.ComputeCameraAngles`: tremor em f110, amplitude 0,6° (roll + pitch), decaimento `exp(−t/0,25 s)`.
- `ViewportEvent.ComputeFov`: +4% em f110, volta em 0,3 s.

---

## 6. Estrutura modular

### 6.1 Arquivo de dados — `assets/etherealms_races/anim/celestial_overload.json`
Uma base + 5 variantes por cima. Mexer numa variante não toca nas outras. Mexer em `fx` não toca em ossos.

```json
{
  "fps": 30, "length": 150,
  "phases": { "Q1":[0,15], "Q2":[15,30], "Q3":[30,45], "Q4":[45,63], "Q5":[63,82], "Q6":[82,102], "Q7":[102,110], "Q8":[110,126], "Q9":[126,150] },
  "server_hit_frame": 110,
  "base": {
    "body":  { "pelvisY": [[0,0],[15,-1],[82,-1.5],[106,-2],[118,-1],[135,-0.3],[150,0]],
               "pelvisZ": [[0,0],[106,0],[110,1.5,"step"],[118,1],[135,0.3],[150,0]],
               "torsoX":  [[0,0],[15,4],[30,-6],[45,8],[82,10],[102,12],[106,14],[110,-10,"step"],[118,-6],[135,2],[150,0]],
               "headX":   [[0,0],[15,-2],[30,3],[45,-4],[82,-5],[102,-6],[106,6],[110,-12,"step"],[118,-6],[135,1],[150,0]],
               "armX":    [[0,0],[15,-20],[30,-35],[45,-60],[82,-70],[102,-75],[106,-78],[110,-30,"step"],[118,-25],[135,-8],[150,0]],
               "armZ":    [[0,0],[15,10],[30,45],[45,8],[82,5],[102,4],[106,3],[110,70,"step"],[118,60],[135,15],[150,0]],
               "legZ":    [[0,0],[15,6],[82,7],[110,9],[118,8],[135,3],[150,0]] },
    "pump":  { "from": 45, "to": 63, "period": 6, "amp": 0.5 },
    "noise": { "from": 63, "to": 102, "hz": 15, "deg": 1.5, "px": 0.15 },
    "glow":  [[0,0.2],[15,0.3],[30,0.4],[45,0.55],[82,0.8],[102,1.0,"step"],[110,1.0],[118,0.35],[150,0.2]],
    "strobe":{ "from": 82, "to": 102, "hz": [6,15], "amp": 0.3 },
    "camera":{ "at": 110, "shakeDeg": 0.6, "decay": 0.25, "fov": 0.04, "radius": 8 }
  },
  "variants": {
    "2": { "name": "A_vapor",
      "bones": {
        "Asas_Mecanicas_D": { "ry": [[0,0],[18,25],[33,-5],[82,-8],[102,-10],[112,35],[126,12],[150,0]], "pump": true },
        "Asas_Mecanicas_E": { "mirror": "Asas_Mecanicas_D" },
        "Lamina{i}_D":      { "i": [0,4], "delay": 1, "rz": [[0,0],[18,6],[33,-2],[102,-4],[112,10],[126,3],[150,0]] },
        "Lamina{i}_E":      { "mirror": "Lamina{i}_D" },
        "Tabardo_Frente":   { "rx": [[0,0],[18,4],[33,-3],[102,-4],[112,-25],[126,8],[150,0]], "spring": true },
        "Nucleo_Pulso":     { "scale": [[0,1],[45,1.04],[82,1.1],[102,1.15,"step"],[110,1]] }
      },
      "fx": [
        { "id": "celestial/a_vapor_frestas",     "from": 15,  "to": 102, "at": [[3,19,4],[-3,19,4],[0,14,-3]] },
        { "id": "celestial/a_aneis_condensados", "from": 63,  "to": 110, "at": [[0,20.6,-5]] },
        { "id": "celestial/a_flash_nucleo",      "from": 102, "at": [[0,20.6,-5]] },
        { "id": "celestial/a_explosao_vapor",    "from": 110, "at": [[0,18,0]] },
        { "id": "celestial/a_poeira_pes",        "from": 110, "at": [[0,0,0]] },
        { "id": "celestial/a_vapor_residual",    "from": 126, "to": 150, "at": [[0,1,0]] }
      ] },
    "3": { "name": "B_magnetico", "bones": { "Espinho{i}": { "i": [0,2], "delay": 2, "y": [[0,0],[15,0.6],[30,1],[82,1.5],[110,-0.4,"step"],[126,0.2],[150,0]], "rz": [[0,0],[15,8],[30,14],[82,18],[102,20],[110,-15,"step"],[126,4],[150,0]] } }, "fx": [] },
    "4": { "name": "C_giroscopio", "spin": { "Aro_Giro": { "degPerFrame": [[0,0],[15,2],[45,6],[63,12],[102,12]], "lockAt": 102, "lockStep": 45 }, "Grampos_Giro": { "ratio": -0.5 }, "Halo_Giro": { "ratio": -0.5 } }, "fx": [] },
    "5": { "name": "D_enferrujado", "sub": ["D1","D2"], "spin": { "Engrenagem_Elmo": { "step": 2, "dir": 1 }, "Engrenagem_Ombro": { "step": 2, "dir": -1 }, "Engrenagem_Peito": { "step": 2, "dir": 1 }, "Roda_Joelho": { "step": 2, "dir": -1 } }, "fx": [] },
    "1": { "name": "E_exaustao", "spin": { "Engrenagem_Elmo_D": { "degPerSec": [[0,90],[30,180],[45,360],[63,720],[110,0]], "overshoot": -30 }, "Engrenagem_Elmo_E": { "mirror": "Engrenagem_Elmo_D" } }, "fx": [] }
  }
}
```
(As variantes B–E seguem o mesmo formato. Os valores completos estão nas tabelas da §4: é só copiar as colunas para `bones`/`fx`.)

Formato das chaves: `[quadro, valor]` interpola com *smoothstep*; `[quadro, valor, "step"]` salta sem interpolar (Q7/Q8). `pump: true` soma a bomba da base; `spring: true` faz a volta do Q9 com mola em vez de curva; `mirror` copia com X/Y/Z espelhados; `{i}` expande para cada índice com `delay` quadros de atraso.

### 6.2 Código (NeoForge 1.21.1) — o que criar

| Peça | Onde | Faz |
|---|---|---|
| `OverloadFxPacket(int entityId, byte sub)` | `network/` (molde: `RepairFxPacket`) | Servidor avisa todos que veem o jogador; `sub` = D1/D2 |
| `CelestialOverload` | `client/render/` | Estado por jogador (`t` em quadros, `sub`, ângulos acumulados); lê o JSON uma vez |
| `CelestialOverload.limbs(PlayerModel m, p, pt)` | chamado do `PlayerModelMixin` (igual `DragonMotion`) | Camada 1: corpo base |
| `CelestialOverload.pose(p, an, pt)` | `RaceLayer` linha ~519, ao lado de `CelestialRepair.pose` | Camada 1: ossos da armadura via `an.bone(...)` |
| `CelestialOverload.glow(p, pt)` | passada nova no `RaceLayer` | Camada 2 |
| `CelestialOverload.tick()` | tick do cliente | Camadas 3–4: dispara/encerra os `.fx` por quadro e faz o *fallback* vanilla |
| Câmera | `ViewportEvent.ComputeCameraAngles` / `ComputeFov` | Camada 4 |

Esqueleto do ponto de entrada (mesma convenção de `CelestialRepair.pose`):
```java
public static void pose(AbstractClientPlayer p, BbModel.Anim an, float pt) {
    S s = STATE.get(p.getId()); int model = RaceLayer.celestialModel(p);
    if (s == null || model == 0) return;
    float f = (s.ticks + pt) * 1.5F;                       // quadro a 30 fps
    Variant v = DATA.variant(model);                        // estilo 1..5 → A..E
    for (BoneTrack b : v.bones) {
        float[] k = b.sample(f, s);                         // rx, ry, rz, x, y, z, escala (já limitado por §2)
        an.bone(b.name, k[0], k[1], k[2], k[3], k[4], k[5], k[6]);
    }
    for (Spin sp : v.spins) an.bone(sp.name, sp.axis == 0 ? s.ang(sp) : 0F, 0F, sp.axis == 2 ? s.ang(sp) : 0F, 0F, 0F, 0F, 1F);
}
```

`BoneTrack.sample` aplica os limites da §2 com *clamp* (deslocamento ≤ 1,0/1,5 px, escala só em ossos `*_Pulso`/`Nucleo_Giro`). Assim, nenhum valor do JSON consegue "quebrar" a armadura.

---

## 7. Mudanças no servidor (`SkillEffects.criticalOverload`)

1. Enviar `OverloadFxPacket` no começo (o servidor sabe o estilo pelo `Customization.Data` do jogador; D1/D2 alterna por um contador no `SkillState`).
2. Dano, empurrão e efeitos em `later(73, ...)` (= f110), não mais em `later(15, ...)`.
3. Lentidão durante a carga: de 15 para **73 ticks** (o jogador fica ancorado, como no Q1).
4. Tirar as partículas do servidor (`ELECTRIC_SPARK`, `FLASH`, `END_ROD`, `LARGE_SMOKE`, `LAVA`). O visual passa a ser todo do cliente/Photon, que conhece a variante.
5. Sons: trocar `LIGHTNING_BOLT_THUNDER` (choca com "sem raios") por `GENERIC_EXPLODE` mais grave + `FIRE_EXTINGUISH` (vapor/fumaça) ou `BEACON_DEACTIVATE` (B/C magnéticos).
6. O superaquecimento (lento/fraco por 4 s) continua depois da descarga, como está.

---

## 8. Ordem sugerida de implementação

1. Decidir os 3 pontos da §0 (duração, lado das hastes da B).
2. `OverloadFxPacket` + `CelestialOverload` com **só o corpo base** (§3.1), em todas as armaduras.
3. Variante A completa (ossos + glow) para validar o formato do JSON.
4. B, C, D (D1/D2), E: só dados no JSON + os *spins* da C/D/E.
5. `.fx` no editor do Photon, uma variante por vez, com o *fallback* vanilla ao lado.
6. Ajuste do servidor (§7) e teste com 2 jogadores (quem vê de fora precisa ver a mesma animação).
