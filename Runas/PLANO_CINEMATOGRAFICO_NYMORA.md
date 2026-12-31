# Planejamento definitivo — Nymora Runas

1. Construção preservada.
2. Colar da Permanência, convergência e livro implementados. Ver PROGRESSO_ETAPA_2.md.
3. Cinematográfica geral implementada, aguardando avaliação. CameraPath, RunasClient e CameraMixin controlam apresentação, lateral, cristal, recuo, obstáculos e saída antecipada. ScribePose coordena postura, levitação, olhar e mão nas viagens longas. Nenhuma alteração no servidor ou nos tempos. Backup checkpoint-pre-camera-etapa3-definitiva.zip. Build e RitualRulesTest passaram. Conferir ao vivo as duas variantes de equipamento, a posição da mão, paredes e teto, pulo, perspectiva e observadores.

4. Desconstrução e reconstrução material implementadas em Reassembly, SkinFragments e TravelLift. Saída por partes até o tórax e chegada em arcos descendentes. Caminhos especiais preservados. Backup checkpoint-pre-materia-etapa4-definitiva.zip. Build e RitualRulesTest passaram com amostragem da curva de saída a 60, 90 e 144 Hz. Validar em jogo a skin, armadura, mixin, retorno e observadores.

## Etapas 5 a 9 implementadas, validação em jogo pendente

5. DistortionPreset e ScribePose escalonam troca, encaixe e reação. Mantidos seis presets e primeiro teste obrigatório sem colar.
6. Reassembly e SkinFragments dispersam matéria das extremidades ao tronco no desfecho fatal.
7. ScribePose diferencia gesto de retorno e viagem conhecida.
8. RitualScore e Ascension reutilizam OGG para fratura, colapso, retorno e montagem.
9. SkinFragments descarta faces totalmente dispersas e preserva inteiras as intactas. RitualRulesTest ampliado. Build offline e testes passaram. JAR íntegro, 26 referências locais diretas OGG verificadas.
Backup checkpoint-pre-final-5-9.zip. Conferir em jogo efeitos com armaduras, skins, shaders, câmera, áudio, skip, morte, respawn, troca de dimensão e observadores. Medir FPS no hardware alvo.

## Histórico anterior à reformulação definitiva

# Plano cinematográfico de Nymora

## 1. Construção do círculo — implementação concluída, aguardando avaliação visual

Backup em `checkpoint-pre-escriba.zip`.

- ScribeMotion, ScribePose, ScribeScope, ScribeJoint e JointMesh coordenam apoio assimétrico, joelhos e cotovelos com UV da skin e restauração ao fim do render.
- BrushHand, SpiritHand e RitePose integram punho, pincel e grimório. ScribeShot, CameraMixin e RunasClient controlam apresentação, detalhe, elevação, lateral, recuo e retorno local.
- Ascension e InkScore seguem o tempo da construção com partial tick. O servidor mantém duração, uso contínuo e conclusão. tools/ScribePaths.java gera scribe.bin a partir das camadas V5, sem alterar os PNGs.
- Build offline e testRitual passaram. ScribeTest verifica pose, câmera e cobertura das máscaras. runClient e runServer disponíveis, sem execução.

Validar no jogo o contato do pincel, o joelho e o livro nas duas mãos dominantes, skins Steve/Alex, armaduras, primeira pessoa e câmera externa sob teto baixo e junto a paredes. Conferir transições, HUD e recuperação ao soltar, trocar item, morrer, desconectar ou mudar de dimensão. Verificar observadores, shaders e fluidez real.

## 2. Travessia, implementada e aguardando avaliação visual

- ScribePose, RitePose e SpiritHand coordenam olhar, braços, tronco e pernas durante a levitação. CameraPath, CameraMixin e RunasClient conduzem a apresentação, o detalhe e o recuo.
- SpiralInk e CircleRenderer ajustam as duas espirais desde os pés e a luz central. A bússola reage a 38 contatos distintos somente na viagem estável. Durações e servidor preservados.
- Backup em checkpoint-pre-travessia-etapa2.zip. Build offline e testRitual passaram, incluindo ordem de absorção e curvas a 60, 90 e 144 amostras por segundo. Conferir no jogo pernas, mãos, leitura das runas, detalhe com e sem bússola, câmera reduzida, pulo e observadores.

## 3. Dissolução e reconstrução, implementada e aguardando avaliação

- Reassembly controla a ordem de seis partes da skin. SkinFragments subdivide as faces UV em peças com profundidade temporária. ScribePose recompõe a postura. Ascension aguarda o chunk e o viajante, substitui as linhas verticais por selo, onda e resíduos. RunasClient enquadra a chegada local e Passage limita o tamanho dos glifos.
- Backup em checkpoint-pre-reconstrucao-etapa3.zip. Build offline e testRitual passaram. Conferir visualmente saída, formação dos pés à cabeça, armaduras, Steve/Alex, shaders, observadores, pulo e retorno da câmera entre dimensões. Renderizadores de skin externos podem não passar pelo buffer vanilla.
 
