# Habilidades (v81)

Z = **DANO**, X = **UTILIDADE**. Ids e ícones não mudaram. Os números ficam no código de cada método em `race/SkillEffects.java`.
**Não alteradas:** Oni (`ground_smash`, `oni_mask`) e o `pounce` do Felino. **Draconato** (`dragon_breath`, `scale_armor`): mesmos efeitos de jogo, agora com animação (Sopro de Fogo: dano em 3 pulsos durante o sopro; Armadura de Escamas: escamas 3D crescendo uma a uma) — ver `docs/RACAS.md`.

> As recargas em `Skills.java` continuam **ignoradas** (sem recarga), como estava. Como várias habilidades agora duram vários segundos, apertar de novo reinicia/empilha o efeito. Se for religar as recargas, os valores de `Skills.add(...)` já existem.

| Raça | Habilidade | O que faz agora |
|---|---|---|
| Elfo | Bênção da Floresta | em qualquer lugar: cura 1 de vida/s em você e aliados a 6 blocos; Flechas Astrais +25%; folhas somem ao correr; na floresta uma fadinha solta magias (1 de dano a cada 1,5 s) nos hostis e em quem você bate/te bate (config `forest_blessing`: `fairy_damage`, `fairy_interval_ticks`); sem recarga por ora. |
| Elfo | Flechas Astrais | 5 flechas orbitam por 15 s e disparam sozinhas em inimigos próximos (4 de dano; mirando e apertando X escolhe o alvo até 48 blocos, caindo até 50%; +20% em floresta). |
| Humano | Golpe Heróico | Avanço + golpe + 2º golpe 0,4 s depois. Finalizador (<35% do alvo) +6; Coragem (você <50%) +30% e cura 3. |
| Humano | Segundo Fôlego | Tira efeitos negativos, cura 2–6 corações (mais se estiver ferido), Absorção e Velocidade II 5 s. |
| Kitsune | Fogo-Fátuo | 3 chamas teleguiadas nos inimigos mais próximos; +50% em alvo já queimando. |
| Kitsune | Ilusão | Invisível 7 s, miragem que atrai monstros, 1º golpe = emboscada (+2 corações). |
| Fada | Pó de Fada | Nuvem 4 blocos à frente por 4 s: explode, revela e depois fere/enfraquece/atrasa. |
| Fada | Voo Ágil | Salto + 5 batidas de asa para a frente (agache para pousar); aliados ganham queda suave. |
| Orc | Golpe Brutal | Arco à frente (+dano por inimigo extra, cura por inimigo) + meia-volta 360°. |
| Orc | Grito de Guerra | Aliados: Força/Resistência/Absorção 12 s (você Força II). Inimigos: fraqueza, empurrão, provocação. |
| Felino | Olhos Noturnos | Visão noturna 2 min (como antes) + Velocidade I; Força I no escuro; tudo em 22 blocos brilha 8 s. |
| Slime | Gosma | Gruda e atrasa; ~1 s depois explode em gotículas (dano, lentidão, lança para cima) e você reabsorve vida. |
| Slime | Quicar | Até 3 quicadas sem dano de queda; cada pouso solta onda de gosma. |
| Unicórnio | Investida do Chifre | Corre 0,7 s com Resistência II jogando inimigos para o alto; +4 se correu 5+ blocos; para na parede. |
| Unicórnio | Luz Curativa | Cura 2,5 corações em 9 blocos, limpa efeitos negativos, Regeneração; o mais ferido recebe o dobro. |
| Celestial | Radiância | 3 pulsos crescentes (4,5/6/7,5). Mortos-vivos: dobro + fogo. Último pulso cega e empurra. |
| Celestial | Ascensão | Você e aliados sobem e descem suave com Regeneração; ao pousar, onda sagrada. |
| Vampiro | Drenar Sangue | 3 sucções (alcance 9), cura 80% do dano, mais forte em alvo <50%; excesso vira Absorção. |
| Vampiro | Forma de Morcego | 6 s invisível, muito rápido, visão noturna, monstros perdem o alvo; golpes roubam vida. |
| Tritão | Maré | Onda de 12 blocos: dano (+na água/chuva), apaga fogo, empurra e atrasa. |
| Tritão | Fôlego Aquático | 1 min de respiração/Graça do Golfinho/condutor; guelras úmidas (sem sufocar em terra 45 s); aliados respiram; cura na água. |
| Nagá | Investida Venenosa | Bote terrestre de até 3,25 blocos, mordida e recuo. Veneno + fraqueza, respinga em volta. Alvo já envenenado: +4 de dano e veneno mais forte. |
| Nagá | Pele Serpentina | Limpa efeitos, Resistência II + Regeneração II 6 s, esmaga inimigos colados, envenena quem bater em você. |
| Sátiro | Chifrada | Avanço (mais forte correndo) + atordoamento; se bater na parede, +4 e fica preso. |
| Sátiro | Flauta de Pã | Melodia de 5 s: cura/velocidade aos aliados, lentidão aos inimigos; acorde final com Pulo/Pressa e empurrão. |
| Demônio | Correntes do Inferno | Prende o inimigo na mira (10 blocos) por 3,5 s, 3 de dano, recarga 22 s. Lógica em `race/HellChains.java`, visual em `client/render/HellChainsRenderer.java`. |
| Demônio | Pacto Sombrio | Paga 2 corações: Força II, Velocidade, Resist. ao fogo e 25% de roubo de vida por 10 s; depois Fraqueza e Lentidão. |
| Anão | Golpe de Forja | Tira Resistência/Absorção do alvo, incendeia, atordoa; +4 se já queimava; fagulhas em volta. |
| Anão | Pele de Pedra | 8 s: Resistência II, Absorção, imune a empurrão, devolve 1,5 coração a quem bater de perto. |

