# Minecraft Mods (Fabric 26.3, Forge 26.3 & NeoForge 1.21.1)

Ready-to-drop mod `.jar` builds, Blockbench 4.10 models, and full Gradle source code.

## Ready-to-Install Mod JARs (`mods/`)
### Minecraft 26.3 — Fabric (Java 25)
- **`mods/finlandia-minigames-5.12.2-mc26.3-fabric.jar`** — **Finlandia Minigames v5.12.2**: all-in-one single-JAR Server + Client Fabric 26.3 minigame hub with **bundled Fabric API (`0.169.0+26.3`)** and **dual-relay Online Singleplayer World Hosting** (`✦ Host Online` / `/host`, capturing `e4mc` addresses with automatic + manual `bore.pub` pure-TCP fallback relay). Features **16 Active Minigames**: **Letter Wipe (MC 26.3)** (full Survival mode, fresh random-seed Overworld + Nether + End every run, permanent 3×3 chunk vertical letter sweeps where non-matching blocks disappear forever, customizable interval/shared-letter/PvP/KeepInv settings, `/letterwipe now [a-z]`, and automatic full world & progress deletion when everyone leaves!); **Swing & Swarm** (always-anchored swing arms, Bow-synced Swarm clones, 8 realistic multi-segment Body Forms); **Gun Game** (zero-lag GPU-blitted 512×512 scopes + smooth ADS + `0.3s` Katana Parry); **Unlimited-Player ROUNDS FFA** (**78 perks** with `0.3s` Parry Master, **1-Per-Match Reroll**, **TITAN Raid Boss**, **27 arenas**); **All-Games Testing Grounds**; **Big 33×33 Sky Parkour Lobbies**; **Kit Evolution FFA**; **Makers Wars II**; **The Pit**; **12 Bed Wars Maps**; **13 SkyWars Maps**; **Pillars of Fortune**; **TNT Fall**; and the **Organic Alpine Sakura Sky Hub**.
- **`mods/sa35pistol-1.0.0-mc26.3-fabric.jar`** — **SA-35 Hi-Power 9mm Pistol v1.0.0**: adds the **Springfield Armory SA-35 (Browning Hi-Power 9mm)** 3D pistol with beveled satin-gunmetal slide, brushed stainless chamber & barrel, 3D commander ring hammer, checkered walnut grip panels, 15-round semi-auto raycast shooting (6.0 body / 9.0 headshot damage, 64-block range, recoil kick, muzzle flash, gunsmoke, tracers), Shift+Right-Click reload, Combat creative tab entry, and Survival crafting recipe.

### Minecraft 26.3 — Forge (`66.1.11`, Java 25)
- **`mods/starkarmory-1.0.0-mc26.3-forge.jar`** — **Stark Armory v1.0.0 (Fisk-Themed Iron Man)**: authentic Fisk's Superheroes-inspired Iron Man suite built cleanly for **Minecraft 26.3 Forge** with all 3 iconic suits (**Mark 46** 4-piece mechanical armor + autonomous flying **Sentry Mode** with hinged dorsal hatches, **Mark 50** single-slot Arc Reactor Nanotech Housing + Crab Cannon / Nano Blade / 100 HP Nano Shield / dorsal thruster wings, and **Mark 85** Endgame Nanotech Housing + 6-pod dorsal Lightning Refocuser & 2.0s Continuous Unibeam/Repulsor Beam + 80 HP Holographic Energy Shield / Nano Blade), full Fisk **Controlled Flight** (Double-Tap Space launch, Sprint Supersonic Boost, Dive, 360° Barrel Rolls, Hover Mode `[G]`, 3-point Superhero Landing shockwave), **JARVIS/FRIDAY translucent visor HUD** with live entity scanner, Fisk ability cards, Damage Reduction + orange Metal Skin gauge, **Hall of Armor Suit Display Stand** block, 1st-person 3D gauntlet rendering, 4 custom 8-frame animated particles/VFX, and 15 custom `.ogg` sounds.

