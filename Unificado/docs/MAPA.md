# Mapa (mod Raças): "quero mudar X → onde mexer"

Use **Ctrl+F**. `JAVA` = `src/main/java/etherealms/races/` · `LANG` = `src/main/resources/assets/etherealms_races/lang/` (edite `pt_br.json` e `en_us.json` iguais). Cores são `0xAARRGGBB`.

## 1. Tela de criação — `JAVA/client/screen/RealmCreateScreen.java`
Os valores mais mexidos ficam no topo, depois de `// ===== AJUSTE AQUI`.

| Quero mudar | Procure por |
|---|---|
| Fundo mais/menos escuro | `BG` (`EE` = bem escuro, `A0` = vê mais o desfoque) |
| Força do desfoque | não é no código: Opções > Vídeo > Efeito de desfoque do menu |
| Partículas (quantidade / cores) | `PARTICLES` (0 = sem) · `PARTICLE_COLORS` · função `drawParticles` |
| Cores de painéis, bordas, destaque, texto | `PANEL_TOP` `PANEL_BOT` `PANEL` `LINE` `SEL` `ROW_SEL` `ACCENT` `TXT` `SUB` `ERR` |
| Verde/vermelho de vantagem/desvantagem | `PRO` · `CON` |
| Margem, altura das linhas, abas | `M` · `ROW_H` · `GAP` · `TOP` · `TAB_Y` · `TAB_H` |
| Tamanho dos 2 quadrados da direita | `SQ2` |
| Largura da lista (esq.) / painel (dir.) | funções `listW()` · `loreW()` |
| Posição do nome / assinatura / Confirmar | `nameY()` · `padY()` · `okY()` · `sqY()` |
| Tamanho do boneco / giro com o mouse | `PLAYER_SCALE` · `TURN_SPEED` |
| Cabeça 3D (tamanho, giro, balanço) | `HEAD_SIZE` `HEAD_HOVER` `HEAD_SPIN` `HEAD_BOB` |
| Animação do clique na cabeça | `drawHead` · duração `ANIM` (ticks; 20 = 1 s) · área clicável `onHead` |
| Ícones das profissões | `JOB_ICONS` (mesma ordem de `Profile.JOBS`) |
| Ícones dos 2 quadrados (Bônus / Personalizar) | `ICON_BONUS` · `ICON_CUSTOM` |
| Troca dos ícones das abas | `iconTick % 25` (velocidade) · `tabIcon` (tamanho `0.75F`) |
| O que o clique nos quadrados faz | `onBonusClick` · `onCustomizeClick` |
| Painel Vantagens/Desvantagens | `drawBonus` · `bonusSection` (faixas e marcadores) |
| Painel da profissão ("O que faz / Combina com") | `drawJobInfo` |
| Círculo cromático + brilho + Hex (aba 3) | `drawWheel` · `drawValueBar` · `pickAt` · `applyColor` · `hexBox` · raio em `page3` (`Mth.clamp(avail / 2, 14, 32)`) |
| Quando o modelo da raça aparece | `avatar` (`modSkin && raceDone`) |
| Botões de categoria + Fem/Masc | `drawCategories` · `catY()` · `gY()` |
| Área de assinatura + lupa | `drawPad` · `padX/padY/padW/padH` |
| O que é enviado ao confirmar | `submit()` |

## 3. Dados e regras
| Quero mudar | Onde |
|---|---|
| Paletas rápidas de pele/cabelo/olhos | `data/Customization.java` → `SKIN` `HAIR` `EYES` |
| Nº de rabos permitidos | `Customization.TAILS` (e `valid()`) |
| Novo campo de aparência | `Customization.Data`: campo + `CODEC` + `STREAM_CODEC` + `valid()` (+ `withRace`, `RaceLayer`, `data()` na tela) |
| Profissões | `data/Profile.java` → `JOBS` + `JOB_ICONS` na tela + 4 chaves no lang (veja abaixo) |
| Limites de nome/idade/biografia/rank | `Profile.NAME_MAX` `AGE_DEFAULT` `BIO_MAX` `RANK_DEFAULT` |
| Opções de personalização de cada raça | `race/RaceTraits.java` → `CATS` · `NO_GENDER` |
| Lista de raças | `race/Races.java` → `ALL` |
| Vantagens/desvantagens | `race/traits/` (veja `docs/RACAS_BONUS.md`) |
| Comandos | `race/RaceCommands.java` |

## 4. Textos (lang)
| Chave | Para quê |
|---|---|
| `etherealms.race.<id>` / `.desc` | nome e história da raça |
| `etherealms.pro.<id>` / `.con.<id>` / `.neu.<id>` | vantagens / desvantagens / neutro (itens separados por `\|`) |
| `etherealms.cat.<raça>.<cat>` · `etherealms.opt.<raça>.<cat>.<n>` | nomes das opções por raça (sem eles vale o geral `etherealms.opt.<cat>.<n>`) |
| `etherealms.jobname.<id>` · `etherealms.job.<id>.desc` · `etherealms.jobdo.<id>` · `etherealms.jobfit.<id>` | profissão: nome, descrição, "o que faz", "combina com" |

## 5. Modelos 3D
Pasta `modelos_bbmodel/<raça>/` + regras de nomes em [`../modelos_bbmodel/LEIA-ME.md`](../modelos_bbmodel/LEIA-ME.md).
Código: `client/render/BbModel` (leitura e desenho), `RaceModels` (achar/carregar, cabeça 3D), `RaceLayer` (no jogo).
Balanço do rabo: `BbModel.node` → `A_TAIL` (`350.0` velocidade, `0.35F` amplitude).



## Sistema de modelos (renderização)
| Quero mudar... | Onde |
|---|---|
| Como o .bbmodel é lido (UV, texturas, grupos, avisos) | `JAVA/client/render/BbModel.java` → `load`, `cube` |
| Nome do grupo → head/braço/perna (`roleOf`), regras de cor (`rule`) | `BbModel.java` → `Tag` |
| Pose copiada do jogador (agachar, nadar...) | `BbModel.java` → `Anim.of` / `Anim.apply` · chamada em `RaceLayer.render` |
| De onde os arquivos são lidos, F3+T, relatório | `JAVA/client/render/RaceModels.java` → `scan`, `folders`, `reload`, `report` |
| Comandos `/racas_modelos`, `/racas_recarregar` | `JAVA/client/ClientCommands.java` |
