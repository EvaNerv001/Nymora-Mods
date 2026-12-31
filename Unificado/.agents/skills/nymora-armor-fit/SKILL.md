---
name: nymora-armor-fit
description: Fits Nymora race accessories to vanilla armor and equipment. Use when helmets, chestplates, elytra, or held items clip horns, ears, hair, tails, masks, chest volume, or race meshes.
---

# Accessory and armor adaptation

Vanilla armor still renders on the player. The race mesh replaces the visible body. Accessories must remain readable with and without equipment.

## Known project behavior

- `ChestLayer` hides the feminine chest volume when a chestplate is equipped (`EquipmentSlot.CHEST`).
- `RaceLayer` comments state armor, items, and name stay vanilla while the body skin is hidden.
- Mask, kanabo, crystal, and night-eye layers have their own visibility rules; read those classes before changing hide logic.

## Workflow

1. Identify the accessory groups in the race `.bbmodel` and the Java layer that draws them.
2. Test leather/iron/diamond helmet and chest, plus elytra if the race has a back accessory.
3. Prefer hide, offset, or inflate rules already used by the project over rewriting armor models.
4. Helmet: horns, ears, hair, and masks are the usual conflicts. Chest: tails, wings, backpacks, chest volume. Legs/boots: digitigrade or tail bases.
5. First-person arms must still match the race when armor is worn.
6. Do not disable armor rendering to hide clipping.

Verify create-preview, third person, and first person with armor on and off.
