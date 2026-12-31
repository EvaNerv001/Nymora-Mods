---
name: nymora-network-sync
description: Adds and repairs Nymora multiplayer packets and client/server state sync. Use when skills, cosmetics, FX, or entity behavior work in single-player but desync for other players.
---

# Multiplayer and synchronization

All race packets register in `network/ModNetwork.java` with protocol registrar `"1"`. Server authority stays on the server; clients play FX from `playToClient` packets or synced data.

## Rules

1. Add a packet by copying an existing payload in `network/` and one register line in `ModNetwork`. Do not invent a second bus.
2. Gameplay results (damage, summons, cooldowns) resolve on the server. Visual-only client prediction must reconcile with the packet.
3. Race/customization already sync through the project's data attachments (`ModData`). Read `Profile` / `Customization` before adding a new channel.
4. FX packets carry ids/phases, not full client state dumps, matching current payloads such as `OrcFx`.
5. Validate handler thread: enqueue client work the same way existing handlers do.
6. Test with a dedicated server run plus a second client when the change is visible to others.

Never trust client-only accessory physics as multiplayer truth.
