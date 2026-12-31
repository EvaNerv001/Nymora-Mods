# Nymora Runas — Reformulação do Grimório

**Fase 1 — Concepção e planejamento**  
**Status:** aguardando aprovação. Nenhum código-fonte, asset existente ou build foi alterado.

Protótipo jogável: [`prototipo.html`](prototipo.html)  
Prévias: pasta [`previas/`](previas/)

As imagens geradas são conceitos visuais, não assets finais. Várias delas inventaram glifos; os símbolos oficiais continuam sendo `textures/codex/r0.png`–`r5.png` e os percursos de `Penmanship.java`.

---

## Escopo desta atualização

Existe um único Grimório: o **Grimório da Magia** já implementado (`nymora_runas:grimorio`).

Os conceitos artísticos A, B e C eram alternativas visuais para esse mesmo item. Não são grimórios diferentes.

**Direção artística aprovada conceitualmente:** Grimório padrão de mago. Couro gasto, pouco dourado fosco, ferragens enferrujadas. Ajustes pedidos: menos ruído no item, inscrição discreta com glifo oficial, páginas com diagramas e anotações, estética pixelizada Dark Fantasy.

Preservar:

- as seis runas oficiais e o alfabeto atual;
- o ID `grimorio`;
- a progressão já gravada dos jogadores (`NymoraManuscript`);
- a integração com a Travessia.

Uma expansão futura com grimórios raciais, alfabetos próprios ou fundamentos exclusivos depende da comunidade e **está fora deste escopo**. Esta proposta não cria novos grimórios, alfabetos, sistemas raciais, itens nem estruturas preparatórias para essa expansão.

O trabalho limita-se à gameplay, narrativa, assistência e qualidade artística do Grimório existente.

As imagens conceituais são só referência. O layout continua em `Codex.java`: texturas pixel art separadas, texto/runas/botões/efeitos pelo código. A comparação está em [`COMPARACAO_LAYOUT_GRIMORIO.md`](COMPARACAO_LAYOUT_GRIMORIO.md).

---

## 0. Estado atual (resumo)

Cada runa já exige dois desafios: caligrafia (`Penmanship` + `Codex`) e uma prova de domínio (`Study.PLAY`).

| Runa | Prova atual | Limite atual |
|---|---|---|
| Caligrafia | Seguir vértices; soltar cancela; 100 ms fora da trilha cancela | Pouca recuperação; tinta em segmentos retos |
| AER | Arrastar a brasa até o núcleo | Quase uma segunda caligrafia |
| KAR | Tocar 4 selos | Sem pressão nem tempo |
| LYN | Parear 4 sinais | Não impede cruzar fios |
| VEY | Tocar no alinhamento, 3 vezes | Janela fixa por cosseno |
| THAR | Girar 3 anéis até o norte | Anéis independentes (`pattern==0`) |
| SEL | Observar 4 luzes e repetir | Já é memória; falta ritual de selos |

A ordem da Travessia hoje vaza em três pontos:

- notas das lições (`KAR pode retê-la`, `Só VEY pode…`, `Falta SEL…`);
- capítulo IX (`A corrente precisa nascer, permanecer…`);
- `Study.SHARE`, que envia `Despertar → Contenção → Vínculo → Ressonância → Transposição → Selamento`.

O laboratório (`Script.simulate`) já ensina por causa e efeito. Isso permanece.

Direção artística vigente (v0.6): ancestral — losango, bronze, marfim, lacre carmesim, âmbar, branco quente na resposta.

---

## 1. Minigames

Regra comum: dois desafios obrigatórios por runa. Assistência opcional, nunca conclui sozinha, nunca altera o progresso já dominado. Servidor continua autoritativo.

### 1.1 Caligrafia (todas as runas)

- **Visual:** pergaminho, guia pálido do glifo oficial, centelha na origem, tinta ferrogalha que engrossa com a velocidade.
- **Mecânica:** botão esquerdo na centelha; seguir o traço; soltar entre traços. Amostragem interpolada, como hoje.
- **Sucesso:** todos os vértices do traço, na ordem.
- **Falha:** sair da faixa além da tolerância, ou soltar antes do fim.
- **Padrão:** tolerância atual (`AER/KAR 6`, `LYN/VEY 4.5`, `THAR/SEL 4`). Recuperação: 180 ms de graça; se voltar à trilha, o traço segue. Fora disso, o traço atual se desfaz; os traços já aceitos permanecem.
- **Assistência:** +3 de margem; guia mais largo; 320 ms de graça; ao falhar, retoma no último vértice aceito.
- **Animação/som:** risco contínuo (`ink`), falha com rachadura curta (`miss`), vértice aceito com anel âmbar (`success`).
- **Prévia:** `prototipo.html` → Caligrafia, com as seis runas selecionáveis. A tinta do protótipo ainda é simplificada; no mod, manter `InkScore`/`Penmanship`.

