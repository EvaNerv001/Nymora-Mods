---
name: nymora-ui-hud
description: Builds Nymora screens, HUDs, and menus. Use when editing SkillHud, RealmCreateScreen, race selection, radial pet menus, fonts, or GUI layers.
---

# Interfaces, HUDs, and menus

## Anchors

- HUD: `client/SkillHud.java` registered with `RegisterGuiLayersEvent` above `VanillaGuiLayers.HOTBAR`
- Frames/icons: `SkillFrame`, `NymoraSkillIcons`
- Create flow: `client/screen/RealmCreateScreen.java`, `MenuTheme`, `RaceStyle`
- Fonts: `assets/etherealms_races/font/rpg.json`, `mc.json`
- Preview rendering uses `RaceLayer` screen flags

## Rules

1. Follow the existing screen/HUD classes; do not introduce a UI library.
2. Key labels and cooldowns come from `SkillHud` / packets already in the mod.
3. Layout must survive the project's GUI scale and the Portuguese strings in `pt_br.json`.
4. Preview models in the create screen must keep using the same race assets as in-world rendering.
5. Input: `SkillHud` reads keys directly so Ctrl/Shift do not eat skill keys; preserve that if editing binds.
6. Verify HUD with hotbar, chat, inventory, and the create screen.

NeoForge GUI docs: https://docs.neoforged.net/docs/1.21.1/ — open the screens/GUI layer page only when the existing registration is not enough.
