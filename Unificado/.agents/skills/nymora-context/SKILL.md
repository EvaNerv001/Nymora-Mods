---
name: nymora-context
description: Manages Nymora session context and file scope. Use when a task spans many races, assets, and systems, or when context is filling with unrelated mods, copies of the project, or whole documentation dumps.
---

# Context management

This workspace is the nested `Nymora_Unificado` mod, not every Nymora folder under Downloads.

## Keep

- Current task files
- Direct callers/callees
- The one skill set chosen by `nymora-development-router`
- Installed versions from Gradle and `run/mods`

## Drop

- Other unzipped Nymora copies (`Nymora_Oni_V5`, older `Orc_Postura` trees, Runas, Taberna) unless the user names them
- Full NeoForge/Iris/Photon documentation
- Unselected skills under `.agents/skills`
- `run/saves`, Gradle caches, and `build/` outputs except logs needed for a crash

## Procedure

1. Restate the task in one sentence and the files that can change.
2. Read the smallest existing implementation that already solves a similar case.
3. If a doc is required, open the specific page or class, not the site root.
4. After edits, keep only verification evidence in the reply.

Do not modify unrelated source to "clean up" context.
