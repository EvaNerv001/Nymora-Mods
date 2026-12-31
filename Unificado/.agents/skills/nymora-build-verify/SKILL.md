---
name: nymora-build-verify
description: Compiles, runs, and verifies the Nymora NeoForge mod. Use when building, debugging crashes, checking mixins, or deciding whether a Nymora task is actually finished.
---

# Debug, compile, and test

## Commands

From the project root, use the wrapper already in the repo:

- Windows: `.\gradlew.bat compileJava`
- Full jar: `.\gradlew.bat build`
- Client: `.\gradlew.bat runClient`
- Server: `.\gradlew.bat runServer`

Gradle wrapper is `9.2.1`. Java toolchain is 21. `git` may be absent on this machine; do not block verification on git.

## Debug order

1. Read the actual compiler error or `run/logs/latest.log`.
2. Load `systematic-debugging` before proposing a fix.
3. Mixin failures: confirm json, target method, and client-only classloading.
4. Missing model/FX: confirm resource path after `processResources`, including `modelos_bbmodel` copy.
5. Load `verification-before-completion` before saying the task is done.
6. Load `minecraft-testing` only if adding automated tests. This repo currently has no dedicated test source set in the inspected tree; do not claim tests ran if they do not exist.

Do not declare success from a code read alone.