### 1.2 AER — controle da centelha

- **Visual:** brasa viva num círculo de pergaminho; o raio mostra a energia.
- **Mecânica:** segurar alimenta; soltar deixa a brasa respirar e esfriar.
- **Sucesso:** manter a energia entre o piso e o teto por 6 s.
- **Falha:** apagar ou estourar.
- **Padrão:** faixa 0.42–0.58; a energia oscila; o tempo usa delta time. 7 s estáveis.
- **Assistência:** faixa 0.34–0.66; oscilação menor; 5 s. Não segura a brasa sozinha.
- **Animação/som:** crepitar baixo enquanto estável; sopro ao apagar; estalo seco ao estourar.
- **Prévia:** `prototipo.html` → AER.

### 1.3 KAR — contenção

- **Visual:** anel rachado; quatro lacres; a essência empurra cada fenda.
- **Mecânica:** clicar um lacre para reforçá-lo. O lacre enfraquece de novo. A pressão sobe quando o lacre está fraco.
- **Sucesso:** manter os quatro lacres firmes e a pressão baixa pelo tempo pedido.
- **Falha:** qualquer fenda chega a 100%.
- **Padrão:** 9 s de contenção ativa; o jogador precisa voltar aos lacres.
- **Assistência:** desgaste e pressão mais lentos; 6 s. Não reforça sozinha.
- **Animação/som:** zumbido grave; lacre com `seal`; ruptura com fumaça carmesim.
- **Prévia:** `prototipo.html` → KAR.

### 1.4 LYN — vínculo sem cruzar

- **Visual:** grade 6×6 no pergaminho; pares coloridos; caminhos desenhados casa a casa.
- **Mecânica:** arrastar de um sinal até o par. O caminho não pode cruzar outro fio nem repetir casa.
- **Sucesso:** todos os pares ligados.
- **Falha:** soltar sem fechar o par.
- **Padrão:** 4 pares. A geração constrói uma solução antes de esconder os caminhos.
- **Assistência:** 3 pares; o início de cada par fica marcado. Não desenha a solução.
- **Animação/som:** fio que viaja; cruzamento com `miss`.
- **Prévia:** `prototipo.html` → LYN.

### 1.5 VEY — sincronizar pulsos

- **Visual:** dois anéis, duas luzes em órbita, núcleo que acende no acordo.
- **Mecânica:** clicar o centro quando as fases coincidem. Três acertos.
- **Sucesso:** 3 alinhamentos.
- **Falha:** toque fora da janela (não zera os acertos; só recusa aquele toque).
- **Padrão:** velocidades diferentes; acerto só se a distância angular real couber na janela estreita. Um acordo vale um acerto; é preciso os pulsos se afastarem antes do próximo.
- **Assistência:** janela mais larga; as velocidades continuam diferentes.
- **Animação/som:** dois tons; no acerto, os tons coincidem (`resonance`).
- **Prévia:** `prototipo.html` → VEY.

### 1.6 THAR — anéis interdependentes

- **Visual:** três anéis de bronze; cada um tem um canal.
- **Mecânica:** clicar um anel gira seu canal 90°. O anel vizinho também gira 90°.
- **Sucesso:** os três canais no norte.
- **Falha:** não há derrota súbita; o custo é o próprio acoplamento.
- **Padrão:** interno move o médio; médio move interno e externo; externo move o médio. A posição inicial é embaralhada a partir do norte, portanto solucionável, e varia a cada tentativa.
- **Assistência:** menos giros no embaralhamento; o vizinho não acompanha.
- **Animação/som:** clique metálico; ao alinhar, os canais acendem em sequência.
- **Prévia:** `prototipo.html` → THAR.

### 1.7 SEL — memória de selamento

- **Visual:** quatro lacres de cera nos pontos cardeais.
- **Mecânica:** observar a sequência; repetir na mesma ordem.
- **Sucesso:** sequência completa.
- **Falha:** lacre errado; a demonstração recomeça, sem apagar o estudo.
- **Padrão:** sequência aleatória de 5 passos, 700 ms cada.
- **Assistência:** sequência aleatória de 4 passos, 900 ms; o botão **Rever selos** repete a demonstração.
- **Animação/som:** cada lacre com tom próprio; erro com cera que racha.
- **Prévia:** `prototipo.html` → SEL.

