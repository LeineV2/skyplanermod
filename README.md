# SkyBlock Planner Mod

The [SkyBlock Planner](https://github.com/verplent/skyblock-planner) inside Minecraft, as a [Fabric](https://fabricmc.net) mod for Minecraft 26.1.2. The same file runs on Windows and Linux.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.1.2.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) and `skyblock-planner-mod-….jar` from the releases of this repository into the `mods` folder: `%APPDATA%\.minecraft\mods` on Windows, `~/.minecraft/mods` on Linux.

## Use

- **O** or `/skyplanner` opens the planner. `/skyplanner hyperion` searches right away. The key can be changed in the game's controls.
- **Recipes:** search an item and click it. The planner shows its recipe down to the raw materials, with how many you carry, and lists what is still missing.
- **Pin** keeps a recipe at the top left while you play. The first pin gets your items first, so nothing counts twice.
- **Catacombs** lists the level and XP that every floor needs.

Only the items in your inventory count so far. Sacks, the ender chest and backpacks don't yet. Pins are kept in `config/skyblock-planner/pins.json`, and are separate from the desktop app's.

## Change the mod

| Folder | What's in it |
| --- | --- |
| `src/main` | Recipes, materials and pins, without any Minecraft code |
| `src/main/resources/planner-data` | The planner's data as JSON |
| `src/client` | The screen, the pins on the HUD, the key and the command |
| `src/test` | Tests of `src/main` |
| `src/gametest` | Starts the real game, uses the planner and takes screenshots |

You need Java 25. On Windows, write `gradlew` instead of `./gradlew`:

```
./gradlew build
./gradlew runClient
./gradlew runClientGameTest
```

The data comes from the desktop planner. After it changed there, run this with [Node.js](https://nodejs.org) and commit the result:

```
node scripts/export-data.js ../skyblock-planner
```

Every change is built and tested on Windows and Linux. What reaches `main` is published as a new release, and the last part of the version number goes up by itself. Change the first two parts in `gradle.properties`.

## License

The code is under the [MIT license](LICENSE). The game data belongs to others and keeps its own licenses, listed in [licenses](licenses/README.md). This is an independent fan project, not affiliated with Hypixel or Mojang.
