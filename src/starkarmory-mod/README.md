# Stark Armory — Fisk-Themed Iron Man (Minecraft 26.3 Forge)

An original, clean-room **Fisk's Superheroes 2.4.0–themed Iron Man** mod built natively for **Minecraft 26.3 — Forge (`66.1.11`, Java 25)**.

## Suits Included
1. **Iron Man (Mark 46 — Tier 7)** — 4-piece mechanical armor (`Helmet`, `Chestplate`, `Leggings`, `Boots`)
   - **94.8% Damage Reduction**, **+8.0 Punch Damage**, **+1.0 Jump Height**, **+8.0 Fall Resistance**
   - **`[R]` + Right-Click — Repulsor Blast**: 12 Energy Damage, 1.5s recharge
   - **`[G]` — Hover Mode**: Stabilized upright hovering with Space/Shift altitude control
   - **`[V]` — Sentry Mode Eject**: Step out of the dorsal hatch into an autonomous flying **Mark 46 Sentry Entity** that follows you and fires Repulsor Blasts at attackers! Right-click a Sentry to toggle **Open Entry Mode** (hinged back hatches open, eyes dim), then walk into it to re-equip your exact armor!
   - **`[X]` — Folding Faceplate Toggle**: Movie-accurate brow-hinged folding faceplate + JARVIS visor toggle
2. **Iron Man (Mark 50 — Tier 8)** — Single-slot **Arc Reactor Chest Housing**
   - **96.0% Damage Reduction** (94.8% while Shield active), **+8.5 Punch** (**+10.5** with Nano Blade), **+10% Sprint Speed**, Cellular Regeneration
   - **`[V]` — Nanite Transformation**: Animated crimson-gold nanotech suit-up wave across the whole body
   - **`[R]` + Right-Click — Crab Cannon**: Articulated right-forearm nanotech cannon firing explosive Energy Bolts (10.5 Energy Damage + non-griefing concussive AoE, 0.75s recharge)
   - **`[C]` — Retractable Nano Blade**: Glowing plasma blade (+2.0 sharp/energy damage, +1.0 jump, +1.5 fall resistance; pauses Cellular Regen while active)
   - **`Shift + [C]` — Retractable Nano Shield**: 100 Shield HP nanotech forearm shield (hold Right-Click to block!)
3. **Iron Man (Mark 85 — Tier 8)** — Single-slot **Endgame Arc Reactor Chest Housing**
   - **96.0% Damage Reduction**, **+8.5 Punch** (**+10.5** with Nano Blade), **+10% Sprint Speed**, Cellular Regeneration
   - **`[V]` — Nanite Transformation**: Endgame gold-crimson nanotech suit-up
   - **`[R]` (Hold) — Continuous Repulsor / Unibeam Beam**: 6-pod dorsal **Nano Lightning Refocuser** fans open during 1.0s charge, then unleashes a roaring 2.0s continuous laser beam dealing **7 Energy + Fire damage** per tick!
   - **`[C]` — Cycle Holographic Energy Shield (80 HP) → Nano Blade → Off**

## FiskHeroes Controlled Flight & Passives (All Active Suits)
- **Double-Tap Space**: Launch into look-steered **Controlled Flight**
- **Hold Sprint (`Ctrl`) while Flying**: **Supersonic Jet Boost** (3D horizontal jet pose, thruster plumes, supersonic vapor rings, FOV speed surge)
- **Double-Tap Space while Boosting**: Enter aerodynamic **Dive**
- **Double-Tap `A` or `D` while Flying**: Acrobatic 360° **Barrel Roll** with lateral evasive strafe
- **Shift while Flying**: Exit flight cleanly
- **Superhero Landing**: Fast flight/dive touchdown cancels all fall damage, slams into a 3-point crouch pose, and releases a shockwave ring knocking back nearby mobs!
- **Metal Skin Fire Shield**: Immune to fire/lava while the orange Metal Skin gauge is charged
- **Projectile Immunity**: Deflects vanilla arrows & projectiles with metallic sparks and ricochet sound
- **Water Breathing**: Unlimited underwater air whenever the helmet mask is closed
- **Hall of Armor Suit Display Stand**: Right-click while wearing a suit to display it in 3D; right-click to quick-equip; Shift-right-click to toggle the translucent Stark glass case!

## Building
```bash
./gradlew build --no-daemon
```
Requires **Java 25** and targets **Minecraft 26.3 — Forge 66.1.11**.
