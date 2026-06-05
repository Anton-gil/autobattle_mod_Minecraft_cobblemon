# Autobattle Mod for Cobblemon

> A **Cobblemon** client-side Fabric mod that fully automates grinding Battle Clone NPCs —
> auto-challenges, auto-selects moves, handles forced switches, and heals your team via the Smartphone mod.

[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-green?logo=minecraft)](https://minecraft.net)
[![Fabric](https://img.shields.io/badge/Loader-Fabric-blue?logo=fabricmc)](https://fabricmc.net)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

---

## Features

- **One-key toggle** — Press `U` (rebindable) to start/stop the mod at any time
- **Smart target scanning** — Finds the named Battle Clone NPC within 16 blocks
- **Auto-battle loop** — Interacts with the clone, accepts the challenge screen, fights the battle, and loops
- **Configurable move slots** — Choose which move slots (1–4) the mod is allowed to use
- **Headless mode** — Keeps submitting battle actions even when BattleGUI is closed (ESC, inventory, etc.)
- **Doubles/triples support** — Auto-selects targets for multi-battle formats
- **Auto-heal** — Sends a heal packet via Cobblemon Smartphone after N battles with a configurable cooldown
- **In-game config commands** — No need to edit JSON manually; use `/autobattle` to tune everything live
- **Human-like delays** — Randomized tick delays between actions to avoid server spam

---

## Requirements

| Mod | Version | Required? |
|-----|---------|-----------|
| [Fabric Loader](https://fabricmc.net/use/installer/) | ≥ 0.15.0 | ✅ Required |
| [Fabric API](https://modrinth.com/mod/fabric-api) | 0.102.0+1.21.1 | ✅ Required |
| [Cobblemon](https://modrinth.com/mod/cobblemon) | 1.7.3+1.21.1 | ✅ Required |
| [Cobblemon Secret Base Trainer](https://www.curseforge.com/minecraft/mc-mods/cobblemon-secret-base) | 1.14.29 | ✅ Required |
| [Cobblemon Smartphone](https://www.curseforge.com/minecraft/mc-mods/cobblemon-smartphone) | 1.0.7 | ⚙️ Optional (needed for auto-heal) |

> **Minecraft version:** 1.21.1  
> **Java:** 21+

---

## Download

### Option 1 — GitHub Releases (recommended)

1. Go to the [**Releases page**](https://github.com/Anton-gil/autobattle_mod_Minecraft_cobblemon/releases)
2. Under the latest release, expand **Assets**
3. Download `autobattle-cobblemon-<version>.jar`

### Option 2 — Build it yourself

See the [Building from Source](#building-from-source) section below.

---

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 1.21.1
2. Download the JAR (see [Download](#download) above)
3. Drop the JAR into your `.minecraft/mods/` folder alongside the required mods above
4. Launch the game — done

---

## Usage

### Toggle

| Action | Default |
|--------|---------|
| Enable / Disable | `U` key |

The key is rebindable under **Options → Controls → AFK Battle Grinder**.

When enabled, the mod will:
1. Scan for a Battle Clone NPC matching your configured target name within 16 blocks
2. Interact with it to start a battle
3. Auto-select moves from your configured slots
4. After the battle ends, check heal conditions and repeat

### Commands

All commands are **client-side** (no server permissions needed).

```
/autobattle                              — Show status (current state + config)
/autobattle toggle                       — Toggle on/off (same as U key)
/autobattle target <name>                — Set the target clone's display name (case-insensitive)
/autobattle moves <s1> [s2] [s3] [s4]   — Set which move slots to use (0-indexed: 0=Slot1)
/autobattle heal battles <n>             — Battles completed before attempting a heal (1–100)
/autobattle heal cooldown <seconds>      — Minimum seconds between heals (5–3600)
/autobattle save                         — Write current config to disk
/autobattle reload                       — Reload config from disk
```

**Examples:**
```
/autobattle target Rival              — Target a clone named "Rival"
/autobattle moves 0 1                 — Only use move slots 1 and 2
/autobattle heal battles 5            — Heal every 5 battles
/autobattle heal cooldown 120         — Minimum 2 minutes between heals
```

---

## Configuration

Config is saved to: `.minecraft/config/afk_battle_grinder.json`

```json
{
  "targetName": "no2",
  "allowedMoveSlots": [0, 1],
  "battlesBeforeHeal": 2,
  "healCooldownMs": 60000
}
```

| Field | Type | Default | Description |
|-------|------|---------|-------------|
| `targetName` | `String` | `"no2"` | Display name of the Battle Clone NPC to target (case-insensitive) |
| `allowedMoveSlots` | `List<int>` | `[0, 1]` | 0-indexed move slots allowed. Empty = use any selectable move |
| `battlesBeforeHeal` | `int` | `2` | Number of battles before attempting a heal |
| `healCooldownMs` | `long` | `60000` | Minimum milliseconds between heals (60000 = 1 minute) |

> Changes made via `/autobattle` commands are saved automatically.  
> You can also edit the JSON file directly and run `/autobattle reload`.

---

## Building from Source

### Prerequisites

- JDK 21+
- An internet connection (Gradle downloads dependencies on first build)

### Steps

```bash
git clone https://github.com/Anton-gil/autobattle_mod_Minecraft_cobblemon.git
cd autobattle_mod_Minecraft_cobblemon
```

**Place dependency JARs** (compile-only, not included in the repo) into `libs/`:

| File | Where to get it |
|------|----------------|
| `cobblemon-secret-base-trainer-fabric-1.14.29.jar` | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/cobblemon-secret-base) |
| `cobblemon_smartphone-fabric-1.0.7.jar` | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/cobblemon-smartphone) |

Then build:

```bash
./gradlew build
# Output: build/libs/autobattle-cobblemon-1.0.0.jar
```

---

## How It Works

The mod uses a **tick-driven state machine** on the client side:

```
IDLE → FIND_TARGET → INTERACT → WAIT_FOR_BATTLE → [HANDLE_CHALLENGE_SCREEN →] IN_BATTLE → BATTLE_ENDED → [HEAL →] FIND_TARGET → ...
```

Move selection is handled via **Mixin injection** into Cobblemon's battle GUI classes.  
A **headless action submitter** handles the case where the player closes the BattleGUI (ESC, inventory)
by constructing a hidden throwaway `BattleGUI` instance to trigger the mixin, without ever touching `mc.currentScreen`.

---

## Contributing

Pull requests and issues are welcome!

- For bug reports: open an [Issue](https://github.com/Anton-gil/autobattle_mod_Minecraft_cobblemon/issues)
- For feature requests: open an Issue with the `enhancement` label
- For code contributions: fork, branch, and open a PR

Please keep code style consistent with the existing codebase (Java 21, Fabric conventions).

---

## License

[MIT](LICENSE) © 2026 Anton-gil
