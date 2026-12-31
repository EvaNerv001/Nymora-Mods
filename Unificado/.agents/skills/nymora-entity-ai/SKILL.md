---
name: nymora-entity-ai
description: Implements Nymora summon and pet behavior. Use when editing ImpAutonomy, UnholySummonEntity, ImpBond, pet interactions, or other custom entity AI in etherealms_races.
---

# Entity AI

Demon imps are the current custom-behavior focus. `ImpAutonomy` runs on the server, picks idle behaviors, and syncs `BEHAVIOR` / `BEHAVIOR_AT` / `BEHAVIOR_VAR` on `UnholySummonEntity`. The client only draws.

## Rules

1. Combat, follow, stay/return, player interaction, and spawn cancel idle autonomy. Keep that priority.
2. Personality weights come from the summon UUID. Do not replace them with a single global timer.
3. Enable a behavior flag only when the `.bbmodel` clip it needs exists, matching the comments in `ImpAutonomy`.
4. Register new entities in `ModEntities` and their renderer in the existing client register path.
5. Goals/brain APIs must be verified against 1.21.1 mapped names in this project, not from memory of older Forge.
6. Verify dedicated server logs plus client animation for the same behavior id.

If the task is only a visual clip, use `nymora-rigging-animation` instead of changing AI.
