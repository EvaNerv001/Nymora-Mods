# Unificado

Abra esta pasta no IntelliJ como projeto Gradle com JDK 21. Use o wrapper incluído. No Windows execute gradlew.bat build para compilar ou gradlew.bat runClient para testar. A primeira preparação precisa de internet. O JAR aparece em build/libs.

## Edição
- Abra os 33 modelos em modelos_bbmodel no Blockbench. Salve as alterações na pasta da raça com as texturas correspondentes. Gradle inclui .bbmodel e PNG no JAR.
- Veja modelos_bbmodel/LEIA-ME.md e tools/fontes para os geradores. Não é preciso executar os scripts para compilar.
- As cenas em blender são fontes de criação. Exporte as mudanças para os modelos e recursos usados no jogo antes de compartilhar. Scripts de autoria podem exigir Blender, Python e dependências próprias.
- As habilidades e raças ficam em src/main/java/etherealms/races/race. As animações exportadas, traduções e texturas ficam em src/main/resources/assets/etherealms_races.

Para enviar ao colega, inclua no mesmo commit o código, modelos, texturas e recursos exportados alterados. A pasta run pertence a cada computador. Para jogar em equipe use o pacote do launcher.
# Nymora Unificado

Projeto Gradle com os mods etherealms_races e nymora_runas. Economia e Eventos acompanham a distribuição como JARs em run/mods. Os fontes desses dois JARs não fazem parte deste projeto.

## Preparação

Extraia a pasta inteira para um caminho curto, como C:\dev\Nymora-Unificado. Instale o JDK 21 de 64 bits. Defina JAVA_HOME para o JDK e inclua a pasta bin no PATH. Confira com java -version e javac -version. No IntelliJ, importe a raiz como projeto Gradle, selecione o Wrapper e use o JDK 21 para o Gradle.

O primeiro uso requer internet para o Gradle 9.2.1, plugins, Minecraft 1.21.1, NeoForge 21.1.266 e mapeamentos Parchment 2024.11.17. Mantenha run/mods intacto. Photon 2.2.14 e LDLib2 2.2.52 também são usados na compilação. Não copie o JAR gerado para run/mods.

## Compilar e executar

Abra o PowerShell na pasta que contém gradlew.bat.

~~~powershell
.\gradlew.bat clean build
.\gradlew.bat runClient
~~~

O JAR sai em build/libs/etherealms_races-0.1.0.jar. Para conferir a configuração sem abrir a janela, use .\gradlew.bat runClient --dry-run. Para o servidor local, use .\gradlew.bat runServer e leia a EULA antes de aceitar. No Linux e macOS, use sh gradlew no lugar de .\gradlew.bat.

## Testar

Execute .\gradlew.bat testClasses. Para rodar explicitamente as verificações de Runas, execute o método main de br.com.nymora.runas.RitualRulesTest na IDE com o classpath de teste e a raiz do projeto como diretório de trabalho. O método main não é um teste JUnit automático.

No cliente, crie um mundo de teste com comandos habilitados, confira o menu de raças e suas habilidades e use /racas_modelos para diagnosticar modelos. Verifique também os rituais e o grimório. Os logs locais ficam em run/logs. Ative os pacotes de recursos e shaders no jogo conforme necessário.

## Recursos de desenvolvimento

Os fontes estão em src/main/java e os recursos em src/main/resources. O Gradle processa os metadados de src/main/templates e inclui os modelos BBModel e PNG de modelos_bbmodel. Preserve os nomes e subpastas. Veja docs e modelos_bbmodel/LEIA-ME.md.

As pastas blender, tools e Cute_REAL contêm material editável. Execute scripts do Blender a partir dos arquivos salvos em disco para que __file__ identifique a pasta correta. Essas ferramentas são opcionais para compilar. Os arquivos de configuração do projeto ficam em run/config. Caches, mundos e saídas de compilação são regenerados localmente.
