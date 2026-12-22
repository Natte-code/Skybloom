# Installing Skybloom

Skybloom is built for **Minecraft Java 1.21.1**. There is one file for each loader; take only the one that fits yours.

| | Fabric | NeoForge |
| --- | --- | --- |
| Loader | Fabric Loader 0.16.14 or newer | NeoForge 21.1.235 or newer, for 1.21.1 |
| Also needed | [Fabric API](https://modrinth.com/mod/fabric-api) for your game version | Nothing |
| Java | 21, which comes with the game | 21, which comes with the game |

The Fabric file also starts on 1.21. That and every other version is untested.

1. Install the loader and start the game once with it.
2. Put the Skybloom file in the `mods` folder. On Fabric, put Fabric API there too.
3. Start the game. The recipes are in the recipe book as you find the ingredients.

## On a server

Put the same file in the `mods` folder of the server, with Fabric API on Fabric. **Everyone who joins needs the mod**, in
the same version: it adds blocks and items the game does not know without it.

`config/skybloom.properties` on the server decides how often finished cakes are found. Use `/reload` after changing it.

## Your own settings

Every player has `config/skybloom-client.properties`. Change it in the game instead: `/skybloomclient settings`, or
a key you choose under Controls. On NeoForge the Config button in the list of mods opens it too.
**Reduced Flashes** is there for players who are sensitive to light.

## Updating and removing

Copy your world before either. Items, cakes and rockets from older versions keep working in newer ones. If you
remove the mod, everything from it disappears from the world: put it back to an earlier
copy if you change your mind.
