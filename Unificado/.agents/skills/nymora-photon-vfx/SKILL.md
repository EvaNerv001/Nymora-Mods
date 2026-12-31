---
name: nymora-photon-vfx
description: Builds Nymora visual effects with Photon, LDLib, and vanilla particles. Use when editing .fx assets, MaskPhotonFx, skill VFX, or particle fallbacks for etherealms_races.
---

# Photon VFX and particles

Photon `2.2.14` and LDLib2 `2.2.52` are runtime mods in `run/mods`. They are optional. `neoforge.mods.toml` marks Photon optional on the client.

## Existing bridge

`MaskPhotonFx` is the only approved call pattern currently in source:

- Resolve `com.lowdragmc.photon.client.fx.FXHelper.getFX(ResourceLocation)`
- Construct `EntityEffectExecutor(FX, Level, Entity, AutoRotate)`
- `FXEffectExecutor.setOffset(Vector3f)`, `setAllowMulti(boolean)`, `setForcedDeath(boolean)`
- `EntityEffectExecutor.start()`
- Id form: `etherealms_races:<path>` maps to `assets/etherealms_races/fx/<path>.fx`
- Missing Photon or missing `.fx` returns false; `MaskFxRenderer` keeps a particle fallback

## Rules

1. Inspect jars or existing `.fx` files before calling any other Photon/LDLib type.
2. Keep the fallback. Skills must still read without Photon.
3. Client FX triggered by gameplay still needs a packet if other players must see it.
4. Vanilla particles already used by the mod (`ModParticles`, `AstralLeafParticle`, `ShadowSlashParticle`) stay valid when Photon is the wrong tool.
5. Do not add Photon as a required Gradle dependency unless asked.

Photon/LDLib docs: https://github.com/Low-Drag-MC/Photon and https://github.com/Low-Drag-MC/LDLib2 — look up one class at a time.
