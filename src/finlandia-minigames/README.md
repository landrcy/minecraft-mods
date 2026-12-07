# • finlandia • Minigames Mod (`v2.0.1`)

A universal **Server + Client Fabric 26.3** minigame hub mod featuring a **Right-Side HUD Panel**, a **Pure Void Arena Dimension** (`finlandia:void_arena`), a **Nether Star Game Selector**, **Lobby Start Star scenes**, the custom proximity-visible **`Nothing Block`** border, and **7 complete playable minigames** (Hypixel Bed Wars + 6 classic Minecraft Realms favorites rebuilt natively for Minecraft 26.3).

## Versioning Policy (`X.Y.Z`)
- **Patch (`+0.0.1`)**: Any update, fix, or tweak (`2.0.0` → `2.0.1` for the Bed Wars bug run, Ghost Mode, Nothing Block border, no crafting, and no advancements).
- **Minor (`+0.1.0`, reset patch to `0`)**: Adding a new minigame.
- **Major (`+1.0.0`, reset minor & patch to `0`)**: Brand-new major overhaul (`1.0.0` → `2.0.0` for the Void Dimension, Hub Star Selector, Right-Side HUD & Realms Arcade Pack).

## What's New in `v2.0.1` (Bed Wars Bug Run & Nothing Block Border)
1. **New Custom Block — `Nothing Block` (`finlandia:nothing_block`)**:
   - **Tinted red and transparent**, **invisible beyond 5 blocks**, and smoothly **fades into view when within 5 blocks** on the client.
   - **Cannot place blocks or liquids on it** and **touching any face kills you instantly** (with Bed Wars kill credit, 5s Ghost respawn, or `FINAL KILL!`; ghosts/lobby/creative safely immune).
   - **Strict 3-Step Bed Wars Map Build Order**:
     1. Removes **all blocks inside** the Nothing Block boundary first.
     2. Places the complete 6-sided hollow **Nothing Block** border shell surrounding the arena.
     3. Builds the Bed Wars islands, Mid, Diamond generators, Beds, and Waiting Lobby inside.
2. **Bed Wars Fire Charge Bug Fix**:
   - Right-clicking any block (or air) with a Fire Charge launches a Bed Wars Fireball cleanly and **never creates fire on blocks**, with anti-double-fire cooldown, self-clip grace when sprinting, and zero teammate knockback griefing.
3. **Bed Wars Adventure Ghost Mode**:
   - Respawning and eliminated players enter **Adventure Ghost Mode** where you **can fly**, **cannot pick up items**, are **100% invisible** (no floating armor), and have **Weakness 255** (cannot attack, deal damage, open shops, or break/place blocks). Flight and effects cleanly clear on respawn or leave.
4. **No Advancements & No Crafting in Bed Wars**:
   - All vanilla advancement grants/popups are suppressed server-wide.
   - Both the **2×2 inventory crafting grid** and **3×3 Crafting Tables** are disabled during Bed Wars.
5. **Additional Bed Wars Bug Fixes**:
   - Accurate post-armor/Protection lethal damage interception (`ServerLivingEntityEvents.ALLOW_DEATH`) instead of raw pre-armor damage checks.
   - Protected Hub/Lobby Nether Stars and starter/permanent Bed Wars tools (`Wooden Sword`, `Shears`, pickaxes, axes) against accidental `Q` drops.
   - Water buckets obey spawn/villager/generator/Nothing Block protection and reset cleanly.
   - Clicking non-replaceable map blocks no longer marks them breakable; stale player-session mappings clear automatically after match reset; clicking Bed Wars beds no longer sleeps in them (shift-clicking still places bed defenses).

## Core Features (`v2.0.0+`)
- **Right-Side HUD Panel**: **`• finlandia •`**, green **`players online: <count>`**, **`version: 2.0.1`**, and live stats for whichever minigame you're playing.
- **Pure Void Dimension (`finlandia:void_arena`)**: Official Minecraft 26.3 empty void sky with zero normal terrain beneath.
- **Finlandia Sky Hub + Nether Star Game Selector + Lobby Start Star**: Right-click `★ Game Selector` to pick a game and `★ Start <Game>` in the waiting lobby to start.
- **7 Playable Minigames**: **Bed Wars**, **Dungeon of the Arbalist**, **Makers Wars II**, **TNT Fall**, **Beaconators**, **Missile Wars**, and **Spleef Arena**.

## Installation (Server + Client)
1. Install **Fabric Loader `0.20.1+`** + **Fabric API `0.169.0+26.3`** for **Minecraft 26.3** (Java 25).
2. Drop `finlandia-minigames-2.0.1-mc26.3-fabric.jar` into `mods/` on both server and client.
3. For a **true pure-void dimension**, create a fresh world (or enable the `finlandia` mod datapack) so Minecraft registers `finlandia:void_arena`.

## Commands
- `/hub` or `/lobby` — Warp to the floating void Hub
- `/menu` or right-click **`★ Game Selector`** — Open the 7-game selector GUI
- `/play <bedwars|arbalist|makerswars|tntfall|beaconators|missilewars|spleef>` — Quick-join any game
- `/bw` — Warp straight into Void Bed Wars
- `/finlandia` — Show server status & version (`2.0.1`)