---

## 2. Narrativa e descoberta

A ordem **não** aparece em lista, setas, notas de “próxima runa”, nem no compartilhamento. Cada texto diz o que a runa faz. O laboratório continua respondendo com a causa da falha, sem nomear a peça que falta como gabarito numerado.

`Mostrar aos próximos` passa a mostrar os seis nomes e funções, embaralhados, e a frase: *A ordem pertence a quem atravessa.*

### Textos novos das lições

**AER · Despertar**  
Significado: Uma brasa espera na ponta do pincel. Sem intenção, a tinta continua fria.  
Nota: A luz nasceu. Uma chama sem limite procura saída por qualquer fresta.  
Tarefa: Segure a centelha. Mantenha-a viva, sem deixá-la estourar.

**KAR · Contenção**  
Significado: A chama escapa por uma borda partida. Só um contorno fechado conserva a essência.  
Nota: O anel reteve o fogo. Uma origem firme ainda não alcança um lugar distante.  
Tarefa: Feche as fendas antes que a essência rompa o anel.

**LYN · Vínculo**  
Significado: Duas marcas guardam memórias diferentes. Um traço limpo entre elas liga a origem ao lugar gravado.  
Nota: A corrente chegou à memória. Chegar não é o mesmo que ser recebido.  
Tarefa: Ligue cada sinal ao seu par, sem cruzar os caminhos.

**VEY · Ressonância**  
Significado: Uma lembrança pode sobreviver ao lugar que a criou. A luz que volta prova que há apoio do outro lado.  
Nota: O reflexo branco voltou. Sem esse acordo, qualquer abertura nasce cega.  
Tarefa: Toque o centro quando os pulsos coincidirem. Repita três vezes.

**THAR · Transposição**  
Significado: Quando o destino responde, a energia contida pode abrir o espaço entre dois lugares.  
Nota: A abertura nasceu entre as linhas. Uma passagem sem limite se desfaz enquanto alguém atravessa.  
Tarefa: Alinhe os três canais ao norte. Cada anel move o vizinho.

**SEL · Selamento**  
Significado: Uma abertura sem limite se desfaz. O selo mantém a passagem enquanto a presença atravessa.  
Nota: O selo reteve o caminho e fechou depois da passagem. Antes da abertura, o mesmo selo só guardaria o vazio.  
Tarefa: Observe os lacres. Depois repita a ordem.

### Capítulos (textos completos para aprovação)

**Índice**  
Sob a cinza das eras, uma escrita ainda respira. Toque a fita para retomar sua pesquisa.

**I · Fundamentos da Magia**  
A magia começa por uma pergunta. Onde nasce a corrente? O que a impede de se perder?

Cada fundamento governa um gesto da energia. O nome sozinho não abre caminho. É preciso compreender a função e depois demonstrá-la.

A tinta registra o que você demonstrar. Use as setas ou a roda para virar a página.

**II · Alfabeto Ancestral**  
(manter `@alfabeto1` / `@alfabeto2`; os glifos oficiais não mudam.)

**III · Aprendizado Rúnico**  
Letras formam palavras. Os fundamentos governam a energia. Cada traço tem direção e ordem.

Comece na centelha. Siga a linha sem soltar. Entre traços, levante a pena. Depois observe o que a tinta faz.

O primeiro exercício ensina a forma. O segundo revela o que ela faz.

**IV · Combinações**  
Toque nos símbolos compreendidos. A ordem muda o resultado. Observe onde a corrente para. Retire o último selo para revisar.

**V · Instrumentos de Inscrição**  
O pincel conduz a tinta. A ordem dos traços vem da fórmula que você descobriu.

Marque a fórmula quando ela estiver completa. Segure o livro na mão secundária e o pincel na principal. Mire em piso firme e mantenha o botão direito até o último traço.

**VI · Círculo da Travessia**  
A borda guarda a origem. O segundo anel conduz a memória. As quatro linhas unem os selos ao centro.

Se o anel se rompe, a corrente escapa. Se as linhas não se encontram, a força não alcança o emblema.

NOVE CAUDAS ABREM O CAMINHO  
A BARREIRA NAO CAI

**VII · Bússola Rúnica**  
(manter o texto atual de uso, vagas e gravação; a bússola não ensina a fórmula.)

**VIII · Colar da Permanência**  
(manter o texto atual do catalisador; o colar não ensina a fórmula.)

