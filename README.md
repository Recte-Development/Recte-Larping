# Recte

Recte is a client-only Minecraft mod: a custom main menu and loading screen, a click GUI, and cosmetic and visual modules that give no gameplay advantage.

## Supported versions

| Minecraft | Loader |
| --- | --- |
| 1.8.9 | Forge 11.15.1.2318 |
| 1.12.2 | Forge 14.23.5.2860 |
| 1.21.11 | Fabric, with Fabric API |

## Modules

## Building

Gradle runs on JDK 25. `common` and the Forge versions compile with JDK 8 and the Fabric version with JDK 21, which Gradle picks up as toolchains, so install all three.

```
./gradlew build
```

The jars land in:

- 1.8.9 Forge: `versions/1.8.9-forge/build/libs/recte-1.8.9-forge-1.0.0.jar`
- 1.12.2 Forge: `versions/1.12.2-forge/build/libs/recte-1.12.2-forge-1.0.0.jar`
- 1.21.11 Fabric: `versions/1.21.11-fabric/build/libs/recte-1.21.11-fabric-1.0.0.jar`

The `-dev` jars keep development names and are not meant to be installed.

## Installing

Install the loader for your Minecraft version and put the matching Recte jar in the game's `mods` folder. On 1.21.11, Fabric API goes in `mods` too. Servers don't need Recte.

## Credits

- Based on LarpClient by Tobias, ported with the developer's permission.
- The Inter font by The Inter Project Authors, under the SIL Open Font License 1.1; the license text is in `common/src/main/resources/assets/recte/fonts/licenses/`.
- Mixin by SpongePowered, under the MIT License, is bundled in the Forge jars.
