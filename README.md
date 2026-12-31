# Nymora Mods
Cada pasta é um projeto independente do IntelliJ para Minecraft 1.21.1, NeoForge 21.1.266 e Java 21. Abra Unificado, Runas ou Eventos pelo respectivo build.gradle e use o wrapper incluído. Leia o README de cada projeto. A primeira preparação usa internet para obter ferramentas, bibliotecas e arquivos do jogo. Nenhum mundo ou perfil de jogador é compartilhado.

Os três projetos usam Photon 2.2.14 e LDLib2 2.2.52. O launcher fornece os JARs em sua área de compilação. Nos projetos independentes, o Gradle consulta o CDN do Modrinth quando não encontra as versões exatas em mods na raiz do repositório. Não coloque uma segunda cópia em run/mods.

Para jogar com a equipe, use o launcher atualizado, escolha a raiz do clone Git e sincronize uma revisão de main que contenha as fontes e os recursos exportados. O Sync distribui mods compilados, shaders e pacotes de recursos. O Git compartilha os fontes entre editores.