**IX · A Travessia**  
Seis fundamentos podem participar de uma passagem. Nem toda reunião deles produz caminho. A corrente precisa cumprir cada função no momento em que essa função ainda faz sentido.

Permaneça três segundos sobre o círculo concluído e escolha uma das memórias gravadas.

Não encontrando seu destino, as letras vagarão por breves instantes antes de se desfazerem. A passagem ainda poderá ser aberta. Contudo, nada mais assegurará que aquilo que atravessou será devolvido na mesma forma.

**X · Dissonância Corporal** e **XI · Colapso da Matéria**  
Manter os textos atuais. Eles descrevem o risco da travessia, não a ordem das runas.

Pistas suficientes, sem gabarito: AER fala em nascer; KAR em borda; LYN em origem e lugar gravado; VEY em resposta; THAR em abertura depois de resposta; SEL em manter a passagem. O laboratório confirma ou desmente a hipótese.

---

## 3. Direção artística

Estética pedida: Grimório padrão de mago. Dark Fantasy medieval, mas sóbrio. Couro, pergaminho, tinta, pouco ouro, metal enferrujado. Sem HUD de jogo mobile.

### Direção escolhida

Um único livro de trabalho: capa de couro marrom gasto, cantos e fecho de ferro enferrujado, um pouco de dourado fosco só no fecho ou numa linha fina. Páginas de pergaminho creme, tinta ferrogalha, títulos carmesim. Fita vermelha simples.

Isso substitui a disputa entre A, B e C. A era a mais próxima; B (cristal violeta) e C (vellum e lacres) saem da mesa.

| Superfície | Tratamento |
|---|---|
| Item | Couro marrom limpo, pouco ruído, fecho fosco, glifo oficial KAR discreto |
| Capa/páginas | Couro sóbrio, ferragem oxidada, diagramas, anotações e runas oficiais |
| Leitura | Moldura de couro, cantos de ferro, páginas claras, runas oficiais |
| Minigame | O mesmo livro aberto; o desafio acontece no pergaminho |
| Feedback | Sucesso: tinta âmbar. Falha: rachadura carmesim. Assistência: guia fantasma no papel |

Prévias revisadas: `previas/grimorio_mago_item_pixel.png`, `previas/grimorio_mago_item_pixel_32.png`, `previas/grimorio_mago_capa_pixel.png`, `previas/grimorio_mago_paginas_pixel.png`.

O violeta continua reservado ao Colar da Permanência e à resposta da Travessia.

### Resolução

O item atual já é **32×32**. Os glifos de estudo em `codex/r*.png` são **16×16**. Os guias de caligrafia são **128×128**.

| Uso | 16×16 | 32×32 | 64×64 |
|---|---|---|---|
| Item no inventário | Silhueta pobre | Legível; padrão atual do mod | Detalhe demais para o slot |
| Glifo na página | Já usado; frágil em escala alta | Melhor leitura no livro | Útil só em close da caligrafia |
| Capa/GUI | Não serve | Base | Ornamento, não ícone |

**Recomendação:** item 32×32; glifos de página 32×32 redesenhados a partir dos 16×16 oficiais, sem mudar a forma; caligrafia continua em 128×128.

Símbolos oficiais a preservar: AER (ápice), KAR (losango), LYN (cruzamento), VEY (curvas frontais), THAR (forquilha), SEL (retângulo barrado).

### Limitações das prévias

- As prévias pixeladas novas reduzem o ruído e usam os glifos oficiais `r0`–`r5`. São estudo de composição, não o PNG final do inventário.
- O item 32×32 ainda é plano; o asset de produção precisará de mais volume sem voltar ao ruído.
- As páginas mostram diagramas e notas de função, sem listar a ordem da Travessia.
- Prévias antigas A/B/C e as primeiras imagens de mago ficam só como histórico.

O protótipo HTML é a referência jogável. Nenhum PNG do mod foi substituído.

### Correções do protótipo nesta revisão

- Trocar de desafio cancela o loop e limpa os eventos anteriores.
- O ponteiro respeita o redimensionamento do canvas.
- A dificuldade normal pede aprendizado; a assistência alarga margem, tempo ou leitura, sem concluir a prova.

---

## 4. Planejamento técnico

### Preservar

Um único item `nymora_runas:grimorio`. Seis runas oficiais e o alfabeto atual. Progressão em `NymoraManuscript`. Integração com a Travessia. Círculo rúnico, teleporte, cinemáticas, Colar da Permanência, Bússola, receitas, `Script.CROSSING`, IDs `cinzel`/`vinculo`/`ritual`, protocolo de estudo, cinco destinos.

