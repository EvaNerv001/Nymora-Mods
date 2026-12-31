# Unificado

Abra esta pasta no IntelliJ como projeto Gradle com JDK 21. Use o wrapper incluído. No Windows execute gradlew.bat build para compilar ou gradlew.bat runClient para testar. A primeira preparação precisa de internet. O JAR aparece em build/libs.

## Edição
- Abra os 33 modelos em modelos_bbmodel no Blockbench. Salve as alterações na pasta da raça com as texturas correspondentes. Gradle inclui .bbmodel e PNG no JAR.
- Veja modelos_bbmodel/LEIA-ME.md e tools/fontes para os geradores. Não é preciso executar os scripts para compilar.
- As cenas em blender são fontes de criação. Exporte as mudanças para os modelos e recursos usados no jogo antes de compartilhar. Scripts de autoria podem exigir Blender, Python e dependências próprias.
- As habilidades e raças ficam em src/main/java/etherealms/races/race. As animações exportadas, traduções e texturas ficam em src/main/resources/assets/etherealms_races.

Para enviar ao colega, inclua no mesmo commit o código, modelos, texturas e recursos exportados alterados. A pasta run pertence a cada computador. Para jogar em equipe use o pacote do launcher.
