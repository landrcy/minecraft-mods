# • finlandia • Minigames Mod (`v1.0.0`)

A universal **Server + Client Fabric 26.3** minigames mod for the **Finlandia** Minecraft server.

## Versioning Policy (`X.Y.Z` — starting at `1.0.0`)
- **Patch (`+0.0.1`)**: Bump on **any** update, tweak, or fix.
- **Minor (`+0.1.0`, reset patch to `0`)**: Bump whenever **adding a new minigame**.
- **Major (`+1.0.0`, reset minor & patch to `0`)**: Bump for a **brand-new major overhaul**.

## Features (`v1.0.0`)
### 1. Custom Left-Side HUD Panel (Client + Server Synced)
- Displays on the **left side** of the screen:
  - **`• finlandia •`** header with dots on both sides
  - **`players online: <count>`** in bright green (live server sync)
  - **`version: 1.0.0`** synced from the server mod version
- Automatically expands during BedWars matches to show the match clock, next generator/bed event countdown, all 4 team bed/alive indicators (`✔` / alive count / `✗` + `YOU`), personal kills/final kills/beds broken, and respawn timer.

### 2. Bare-Bones Hypixel BedWars (`/bw`)
- **Procedural Geometric Stone Arena** (`/bw create <name>`): builds 4 symmetrical stone-variant team islands (Red, Blue, Green, Yellow), 4 diagonal Diamond islands, a central stone Mid island with 2 Emerald generators, and an overhead glass waiting lobby box.
- **Resource Generators**:
  - Team base Iron & Gold Forge pits (+ Emeralds at Forge Tier III+)
  - Floating spinning Diamond & Emerald block displays with live 3-line countdown holograms (`Tier I` / `Diamond` / `Spawns in Ns`) and timed Tier II / III match upgrades.
- **Two Custom Villager Shop GUIs per Base** (intercepts right-click so vanilla villager trading never opens):
  - **`ITEM SHOP`** (Iron / Gold / Emeralds) — 8 category tabs (`Quick Buy`, `Blocks`, `Melee`, `Armor`, `Tools`, `Ranged`, `Potions`, `Utility`), hover pricing & live affordability feedback, click-to-buy, permanent armor/shears, upgradeable tools, Fireballs, and auto-igniting TNT.
  - **`TEAM UPGRADES`** (Diamonds) — tabbed **Player Upgrades** (`Sharpened Swords`, `Reinforced Armor I-IV`, `Maniac Miner I-II`) and **Base & Traps** (`Iron Forge I-IV`, `Heal Pool`, and 4 base traps with a 3-slot queue).
- **Hypixel Mechanics & Sounds**:
  - Ender Dragon roar + dramatic title & chat banner on enemy bed destruction; blocks breaking your own bed or map stone.
  - Protection preventing placing blocks in spawn zones, near shop villagers, or on resource generators.
  - Void-death combat attribution, resource transfer to killer, 5-second spectator respawn countdown (when bed is alive), `FINAL KILL!` thunder alerts, team elimination announcements, victory celebration, and automatic full arena reset.

## Installation (Server + Client)
1. Install **Fabric Loader `0.20.1+`** and **Fabric API `0.169.0+26.3`** for **Minecraft 26.3** (Java 25) on both the server and client.
2. Drop `finlandia-minigames-1.0.0-mc26.3-fabric.jar` into `mods/` on both the server and client.

## Quick Commands
```text
/bw create arena1       # Build a floating geometric stone BedWars map
/bw join arena1         # Enter the waiting lobby
/bw team red            # (Optional) Choose red, blue, green, or yellow
/bw start arena1        # Admin force-start (works solo for testing too!)
/bw stop arena1         # Admin force-stop & full arena reset
/bw leave               # Exit & restore your original inventory/location
/finlandia              # Show server name, players online, and version
```

## Building
```bash
./gradlew build --no-daemon
```
