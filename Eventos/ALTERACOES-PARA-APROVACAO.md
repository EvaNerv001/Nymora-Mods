# Nymora Events — Taberna da Demônia
## Alterações para aprovação (27/12/2026)

Versão do JAR: `nymora-events-1.6.0.jar` (Minecraft 1.21.1, NeoForge 21.1.266, Java 21). O número da versão não foi alterado.
O JAR está em `build/libs/` e na raiz do pacote enviado.

### Validação
- `gradlew check`: todos os testes automáticos passam.
  - DemonAnimationTest: 5000 verificações.
  - DemonModelTest: 11 clipes.
  - PhysicalDuelTest: 3000 partidas, incluindo um teste novo da mão de 3 cartas.
  - TavernMatchTest: 1.137.829 asserções.
  - TavernViewTest: 6500 verificações.
  - Timeline e Atmosphere: OK.
- `gradlew clean jar --rerun-tasks --no-build-cache`: compilação concluída com sucesso.
- Nenhuma dependência foi adicionada. As regras de probabilidade, os valores das bebidas e os efeitos das cartas foram preservados. O modelo v04 e as taças V3 não foram alterados.

### O que mudou

**Mesa e cena**
- Cadeiras e mesa não somem mais quando a Demônia sai do campo de visão. Antes, o recorte de visão da aldeã apagava o cenário inteiro.
- Mesa, cadeiras e Demônia agora têm colisão, sem criar entidades ou blocos extras. As caixas são calculadas a partir do modelo.
- A mesa já fica posta antes de alguém sentar: baralho em pilha e três taças. Nada surge do nada quando a partida começa.
- Ampulheta 3D na lateral direita da mesa. Ela vira a cada 30 segundos e acompanha o tempo do mundo, então todos os jogadores veem a mesma ampulheta.

**HUD**
- O retrato do jogador agora é mostrado de frente, com a skin real.
- O centro do HUD mostra apenas o relógio.
- O balão das cartas só aparece enquanto o jogador olha para a carta ou para o baralho.

**Jogabilidade**
- O jogador pode guardar até 3 cartas na mão. Continua comprando 1 por turno, o limite de 4 compras por partida continua igual e a Demônia continua com 1 carta.
- As cartas na mão ficam abertas sobre a mesa, e o jogador clica na que quer usar.
- O jogador pode usar no máximo 1 carta por turno. Sem esse limite, seria possível acumular 3 cartas e usar todas de uma vez.
- O embaralhamento das taças começa devagar e acelera: são 10 trocas em cerca de 4 segundos. A carta Troca faz uma versão curta, com 3 trocas.
- As doses são mostradas antes do embaralhamento, e ninguém consegue selecionar taças enquanto elas embaralham.
- Brilho dourado na taça selecionada, que não revela a dose.
- Toda a interação usa o botão direito do mouse. O mod não registra nenhuma tecla própria.

**Correções visuais**
- Removida a ponta branca que aparecia na mão do jogador.
- Animação de derrota refeita: a câmera tomba sobre a mesa e aparece um cartão "DERROTA".

**Servidor multijogador**
- Corrigido o erro "Falha ao montar os objetos da mesa", que cancelava todas as partidas.
- Os logs de cada clique e de cada turno passaram para o nível de depuração, para não encher o log do servidor.
- A Demônia está protegida contra raio. Um raio a transformaria em bruxa e destruiria a mesa.
- Mensagens em português, incluindo "A Demônia já está em uma partida. Aguarde sua vez.".

**Desempenho, para PCs mais fracos**
- O esqueleto da Demônia, com 294 peças, passou a ser animado uma vez por quadro. Antes era animado duas vezes.
- As buscas de entidades da mesa e do HUD passaram a rodar uma vez por tique, e não mais a cada quadro.
- Menos alocação de memória por quadro, o que reduz as travadas.

### Testado dentro do jogo
- Pelo desenvolvedor:
  - colisão da mesa, cadeiras e Demônia;
  - cadeiras não somem mais;
  - embaralhamento acelerando;
  - relógio central;
  - mesa já posta;
  - retrato de frente;
  - mão sem a ponta branca.
- Pelo responsável do projeto:
  - balão das cartas;
  - partida iniciando ao sentar, depois da correção do erro de montagem.

### Ainda não testado dentro do jogo
- Partida completa do início ao fim, com vitória e derrota.
- Mão de 3 cartas jogando de verdade.
- Ampulheta.
- Nova animação de derrota.
- Brilho das taças.
- Shaders (Iris).
- Ganho de FPS: não foi medido.
- Multijogador: dois jogadores ao mesmo tempo, espectadores e desconexão no meio da partida.

### Pendências conhecidas
- Turno da Demônia: quando ela usa uma carta, a reação facial é sobrescrita imediatamente pela animação de compra. Além disso, a taça dourada some antes de chegar à mão dela no gole.
- Melhoria visual das cadeiras: o pedido ficou ambíguo e ainda não foi feita.

### Arquivos alterados em relação ao pacote recebido
- Alterados:
  - `NymoraEventsClient.java`
  - `TabernaLayout.java`
  - `TabernaRules.java`
  - `TabernaWorld.java`
  - `TavernHudPayload.java`
  - `TavernHudSnapshot.java`
  - `tavern/client/DemonRenderer.java`
  - `tavernclient/TavernCamera.java`
  - `tavernclient/TavernDrinkRendering.java`
  - `tavernclient/TavernHud.java`
  - `nymora_events.mixins.json`
  - `PhysicalDuelTest.java`
- Novos:
  - `TavernScene.java`
  - `mixin/TavernCollisionMixin.java`
  - `tavernclient/TavernWorldFx.java`
  - `textures/misc/hourglass.png`
  - `textures/misc/tavern_glow.png`
- Ambiente: os arquivos `gradle.properties.txt` e `gradle/wrapper/gradle-wrapper.properties.txt` chegaram com a extensão `.txt`. Foram criadas cópias com o nome correto, e os originais foram mantidos.

Nota técnica: o pacote de rede do HUD mudou de versão, de `"1"` para `"2"`, por causa da mão de 3 cartas. Servidor e clientes precisam usar o mesmo JAR.