Não criar: novo grimório, novo alfabeto, sistema racial, item extra ou gancho preparatório para expansão futura.

### Arquivos que a implementação tocaria

| Área | Arquivos |
|---|---|
| Textos | `manuscrito.json`, `fundamentos.txt`, `catalisador.txt` (só se o capítulo IX mudar), `GrimoireLore.java` |
| Regras | `Study.java` (`PLAY`, `SHARE`, assistência), `Penmanship.java` (tolerância/recuperação) |
| Tela | `Codex.java` (caligrafia, seis provas, laboratório) |
| Som | `Chime.java`, `sounds.json`, novos `.ogg` se aprovados |
| Arte | `textures/item/grimorio.png`, `gui/folio.png`, `gui/cover.png`, `codex/*.png` — só depois de aprovação da arte |
| Testes | novos testes de `Penmanship`/`Study`; `RitualRulesTest` e `ScribeTest` permanecem |

Não mexer: `CircleRenderer`, `Travel`, `CameraPath`, `Permanence`, `Destinations`, cinemáticas, receitas.

### Riscos

- Cliente julgar sucesso sozinho: o servidor deve continuar validando `INK`/`PLAY`.
- Assistência alterar domínio já gravado.
- Textos locais em `config/nymora_runas/grimorio/` sobrescreverem a narrativa nova.
- `SHARE` antigo em mundos/clientes mistos.
- GUI scale: o livro 420×260 já escala; provas novas precisam caber na página direita.
- Trocar 16×16 por 32×32 nos glifos exige revisar `Codex.rune()` e o atlas de tinta.

### Dependências

Nenhuma biblioteca nova. Sons novos são opcionais; os `Chime` atuais cobrem o primeiro corte.

### Ordem recomendada (só após aprovação)

1. Textos e `SHARE` (descoberta).  
2. Caligrafia: fluidez, graça, recuperação.  
3. Provas AER → KAR → LYN → VEY → THAR → SEL, uma por vez, com validação no servidor.  
4. Feedback visual/sonoro.  
5. Arte 32×32, se aprovada.  
6. Build e teste em cliente; esta fase não executa isso.

---

## 5. Revisões

### 5.1 Artística

A direção de mago — couro, pouco ouro, ferragem enferrujada — combina com o item atual e com um livro de estudo. Evita o cristal violeta, que compete com o Colar.

As prévias novas acertam o clima. O item ainda mostra ouro limpo demais; na produção, o fecho deve parecer gasto. As prévias geradas não podem ir para o JAR. Os seis glifos oficiais permanecem.

32×32 é o ponto certo para o item. 16×16 nos glifos de página é o limite atual de leitura.

### 5.2 Gameplay e balanceamento

Dois desafios por runa permanecem. AER deixa de ser caligrafia repetida. KAR, LYN e THAR ganham a fantasia pedida (pressão, não cruzar, interdependência). VEY e SEL refinam o que já existia.

Tempos curtos (4–8 s) cabem num livro que não pausa o mundo. Assistência reduz precisão e tempo, sem pular a prova.

A descoberta fica no texto de função + laboratório. O risco é o jogador ignorar o laboratório; o capítulo IV precisa continuar convidando o teste, sem listar a ordem.

`Mostrar aos próximos` deixa de ser atalho de spoiler e vira partilha de vocabulário.

### 5.3 Técnica e integração

O recorte cabe em `Study`, `Penmanship`, `Codex` e `manuscrito.json`, sempre sobre o item `grimorio` já registrado. Teleporte, círculo, cinemática, colar e bússola ficam intactos se `CROSSING` e os pacotes atuais não mudarem de significado. A progressão antiga continua válida: quem já dominou uma runa não refaz o estudo.

A recuperação da caligrafia exige cuidado: o servidor valida a amostra completa; a graça de 180 ms precisa existir nos dois lados ou só no cliente com reenvio do traço aceito.

Não há implementação nesta fase.

---

## 6. Pedido de aprovação

Aguardando decisão explícita sobre:

1. Prévias revisadas do Grimório de mago.  
2. Protótipo corrigido.  
3. Textos dos capítulos e das seis lições.  
4. Resolução 32×32 para item e glifos de página.  
5. Comparação de layout em `COMPARACAO_LAYOUT_GRIMORIO.md`.  
6. Autorização para iniciar a Fase 2.

O escopo permanece um único Grimório, o alfabeto atual e a Travessia existente. Sem aprovação explícita, nada será implementado.
