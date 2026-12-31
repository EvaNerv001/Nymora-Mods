# Comparação de layout — Grimório atual × refinamento

**Fase 1. Nada foi implementado.**  
As imagens conceituais são só direção artística. Não entram como fundo da interface.

O Grimório continua sendo `Codex.java` sobre o item `nymora_runas:grimorio`. Textos, runas, diagramas, botões e efeitos seguem desenhados pelo código.

---

## Layout atual

| Peça | Estado |
|---|---|
| Tela | `Codex` 420×260, escala por GUI, abertura e virada de página |
| Fundo | `textures/gui/folio.png` 420×260 — livro claro, moldura fina, anéis no vinco |
| Capa | `textures/gui/cover.png` 210×260 — couro escuro, losango, fecho |
| Fitas | `textures/gui/ribbon.png` 12×32 — laboratório e descobertas |
| Texto | Fonte do Minecraft, `typeScale`, marrom/carmesim |
| Runas | `codex/r0–r5` e `l0–l5` 16×16; guias de tinta 128×128 |
| Diagramas | `@circulo` usa `codex/ink/v5.png`; `@fundamentos` desenha as seis runas |
| Botões | `button()` por código: filete e texto, sem textura de botão |
| Navegação | setas, roda, Índice, fitas, hits atuais |
| Sistemas | `Study`, `Penmanship`, laboratório, progressão, Travessia |

`gui/button.png`, `panel.png`, `paper.png` e `diagram.png` existem, mas o `Codex` atual não monta a leitura em cima de uma imagem gerada.

---

## Proposta de refinamento

Aproximar o livro da direção de mago: couro, pergaminho, pouco ouro fosco, ferro enferrujado. Sem ruído excessivo. Sem substituir o layout por um JPEG/PNG de conceito.

### Preservar

- Um único Grimório e o ID `grimorio`.
- `Codex` como tela; tamanho lógico 420×260; cálculo de `scale`, `ox`, `oy` e `typeScale`.
- Abertura da capa, vinco, virada de página, véu de fundo.
- Hits de Voltar, Índice, Avançar, fitas e índice de capítulos.
- Páginas, modos `txt` / `lab` / `record` / runa / fragmento.
- `Study`, `Penmanship`, `Script`, pacotes, `NymoraManuscript`.
- Glifos oficiais e alfabeto atual.
- Figuras já dinâmicas: `@circulo`, `@alfabeto`, `@pincel`, `@compasso`, `@colar`, `@fundamentos`, `@dissonante`.
- Caligrafia, provas, laboratório, marcar fórmula, mostrar aos próximos.
- Animações de tinta, chama, anel e descoberta, independentes da textura de fundo.
- Progressão já gravada e integração com a Travessia.

### Modificar

| Elemento | Hoje | Refinamento |
|---|---|---|
| `folio.png` | Pergaminho claro, moldura discreta | Mesmo 420×260; couro marrom nas bordas, cantos de ferro oxidado, pergaminho um pouco mais gasto. Continua só moldura e papel. |
| `cover.png` | Couro escuro e losango geométrico | Couro de mago, fecho fosco, glifo oficial KAR pequeno. Mesma animação de abertura. |
| `ribbon.png` | Fita vermelha lisa | Mesmo tamanho; tecido um pouco gasto. Mesmos hits. |
| Margens | Texto começa em x=30/237, y=54 | Manter área útil; ganhar 2–4 px de respiro interno para ornamento sem cortar linha. |
| Títulos | Filete simples + losango carmesim | Mesma posição; filete de ferro/ouro fosco desenhado ou em textura mínima. |
| `button()` | Filete e texto | Mesma função e hits; cantos de ferro e hover carmesim, ainda por código. |
| Cores | `BROWN`, `RED`, `GOLD`, `FAINT` | Ajuste leve de couro/ferrugem; contraste do texto permanece. |
| Item `grimorio.png` | 32×32 atual | Menos ruído; glifo oficial discreto. Não muda o ID. |
| Páginas de leitura | Texto + figuras `@` | Diagramas e anotações continuam via `leaf()` / `figure()`, não via imagem de página inteira. |

### Adicionar

Somente peças pequenas e separadas, se a aprovação pedir:

- `gui/canto.png` — canto de ferro 8×8 ou 12×12, reutilizado nos quatro cantos.
- `gui/filete.png` — filete horizontal curto para títulos.
- Opcional: `codex/r0–r5` em 32×32 redesenhados a partir dos 16×16 oficiais, sem mudar a forma.

Diagramas novos de leitura, se aprovados, entram como `@` em `manuscrito.json` e são desenhados em `figure()` com runas oficiais e primitivas (`ring`, `line`, `rune`). Não como fundo estático.

### Não fazer

- Não colar prévia de IA como `folio.png` ou fundo da tela.
- Não trocar `Codex` por uma GUI nova.
- Não recriar `Study`, teleporte, círculo, colar ou bússola.
- Não criar outro grimório, alfabeto ou item.
- Não gravar texto, runa ou botão dentro da textura de página.

---

## Texturas × código

| Camada | Responsável |
|---|---|
| Couro, papel, cantos, fitas, capa | Texturas pixel art separadas |
| Texto, índice, notas | `Codex.text` / `wrap` / `leaf` |
| Runas e alfabeto | Blit dos PNGs oficiais |
| Diagramas e minigames | Código, com efeitos por cima |
| Botões e hover | `button()` e `hit()` |
| Escala | O mesmo `init()` atual |

Legibilidade: manter a fonte do Minecraft, `typeScale` e a área de 152 px por página. Testar GUI scale 1–4 depois da implementação.

---

## Ordem, se aprovado

1. Redesenhar `folio`, `cover`, `ribbon` e o item, sem mudar hits.  
2. Ajustar margens, títulos e `button()`.  
3. Acrescentar diagramas dinâmicos nas páginas de leitura.  
4. Só então revisar minigames e textos já propostos.

Aguardo aprovação explícita desta comparação antes de qualquer alteração no mod.
