# Personalização do Grimório

## Lore, capítulos e páginas

No IntelliJ edite `run/config/nymora_runas/grimorio/01_lore.txt`. No jogo use `config/nymora_runas/grimorio/` dentro da instância do cliente. Copie o exemplo do projeto ou crie arquivos .txt em UTF-8. Eles são locais e lidos em ordem de nome. O JAR funciona sem esses arquivos.

Exemplo de `02_lendas.txt`

```txt
# IX | O primeiro selo
A primeira inscrição surgiu ao anoitecer.
---
Ao amanhecer, a pedra ainda guardava calor.

# X | O chamado
A floresta respondeu.
```

Cada cabeçalho começa um capítulo. Use um código curto e título breve. O texto quebra automaticamente a cada 12 linhas por página. Uma linha com três hífens força nova página. As setas junto ao índice mostram mais capítulos.

Use I a VI para substituir as páginas narrativas originais. Os exercícios e as fórmulas permanecem. Para acrescentar capítulos, use códigos novos. Feche o livro, digite `/grimorio reload` no chat e reabra. Para restaurar o conteúdo original, retire os TXT e recarregue.

## Arquivos do projeto

Em `src/main/resources/assets/nymora_runas/` ficam `manuscrito.json` (textos padrão e exercícios, por exemplo o campo `meaning`), `textures/codex/r0.png` a `r5.png` (runas), `l0.png` a `l5.png` na mesma pasta (acesas) e `textures/gui/folio.png` (livro).

Em `src/main/java/br/com/nymora/runas/` ficam os seguintes arquivos. Alterações Java exigem recompilação.

- `client/Codex.java` usa a fonte do Minecraft. Ajuste `typeScale` em `init` e as margens em `content`. Trocar .86f por .90f aumenta o texto.
- `Penmanship.java` define os percursos. Mantenha a correspondência com os glifos de `tools/Art06.java` na raiz do projeto.
- `CameraPath.java`, `client/RunasClient.java` e `client/Ascension.java` controlam câmera e efeitos.
- `client/Kitsune.java` e `client/KitsuneRig.java` controlam a animação e o modelo. O editável fica em `Kitsune.bbmodel` na raiz. A textura fica em `src/main/resources/assets/nymora_runas/textures/ritual/kitsune.png`.
