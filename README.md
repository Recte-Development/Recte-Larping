# Recte

Recte is a client-only Minecraft mod: a custom main menu and loading screen, a click GUI, and cosmetic and visual modules that give no gameplay advantage.

## Supported versions

| Minecraft | Loader |
| --- | --- |
| 1.8.9 | Forge 11.15.1.2318 |
| 1.12.2 | Forge 14.23.5.2860 |
| 1.21.11 | Fabric, with Fabric API |

## Modules

Right Shift opens the click GUI; rebind it under Controls, in the Recte section. Settings are saved to `config/recte/config.json`. Cosmetics are drawn only on your own client: other players don't see them.

Visuals tab:

- **Custom Chat**: stacks repeated messages, adds timestamps and entry animations, and restyles the chat.
- **Menu Background**: your own PNG or JPG behind the main menu, from `config/recte/backgrounds/`.
- **Block Overlay**: restyles the outline and fill of the block you aim at.
- **CustomCrosshair**: a crosshair shape, color and spin of your choice in place of vanilla's.
- **HUD**: a watermark with frame rate and clock, and the list of enabled modules.
- **SmoothCamera**: smooths how the camera follows you. It never changes where you look.
- **Map Art**: your own image on a map with a given ID, from `config/recte/mapart/<id>.png`.

Cosmetics tab:

- **SwingAnimation**: swing and block-hit animation styles.
- **ViewModel**: size, position and rotation of the item in each hand, and swing speed.
- **Player Trail**: a fading trail and copies of your player behind you.
- **Click Pulse**: a ring from the crosshair when you click.
- **JumpFX**: effects when you jump and land.
- **Hats**: a crown, halo, cone or Shakespeare bust.
- **Wings**: glowing wings or Ender Dragon wings.
- **Headless Korblox**: hides your head and swaps a leg for a bone leg.
- **Hide Armour**: hides worn armour.
- **Ambient Particles**: sparkles and comets around you.
- **Item Physic**: dropped items lie flat, float in water and tumble.
- **Capes**: any official cape, downloaded from Mojang's texture server.
- **Walk Style**: walking animation styles, in third person.
- **Emotes**: hold B for the emote wheel. Floss is included.
- **Idle Emote**: plays an emote once you have stood still for a while.
- **Astral Weapon Trails**: glowing trails behind your sword swings.
- **Celestial Weather**: meteors, stardust, and glowing rain and snow.
- **Fog**: soft distance fog that leaves the sky clear.
- **KillFX**: a finisher effect when a player you hit dies.
- **Line Glyphs**: animated lines around you.
- **No Block Rotation**: stops block textures from being randomly rotated.
- **Motion Blur**: blur while the camera moves.

## Building

Gradle runs on JDK 25. `common` and the Forge versions compile with JDK 8 and the Fabric version with JDK 21, which Gradle picks up as toolchains, so install all three.

```
./gradlew build
```

The jars land in:

- 1.8.9 Forge: `versions/1.8.9-forge/build/libs/recte-1.8.9-forge-1.1.0.jar`
- 1.12.2 Forge: `versions/1.12.2-forge/build/libs/recte-1.12.2-forge-1.1.0.jar`
- 1.21.11 Fabric: `versions/1.21.11-fabric/build/libs/recte-1.21.11-fabric-1.1.0.jar`

The `-dev` jars keep development names and are not meant to be installed.

## Installing

Download the jar for your Minecraft version from the repository's Releases page, or build it as above. Install the loader for your Minecraft version and put the matching Recte jar in the game's `mods` folder. On 1.21.11, Fabric API goes in `mods` too. Servers don't need Recte.

## Credits

- Based on LarpClient by Tobias, ported with the developer's permission.
- The Inter font by The Inter Project Authors, under the SIL Open Font License 1.1; the license text is in `common/src/main/resources/assets/recte/fonts/licenses/`.
- Mixin by SpongePowered, under the MIT License, is bundled in the Forge jars.
