---
name: nymora-game-design
description: Designs and balances Nymora races, skills, and SMP fantasy. Use when changing cooldowns, damage, race passives, professions, lore, or player-facing ability rules.
---

# Game design and balance

Preserve existing race fantasy and decisions. Read `HABILIDADES.md`, `README.md`, lang files, `Skills`, `SkillEffects`, and the race `*Traits` class before changing numbers.

## Rules

1. Server gameplay and client fantasy stay aligned: if the tooltip says one cooldown, `SkillCooldownPacket` and server state must match.
2. Change one race or skill at a time unless the user asks for a pass across all races.
3. SMP constraints: other players must see the skill, and dedicated-server play cannot depend on client-only state.
4. Lore lives in lang/docs already written in Portuguese; do not rewrite lore as part of a numeric tweak.
5. Optional VFX never become the only carrier of gameplay information.
6. After a numbers change, compile and verify the skill in client plus the tooltip/HUD.

Ask one short question only when the intended fantasy or power budget is missing and would change the design.
