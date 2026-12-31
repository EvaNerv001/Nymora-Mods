# Nymora Mods
Cada pasta é um projeto independente do IntelliJ para Minecraft 1.21.1, NeoForge 21.1.266 e Java 21. Abra Unificado, Runas ou Eventos pelo respectivo build.gradle e use o wrapper incluído. Leia o README de cada projeto. A primeira preparação usa internet para obter ferramentas, bibliotecas e arquivos do jogo. Nenhum mundo ou perfil de jogador é compartilhado.

Os três projetos usam Photon 2.2.14 e LDLib2 2.2.52. O launcher fornece os JARs em sua área de compilação. Nos projetos independentes, o Gradle consulta o CDN do Modrinth quando não encontra as versões exatas em mods na raiz do repositório. Não coloque uma segunda cópia em run/mods.

Para jogar com a equipe, use o launcher atualizado, escolha a raiz do clone Git e sincronize uma revisão de main que contenha as fontes e os recursos exportados. O Sync distribui mods compilados, shaders e pacotes de recursos. O Git compartilha os fontes entre editores.

## Edição em equipe

Vincule a raiz do repositório no Nexus. Cada editor usa seu próprio identificador e sua branch pessoal. Antes de editar, sincronize com a dev. Com o modo automático ativo, o Nexus registra arquivos novos, alterados e removidos na branch pessoal, inclusive em pastas novas que não estejam ignoradas. Revise as mudanças antes de entregar à dev. Publique na main só depois de validar.

- Edite código, habilidades e física em Unificado/src/main/java. Os recursos do jogo ficam em Unificado/src/main/resources, incluindo sons, texturas, efeitos e animações.
- Mantenha modelos e texturas de Blockbench em Unificado/modelos_bbmodel. Salve os projetos do Blender em Unificado/blender e atualize também as exportações usadas pelo jogo.
- As instruções do Codex estão em Unificado/AGENTS.md e Unificado/.agents/skills. Abra Unificado como projeto para usá-las.
- No Windows, rode a partir de Unificado o comando .\gradlew.bat build para gerar o JAR ou .\gradlew.bat runClient para testar. Sincronizar o código não substitui o mod no jogo em execução.

O Gradle Wrapper faz parte dos fontes. Caches, saídas da IDE, logs, mods externos e mundos ficam locais. O atualizador Git do launcher usa src/main, os arquivos de configuração do Gradle e os modelos e PNGs de modelos_bbmodel. Se criar uma pasta de recursos fora desses caminhos, confira também o empacotamento do Gradle e do launcher.
