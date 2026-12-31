---
name: nymora-shaders
description: Edits Nymora shaderpacks, GLSL, and OpenGL state for the Iris pipeline. Use when changing run/shaderpacks, core shaders, entity emission under shaders, or raw GL usage in this client.
---

# GLSL, OpenGL, and shaderpacks

Active pack name is stored in `run/config/iris.properties` (`shaderPack=Nymora_Dark_Fantasy_5.3.1_Eclipse_Sem_Feixe(1).zip`). Shaders may be disabled there even when a pack is selected. Treat the pack zip and Iris config as the source of truth.

## Rules

1. Identify whether the bug happens with shaders off, shaders on, and Sodium only.
2. Read the actual pack files (`shaders.properties`, `*.vsh`, `*.fsh`, `*.glsl`) before proposing uniforms or program names.
3. Minecraft 1.21.1 uses the core shader / `RenderType` path. Do not paste modern 26.x or Bedrock shader code.
4. Custom entity draws must set the same fog, light, overlay, and transparency state as neighboring vanilla/mod draws.
5. `glow` parts in `BbModel` are the current emissive mechanism; shader emission is additional, not a silent replacement.
6. Raw OpenGL belongs behind existing Blaze3D wrappers unless a measured incompatibility requires otherwise.

## References

- Pack options: https://shaders.properties/
- OpenGL: https://wikis.khronos.org/opengl/ — look up the function you are about to call.
- Iris: https://github.com/IrisShaders/Iris

Load `nymora-iris-sodium` whenever the change can break Sodium terrain or Iris pipelines.
