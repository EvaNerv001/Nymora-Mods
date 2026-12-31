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
