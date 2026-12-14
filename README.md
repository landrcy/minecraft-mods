# Minecraft Mods (Fabric 26.3, Forge 26.3 & NeoForge 1.21.1)

Ready-to-drop mod `.jar` builds, Blockbench 4.10 models, and full Gradle source code.

## Ready-to-Install Mod JARs (`mods/`)
### Minecraft 26.3 — Fabric (Java 25)
- **`mods/finlandia-minigames-5.10.3-mc26.3-fabric.jar`** — **Finlandia Minigames v5.10.3**: universal Server + Client Fabric 26.3 minigame hub featuring 15 active minigames, **Swing** (fluid dual-arm Spider-Man swinging with your actual skinned arms in 1st-person/F5/multiplayer, smooth continuous Stilt Legs with `V`/`C`, and 6 stackable body-part morphs), **All-Games Testing Grounds** (100m Gun Shooting Range with 10 force-loaded Mannequin dummies & shatterable glass, Swing Parkour Towers, Bed Wars Blast Pit, Combat Ring & 54-slot All-Games Armory), **Gun Game on Timberbasin Hollow** (10 randomized custom 3D weapons, physical 3D bullets, true FPS LMB shoot / RMB ADS / R reload, 20 real studio SFX), **Unlimited-Player ROUNDS FFA** (24 custom arenas + 51 stackable upgrades + 1-minute Shrinking Storm Circle 3D glowing barrier + high-midair >1.45b airborne +1 reach & +1 dmg + Weeping Angel keeps armor visible while invisible + Berserker's Debt 15% Max HP swing cost), **Kit Evolution FFA**, **Makers Wars II**, **The Pit**, **12 Bed Wars Maps**, **13 SkyWars Maps**, **Pillars of Fortune**, **TNT Fall**, and the **Organic Alpine Sakura Sky Hub**.
- **`mods/sa35pistol-1.0.0-mc26.3-fabric.jar`** — **SA-35 Hi-Power 9mm Pistol v1.0.0**: adds the **Springfield Armory SA-35 (Browning Hi-Power 9mm)** 3D pistol with beveled satin-gunmetal slide, brushed stainless chamber & barrel, 3D commander ring hammer, checkered walnut grip panels, 15-round semi-auto raycast shooting (6.0 body / 9.0 headshot damage, 64-block range, recoil kick, muzzle flash, gunsmoke, tracers), Shift+Right-Click reload, Combat creative tab entry, and Survival crafting recipe.

### Minecraft 26.3 — Forge (`66.1.11`, Java 25)
- **`mods/starkarmory-1.0.0-mc26.3-forge.jar`** — **Stark Armory v1.0.0 (Fisk-Themed Iron Man)**: authentic Fisk's Superheroes-inspired Iron Man suite built cleanly for **Minecraft 26.3 Forge** with all 3 iconic suits (**Mark 46** 4-piece mechanical armor + autonomous flying **Sentry Mode** with hinged dorsal hatches, **Mark 50** single-slot Arc Reactor Nanotech Housing + Crab Cannon / Nano Blade / 100 HP Nano Shield / dorsal thruster wings, and **Mark 85** Endgame Nanotech Housing + 6-pod dorsal Lightning Refocuser & 2.0s Continuous Unibeam/Repulsor Beam + 80 HP Holographic Energy Shield / Nano Blade), full Fisk **Controlled Flight** (Double-Tap Space launch, Sprint Supersonic Boost, Dive, 360° Barrel Rolls, Hover Mode `[G]`, 3-point Superhero Landing shockwave), **JARVIS/FRIDAY translucent visor HUD** with live entity scanner, Fisk ability cards, Damage Reduction + orange Metal Skin gauge, **Hall of Armor Suit Display Stand** block, 1st-person 3D gauntlet rendering, 4 custom 8-frame animated particles/VFX, and 15 custom `.ogg` sounds.

### Minecraft 1.21.1 — NeoForge
- **`mods/airsteppers-2.4.0.jar`** — **Air Steppers v2.4.0**: shadow-free full-body 5-block articulated Wind Monster with elevated upper-chest suspension & seamless F5 ↔ 1st-person POV camera height (`CameraMixin`), full 3rd-person (`F5`) Superman flight outstretched arms & attack animations (`PlayerModelMixin`), rock-steady aerodynamic 1st-person flight hands, zero-clipping skin-sleeve-cleared hand wind aura, real mouse-flick throw physics, colossal 3.5× Monster Form tentacle (24-block reach), unlimited spam + free permanent `[V]` toggle, 22/36-block `[Z]` Blink, and 10 authentic wind `.ogg` sounds.
- **`mods/nanomultitool-2.3.0.jar`** — **Nano Multi-Tool v2.3.0**: diagonal two-handed axe-chopping stance (one hand top of handle, one hand bottom, sculpted 3D side profile clearly visible), hand-locked non-floating Compound Bow / MEGA Railbow showing bow side, true additive ambient crimson plasma bloom (`RenderType.eyes`), 0.55s pause-in-place visible morph animation, keeps last form, and 7 heavy metallic sci-fi `.ogg` sounds.
- **`mods/techhand-1.0.0.jar`** — **Tech Hand v1.0.0**: equippable cybernetic 5-finger robotic hands with translucent glass chambers and a dual-gyro rotating radioactive core in the left hand.

## Quick Download URLs (for Local/Remote Agents)
```bash
# Finlandia Minigames v5.10.3 (Minecraft 26.3 Fabric / Java 25)
curl -L -o finlandia-minigames-5.10.3-mc26.3-fabric.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/finlandia-minigames-5.10.3-mc26.3-fabric.jar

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
