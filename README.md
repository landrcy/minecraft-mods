# Minecraft 1.21.1 NeoForge Mods

Ready-to-drop **NeoForge 1.21.1** `.jar` builds, Blockbench 4.10 models, and full Gradle source code.

## Ready-to-Install Mod JARs (`mods/`)
- **`mods/airsteppers-2.2.0.jar`** — **Air Steppers v2.2.0**: pure-white winged aero boots, clean see-through pure-white hand aura sheath, infinite air jumps, hover → release-to-fly rocket flight with both hands sticking out dynamically in front + tap-jump air-brake stop, double-tap `W`/`S` directional air dash, camera-locked smooth wind tendril, Air Vortex Lance & full-destructive Crescent Slash, first-person Ghost Wind Monster claws + emergence animation, `[Q]` Monster Surge, `[Z]` Gale Blink, `[X]` Cyclone Pull, `[C]` Tempest Barrage, 10 authentic multi-band rushing-wind `.ogg` sounds & 3 custom particles.
- **`mods/nanomultitool-2.0.0.jar`** — **Nano Multi-Tool v2.0.0**: exact 40-cube Blockbench obsidian-black & glowing crimson rig, two-handed heavy weapon stance, aim-aware charge-up morphing swing (Pickaxe / Clean Shovel / Axe / Sword), full-view Compound Bow & MEGA Railbow, per-form Tier-2 MEGA upgrades, 7 custom `.ogg` sounds & 3 custom particles.
- **`mods/techhand-1.0.0.jar`** — **Tech Hand v1.0.0**: equippable cybernetic 5-finger robotic hands with translucent glass chambers and a dual-gyro rotating radioactive core in the left hand.

## Quick Download URLs (for Local/Remote Agents)
```bash
# Air Steppers v2.2.0
curl -L -o airsteppers-2.2.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/airsteppers-2.2.0.jar

# Nano Multi-Tool v2.0.0
curl -L -o nanomultitool-2.0.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/nanomultitool-2.0.0.jar

# Tech Hand v1.0.0 (optional)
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
