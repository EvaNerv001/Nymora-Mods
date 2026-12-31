---
name: nymora-development-router
description: Selects only the Agent Skills needed for a Nymora SMP task. Use at the start of any Nymora, etherealms_races, NeoForge, Blockbench, Blender, Photon, Iris, Sodium, mixin, HUD, or shader work so unused skills stay unloaded.
---

# Nymora development router

Select the smallest skill set that can finish the task. Read this file first. Then read only the matching `SKILL.md` files. Open a skill's `references/` only after that skill is selected and the extra detail is required.

## Mandatory rules

- Não carregar todas as Skills simultaneamente.
- Não ler documentações inteiras desnecessariamente.
- Não duplicar Skills com a mesma finalidade.
- Utilizar carregamento progressivo de referências.
- Priorizar as versões reais das dependências instaladas.
- Não inventar APIs, classes ou métodos.
- Verificar resultados antes de declarar uma tarefa concluída.
- Preservar decisões existentes do projeto.

## Startup

1. Read `gradle.properties`, `build.gradle`, and the files the task actually touches.
2. Classify the task with the table below.
3. Load at most 1 process skill and 1–3 domain skills.
4. If an external skill and a Nymora skill cover the same job, load the Nymora skill for project rules and the external skill only for the missing procedure.
5. Stop. Do not preload the rest of `.agents/skills/`.

Installed versions to trust before any API claim:

- Minecraft `1.21.1`, NeoForge `21.1.266`, Java `21`, Gradle `9.2.1`, ModDevGradle `2.0.148`
- Runtime jars in `run/mods/`: Photon `2.2.14`, LDLib2 `2.2.52`, Iris `1.8.14-beta.1`, Sodium `0.8.15`, Player Animation Library `1.1.6`
- Mod id `etherealms_races`, package `etherealms.races`
- Source of truth for Photon calls already used: `src/main/java/etherealms/races/client/render/MaskPhotonFx.java`

If a jar version differs from this list, the jar wins.

## Route

| Task | Load | Skip unless needed |
|---|---|---|
| Java / NeoForge gameplay, items, data | `nymora-neoforge-java`, `minecraft-modding` | `java-development` only for general Java/Gradle issues |
| Compile, crash, test, Gradle | `nymora-build-verify`, `systematic-debugging`, `verification-before-completion` | `minecraft-testing` if adding tests |
| Entity or accessory render | `nymora-entity-rendering` | `nymora-iris-sodium` if the bug is shader-only |
| `.bbmodel`, voxel cubes, pivots | `nymora-bbmodel`, `blockbench-modeling` | Blockbench MCP skills only if Blockbench MCP tools exist |
| UV, texture, emissive glow | `nymora-texturing-uv`, `blockbench-texturing` | `blockbench-pbr-materials` only for PBR/Iris maps |
| Rig, IK, body clips | `nymora-rigging-animation`, `rig-motion-skill` | `blockbench-animation` if editing Blockbench clips |
| Blender / bpy / GLB / `.blend` | `nymora-blender-export` | `blender-mcp` only if Blender MCP tools exist in the session |
| Hair, tail, mask springs, collision | `nymora-physics` | |
| Armor covering ears, horns, tails, chest | `nymora-armor-fit` | `nymora-entity-rendering` |
| Photon `.fx`, LDLib, particles | `nymora-photon-vfx` | `blockbench-particles` only for Bedrock particle JSON |
| Shaderpack, GLSL, OpenGL | `nymora-shaders` | `nymora-iris-sodium` |
| Iris / Sodium compatibility | `nymora-iris-sodium` | |
| HUD, menus, screens | `nymora-ui-hud` | |
| Packets, client/server state | `nymora-network-sync` | |
| Imp, summon, mob behavior | `nymora-entity-ai` | |
| FPS, GC, allocations, Sodium cost | `nymora-performance` | `java-development` JVM files only if profiling evidence exists |
| Race fantasy, skill numbers | `nymora-game-design` | |
| Long session, many files, context | `nymora-context` | |
| Plan a multi-step change | `writing-plans`, then `executing-plans` | `subagent-driven-development` only for large parallel work |
| Review request / review comments | `requesting-code-review` or `receiving-code-review` | |

## Progressive references

- Official docs listed in a skill are lookup targets, not files to ingest whole.
- Read the project's existing class before searching the web.
- Never copy Minecraft 26.x, Fabric, Paper, Spring Boot, Hytale, or Roblox instructions into this 1.21.1 NeoForge mod.

## MCP

Do not install MCP servers. If a selected skill needs Blockbench MCP or Blender MCP and those tools are absent, say so and continue with file/JSON/bpy workflows that do not need MCP.

## Done

A task is complete only after `nymora-build-verify` or the selected verification skill has evidence: compile, targeted run, model JSON check, or screenshot/log as the change requires.
