# Scripts do Oni (`modelos_bbmodel/oni/scripts/`)

Todos leem e gravam direto em `modelos_bbmodel/oni/` (`oni.bbmodel` = máscara no rosto + chifres + corda + colar; `Oni_Skill_Mask.bbmodel` = máscara na mão da habilidade).
Uso: `python3 modelos_bbmodel/oni/scripts/<script>.py` (precisa de Pillow; funciona de qualquer pasta).

> ⚠️ **Faça cópia de `oni.bbmodel` e `Oni_Skill_Mask.bbmodel` antes de rodar qualquer um.** Testei a pipeline inteira em várias ordens e o resultado NÃO ficou igual aos arquivos atuais: eles têm ajustes feitos à mão no Blockbench depois dos scripts. Os arquivos atuais são a versão que vale.

## Ordem sugerida (deduzida dos comentários de cada script)
| # | Script | O que faz | Observação |
|---|---|---|---|
| 1 | `gerar_chifres_oni.py` | **CRIA a forma** dos chifres (só cubos): estilo 1 = dois chifres na testa, estilo 2 = um chifre. Também tira a malha antiga. | Só se precisar refazer a forma do zero. Regrava `oni_horn_light.png` (a versão que o script 2 substitui). |
| 2 | `gerar_chifre_oni.py` | **Mantém a forma** e refaz só a TEXTURA do chifre (`oni_horn_light.png`) + acrescenta os anéis de relevo. | Rode sempre depois do 1. Os dois NÃO são duplicados: um cria a forma, o outro dá o acabamento. |
| 3 | `gerar_mascara_mao.py` | Cria `Oni_Skill_Mask.bbmodel` (máscara na mão) a partir da máscara do rosto. | Recria o arquivo da mão do zero: depois dele é preciso rodar 4 a 8 de novo. |
| 4 | `tingir_mascara_oni.py` | Pele da máscara passa a seguir a cor escolhida em "Chifre e máscara" (olhos/boca/dentes ficam fixos). | Lê `oni_mask_pixel.png` (NÃO apague). |
| 5 | `olho_vermelho_oni.py` | Íris da máscara vermelha permanente e brilhante (`glow_iris_*`). | Depois do 4. |
| 6 | `olho_fix_oni.py` | Deixa SÓ o globo do meio vermelho/brilhante; esclera e contorno ficam fixos. | Depois do 4 e do 5 (e o 5 NÃO é duplicado dele: o 6 ajusta o resultado do 5). |
| 7 | `gerar_colar_oni.py` | Colar de 10 contas (grupo `necklace`). | Só troca o colar. |
| 8 | `gerar_corda_oni.py` | Corda bordada da máscara (rosto + mão). | Depois do 3 (mexe também no arquivo da mão). |
| — | `gerar_rachadura_oni.py` | Textura da rachadura do Esmagar o Chão: grava em `src/main/resources/.../textures/effect/smash_crack.png`. | Independente dos outros. |
| — | `icones_oni.py` | Ícones das habilidades do Oni. | Grava em `saidas_scripts/oni/icones/` na raiz do projeto (não toca o jogo). |
