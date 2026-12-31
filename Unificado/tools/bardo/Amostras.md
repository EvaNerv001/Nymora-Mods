# Alaúde • Modo Livre

Nenhuma gravação distribuída nesta etapa. A coleção [Lute collections](https://www.polyphone.io/en/soundfonts/plucked-strings/808-lute-collections) está marcada para uso pessoal. [Vieuxmac](https://www.polyphone.io/en/soundfonts/instrument-sets/524-vieuxmac-early-musical-instrument-v2-3-4-sf2-circa-a-430-hz-classical-pitched) também limita redistribuição. Não usar gravações de obras musicais.

## Importação
Preparar notas isoladas de alaúde acústico em Vorbis mono. Nomear s0_f0.ogg até s5_f12.ogg. As cordas 0–5 correspondem a G2 C3 F3 A3 D4 G4, com um semitom por traste. Preferir todas as posições. Uma cobertura reduzida pode usar os trastes 0, 3, 6, 9 e 12 de cada corda. A reprodução aceita no máximo dois semitons de ajuste por corda.

Conferir os termos de redistribuição dos samples individuais e derivados. Incluir provenance.json com os campos author, source, license (texto e link), changes e redistributionVerified (booleano). Cumprir as demais exigências da licença. Executar na raiz do projeto após autorização das amostras.

    node tools/bardo/import-lute.cjs "pasta das notas"

O importador verifica cabeçalhos e cobertura antes da cópia e inclui os créditos junto aos arquivos. O volume no cliente usa a categoria de discos.

## Uso
Clique direito com o alaúde para abrir. Clique esquerdo nas cordas toca e arrastar dedilha. Clique direito marca ou desmarca trastes. Os botões de tônica e qualidade avançam com o esquerdo e recuam com o direito. O botão #/b alterna a grafia. Acorde toca simultaneamente. Baixo e Cima percorrem as cordas em sentidos opostos. Esc fecha.
