# Nymora Events 1.6.0 — Minecraft 1.21.1 / NeoForge 21.1.266
Projeto fonte. Requer JDK 21 e acesso à internet no primeiro build. O wrapper foi incorporado do MDK enviado. O NeoForge está fixado exatamente em 21.1.266 (gradle.properties e dependência do mod).
No Windows, em uma pasta extraída, abra COMPILAR_MOD.bat (usa o Gradle Wrapper incluído, baixa Gradle 8.14.3 oficial e verifica SHA-256; não altera sua pasta .minecraft). Se a execução de PowerShell estiver bloqueada, use IntelliJ → projeto Gradle → tarefa build ou execute gradlew.bat build (Windows) ou ./gradlew build (Linux) no terminal.
JAR esperado: build/libs/nymora-events-1.6.0.jar. Instale nos clientes e servidor, substituindo versões anteriores do mesmo mod. Os clientes e o servidor devem usar a mesma versão.

## Atmosfera
A configuração local é criada em config/nymora_events-client.toml.
detail = 0 (desliga), 1 (Fast, padrão), 2 (Balanced), 3 (Cinematic).
groundMist (desligado por padrão), ash e spores são toggles independentes. O menu Mods > Nymora Events > Config permite controlar também mistScale (0.4–1.4), ambientSound e ambientVolume. O cliente mede nove posições de bioma carregadas por segundo, interpolando o valor em cerca de dois segundos; nenhuma consulta carrega chunks. O shader continua com a bruma original se Iris não disponibilizar a ponte. Sons curtos originais são produzidos localmente, sem loops nem pacotes por tick.
O mod cria partículas locais com sprites personalizados, ancoradas no mundo após o nascimento e dissipação suave; não move uma camada de fog com a câmera. A neblina de larga escala continua no shader. Não há geração de chunks, chamadas de rede por partícula ou novas entidades. Partículas minimizadas no Minecraft desativam a emissão. Em dimensões customizadas com skylight, aplica bruma em biomas com tags de floresta; outras ficam sem efeitos locais por padrão.

## Lua de Sangue
Comandos OP 2:
- /luadesangue iniciar 120 — eclipse de 20 s, totalidade 120 s e dissipação de 15 s.
- /luadesangue iniciar_noite 120 — também ajusta Overworld para meia-noite.
- /luadesangue parar — saída gradual de 15 s.
- /luadesangue status
Prefixo alternativo: /nymoraevent luadesangue ...
Sem efeitos de gameplay. Estado reinicia com o servidor. O shader deve estar no modo Evento do servidor (padrão).
A Lua de Sangue colore a atmosfera conforme o shader; Nether e End recebem apenas os ajustes atmosféricos existentes, sem criar uma lua artificial. A bruma e cinzas locais acompanham o evento.
A integração de uniforms usa o Mixin opcional da versão original, compatibilidade de execução em Iris 1.8.4 pendente. Caso o hook não funcione, os efeitos locais do mod continuam, mas o evento não aciona a transformação GLSL.

## Taberna da Demônia

Posicione-se onde a Demônia vai ficar e olhe na direção do assento do jogador. Deixe três blocos livres à frente e espaço para a cadeira. A mesa é visual e acompanha o modelo.

| Comando | Uso |
|---|---|
| /taberna criar [altura] | Posiciona a Demônia com a mesa e duas cadeiras. A altura padrão é 1 bloco. |
| /taberna configurar [altura] | Reorienta a mesa próxima conforme a direção do administrador. Aceita de 0.5 a 1.6. |
| /taberna dificuldade facil | Também aceita normal e dificil. |
| /taberna remover | Remove a Demônia próxima se estiver livre. |
| /taberna camera | Centraliza a visão durante a partida. |
| /taberna sair | Encerra o duelo. Shift também desmonta. |

Os quatro primeiros comandos exigem nível de permissão 2. Use o botão direito na Demônia para sentar. Clique numa taça para selecionar, depois nela para beber ou na Demônia para oferecer. Quem atingir 10 perde. As intensidades variam de 1 a 4. As três taças são reabastecidas quando a última é consumida.

Clique no baralho à esquerda para comprar e na carta à direita para usar. Oráculo e Trapaça pedem uma taça como alvo. Outro clique na carta cancela a escolha. Cada lado começa com quatro compras, mantém uma carta e pode comprar e usar no máximo uma por turno. Beber por escolha própria uma intensidade de 1 ou 2 recupera uma compra até o limite de quatro. A vitória rende 5 XP.

## Validação da versão 1.6.0

O teste PhysicalDuelTest exercita as regras atuais nas três dificuldades. Os testes TavernMatchTest e TavernViewTest cobrem o código histórico. A tela, o serviço e o pacote de interface antigos ficam excluídos da compilação. Veja [o relatório de validação](VALIDACAO-1.6.0.md).

## Histórico da validação atmosférica
TimelineTest, AtmosphereBudgetTest e AtmosphereStateTest executados em Java 21 com sucesso.
O shader integrado passou 372 compilações GLSL (360 fragmentos e 12 vértices de terreno) em Mesa, com macros Iris simuladas, sem DH/Colorwheel. O mod não foi compilado contra NeoForge/Iris neste ambiente, portanto não há JAR pré-compilado nem validação em jogo. Não é um benchmark.
