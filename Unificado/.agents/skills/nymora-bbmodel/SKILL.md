---
name: nymora-bbmodel
description: Authors and validates Nymora Blockbench .bbmodel voxel models. Use when creating or repairing race models, cubes, groups, pivots, embedded textures, or copied assets under modelos_bbmodel.
paths:
  - "**/*.bbmodel"
  - "modelos_bbmodel/**"
  - "**/BbModel.java"
  - "**/RaceModels.java"
---

# Nymora BBModel

`.bbmodel` is JSON. `processResources` copies `modelos_bbmodel/**/*.bbmodel` and `**/*.png` into `assets/etherealms_races/bbmodel`. Runtime loading is `BbModel` / `RaceModels`.

## Authoring

1. Inspect the current `.bbmodel` and the race folder `LEIA-ME` if present.
2. Use cubes/groups consistent with existing race files. Java Edition player accessories here are rigid groups, not a deforming armature.
3. Put joint pivots on group origins. Keep names the runtime already understands; read `BbModel.Tag.roleOf` and the class header before renaming.
4. Embedded textures are often base64 PNG. Keep UVs the loader already reads: saved per-face UV or Blockbench box UV.
5. `glow*` groups render unshaded and untinted. Tinted parts need light textures because color is multiplied.

## Validation

- JSON parses; `elements`, `groups`/`outliner`, and textures resolve.
- Every animated or physics group used by Java still exists after the edit.
- No cube uses a missing texture index.
- Resource copy still picks the file up under `modelos_bbmodel`.
- If Blockbench MCP is unavailable, edit JSON or use Blockbench desktop; do not install MCP.

Load `blockbench-modeling` for cube workflow. Load `blockbench-use` only when MCP tools are actually present.
