# Minigames Framework (Paper 26.3 — 100% Server-Side)

A modular, pure server-side Minecraft minigame framework built for **Paper 26.3** (latest stable Java Edition release) on **Java 25**. Vanilla Minecraft 26.3 clients can join and play without installing any client-side mods.

## Why Paper 26.3?
- **100% server-side**: Drop the `.jar` into your Paper server's `plugins/` folder — vanilla clients connect with zero downloads.
- **Purpose-built minigame primitives**: Native Adventure MiniMessage UI (titles, action bars, boss bars, sidebars), modern Brigadier commands (`LifecycleEvents.COMMANDS`), inventory GUIs, and high-throughput async chunk loading.

## Architecture Overview
- `api/` — Pluggable contract (`Minigame`, `AbstractMinigame`, `GameDefinition`, `GameRules`, `GameState`, `GameResult`, `GameTypeRegistry`).
- `arena/` — Persistent YAML-backed arenas (`Arena`, `ArenaBounds`, `SpawnPoint`, `ArenaManager`).
- `session/` — Match state machine (`GameSession`: `WAITING -> STARTING -> ACTIVE -> ENDING -> RESETTING`), `SessionManager`, `SessionSidebar`, and automatic `BlockRollbackTracker`.
- `player/` — Lossless `PlayerSnapshot` & `PlayerStateService` (captures & restores inventory, armor, offhand, health, XP, potion effects, gamemode, flight, and location).
- `listener/` — Centralized `SessionEventBridge` enforcing `GameRules` and routing active gameplay hooks cleanly per session.
- `ui/` — Adventure MiniMessage `MessageService` and server-side `/mg menu` chest `LobbyGui`.
- `command/` — Paper Brigadier `/minigame` (`/mg`) player + admin commands with live tab-completion.
- `games/` — `TemplateMinigame` starter blueprint (`template`) for end-to-end verification and scaffolding new games.

## Building
Requires **Java 25** (Gradle 9.9.3 wrapper included):

```bash
./gradlew build --no-daemon
```

Output JAR: `build/libs/minigames-0.1.0-mc26.3-paper.jar`

## Adding a New Minigame
1. Create a class extending `AbstractMinigame` under `io.github.landrcy.minigames.games` (see `TemplateMinigame.java` for a minimal example).
2. Define its `GameDefinition` (`id`, `displayName`, `icon`, min/max players, countdown, max duration, default `GameRules`).
3. Override only the lifecycle/event hooks you need (`onStart`, `onSecond`, `onPlayerPvp`, `onBlockBreak`, `onPlayerMove`, etc.) and call `session.end(GameResult.winner(...))` when a winner is decided.
4. Register it in `MinigamesPlugin#registerBuiltInGames()`:
   ```java
   gameTypeRegistry.register(MyGame.DEFINITION, MyGame::new);
   ```

## Quick In-Game Setup
```text
/mg admin create arena1 template
/mg admin setlobby arena1
/mg admin addspawn arena1
/mg admin setpos1 arena1
/mg admin setpos2 arena1
/mg join arena1
```