### Minecraft 1.21.1 — NeoForge
- **`mods/nullaperture-2.0.0-mc1.21.1-neoforge.jar`** — **P-07 Null Aperture v2.0.0**: complete cinematic VFX overhaul — sleek articulated **P-07 Orbital Designator** (280m raycast, deploying telemetry wing-fins, Cold Aerospace Defense Terminal HUD), 3 tall **Floating-Segment Dark Obelisks** (UV-mapped steel plating with physically detaching levitating emitter rings & glowing white-gold plasma gaps), **smooth pitch-black Event Horizon sphere** wrapped in counter-rotating swirling white-gold/amber accretion disks & 18 rotating god-rays, continuous additive plasma beams + jagged crackling lightning, **curved glowing tractor tethers physically latching onto 11 massive Stink-O-scale `9×11×9–11×12×11` hillside & tree islands** dripping falling rock rubble & dust trails, **creeping cinematic letterbox bars + HUD/hand auto-hide**, eerie **1.6s Dead Silence** with oppressive sky/fog dimming & violent radial suction streaks, **expanding 3D glowing shock dome + ground-skimming ionized plasma ring** with true distance-delayed seismic boom & camera shake, **250+ depth-sorted soft billowing volumetric dust/smoke clouds**, jagged terraced basalt/obsidian crater, silent hovering **5×9×5 Dead Null Monolith** remnant, and 10 bespoke synthesized `.ogg` sounds.
- **`mods/airsteppers-2.4.0.jar`** — **Air Steppers v2.4.0**: shadow-free full-body 5-block articulated Wind Monster with elevated upper-chest suspension & seamless F5 ↔ 1st-person POV camera height (`CameraMixin`), full 3rd-person (`F5`) Superman flight outstretched arms & attack animations (`PlayerModelMixin`), rock-steady aerodynamic 1st-person flight hands, zero-clipping skin-sleeve-cleared hand wind aura, real mouse-flick throw physics, colossal 3.5× Monster Form tentacle (24-block reach), unlimited spam + free permanent `[V]` toggle, 22/36-block `[Z]` Blink, and 10 authentic wind `.ogg` sounds.
- **`mods/nanomultitool-2.3.0.jar`** — **Nano Multi-Tool v2.3.0**: diagonal two-handed axe-chopping stance (one hand top of handle, one hand bottom, sculpted 3D side profile clearly visible), hand-locked non-floating Compound Bow / MEGA Railbow showing bow side, true additive ambient crimson plasma bloom (`RenderType.eyes`), 0.55s pause-in-place visible morph animation, keeps last form, and 7 heavy metallic sci-fi `.ogg` sounds.
- **`mods/techhand-1.0.0.jar`** — **Tech Hand v1.0.0**: equippable cybernetic 5-finger robotic hands with translucent glass chambers and a dual-gyro rotating radioactive core in the left hand.

## Quick Download URLs (for Local/Remote Agents)
```bash
# P-07 Null Aperture v2.0.0 (Minecraft 1.21.1 NeoForge)
curl -L -o nullaperture-2.0.0-mc1.21.1-neoforge.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/nullaperture-2.0.0-mc1.21.1-neoforge.jar

# Finlandia Minigames v5.12.2 (Minecraft 26.3 Fabric / Java 25 — Fabric API & Online Hosting bundled!)
curl -L -o finlandia-minigames-5.12.2-mc26.3-fabric.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/finlandia-minigames-5.12.2-mc26.3-fabric.jar

# SA-35 Hi-Power 9mm Pistol v1.0.0 (Minecraft 26.3 Fabric / Java 25)
curl -L -o sa35pistol-1.0.0-mc26.3-fabric.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/sa35pistol-1.0.0-mc26.3-fabric.jar

# Stark Armory v1.0.0 (Minecraft 26.3 Forge 66.1.11 / Java 25)
curl -L -o starkarmory-1.0.0-mc26.3-forge.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/starkarmory-1.0.0-mc26.3-forge.jar

# Air Steppers v2.4.0 (Minecraft 1.21.1 NeoForge)
curl -L -o airsteppers-2.4.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/airsteppers-2.4.0.jar

# Nano Multi-Tool v2.3.0 (Minecraft 1.21.1 NeoForge)
curl -L -o nanomultitool-2.3.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/nanomultitool-2.3.0.jar

# Tech Hand v1.0.0 (Minecraft 1.21.1 NeoForge)
curl -L -o techhand-1.0.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/techhand-1.0.0.jar
```

## Blockbench 4.10 Models (`models/`)
- `models/p07_designator.bbmodel`
- `models/null_pylon.bbmodel`
- `models/sa35_pistol.bbmodel`
- `models/iron_man_mark46.bbmodel`
- `models/iron_man_mark50.bbmodel`
- `models/iron_man_mark85.bbmodel`
- `models/air_steppers_boots.bbmodel`
- `models/wind_monster_avatar.bbmodel`
- `models/nano_multitool_mega.bbmodel`
- `models/heavy_mortar.bbmodel`
- `models/tech_hand.bbmodel`

## Source Code (`src/`)
- `src/starkarmory-mod/` builds with `./gradlew build --no-daemon` (**Java 25**, **Minecraft 26.3 Forge 66.1.11**).
- Other mods under `src/` build with `./gradlew build --no-daemon` (Java 21, NeoForge 1.21.1).
