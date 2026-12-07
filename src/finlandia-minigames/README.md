# • finlandia • Minigames Mod (`v3.0.1`)

A universal **Server + Client Fabric 26.3** minigame hub mod featuring a **Right-Side HUD Panel**, a **Pure Void Sky Hub + Bed Wars** (`finlandia:void_arena` with **Small / Medium / Large** maps, **2/3 Ready-Up Start**, custom proximity-visible **`Nothing Block`** border & Adventure Ghost Mode), a **Nether Star Game Selector**, and **4 authentic, full community-created Minecraft Realms / Planet Minecraft minigame maps** upgraded & ported to **Minecraft 26.3** inside their own dedicated isolated custom dimensions!

## Versioning Policy (`X.Y.Z`)
- **Patch (`+0.0.1`)**: Any update, fix, or tweak (`3.0.0` → **`3.0.1`**).
- **Minor (`+0.1.0`, reset patch to `0`)**: Adding a new minigame.
- **Major (`+1.0.0`, reset minor & patch to `0`)**: Brand-new major overhaul.

## What's New in `v3.0.1` (Bed Wars Ready-Up + Bigger Small / Medium / Large Maps)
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
2. Drop `finlandia-minigames-3.0.1-mc26.3-fabric.jar` into `mods/` on both server and client.
3. **Important**: Start a **fresh world** (if upgrading from pre-3.0.0) so Minecraft registers all 5 custom dimensions (`void_arena`, `makers_wars`, `arbalist`, `island_fall`, `beaconators`).

## Commands
- `/hub` or `/lobby` — Warp to the floating void Hub
- `/menu` or right-click **`★ Game Selector`** — Open the 5-game selector GUI
- `/play <bedwars|makerswars|arbalist|islandfall|beaconators>` — Warp directly into any game or authentic map
- `/ready` or `/bw ready` — Toggle Ready-Up in Bed Wars lobby (2/3 rounded up to start)
- `/bw size <small|medium|large>` — Pick Small, Medium, or Large Bed Wars arena
- `/bw create <arena> [small|medium|large]` — Create a custom-sized void Bed Wars arena (OP)
- `/leave` — Cleanly exit your current game/map and restore your state
- `/finlandia` — Show server status & version (`3.0.1`)