## 4. Dissonância corporal implementada, aguardando avaliação

4. Dissonância — sorteio único no servidor. Com bússola, sucesso garantido. Sem ela, 76% normal, 22% morte, 2% dissonância. Primeira viagem válida sem bússola por jogador e mundo com force_first_unstable_distortion=true, first_test_distortion_preset=CHAOTIC_RECONSTRUCTION e distortion_duration_ticks=-1. Persistir teste somente após sucesso. Presets HEAD_DISPLACED, ARM_LEG_SWAP, INVERTED_TORSO, BACKWARD_LIMBS, HEAD_LEG_SWAP e CHAOTIC_RECONSTRUCTION. Sincronizar, manter até morte ou cura, comandos de aplicação, consulta, cura, seleção e reinício do teste.
- Travel, TravelState, Distortion, DistortionPreset, RiteTiming e RuneNet controlam reserva, teste, preset, sincronização e comandos. Ascension, RunasClient e ScribePose aplicam a montagem visual. Configuração local em run/config/nymora-rituais.toml.
- Operador nível 2 pode usar `/runas dissonancia aplicar <jogador> <PRESET>`. Consultar, curar e reiniciar_teste recebem apenas o jogador.
- Backup checkpoint-pre-dissonancia-etapa4.zip. Build e testRitual passaram para distribuição de 100 resultados, 32 combinações de condições e 6 mapeamentos. Validar chegada, persistência, comandos, respawn, armaduras, observadores e reconexão no Minecraft.

## 5. Ruptura espiritual implementada, aguardando avaliação

5. Ruptura espiritual — câmera lateral, alma translúcida, vínculos rompidos, queda e morte na origem sem retorno ao dourado. “A alma de %1$s atravessou a barreira. Seu corpo, não.”
- Rupture e SeveredSoul coordenam a cópia visual da skin, três vínculos e fragmentos. ScribePose mantém o corpo na origem. Ascension, RunasClient, SkinFragments, SpiralInk e CircleRenderer separam o colapso da viagem normal. Travel e traduções atualizam a mensagem vanilla.
- Backup checkpoint-pre-ruptura-etapa5.zip. Build e testRitual passaram, incluindo curvas amostradas a 60, 90 e 144 Hz. Validar no jogo o enquadramento simultâneo, a queda, a morte ao pular, keepInventory, respawn e observadores. O teste inicial de dissonância continua ativo.

## 6. Viagens abreviadas implementadas, aguardando avaliação

6. Viagens curtas — coreografias próprias, preservar leitura dos desfechos e salto da cena sem alterar resultado.
- TravelCut, Travel e RuneNet identificam a modalidade no byte de evento existente. Usar o mesmo JAR nos dois lados. Ascension, ScribePose, SpiralInk e RunasClient ajustam atuação, câmera, glifos e chegada. Durações normais preservadas. Falha fatal sem pulo reserva pelo menos 64 ticks após confirmação. Dissonância mantém a chegada mínima de 64 ticks sem pulo.
- Backup checkpoint-pre-abreviadas-etapa6.zip. Build e testRitual passaram com quatro perfis, esperas e curvas. Conferir no jogo destino conhecido, retorno na janela, Enter, morte e dissonância, também com observadores.

## 7. Design sonoro implementado, aguardando avaliação

7. Som — auditar recursos e sincronizar escrita, selos, viagem, reconstrução e ruptura.
- RitualScore, Ascension, Writing, Travel, Chime e sounds.json sincronizam sete sequências. 15 novos OGG mono em sounds/ritual. tools/ritual_audio.py permite regenerar offline com libsndfile. Não há nova dependência do jogo.
- Backup checkpoint-pre-som-etapa7.zip. Build e testRitual passaram. Conferidos eventos, arquivos no JAR, decodificação e níveis de sinal. Ouvir no jogo para avaliar timbre, volume, sobreposição, cancelamento e distância em multiplayer.

## Etapa atual — 8. Grimório e interfaces implementados, aguardando avaliação

8. Grimório e interfaces — preservar TXT, refinar diagramação e ensinar risco de 22 mortes e duas dissonâncias por cem somente no livro.
- Codex, Folio, GrimoireLore e RuneScreen ajustam paginação, ilustrações, índice e seleção. RiteTiming e TravelState alimentam os marcadores {{mortes_em_cem}} e {{dissonancia}}. O TXT local 06_catalisador.txt era idêntico ao modelo antigo. Atualizado com o modelo do JAR, sem alterar 01_lore.txt.
- Backup checkpoint-pre-grimorio-etapa8.zip. Build e testRitual passaram. Verificar no jogo fontes, margens, abas, nomes longos, alterações por /grimorio reload e escalas de GUI.

## Próxima etapa — aguardar avaliação antes da etapa 9

9. Validar desempenho, Iris/Sodium, shaders, multiplayer, interrupções, skins, armaduras e acessórios.
