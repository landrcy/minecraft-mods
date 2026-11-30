# Minecraft 1.21.1 NeoForge Mods

Ready-to-drop **NeoForge 1.21.1** `.jar` builds, Blockbench 4.10 models, and full Gradle source code.

## Ready-to-Install Mod JARs (`mods/`)
- **`mods/airsteppers-2.3.0.jar`** — **Air Steppers v2.3.0**: full-body 5-block articulated Wind Monster (horned head, glowing eyes, open ribcage, animated attack arms, pelvis, thighs, shins & clawed feet), custom hand casting animations on EVERY attack in both Normal & Monster Form, clean non-clipping Monster Form wind-claw hands, real mouse-flick throw physics on grabbed blocks & mobs, colossal 3.5× Monster Form Wind Tentacle (24-block reach), unlimited spammable abilities with zero cooldowns/charge bar + permanent free `[V]` form toggle, long-range `[Z]` Gale Blink (22 blocks normal / 36 blocks Monster), infinite air jumps, rocket flight with outstretched animated hands, double-tap `W`/`S` air dash, and 10 authentic multi-band rushing-wind `.ogg` sounds.
- **`mods/nanomultitool-2.2.0.jar`** — **Nano Multi-Tool v2.2.0**: exact 40-cube obsidian-titanium & crimson rig, true additive ambient crimson plasma glow (`RenderType.eyes` bloom), natural upright two-handed grip & forward-facing Compound Bow / MEGA Railbow, fixed MEGA Halo spin (no spinning arrow), 0.55s pause-in-place visible morph animation when hitting a new block/mob, keeps last used form, and 7 heavy industrial metallic sci-fi `.ogg` sounds.
- **`mods/techhand-1.0.0.jar`** — **Tech Hand v1.0.0**: equippable cybernetic 5-finger robotic hands with translucent glass chambers and a dual-gyro rotating radioactive core in the left hand.

## Quick Download URLs (for Local/Remote Agents)
```bash
# Air Steppers v2.3.0
curl -L -o airsteppers-2.3.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/airsteppers-2.3.0.jar

# Nano Multi-Tool v2.2.0
curl -L -o nanomultitool-2.2.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/nanomultitool-2.2.0.jar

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
