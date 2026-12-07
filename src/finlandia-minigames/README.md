# • finlandia • Minigames Mod (`v2.0.0`)

A universal **Server + Client Fabric 26.3** minigame hub mod featuring a **Right-Side HUD Panel**, a **Pure Void Arena Dimension** (`finlandia:void_arena`), a **Nether Star Game Selector**, **Lobby Start Star scenes**, and **7 complete playable minigames** (Hypixel Bed Wars + 6 classic Minecraft Realms favorites rebuilt natively for Minecraft 26.3).

## Versioning Policy (`X.Y.Z`)
- **Patch (`+0.0.1`)**: Any update, fix, or tweak.
- **Minor (`+0.1.0`, reset patch to `0`)**: Adding a new minigame.
- **Major (`+1.0.0`, reset minor & patch to `0`)**: Brand-new major overhaul (`1.0.0` → `2.0.0` for the Void Dimension, Hub Star Selector, Right-Side HUD & Realms Arcade Pack).

## What's New in `v2.0.0`
1. **Right-Side HUD Panel**:
   - Anchored cleanly on the **right side** of the screen showing **`• finlandia •`**, green **`players online: <count>`**, **`version: 2.0.0`**, and live stats for whichever minigame you're playing!
2. **Pure Void Dimension (`finlandia:void_arena`)**:
   - Official Minecraft 26.3 empty flat void dimension — Bed Wars and all Realms arenas float over **true endless void sky** with zero normal terrain beneath!
3. **Finlandia Sky Hub + Nether Star Game Selector + Lobby Start Star**:
   - Join or run `/hub` (`/lobby`) to warp to the floating sky hub and receive your **`★ Game Selector`** Nether Star.
   - Right-click the Star to open the **54-slot Game Selector GUI** and warp straight into any minigame's waiting scene.
   - In every waiting lobby, right-click the **`★ Start <Game>`** Star to launch the match (solo or with friends!) — plus a Team/Kit Config item and Return-to-Hub bed.
4. **7 Playable Minigames (Rebuilt Natively for MC 26.3 — Zero Broken Legacy Command Blocks!)**:
   - **Bed Wars** (`bedwars`): Pure-void geometric stone islands, Base Forges + spinning Diamond/Emerald holograms, 2 custom tabbed Villager GUIs (Item Shop + Diamond Team Upgrades/Traps), spawn/villager/generator build protection, Fireballs, auto-TNT, Ender Dragon bed-break roar, and 5s respawn.
   - **Dungeon of the Arbalist** (`arbalist`): 3×3 randomized stone dungeon grid, locked Iron Bar doors bought with Gold Coins, Arbalist Forge Crossbow Upgrade Villager (`Quick Charge`, `Multishot`, `Piercing IV`, Boosters), Ghost teammate revives, Center Overlord Boss & Escape Portal!
   - **Makers Wars II** (`makerswars`): Void SkyWars with a **1,000-Point Custom Kit Builder GUI** (weapons, armor, blocks, lava, ender pearls, and Blaze/Skeleton summon orbs!).
   - **TNT Fall** (`tntfall`): 4 stacked crumbling void layers + escalating raining TNT waves + 3 Double-Jump Feathers!
   - **Beaconators** (`beaconators`): Expanding void spiral arena with **5 active glowing Beacons**, Attackers vs Defenders, Defender Beacon-Warp Compass, and authentic Coin Shop (`Life Extractor`, `Fire Spell`, `Bridge Destroyer Scroll`, `Blazing Torch`)!
   - **Missile Wars** (`missilewars`): Red vs Blue void chasm with native Java flying Slime/Honey + TNT missiles (Tomahawk, Shieldbuster, Lightning, Juggernaut, Barrier Shield Walls) you can ride across the void to blow up the enemy Nether Portal!
   - **Spleef Arena** (`spleef`): 3-layer void snow spleef with Efficiency V Diamond Shovel & snow-breaking Snowballs!

## Installation (Server + Client)
1. Install **Fabric Loader `0.20.1+`** + **Fabric API `0.169.0+26.3`** for **Minecraft 26.3** (Java 25).
2. Drop `finlandia-minigames-2.0.0-mc26.3-fabric.jar` into `mods/` on both server and client.
3. For a **true pure-void dimension**, create a fresh world (or enable the `finlandia` mod datapack) so Minecraft registers `finlandia:void_arena`.

## Commands
- `/hub` or `/lobby` — Warp to the floating void Hub
- `/menu` or right-click **`★ Game Selector`** — Open the 7-game selector GUI
- `/play <bedwars|arbalist|makerswars|tntfall|beaconators|missilewars|spleef>` — Quick-join any game
- `/bw` — Warp straight into Void Bed Wars
- `/finlandia` — Show server status & version (`2.0.0`)