## Onde mexer
- `SkillEffects.java`: um método por habilidade (`forestBlessing`, `astralArrows`, ...), com as ferramentas no começo do bloco novo (`around`, `repeat`, `loop`, `cleanse`...).
- `SkillEffects.modifyDamage(...)` (chamado em `RacePowers.damage`): Marca, Emboscada, roubo de vida, veneno e espinhos.
- `SkillEffects.hydrated(...)` (usado em `RacePowers`, Tritão): Fôlego Aquático.
- Textos: `lang/pt_br.json` e `lang/en_us.json` (`etherealms.skill.<id>.desc`).
# Habilidades das raças — Nymora (atualizado 29/12/2026)

Cada raça tem 2 habilidades: **Z = DANO** e **X = UTILIDADE**.
Fonte: `race/Skills.java` (qual habilidade é de qual raça), `race/SkillEffects.java` (o efeito) e `lang/pt_br.json` (nome e texto).

> **Recargas:** hoje quase todas estão **desligadas**. Têm recarga de verdade: Fogo-Fátuo da Kitsune (30 s), Correntes do Inferno do Demônio (22 s) e a Cristalização do Draconato (config `cooldown_seconds`).
> A Evasão Espectral da Kitsune está em **modo de teste** (`PhantomReflex.TEST_MODE = true`): dura para sempre e não gasta cargas.

---

## Elfo
- **Z — Bênção da Floresta** (`forest_blessing`): em qualquer lugar cura 1 de vida/s em você e nos aliados a até 6 blocos. Flechas Astrais ficam +25% mais fortes. Folhas giram em você (somem quando você corre). Na floresta aparece uma fadinha que solta pequenas magias nos hostis e em quem você bate ou te bate.
- **X — Flechas Astrais** (`astral_arrows`): 5 flechas orbitam você por 15 s e disparam sozinhas nos inimigos próximos. Mire e aperte X para escolher o alvo (até 48 blocos, com menos dano).

## Humano
- **Z — Granada de Redstone** (`heroic_strike`): arremessa uma granada que explode ao bater em algo (ou em 1,5 s). A explosão elétrica fere, empurra e atrasa quem está perto. Não quebra blocos.
- **X — Gancho Mecânico** (`second_wind`): dispara um cabo até 24 blocos. Se prender numa superfície, o cabo te puxa até lá, sem dano de queda. Agache para soltar.

## Kitsune
- **Z — Fogo-Fátuo** (`ninefold_rupture`): Z concentra (1,2 s) e acende nove chamas espirituais nas pontas das caudas, que ficam armadas por até 20 s. Z de novo dispara as chamas em leque: uma explosão espiritual de 8 de dano, raio 4, com empurrão. Alcance 10. Recarga 30 s.
- **X — Evasão Espectral** (`phantom_reflex`): por 5 s uma mini Kitsune te protege. Esquiva até 2 ataques sem levar dano e reaparece atrás do atacante.

## Draconato
- **Z — Sopro de Dragão** (`dragon_breath`): inspira, acumula fogo no peito e sopra chamas em cone à frente (3 pulsos de dano e fogo).
- **X — Cristalização** (`scale_armor`): cristais crescem sobre o corpo e a armadura, somam proteção de nível ferro e se quebram por região.

## Fada
- **Z — Pó de Fada** (`pixie_dust`): nuvem mágica 4 blocos à frente por 4 s. Enfraquece, revela (brilho) e atrasa os inimigos dentro dela, ferindo um pouco.
- **X — Casulo Feérico** (`flutter`): envolve o aliado na mira (ou você) numa flor de lótus por 5 s com Resistência III, Regeneração II e Absorção. Dentro da flor fica preso: não anda, não pula, não ataca e não usa habilidades.

## Oni
- **Z — Esmagar** (`ground_smash`): golpe de kanabô no chão que fere e empurra os inimigos ao redor.
- **X — Máscara Oni** (`oni_mask`): veste a máscara, solta um grito e ganha Força II, Velocidade I e Resistência I por 3 minutos.

## Orc
- **Z — Arremesso Brutal** (`cleave`): agarra a criatura à frente, levanta acima da cabeça e arremessa para onde você mira. Ao bater no chão ou na parede, leva mais dano.
- **X — Postura Inabalável** (`war_cry`): finca os pés no chão e, por 8 s, não é empurrado por golpes e recebe 30% menos dano.

