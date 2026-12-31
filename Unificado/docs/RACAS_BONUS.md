# Vantagens e desvantagens por raça

Implementadas em `src/main/java/etherealms/races/race/traits/` (um arquivo por raça; `Traits.java` é o núcleo). Os textos abaixo são os mesmos do jogo.

Condições gerais:
- Frio: bioma/altitude em que neva (sem fonte de luz forte perto) ou neve fofa.
- Calor: Nether, bioma com temperatura 1,5+ ou lava.
- Escuro: nível de luz abaixo de 7.
- Dano físico: golpes, projéteis, explosões e queda.
- Estado (sede, energia, hidratação) é salvo ao desconectar e zera na morte ou ao trocar de raça.

## Elfo (`elf`)

**Vantagens**
- Harmonia Silvestre: em ambiente florestal (bioma + árvores naturais), +20% de dano com arcos e Flechas Astrais
- Percepção Natural: vê brilho em colheitas e plantas úteis

**Desvantagens**
- Dependência Natural: em lugar sem verde, -15% de magia e sem percepção
- Fragilidade Física: +12% de dano físico

## Humano (`human`)

**Vantagens**
- Conhecimento Tecnológico: 20% de ganhar +1 mecanismo ao fabricar
- Versatilidade: +10% de experiência

**Desvantagens**
- Sem Especialização: nenhum bônus de ambiente ou de raça especializada
- Dependência de Equipamentos: sem armadura +10% de dano; mão vazia bate e minera pior

## Kitsune (`kitsune`)

**Vantagens**
- Herança Espiritual: +15% de dano mágico e de habilidades
- Instinto Sobrenatural: sente mortos-vivos, bruxas e endermen a 20 blocos

**Desvantagens**
- Legado Incompleto: após uma habilidade, o poder se esgota (-10%) por 20 s
- Constituição Delicada: +12% de dano físico

## Draconato (`draconian`)

**Vantagens**
- Sangue Vulcânico: -60% de dano de fogo e queima menos tempo
- Constituição Dracônica: -25% em impactos, -8% em dano físico

**Desvantagens**
- Sensibilidade ao Frio: no frio, mais lento, bate menos e congela pior
- Estrutura Imponente: -15% de velocidade em lugares apertados

## Fada (`fairy`)

**Vantagens**
- Asas Naturais: plana ao cair (agache para cair normal)
- Sensibilidade Mágica: vê fontes de magia próximas

**Desvantagens**
- Consumo Mágico: cada habilidade gasta fome
- Fragilidade Física: +20% de dano físico

## Oni (`oni`)

**Vantagens**
- Força Oni: +15% corpo a corpo e mais empurrão
- Presença Intimidante: monstros menores perto ficam fracos e lentos

**Desvantagens**
- Desconfiança Social: aldeões cobram +25%
- Mobilidade Pesada: -6% de velocidade

## Orc (`orc`)

**Vantagens**
- Força Muscular: +10% corpo a corpo e +20% de mineração
- Estrutura Robusta: resiste a empurrões e explosões

**Desvantagens**
- Agilidade Reduzida: -8% de velocidade
- Metabolismo Exigente: esforço gasta mais fome

## Felino (`feline`)

**Vantagens**
- Conhecimento Agrícola: 50% de colheita extra; não pisa a plantação
- Agilidade Felina: mais rápido, salta mais e cai melhor

**Desvantagens**
- Constituição Leve: é empurrado mais longe
- Dependência de Alimentação: a fome cai mais rápido

## Slime (`slime`)

**Vantagens**
- Corpo Maleável: -70% de dano de queda e metade de impactos
- Elasticidade: salta bem mais alto

**Desvantagens**
- Vulnerabilidade ao Calor: +50% de fogo; lento no calor
- Equipamentos: armadura 30% menos eficiente

## Unicórnio (`unicorn`)

**Vantagens**
- Afinidade Arcana: +20% de dano mágico e de habilidades
- Conhecimento Erudito: encantar custa 1 nível a menos

**Desvantagens**
- Constituição Delicada: +12% de dano físico
- Dependência Arcana: 3 habilidades em 30 s causam exaustão

## Celestial (`celestial`)

**Vantagens**
- Estrutura Metálica: +4 de armadura
- Contaminantes: imune a veneno e fome
- Metabolismo Artificial: não come; a barra de fome é energia

**Desvantagens**
- Núcleo Instável: dano mágico desliga a armadura própria por 8 s
- Manutenção: recarregue no sol, perto de bloco de redstone ou agachado usando pó no ar

## Tritão (`merling`)

**Vantagens**
- Adaptação Aquática: respira e nada melhor
- Visão Submarina: enxerga debaixo d'água
- Conhecimento Marinho: pesca extra e sente criaturas aquáticas

**Desvantagens**
- Dependência Aquática: 5 e 10 min seco causam penalidades
- Adaptação Terrestre: -6% de velocidade em terra

## Nagá (`naga`)

**Vantagens**
- Sentidos Serpentinos: sente quem se move a 14 blocos
- Escamas Naturais: +3 de armadura
- Adaptação Corporal: sobe 1 bloco deslizando e nada mais rápido

**Desvantagens**
- Sensibilidade ao Frio: bem mais lento no frio
- Movimentação: lento em gelo, neve e areia das almas

## Sátiro (`satyr`)

**Vantagens**
- Resistência ao Frio: não congela
- Passos Montanheses: em rocha ou montanha, sobe e corre melhor
- Altitude: acima de Y 120 salta mais e regenera

**Desvantagens**
- Sensibilidade ao Calor: lento e com mais fome no calor
- Regiões Áridas: minera 15% mais devagar

## Demônio (`demon`)

**Vantagens**
- Afinidade Profana: +15% em habilidades; invocação +25%
- Resistência Infernal: -50% de fogo e imune a wither
- Presença: criaturas do Nether não atacam primeiro

**Desvantagens**
- Instabilidade: dano mágico causa fraqueza
- Rejeição Social: aldeões cobram +35% e animais fogem

## Anão (`dwarf`)

**Vantagens**
- Resistência Ancestral: efeitos no corpo duram metade
- Centro de Gravidade: quase não é empurrado
- Espaços Baixos: mais rápido sob teto baixo

**Desvantagens**
- Baixa Estatura: alcance menor
- Passos Curtos: -8% de velocidade
- Maldição: leite não remove efeitos ruins

## Adaptações em relação à proposta
- Humano / Sem Especialização: é a ausência de bônus especializados (não há efeito próprio).
- Draconato / Estrutura Imponente: a colisão não muda; há lentidão em lugares apertados.
- Anão / Espaços Baixos: a colisão não muda; há mais velocidade sob teto baixo.
- Fada, Unicórnio, Kitsune: não existe barra de energia mágica nem recarga ativa; o custo é fome, exaustão ou perda temporária de bônus.
- Celestial: a barra de fome representa a energia do núcleo.
- Vampiro: sem vantagens e desvantagens (removidas a pedido).
- Reações sociais: valem para aldeões (preços) e algumas criaturas, não para NPCs de outros mods.
