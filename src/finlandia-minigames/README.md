# • finlandia • Minigames Mod (`v3.0.2`)

A universal **Server + Client Fabric 26.3** minigame hub mod featuring a **Right-Side HUD Panel**, a **Pure Void Sky Hub + Bed Wars** (`finlandia:void_arena` with **Small / Medium / Large** maps, **2/3 Ready-Up Start**, custom proximity-visible **`Nothing Block`** border & Adventure Ghost Mode), a **Nether Star Game Selector**, and **4 authentic, full community-created Minecraft Realms / Planet Minecraft minigame maps** upgraded & ported to **Minecraft 26.3** inside their own dedicated isolated custom dimensions!

## Versioning Policy (`X.Y.Z`)
- **Patch (`+0.0.1`)**: Any update, fix, or tweak (`3.0.1` → **`3.0.2`**).
- **Minor (`+0.1.0`, reset patch to `0`)**: Adding a new minigame.
- **Major (`+1.0.0`, reset minor & patch to `0`)**: Brand-new major overhaul.

## What's New in `v3.0.2` (Major Bug-Fix Pass Across All 5 Games)
- **Bed Wars Pitch-Black Darkness Fixed**: [`NothingBlock`](src/main/java/io/github/landrcy/finlandia/block/NothingBlock.java) now propagates 100% of skylight (`propagatesSkylightDown = true`, `getShadeBrightness = 1.0f`, empty visual shape) so the Nothing Block roof never shadows the Bed Wars arena.
- **Island Fall (& Beaconators) Map Artworks Fixed**: Bundled & remapped all Island Fall (`+1000`) and Beaconators (`+2000`) custom `minecraft:map_id` artworks so lobby wall maps display cleanly with zero ID collision against Arbalist (`0..56`).
- **Makers Wars II Multi-Round & Respawn Fixes**:
  - Replaced bounding-box `@e[x=...,dx=...]` scoping with `distance=0..` across all 4 imported maps so `sort=nearest` sorts from exact execution coordinates (fixing duplicated/stacked `"Right click me"` statues after Round 1!) and `tp @e 0 -1000 0; kill @e` cleanly removes old entities.
  - Set per-dimension forced `RespawnConfig` + `ServerPlayerEvents.AFTER_RESPAWN` safeguard (saving/restoring personal respawn beds in `PlayerSnapshot`) so dying inside Makers Wars II or any imported map NEVER sends you back to the Overworld!
- **Dungeon of the Arbalist Fixes**:
  - Fixed `sort=nearest` across all 995 functions (unbreaking raycast doors, shop items, boss buttons, and enemy spawning!).
  - Force-loaded critical machinery chunks (`(0,0)` RNG chest / shulker / sign in Arbalist & Makers Wars II, plus command block rooms in Island Fall & Beaconators).
  - Upgraded remaining MC 26.3 `equipment.{offhand,head,chest,legs,feet}` slot checks, `.count` NBT paths, indented `summon`/`give` DFU lines (`lobby:npc/summon`), colored leggings shulker box, and witch lingering potions.
- **Never Get Stuck in Any Minigame Lobby**: Keeps the **`★ Game Selector`** Nether Star in an open hotbar slot across real map lobbies, sends clickable **`[★ Game Menu]`** & **`[⌂ Return to Lobby]`** buttons on join, and supports `/lobby`, `/hub`, `/menu`, `/leave`, and `/exit` universally.

