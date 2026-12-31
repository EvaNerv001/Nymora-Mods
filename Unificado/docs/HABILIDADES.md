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
