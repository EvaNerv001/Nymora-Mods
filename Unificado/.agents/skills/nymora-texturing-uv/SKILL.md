---
name: nymora-texturing-uv
description: Paints and repairs Nymora UVs, race textures, and emissive glow parts. Use when editing PNG skins, bbmodel UVs, glow groups, tint masks, or Iris-facing emissive pixels.
---

# Nymora texturing, UV, and emissive materials

## Runtime contract

- `BbModel` multiplies tint colors onto light textures for `skin`/`fur`/`hair`/`eye`.
- `glow*` keeps the texture color, renders fullbright/unshaded, and is the project's emissive path.
- Chest and similar layers reuse the player's own skin UVs.
- Resource and shader packs in `run/resourcepacks` and `run/shaderpacks` can change how emission looks. Iris may be present with shaders disabled (`run/config/iris.properties`).

## Workflow

1. Open the actual PNG and the `.bbmodel` UV for the edited cubes.
2. Keep pixel-art scale already used by that race. Do not introduce a second atlas layout without updating every cube UV.
3. For tinted regions, paint near-white/light values; put final hue in code/customization, not in a dark texture.
4. For emissive regions, name the group/cube `glow...` or follow the existing glow asset for that race. Confirm `BbModel` still classifies it as glow.
5. If the request is LabPBR/Iris `_n`/`_s` maps, load `nymora-shaders` and `blockbench-pbr-materials` and inspect the active shaderpack before adding files.
6. Validate by loading the model in-game or by checking UV rectangles against texture size.

Do not invent a custom RenderType until the current glow path is shown to be insufficient.
