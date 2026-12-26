# SkyBlock Planner Mod

The [SkyBlock Planner](https://github.com/verplent/skyblock-planner) inside Minecraft, as a [Fabric](https://fabricmc.net) mod for Minecraft 26.1.2. The same file runs on Windows and Linux.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.1.2.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) and `skyblock-planner-mod-….jar` from the releases of this repository into the `mods` folder: `%APPDATA%\.minecraft\mods` on Windows, `~/.minecraft/mods` on Linux.

## Use

- **Right shift** or `/skyplanner` opens the planner, in the look of the desktop app. `/skyplanner hyperion` opens that item right away. The key can be changed in the game's controls.
- **Search** finds every item with a recipe. **Enter** opens the first result.
- **An item's page** shows its recipe, the whole crafting tree and the raw materials that are still missing, with how many you carry. Click an ingredient to open it, and use the arrows at the top to go back.
- **Pin recipe** puts it on the overview, in the sidebar and at the top left while you play. The first pin gets your items first, so nothing counts twice.
- **Catacombs** lists the level and XP that every floor needs.

Only the items in your inventory count so far. Sacks, the ender chest and backpacks don't yet. Pins are kept in `config/skyblock-planner/pins.json`, and are separate from the desktop app's.

## Change the mod

| Folder | What's in it |
| --- | --- |
| `src/main` | Recipes, materials and pins, without any Minecraft code |
| `src/main/resources/planner-data` | The planner's data as JSON |
| `src/client` | The screen (`PlannerScreen`), its look (`Ui`), the pins on the HUD, the key and the command |
| `src/client/resources` | The icons, the logo and the font |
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

New items also need their icons. `scripts/make-assets.py` says how to make them. The icons are in the order of the items, so always run it after the data changed.

Every change is built and tested on Windows and Linux. What reaches `main` is published as a new release, and the last part of the version number goes up by itself. Change the first two parts in `gradle.properties`.

## License

The code is under the [MIT license](LICENSE). The game data belongs to others and keeps its own licenses, listed in [licenses](licenses/README.md). This is an independent fan project, not affiliated with Hypixel or Mojang.
