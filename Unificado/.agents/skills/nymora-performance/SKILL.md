---
name: nymora-performance
description: Optimizes Nymora CPU, GPU, and memory cost. Use when race rendering, physics, particles, Photon FX, or HUD work drops FPS, allocates per frame, or spikes memory with Sodium and Iris.
---

# CPU, GPU, and memory

Measure before changing. This client already draws a full bbmodel per visible player, runs springs, and may spawn Photon or particles.

## Hot spots to inspect first

- `RaceLayer` / `BbModel` per-player per-frame work and texture binds
- `WeakHashMap` physics state
- Particle spam in skill renderers
- HUD string/layout work in `SkillHud`
- Shader interaction causing extra entity redraws

## Rules

1. Use existing logs, F3, or a profiler. Do not guess a bottleneck.
2. Remove per-frame allocations in render paths; reuse the project's existing scratch objects.
3. Skip off-screen or preview-irrelevant work with the same visibility checks the renderer already has.
4. Keep Sodium/Iris enabled during the measurement that justified the change.
5. Do not "optimize" by lowering texture quality or disabling race features unless asked.
6. Re-measure the same scene after the change.

JVM tuning files from `java-development` load only if the evidence is heap/GC, not draw-call cost.
