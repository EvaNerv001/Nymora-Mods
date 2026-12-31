Gerar os .fx da Sobrecarga Critica do Celestial (src/main/resources/assets/etherealms_races/fx/celestial)
1. Classpath do mod: ./gradlew -I <script que imprime sourceSets.main.compileClasspath + runtimeClasspath> printCp --no-configuration-cache
2. javac -proc:none -d <saida> -cp <classpath> tools/photon/GenerateOniFx.java tools/photon/GenerateOniFxBoot.java tools/photon/GenerateCelestialFx.java
3. java -cp <saida>;<classpath>;tools/photon/lib/META-INF/jarjar/kilagraph-neoforge-1.21.1-21.1.0.20.jar;tools/photon/lib/META-INF/jarjar/kotlin-stdlib-2.1.20.jar;tools/photon/lib/META-INF/jarjar/taffy-1.1.5.jar GenerateCelestialFx
(Rodar da raiz do projeto. Usa o JDK 21.)
