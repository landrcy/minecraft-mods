# Tech Hand — Minecraft NeoForge 1.21.1 Mod

An equippable **Cybernetic Tech Hand Rig** that puts Minecraft-style blocky robotic hands right in front of you in first-person (and on your arms in third-person!), complete with translucent Minecraft-style glass chambers and a **rotating glowing radioactive core** inside the left hand powering the entire rig.

## Features
- **Equippable Cybernetic Gear (`techhand:tech_hand_rig`)**: Equip in the Chestplate armor slot (or right-click to equip). Find it in the **Tech Hand** / Combat / Tools Creative tabs, or craft it in Survival.
- **Both Robotic Hands in Front of You**: Displays both blocky Minecraft-style robotic arms in first-person view with idle hover, walk/punch swing animations, and power surges when sprinting or attacking.
- **Left Hand — Glass Chamber & Rotating Radioactive Core**: Built with a hollow 4-rail metal chassis and translucent Minecraft-style glass panes housing a continuously spinning fullbright uranium core cube, counter-rotating containment gyro ring, and pulsing radioactive aura.
- **Right Hand — Powered Actuator with Glass Conduit**: Matching blocky robotic hand with a glass-covered recessed channel containing 3 glowing energy cells that pulse in a wave fed from the left core.
- **Third-Person Support**: Full 3D robotic arms, glass chambers, spinning radioactive core, and subtle green radioactive particles visible in F5 and multiplayer.
- **Display Mode Toggle (`H`)**: Press `H` (rebindable in Controls → Tech Hand) to cycle between **Smart Mode** (default), **Always Front Mode**, and **Hidden**.

## Crafting Recipe (Shaped)
```
[Iron Ingot] [Glass]   [Iron Ingot]
[Redstone]   [Emerald] [Redstone]
[Iron Ingot] [Iron Ingot] [Iron Ingot]
```
Or via command: `/give @s techhand:tech_hand_rig`

## Installing
1. Install **NeoForge for Minecraft 1.21.1**.
2. Copy `build/libs/techhand-1.0.0.jar` into your `.minecraft/mods/` folder.
3. Launch Minecraft 1.21.1 (NeoForge).

## Building from Source
```bash
./gradlew build
```
The compiled mod JAR is output to `build/libs/techhand-1.0.0.jar`.
