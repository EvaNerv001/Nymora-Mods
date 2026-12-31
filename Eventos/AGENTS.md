# AGENTS.md

## Permanent project workflow

Project root: C:\Users\menin\Downloads\MDK-1.21.1-ModDevGradle-main\MDK-1.21.1-ModDevGradle-main\Taberna
Minecraft test mods folder: C:\Users\menin\Downloads\Raca_v241_animacao_nova\Raca_v152\Raca_v111\run\mods

Whenever an implementation is completed:

- Run the relevant automated tests, then generate the distributable JAR with `.\gradlew.bat clean jar --rerun-tasks --no-build-cache --console=plain`.
- Find the updated JAR in `build\libs`.
- Back up the previous Nymora Events JAR outside the mods folder.
- Transfer the new JAR to the Minecraft test mods folder automatically.
- Replace only Nymora Events and leave no duplicate versions.
- If compilation fails, preserve the previous JAR.
- Never alter other mods, shaders, worlds, or settings.
- Do not make commits.

## Project constraints

- Preserve current models, rules, fixes, and systems. Do not restore old versions or create duplicate systems.
- Do not enable risky_eval or install dependencies.
- For in-game validation, report only tests actually executed. Do not treat compilation as proof of visual behavior.
- For Blockbench work, preserve original models and save revisions. Provide real viewport previews from front, side, and perspective views when requested.
