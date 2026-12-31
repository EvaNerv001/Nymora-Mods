---
name: nymora-iris-sodium
description: Keeps Nymora rendering compatible with Iris 1.8.14 and Sodium 0.8.15 on NeoForge 1.21.1. Use when accessories, glow, particles, or mixins break only with Sodium or shaderpacks enabled.
---

# Iris and Sodium compatibility

Installed runtime:

- `iris-neoforge-1.8.14-beta.1+mc1.21.1.jar`
- `sodium-neoforge-0.8.15+mc1.21.1.jar`
- Also present: EntityCulling, Distant Horizons, Not Enough Animations, Shoulder Surfing

## Checks

1. Reproduce with Sodium+Iris on, Iris shaders off, and both off.
2. Do not rely on vanilla chunk renderer internals; Sodium replaces them.
3. Entity/player layers are usually safer than world-terrain hooks. If a mixin targets `LevelRenderer`, `SectionCompiler`, or similar, re-read Sodium/Iris sources or docs before editing.
4. Avoid leftover GL state after `RaceLayer` and VFX draws; state leaks show up as Sodium terrain corruption.
5. Shoulder Surfing and Not Enough Animations also pose the player. Confirm accessories still follow `PlayerModel` after those mods.
6. Distant Horizons LOD is not a reason to change race render distance unless the user reports a specific DH bug.

Iris: https://github.com/IrisShaders/Iris
Sodium: https://github.com/CaffeineMC/sodium

This mod currently has no compile dependency on either jar. Keep integrations optional unless the user asks to bind them.
