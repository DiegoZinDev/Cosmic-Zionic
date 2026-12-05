# Cosmic Zionic

Open source tech and cosmic progression mod for Minecraft 26.1.2 (NeoForge 26.1.2.130).

**Status: alpha 0.1.1.** Content is incomplete and may change between versions, including in ways that break saved
worlds. Back up your world before trying it.

*PT-BR: mod open source de tecnologia e progressão cósmica, em fase alfa. Faça backup do mundo antes de usar.*

## Modules

| Folder | Mod id | Role |
|---|---|---|
| `zionic-core` | `zioniccore` | Energy, models, shared logic |
| `zionic-fx` | `zionicfx` | Rendering and visual effects |
| `cosmic-zionic` | `cosmiczionic` | Items, blocks, entities and progression |

All three JARs are needed together.

## Requirements

- Minecraft 26.1.2 with NeoForge 26.1.2.130 or newer
- GeckoLib 5.5.3 or newer
- Optional: Iris (shader packs), JEI

## Install

Download the three JARs from the Releases page, plus GeckoLib, and put them in your `mods` folder.

## Build

JDK 25 is required.

```
./gradlew build
```

The JARs are written to each module's `build/libs` folder. To start a development client:

```
./gradlew :cosmic-zionic:runClient
```

The scripts in `tools/` generate the meshes, textures and animations (Python 3 with Pillow; Blender for the sculpt
scripts). Some code comments point to internal design notes that are not part of this repository.

## License

MIT, for both code and art assets. See [LICENSE](LICENSE). GeckoLib, Iris and JEI are separate projects with their own
licenses and are not included here.
