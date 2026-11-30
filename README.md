# Minecraft 1.21.1 NeoForge Mods

Ready-to-drop **NeoForge 1.21.1** `.jar` builds, Blockbench 4.10 models, and full Gradle source code.

## Ready-to-Install Mod JARs (`mods/`)
- **`mods/airsteppers-1.0.0.jar`** — **Air Steppers**: winged aero boots, F5 idle foot bounce, wind-charge double jump, hold-jump float → Superman 3D rocket flight + instant stop, persistent Breeze-shader hand gusts, left-click white air blast & charged Crescent Wind Slice, 20-block scrollable wind tendril (grab/throw blocks + choke mobs & second-hand throat soul extraction), and `[V]` towering Ethereal Wind Monster Colossus (minimalist, zero HUD bars).
- **`mods/nanomultitool-1.0.0.jar`** — **Nano Multi-Tool**: obsidian-black & glowing crimson 3D animated morphing tool that transforms mid-swing into Pickaxe, Clean Flat-Top Shovel, Axe, Sword, or Compound Bow (hold right-click), plus per-form Tier-2 MEGA Overdrive upgrades (3×3 mining, tree vein-chopper, crimson AoE cleave, piercing explosive railbow).
- **`mods/techhand-1.0.0.jar`** — **Tech Hand**: equippable cybernetic 5-finger robotic hands with translucent glass chambers and a dual-gyro rotating radioactive core in the left hand.

## Quick Download URLs (for Local/Remote Agents)
```bash
# Air Steppers
curl -L -o airsteppers-1.0.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/airsteppers-1.0.0.jar

# Nano Multi-Tool
curl -L -o nanomultitool-1.0.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/nanomultitool-1.0.0.jar

# Tech Hand (optional)
curl -L -o techhand-1.0.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/techhand-1.0.0.jar
```

## Blockbench 4.10 Models (`models/`)
- `models/air_steppers_boots.bbmodel`
- `models/wind_monster_avatar.bbmodel`
- `models/nano_multitool_mega.bbmodel`
- `models/heavy_mortar.bbmodel`
- `models/tech_hand.bbmodel`

## Source Code (`src/`)
Each mod under `src/` builds with `./gradlew build --no-daemon` (Java 21, NeoForge 1.21.1).