## Felino
- **Z — Garras Cruzadas** (`pounce`): passo rápido à frente e dois cortes seguidos com as garras, direita e esquerda, em quem estiver na frente.
- **X — Reflexo Acrobático** (`night_eyes`): esquiva lateral rápida para longe do inimigo mais perto. No meio do salto nenhum golpe acerta; depois ganha Velocidade por 2 s.

## Slime
- **Z — Degeneração** (`split`): gosma que gruda e atrasa o alvo; 1 s depois explode em gotículas, ferindo e lançando quem está perto.
- **X — Imitação** (`imitacao`): mate uma criatura e aperte X em até 5 s para salvar a forma dela (só 1 forma; salvar outra apaga a anterior). Depois, X transforma você nela por até 30 s, só na aparência, sem copiar poderes. X de novo volta ao normal.

## Unicórnio
- **Z — Investida do Chifre** (`horn_charge`): corre de cabeça baixa por 0,7 s com Resistência, jogando para o alto quem atravessar.
- **X — Luz Curativa** (`healing_light`): cura aliados num raio de 9 blocos e remove efeitos negativos. O mais ferido recebe cura em dobro.

## Celestial
- **Z — Sobrecarga Crítica** (`radiance`): segure Z para carregar o núcleo por até 5 s. Quanto mais segura, mais forte (dano 8 → 24, raio 4,5 → 8 blocos), mas consome sua vida até meio coração. Solte para descarregar ao redor: fere, empurra e atordoa. Não fere você e não quebra blocos. Depois superaquece: lento e fraco por 4 s. Animação diferente para cada armadura (ver `docs/CELESTIAL_SOBRECARGA_ANIMACAO.md`).
- **X — Autorreparação** (`ascend`): os mecanismos restauram sua estrutura metálica aos poucos: recupera 8 corações em 8 s. Levar dano deixa o reparo mais lento.

## Vampiro
- **Z — Drenar Sangue** (`blood_drain`): suga o alvo 3 vezes seguidas, enfraquece e te cura. O excesso de cura vira Absorção.
- **X — Forma de Morcego** (`bat_form`): vira morcego por 6 s: invisível, muito rápido, queda suave. Seus golpes roubam vida.

## Tritão
- **Z — Tridente de Água** (`tidal_wave`): a água em volta se junta na sua mão e vira um tridente; mire e clique com o botão esquerdo para arremessar em linha reta. Atravessa todas as criaturas no caminho (mais dano se estiverem molhadas). Precisa de água: estar nela, na chuva, a até 3 blocos dela ou ter no inventário (balde, garrafa d'água, peixe no balde, esponja molhada).
- **X — Corrente Favorável** (`aqua_breath`): dentro da água, uma correnteza te lança rápido na direção da mira e dá Graça do Golfinho por 8 s. Fora da água não funciona.

## Nagá
- **Z — Bote Venenoso** (`venom_spit`): avança até a criatura na mira e morde, injetando veneno forte por 6 s.
- **X — Deslizamento** (`coil`): desliza rente ao chão bem rápido para a frente (~9 blocos). Quem estiver no caminho é empurrado de lado e fica lento.

## Sátiro
- **Z — Chifrada** (`headbutt`): avança com os chifres e atordoa o alvo. Se ele bater numa parede ao ser empurrado, leva dano extra.
- **X — Canção da Montanha** (`pan_flute`): toca por 5 s a melodia escolhida para os aliados perto: Cura, Mobilidade (velocidade e salto) ou Proteção (resistência e absorção). Agachado + X troca a melodia.

## Demônio
- **Z — Correntes do Inferno** (`hell_chains`): correntes saem do chão e prendem o inimigo na mira (até 10 blocos) por 3,5 s. Pouco dano. Recarga 22 s.
- **X — Portal Profano** (`unholy_portal`): desenha um círculo ritualístico e invoca um diabrete que luta ao seu lado por 30 s.

## Anão
- **Z — Quebra-Montanhas** (`forge_strike`): golpe pesado no chão que solta uma onda de impacto em 3 anéis (até 6 blocos): fere, joga para cima e atrasa. Não quebra blocos.
- **X — Forja Portátil** (`stone_skin`): uma bigorna temporária aparece por 3 s; três marteladas restauram parte da durabilidade da armadura e dos itens nas mãos, seus e dos aliados perto.

---

## Habilidades antigas (no código, mas sem tecla)
Golpe Heróico e Segundo Fôlego (Humano), Fogo-Fátuo teleguiado `foxfire` (Kitsune), golpe largo `cleave` (Orc), bote `pounce` e Olhos Noturnos (Felino), Quicar `bounce` (Slime). Continuam em `SkillEffects.java` caso queira religar.

## Onde mexer
- `race/Skills.java`: qual habilidade vai em qual raça e as recargas.
- `race/SkillEffects.java`: o efeito (o `switch` em `cast` liga cada id ao método: `redstoneGrenade`, `grapplingHook`, `brutalThrow`...).
- Arquivos próprios: `NinefoldRupture.java`, `PhantomReflex.java`, `HellChains.java`, `Mimicry.java`, `Crystals.java`.
- Textos: `lang/pt_br.json` e `lang/en_us.json` (`etherealms.skill.<id>` e `.desc`).
