# Changelog

All notable changes to **Autobattle Mod for Cobblemon** are documented here.

Format follows [Keep a Changelog](https://keepachangelog.com/en/1.0.0/).  
This project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [Unreleased]

---

## [1.0.0] — 2025-06-05

### Added
- Fully automated battle grinder loop targeting Cobblemon Secret Base Trainer Battle Clone NPCs
- State machine with 8 states: `IDLE → FIND_TARGET → INTERACT → WAIT_FOR_BATTLE → HANDLE_CHALLENGE_SCREEN → IN_BATTLE → BATTLE_ENDED → HEAL`
- **Headless action submitter** — continues submitting battle actions even when the BattleGUI is closed (player presses ESC, opens inventory, etc.)
- Mixins for all four Cobblemon battle selection screens:
  - `BattleGeneralActionSelectionMixin` — auto-selects Fight
  - `BattleMoveSelectionMixin` — picks from configured move slots with fallback
  - `BattleSwitchPokemonSelectionMixin` — auto-picks first available Pokémon on forced switch
  - `BattleTargetSelectionMixin` — auto-selects target in doubles/triples
- Automatic heal via Cobblemon Smartphone mod's `HealPokemonPacket` (configurable battle count + cooldown)
- Toggle keybind (`U` key, rebindable in Controls menu)
- Full `/autobattle` command tree: `status`, `toggle`, `target`, `moves`, `heal battles`, `heal cooldown`, `save`, `reload`
- JSON config file (`config/afk_battle_grinder.json`) — persists target name, allowed move slots, heal settings
- Human-like randomized delays between all actions to avoid server spam
- Battle counter displayed in action bar after every completed battle

[Unreleased]: https://github.com/Anton-gil/autobattle_mod_Minecraft_cobblemon/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/Anton-gil/autobattle_mod_Minecraft_cobblemon/releases/tag/v1.0.0
