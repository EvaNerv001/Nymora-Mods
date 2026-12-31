# Sistema de raças

Tudo é do próprio mod (sem Origins). A ficha de design de cada raça está em [`RACAS_BONUS.md`](RACAS_BONUS.md).

## Como os dados são guardados (`data/ModData.java`)
Todos salvos com o jogador, mantidos na morte (`copyOnDeath`) e sincronizados com o cliente.
| Dado | Conteúdo |
|---|---|
| `CUSTOM` (`Customization.Data`) | **raça** + aparência. **Raça vazia = personagem não criado.** |
| `PROFILE` (`Profile`) | nome, idade, profissão, biografia, rank |
| `SIGNATURE` | assinatura em Base64 (~4 KB) |
| `CARD` (`CardExtra`) | título, guilda, dinheiro, profissão, classe (o jogador escreve) |

## Adicionar uma raça nova
1. `race/Races.java` → nova linha em `ALL`: `new Race("dwarf", Items.IRON_PICKAXE)` (id em minúsculas; a ordem é a da lista na tela).
2. Lang (`pt_br.json` **e** `en_us.json`): `etherealms.race.dwarf` (nome) e `etherealms.race.dwarf.desc` (história).
3. Opcional — painel de vantagens: `etherealms.pro.dwarf` / `.con.dwarf` / `.neu.dwarf` (itens separados por `|`). Sem isso mostra "Em breve".
4. Opcional — opções de personalização: `race/RaceTraits.java` (`CATS`) e nomes `etherealms.cat.dwarf.*` / `etherealms.opt.dwarf.*`. Sem entrada em `CATS` a raça usa o padrão (cabelo, estilo, pele, olhos).
5. Opcional — vantagens/desvantagens: nova classe em `race/traits/` + linha em `Traits.BY_RACE`.
6. Opcional — modelo 3D: `modelos_bbmodel/dwarf/dwarf.bbmodel`.

> O servidor só aceita raças que estão em `Races.ALL` (`Races.known`).

## Adicionar uma vantagem ou desvantagem
Cada raça tem sua classe em `race/traits/` (interface `RacePassive`). Atributos: `Traits.add/mul` (temporários). Estado salvo: chaves `nym_*`. Lista completa em `RACAS_BONUS.md`.

## Comandos
- `/raca resetar <jogador>` (nível 2): apaga o personagem; a tela de criação abre de novo.
- `/raca definir <jogador> <raça>` (nível 2): troca só a raça (mantém aparência, nome e profissão).
- `/cartao`: devolve o Cartão de ID (se o jogador já criou o personagem).

## Vantagens e desvantagens
Ver `RACAS_BONUS.md`.

## Draconato: habilidades com animação
- **Z Sopro de Fogo** (`SkillEffects.dragonBreath`): `BreathFxPacket` → `BreathState` (linha do tempo) → pose `DragonMotion.breath` (3ª pessoa, via `RaceLayer.applyPounce`), `DragonBreathFirstPerson` (1ª pessoa), `DragonFxRenderer` (partículas, sons, câmera). Dano em 3 pulsos a partir de 1,4 s (`BREATH_WINDUP`).
- **X Armadura de Escamas** (`SkillEffects.scaleArmor`): `ScaleFxPacket` → `ScaleState` → escamas 3D saindo da pele (modelo `Draconian_Skill_Animations.bbmodel`, animação `dragon_scales`), crescendo escama por escama (mãos → braços → bochechas); 1ª e 3ª pessoa. Quem passa a ver o jogador depois recebe a armadura já formada (`PlayerEvent.StartTracking`).
