---
name: nymora-blender-export
description: Moves Nymora assets between Blender, glTF, and Minecraft bbmodel or texture workflows. Use when editing .blend files, bpy scripts, Oni animation previews, or exporting Blender work into this mod.
paths:
  - "blender/**"
  - "**/*.blend"
  - "**/*.blend1"
  - "**/*.glb"
  - "**/*.gltf"
---

# Blender to Nymora / Minecraft

Blender 5.3 is installed at `C:\Program Files\Blender Foundation\Blender 5.3`. Project work already lives under `blender/`, for example `blender/oni_v21/`.

## Workflow

1. Inspect the existing `.blend` and any `bpy` script beside it before writing a new pipeline.
2. Prefer `blender --background --python script.py` for batch export. Check the script's own failure path; a Blender process can exit 0 after a Python error unless configured otherwise.
3. Minecraft Java delivery for this mod is usually `.bbmodel` + PNG, not a raw GLB in the jar. Use GLB only as an intermediate the user requested.
4. Convert axes, scale, and origins explicitly. Minecraft/Blockbench units are 16 px per block; confirm the current file's scale instead of assuming meters.
5. Rigid accessories must survive as named groups/objects that `BbModel` can bind.
6. Do not start or reconfigure Blender MCP. If MCP tools are absent, stay on files and bpy.

## References

- bpy: https://docs.blender.org/api/current/ — open only the modules the script uses.
- glTF: https://github.com/KhronosGroup/glTF
- Load `blender-mcp` only when that MCP server is already connected.
- Load `voxel-diorama-blender` only for cube dioramas, not for player accessories.
