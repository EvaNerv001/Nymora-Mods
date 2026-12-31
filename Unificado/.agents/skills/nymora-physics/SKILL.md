---
name: nymora-physics
description: Tunes Nymora client-side accessory physics, springs, elasticity, and collision response. Use when hair, tails, earrings, masks, cloth, or impact motion jitters, clips, or ignores player movement.
---

# Nymora physics, elasticity, collisions

Accessory physics currently lives on the client in `RaceLayer.Phys` and is consumed by `BbModel`. It is a damped spring system driven by player motion, look, swim, elytra, jump, hurt, and sleep. Tail history uses delayed samples so later joints follow earlier ones.

## Rules

1. Read the current spring integration in `RaceLayer.animOf` before changing constants.
2. Keep `dt` clamped as the current code does; large frame gaps must not explode the spring.
3. Sleep, swim, fly, ride, and first-person need explicit checks; do not assume ground idle.
4. Collision here is visual: keep hair/tails/masks from cutting the head, torso, or armor using the project's existing offsets and group rules. Do not add a full physics engine.
5. Server combat knockback stays in gameplay code; this skill covers render-side secondary motion unless the user is changing traits such as slime jump.
6. Verify walk, sprint, jump, land, sharp turn, look up/down, swim, and the accessory that was edited.

Preserve per-player `WeakHashMap` state and the separation between hair, earrings, tail, and mask springs.
