# Taberna da Demônia 1.6.0

Artefato gerado em `build/libs/nymora-events-1.6.0.jar`. Use a mesma versão no cliente e no servidor. O pacote não inclui GeckoLib, o serviço antigo, a tela antiga nem a automação de testes.

## Ambiente

Minecraft 1.21.1, NeoForge 21.1.266 e Temurin 21.0.13.1. O Gradle 8.14.3 não conseguiu conectar ao daemon. A compilação usou javac com o classpath local produzido pelo ModDevGradle e jar com as classes e os recursos. O cliente de desenvolvimento foi iniciado com os argumentos locais do NeoForge. O teste em jogo usou as classes compiladas e um controlador temporário de testes separado da distribuição.

## Testes executados

- PhysicalDuelTest passou em 3.000 partidas com 5.878 reabastecimentos. Foram exercitadas as seis cartas, as três dificuldades, a rejeição de ações duplicadas, o limite de 10, as informações secretas e os quadros de pega e soltura.
- DemonModelTest percorreu os 11 clipes em 486 quadros da cena presencial, além de 1.331 quadros do modelo original.
- TimelineTest, AtmosphereBudgetTest, AtmosphereStateTest, DemonAnimationTest, TavernMatchTest e TavernViewTest passaram. As simulações do sistema antigo não integram o total de partidas presenciais.
- No servidor integrado, o cliente com a mão esquerda venceu por 7 a 10 com shaders desligados. A partida com BSL 10.1.1 e Iris 1.8.14-beta.1 mais Sodium 0.8.13 terminou em derrota por 10 a 9 durante a integração. A contagem no entorno voltou a duas entidades após a partida em ambos os casos.
- O primeiro teste com Sodium 0.6.13 falhou por incompatibilidade com o Iris instalado. A troca para 0.8.13 ocorreu apenas na pasta de teste. O ambiente bloqueou a consulta de chaves públicas da Mojang, sem impedir o mundo local.

## Conferência final

Com BSL ativo, o cliente enviou as interações ao servidor integrado e terminou com 10/10 em quatro taças contra 7/10 em duas da Demônia. A área voltou a duas entidades. As 69 classes do JAR coincidiram byte a byte com as classes usadas nessa execução. A validação sem shaders e com a mão esquerda antecedeu os ajustes finais de cartas e da posição do braço.

SHA-256 do JAR — 45C24C45A84C4B65948F87E542EB826891F74C3A26AA0179F441903D7673A025

[Visão da mesa](art/previews-1.6.0/mesa.png) · [Oferta](art/previews-1.6.0/oferta.png) · [Gole](art/previews-1.6.0/gole.png) · [Terceira pessoa](art/previews-1.6.0/terceira.png) · [Mão esquerda](art/previews-1.6.0/esquerda.png)

## Limites

As partidas foram automatizadas. A seleção dos alvos foi feita por entidade, sem apontar o mouse manualmente. Não houve duas conexões simultâneas, teste em servidor dedicado, teste de todas as formas de abandono ou verificação visual da Lua de Sangue. A mesa e as cadeiras são elementos do renderer, sem colisão própria. A Demônia usa um aldeão persistente sem IA como entidade base. Os gestos de carta usam a movimentação da carta e expressões do rig existente. Não há um clipe exclusivo de dedos segurando a carta.
