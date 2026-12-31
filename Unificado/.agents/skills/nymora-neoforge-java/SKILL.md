---
name: nymora-neoforge-java
description: Implements and edits Nymora NeoForge 1.21.1 Java 21 gameplay code. Use when changing etherealms_races sources, registries, mixins, data attachments, items, or Gradle wiring for this mod.
---

# Nymora NeoForge Java

Preserve this project's layout and decisions. Confirm every API against existing sources or the NeoForge 1.21.1 / Minecraft 1.21.1 jars already used by the build. Do not invent classes or methods.

## Project facts

- Mod id: `etherealms_races`
- Main class: `etherealms.races.EtherealmsRaces`
- Mappings: Parchment `1.21.1` / `2024.11.17`
- Mixins: `src/main/resources/etherealms_races.mixins.json` (`JAVA_21`, client mixins only today)
- Metadata template: `src/main/templates/META-INF/neoforge.mods.toml`
- `build.gradle` currently declares no other-mod compile dependencies. Photon is optional at runtime via reflection in `MaskPhotonFx`.

## Workflow

1. Read the touched class and its callers.
2. Match the existing style: compact methods, Portuguese comments where the file already uses them, no new frameworks.
3. Client-only code stays behind client classes or `Dist.CLIENT` checks already used by the project.
4. New mixins require a json entry and a real target method verified in the mapped sources.
5. Do not add required dependencies on Photon, Iris, Sodium, or PAL unless the user asks. Optional integrations must fail soft.
6. Compile with the wrapper. See `nymora-build-verify`.

## References

- NeoForge 1.21.1: https://docs.neoforged.net/docs/1.21.1/
- Mixin: https://github.com/SpongePowered/Mixin
- Load `minecraft-modding` only for loader-generic procedure not already answered by this repo.
- Load `java-development` only for Java/Gradle questions outside Minecraft APIs. Ignore its Spring Boot routes.