## Included in `v3.0.1` (Bed Wars Ready-Up + Bigger Small / Medium / Large Maps)
- **2/3 Rounded-Up Ready-Up System**: Matches no longer auto-start before everyone is set. Right-click your lobby **`★ Ready Up`** star (or type `/ready` / `/bw ready`) to toggle ready (glows bright green **`✔ READY! ★`**). The countdown starts automatically once at least **⌈2/3 × players⌉** are ready (e.g. 1/1, 2/2, 2/3, 3/4, 4/5, 4/6, 6/8, 11/16) and pauses cleanly if someone unreadies or new unready players join.
- **Bigger Bed Wars Arenas & Larger Islands (Small / Medium / Large)**:
  - **Small** (`153×153`): Fast rush battles — `17×19` team islands, `27×27` Mid (2 Emerald gens), `13×13` Diamond islands (~32-block bridge gap).
  - **Medium** (`197×197`, default): Spacious classic — `21×23` team islands, `35×35` Mid (4 Emerald gens), `15×15` Diamond islands (~44-block bridge gap).
  - **Large** (`249×249`): Massive tournament arena — `25×27` team islands, `45×45` Mid (4 Emerald gens + outer PvP cover walls), `19×19` Diamond islands (~59-block bridge gap).
- **In-Lobby Map Size GUI & Commands**: Right-click the **`Map Size`** item in slot 1 of the Bed Wars waiting lobby (or run `/bw size <small|medium|large>`) to rebuild the arena live to Small, Medium, or Large, complete with its scaled hollow **`Nothing Block`** border shell.

## Included Minigames & Authentic MC 26.3 Ported Maps
1. **Void Bed Wars** (`finlandia:void_arena` — *Custom Finlandia Void Bed Wars*): Small / Medium / Large arenas, 2/3 Ready-Up lobby, proximity-visible **`Nothing Block`** border (`≤ 5` blocks), Adventure Ghost Mode, no-fire Fire Charges, dual Villager Shops, no crafting, and no vanilla advancements.
2. **Makers Wars II** (`finlandia:makers_wars` — *Official MineMakers Team `v2.4.0`*, native MC 26.3): 168 datapack functions, 16 custom advancements, all 9 arenas, Market phase, 8 teams, and Hazards.
3. **Dungeon of the Arbalist** (`finlandia:arbalist` — *Official Command Realm `v1.1.4`*, ported `1.20.1 → 26.3`): 231 procedural room structures, 995 functions, 241 loot tables, 134 advancements, 57 custom map artworks, 249 objectives, 92 teams, and 4 command storages.
4. **Island Fall** (`finlandia:island_fall` — *Official Minermen Team Realms Map*, ported `1.16.4 → 26.3`): 436 sky-island structures, 1,769 upgraded command blocks, 743 structure blocks, `mctools` loot tables, elytra toggle, and per-dimension shrinking world border.
5. **Beaconators** (`finlandia:beaconators` — *Official Jbip / MineMakers `v0.8a`*, ported `1.8 → 26.3`): All 494 command blocks rewritten to 26.3 syntax (coin shop, grappling hook, fire spell, double jump, scrolls, Bonus Pig/Ocelot, and Diamond Mystery).

## Installation (Server + Client)
1. Install **Fabric Loader `0.20.1+`** + **Fabric API `0.169.0+26.3`** for **Minecraft 26.3** (Java 25).
2. Drop `finlandia-minigames-3.0.2-mc26.3-fabric.jar` into `mods/` on both server and client.
3. **Important**: Existing `v3.0.0`/`v3.0.1` worlds automatically re-extract the upgraded `v3.0.2` maps and auto-repair stale Bed Wars skylight on boot! (If upgrading from pre-`3.0.0`, start a fresh world so Minecraft registers all 5 custom dimensions.)

## Commands
- `/hub` or `/lobby` — Warp to the floating void Hub from anywhere
- `/menu` or right-click **`★ Game Selector`** — Open the 5-game selector GUI
- `/play <bedwars|makerswars|arbalist|islandfall|beaconators>` — Warp directly into any game or authentic map
- `/ready` or `/bw ready` — Toggle Ready-Up in Bed Wars lobby (2/3 rounded up to start)
- `/bw size <small|medium|large>` — Pick Small, Medium, or Large Bed Wars arena
- `/bw create <arena> [small|medium|large]` — Create a custom-sized void Bed Wars arena (OP)
- `/leave` or `/exit` — Cleanly exit your current game/map and restore your state
- `/finlandia` — Show server status & version (`3.0.2`)
