# Runas
Abra esta pasta no IntelliJ com JDK 21 e Gradle Wrapper. Execute gradlew.bat build para compilar e gradlew.bat runClient para jogar em desenvolvimento. O primeiro preparo pode exigir internet. Photon e LDLib2 são resolvidos automaticamente. Não duplique essas bibliotecas em run/mods.

Os modelos do colar ficam em art/models/permanence_necklace. As ferramentas de autoria ficam em tools e a direção de arte em development/art_direction_v06. O cliente lê src/main/resources/assets/nymora_runas/permanence.bin. O script model.py principal gera o binário e pode sobrescrever o modelo. Guarde as edições antes de executar geradores. Alterar apenas o arquivo Blockbench não atualiza o binário. Envie ao Git o modelo, os geradores alterados e os recursos finais.
