# • finlandia • Minigames Mod (`v3.0.0`)

A universal **Server + Client Fabric 26.3** minigame hub mod featuring a **Right-Side HUD Panel**, a **Pure Void Sky Hub + Bed Wars** (`finlandia:void_arena` with custom proximity-visible **`Nothing Block`** border & Adventure Ghost Mode), a **Nether Star Game Selector**, and **4 authentic, full community-created Minecraft Realms / Planet Minecraft minigame maps** upgraded & ported to **Minecraft 26.3** inside their own dedicated isolated custom dimensions!

## Versioning Policy (`X.Y.Z`)
- **Patch (`+0.0.1`)**: Any update, fix, or tweak.
- **Minor (`+0.1.0`, reset patch to `0`)**: Adding a new minigame.
- **Major (`+1.0.0`, reset minor & patch to `0`)**: Brand-new major overhaul (`2.0.1` → **`3.0.0`** for importing the real, full original minigame maps, pre-upgraded via Mojang's official Minecraft 26.3 upgrader & bundled into one self-contained `.jar`).

## What's New in `v3.0.0` (Real Imported Official Minigame Maps)
Removed all placeholder Java recreations and bundled **4 REAL, FULL official minigame maps** — downloaded directly from their original creators, upgraded to **Minecraft 26.3 (`DataVersion 5023`)** via Mojang's DataFixerUpper, ported & dimension-isolated so all 4 run side-by-side cleanly with **Bed Wars** and the **Sky Hub**:

1. **Makers Wars II** (`finlandia:makers_wars` — *Official MineMakers Team `v2.4.0`*)
   - Native MC 26.3 world, 168 datapack functions, 16 custom advancements, 9 arenas (Canyon, Desert, End, Inferno, Outpost, Plains, Ruins, Village, Winter), full Market phase, 8 teams, and custom Hazards — dimension-scoped so it never interferes with Hub or Bed Wars.
2. **Dungeon of the Arbalist** (`finlandia:arbalist` — *Official Command Realm `v1.1.4`*)
   - Complete roguelite crossbow dungeon ported from `1.20.1` → `26.3`: all 231 procedural dungeon room structures, 995 datapack functions, 241 loot tables, 134 custom advancements, 57 custom map artworks, 249 scoreboard objectives, 92 teams, and 4 command storages.
3. **Island Fall** (`finlandia:island_fall` — *Official Minermen Team Realms Map*)
   - Full Minecraft Realms sky-island survival battle ported from `1.16.4` → `26.3`: 436 sky-island structures, 1,771 upgraded command blocks, 743 structure blocks, 10 `mctools` loot tables (explosive & lightning arrows, custom weapons), elytra toggle, and per-dimension shrinking world border.
4. **Beaconators** (`finlandia:beaconators` — *Official Jbip / MineMakers `v0.8a` Classic Map*)
   - Authentic 1.8 classic Strikers vs Defenders 3-Beacon assault map upgraded to `26.3`: all 497 command blocks rewritten from 1.8 → 26.3 syntax (coin shop, grappling hook, fire spell, double jump, War Scream & Bridge Destroyer scrolls, Bonus Pig/Ocelot, and Diamond Mystery side quest).
5. **Void Bed Wars** (`finlandia:void_arena` — *Custom Finlandia Void Bed Wars*)
   - Kept 100% intact with the proximity-visible **`Nothing Block`** (`finlandia:nothing_block`, visible ≤ 5 blocks, red-tinted transparent, unbuildable, lethal on touch), Fire Charge no-fire fix, Adventure Ghost Mode, no crafting, and no vanilla advancements.

## Core Features
- **One Self-Contained `.jar`**: Automatically extracts all 4 pre-upgraded MC 26.3 real map regions, custom map artworks, command storages, and scoreboards into their isolated dimensions on first server boot.
- **Zero Interference**: Each imported map's datapack tick loop pauses automatically when zero players are inside its dimension, and vanilla advancements remain suppressed while custom datapack advancements work 100%.
- **Right-Side HUD Panel**: **`• finlandia •`**, green **`players online: <count>`**, **`version: 3.0.0`**, and live info for whichever minigame or real map you're playing.

## Installation (Server + Client)
1. Install **Fabric Loader `0.20.1+`** + **Fabric API `0.169.0+26.3`** for **Minecraft 26.3** (Java 25).
2. Drop `finlandia-minigames-3.0.0-mc26.3-fabric.jar` into `mods/` on both server and client.
3. **Important**: Start a **fresh world** (so Minecraft registers all 5 custom dimensions: `void_arena`, `makers_wars`, `arbalist`, `island_fall`, `beaconators`). On first boot, all 4 authentic maps auto-install automatically!

## Commands
- `/hub` or `/lobby` — Warp to the floating void Hub
- `/menu` or right-click **`★ Game Selector`** — Open the 5-game selector GUI
- `/play <bedwars|makerswars|arbalist|islandfall|beaconators>` — Warp directly into any game or authentic map
- `/leave` — Cleanly exit your current game/map and restore your state
- `/bw` — Warp straight into Void Bed Wars
- `/finlandia` — Show server status & version (`3.0.0`)
