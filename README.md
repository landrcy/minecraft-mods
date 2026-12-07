# Minecraft 1.21.1 NeoForge Mods

Ready-to-drop **NeoForge 1.21.1** `.jar` builds, Blockbench 4.10 models, and full Gradle source code.

## Ready-to-Install Mod JARs (`mods/`)
- **`mods/airsteppers-2.4.0.jar`** — **Air Steppers v2.4.0**: shadow-free full-body 5-block articulated Wind Monster with elevated upper-chest suspension & seamless F5 ↔ 1st-person POV camera height (`CameraMixin`), full 3rd-person (`F5`) Superman flight outstretched arms & attack animations (`PlayerModelMixin`), rock-steady aerodynamic 1st-person flight hands, zero-clipping skin-sleeve-cleared hand wind aura, real mouse-flick throw physics, colossal 3.5× Monster Form tentacle (24-block reach), unlimited spam + free permanent `[V]` toggle, 22/36-block `[Z]` Blink, and 10 authentic wind `.ogg` sounds.
- **`mods/nanomultitool-2.3.0.jar`** — **Nano Multi-Tool v2.3.0**: diagonal two-handed axe-chopping stance (one hand top of handle, one hand bottom, sculpted 3D side profile clearly visible), hand-locked non-floating Compound Bow / MEGA Railbow showing bow side, true additive ambient crimson plasma bloom (`RenderType.eyes`), 0.55s pause-in-place visible morph animation, keeps last form, and 7 heavy metallic sci-fi `.ogg` sounds.
- **`mods/techhand-1.0.0.jar`** — **Tech Hand v1.0.0**: equippable cybernetic 5-finger robotic hands with translucent glass chambers and a dual-gyro rotating radioactive core in the left hand.
- **`mods/minigames-0.1.0-mc26.3-paper.jar`** — **Minigames Framework v0.1.0 (Minecraft 26.3 / Paper — 100% Server-Side)**: modular server-side minigame framing for vanilla Java 26.3 clients featuring a pluggable `Minigame`/`GameTypeRegistry` API, `WAITING -> STARTING -> ACTIVE -> ENDING -> RESETTING` session engine, lossless player snapshot/restore, YAML-backed arenas & bounds, automatic block rollback, per-session Adventure boss bars & sidebars, `/mg menu` server-side chest GUI, Paper Brigadier `/minigame` (`/mg`) player & admin commands, and a `template` sandbox game.
- **`mods/finlandia-minigames-2.0.1-mc26.3-fabric.jar`** — **• finlandia • Minigames v2.0.1 (Minecraft 26.3 / Fabric — Server + Client)**: Right-side HUD panel (`• finlandia •`, green `players online:`, `version: 2.0.1`), bundled **Pure Void Dimension** (`finlandia:void_arena`), floating Void Hub + **Nether Star Game Selector** + **Lobby Start Star**, custom proximity-visible **`Nothing Block`** lethal red-transparent border surrounding Bed Wars (strict 3-step clear-interior → Nothing Block shell → map build), Bed Wars Fire Charge no-fire fix, Adventure Ghost Mode (fly + invisible + Weakness 255 + no item pickup), no advancements, no crafting in Bed Wars, post-armor death interception, plus 6 classic Minecraft Realms minigames rebuilt natively for MC 26.3 (**Dungeon of the Arbalist**, **Makers Wars II**, **TNT Fall**, **Beaconators**, **Missile Wars**, and **Spleef Arena**).

## Quick Download URLs (for Local/Remote Agents)
```bash
# Air Steppers v2.4.0
curl -L -o airsteppers-2.4.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/airsteppers-2.4.0.jar

# Nano Multi-Tool v2.3.0
curl -L -o nanomultitool-2.3.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/nanomultitool-2.3.0.jar

# Tech Hand v1.0.0 (optional)
curl -L -o techhand-1.0.0.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/techhand-1.0.0.jar

# Minigames Framework v0.1.0 (Paper 26.3 server-side plugin)
curl -L -o minigames-0.1.0-mc26.3-paper.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/minigames-0.1.0-mc26.3-paper.jar

# Finlandia Minigames v2.0.1 (Fabric 26.3 universal server + client mod)
curl -L -o finlandia-minigames-2.0.1-mc26.3-fabric.jar https://github.com/landrcy/minecraft-mods/raw/main/mods/finlandia-minigames-2.0.1-mc26.3-fabric.jar
```

## Blockbench 4.10 Models (`models/`)
- `models/air_steppers_boots.bbmodel`
- `models/wind_monster_avatar.bbmodel`
- `models/nano_multitool_mega.bbmodel`
- `models/heavy_mortar.bbmodel`
- `models/tech_hand.bbmodel`

## Source Code (`src/`)
- NeoForge 1.21.1 mods under `src/` build with `./gradlew build --no-daemon` (Java 21).
- `src/minigames-framework/` builds with `./gradlew build --no-daemon` (Java 25, Paper 26.3).
- `src/finlandia-minigames/` builds with `./gradlew build --no-daemon` (Java 25, Fabric 26.3).
