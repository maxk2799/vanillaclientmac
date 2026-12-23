# Vanilla Client for macOS

Minecraft 1.21.1 injectable client with 25+ cheat modules.

## Features

### Combat (12 modules)
- **AutoDetap** - W-tap after hits for max knockback (legit/grim/vulcan presets)
- **AutoDoubleHand** - Mainhand ↔ offhand swap on hit
- **Killaura** - Auto-attack nearby entities
- **TriggerBot** - Auto-click when target in range
- **Velocity** - Control knockback
- **Criticals** - Jump critical hits
- **Reach** - Extended attack range
- **AutoBlock** - Auto shield block
- **AntiKnockback** - Reduce knockback
- **Hitboxes** - Extended hit detection
- **LeftClicker** - Auto left-click attacks

### Movement (4 modules)
- **Scaffold** - Auto block placement while jumping
- **Bhop** - Bunny hop automation
- **Sprint** - Auto sprint
- **Fastbreak** - Faster block breaking

### Visual (3 modules)
- **ESP** - Entity outlines through walls
- **Tracers** - Lines to entities
- **Fullbright** - Maximum brightness

### Crystal PVP (5 modules)
- **AutoCrystal** - Auto place/destroy end crystals
- **AntiCrystal** - Auto break enemy crystals
- **Surround** - Auto surround with blocks
- **Burrow** - Auto burrow under you
- **AutoTotem** - Auto totem in offhand

### Mace (3 modules)
- **MaceBoost** - Enhanced mace damage
- **SmashBoost** - Mace smash enhancement
- **WindCharge** - Auto wind charge usage

## Installation

1. Download `Vanilla-1.0.0.dmg` from [Releases](https://github.com/maxk2799/vanillaclientmac/releases)
2. Open the DMG and install the application
3. Launch Minecraft 1.21.1 (Java 26.x Deep Freeze)
4. The Vanilla daemon will automatically inject into Minecraft
5. Press **Right Shift** in-game to open the ClickGUI

## Controls

- **Right Shift** - Open/close ClickGUI
- **End** - Kill/unhook the client

## Requirements

- macOS 10.15+
- Minecraft 1.21.1 (Java 26.x Deep Freeze)
- Java 21+

## Build

```bash
./gradlew clean fatJar
./gradlew installer  # Creates DMG in build/dist/
```

## Target

- Minecraft 1.21.1 (Java 26.x Deep Freeze)

## License

MIT
