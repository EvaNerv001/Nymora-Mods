---
name: nymora-rigging-animation
description: Rigs and animates Nymora bodies, accessories, and skill motions. Use when editing bbmodel clips, PlayerModel mixin poses, skill motion classes, or Blender/Blockbench character animation for this mod.
---

# Nymora rigging and animation

Two animation sources exist and must stay distinct:

1. Locomotion pose copied from vanilla `PlayerModel` after `setupAnim`.
2. Extra clips stored on the `.bbmodel`, plus skill motion classes such as `MaskMotion`, `PounceMotion`, `SmashMotion`, `DragonMotion`, `DemonMotion`.

`PlayerModelMixin` applies feline pounce and orc stance on top of the player model, then copies jacket/hat/sleeves/pants from the posed parts.

## Rules

1. Read the current clip names in the target `.bbmodel` and the Java that plays them. `ImpAutonomy` already documents missing clips that stay disabled until the clip exists.
2. Rigid Minecraft animation: split bends at joints; keep overlap so rotation does not open holes.
3. Skill poses that must affect armor and the race mesh belong on `PlayerModel` parts or on groups bound to those parts.
4. Do not assume Player Animation Library drives this mod. It is a runtime jar, not the current pose source. Inspect before integrating it.
5. IK is optional polish. Prefer the existing delayed-spring and clip approach unless the user asks for an IK solve.
6. Verify idle, walk, sneak, swim, sleep, first person, and the skill that was changed.

Load `rig-motion-skill` for acting/timing. Load `blockbench-animation` for clip editing. Keep Roblox R6 guidance out of this Java project.
