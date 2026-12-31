---
name: nymora-entity-rendering
description: Renders Nymora player races, accessories, and custom entities in Minecraft 1.21.1. Use when editing RaceLayer, BbModel drawing, RenderLayer registration, first-person arms, or entity renderers.
---

# Nymora entity and accessory rendering

The race body is a `.bbmodel` drawn as a `RenderLayer` on the player. The vanilla skin is hidden by mixin; armor, held items, and the name stay vanilla. Pose comes from the already-animated `PlayerModel`.

## Anchors

- Registration: `client/ClientInit.java` `AddLayers`
- Player layer: `client/render/RaceLayer.java`
- Model runtime: `client/render/BbModel.java`, `RaceModels.java`
- Extra layers: `ChestLayer`, `KanaboLayer`, `CrystalLayer`, `NightEyesLayer`
- Entity renderers: `UnholyRenderers`, `HellChainsRenderer`, `AstralArrowRenderer`, `ForestAuraRenderer`
- First person: `MaskFirstPerson`, `SmashFirstPerson`, `DemonFirstPerson`, `DragonBreathFirstPerson`

## Rules

1. Keep accessory transforms parented to the same `PlayerModel` parts the game already posed.
2. Group names in `BbModel` drive binding (`head`, `right_arm`, `left_arm`, `right_leg`, `left_leg`) and tint/visibility prefixes (`glow`, `skin`, `hair`, `eye`, `tail`, `fem`, `masc`).
3. Draw with the `RenderType` already used by the neighboring layer. Check Iris/Sodium impact before adding a new core shader or raw GL state.
4. First-person rendering must not assume the third-person body pass ran.
5. Preview screens set `RaceLayer.SCREEN_PASS` / `PREVIEW`; keep that path working.
6. Verify in third person, first person, armor, and the character-create preview.

Do not replace this bbmodel pipeline with GeckoLib or PAL unless the user asks. PAL is installed in `run/mods` but is not a compile dependency.
