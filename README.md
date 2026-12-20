# Skybloom
**First Light · 0.1.0-alpha.1 · Minecraft Java 1.21 / 1.21.1 targets**

Design fireworks in Survival and choreograph them with redstone or commands.
This first technical preview contains a single golden Willow. Its 24 branches
rise, turn amber and fall over 46 game ticks. The rest is on the [roadmap](DESIGN.md).

## Try the prototype

Build with JDK 21 or newer and PowerShell 7.4+ from the project root.

    pwsh -File ./build.ps1

The script checks loader library hashes, runs trajectory assertions and packages
two JARs in build/libs. Install just the matching one in mods. Use Fabric Loader
0.16.14+ with Fabric API for resource loading, or NeoForge for your game version.
Use a disposable test world with commands enabled. Runtime testing is pending.

Stand outside, look up and run

    /function skybloom:willow

For a three-part finale, put these commands in separate impulse command blocks.
Connect a button to the first, then delay the next two by four redstone ticks each.

    execute positioned ~-9 ~ ~ run function skybloom:willow
    execute positioned ~9 ~ ~ run function skybloom:willow
    execute positioned ~ ~5 ~ run function skybloom:willow

Each burst originates 18 blocks above its command position. The preview
uses server functions and vanilla dust. Avoid rapid clocks and large shows.
The current tick handler covers the three vanilla dimensions. Custom dimensions
and particle budgets are pending. Remove leftover markers before uninstalling
with `/kill @e[type=minecraft:marker,tag=skybloom.willow]` in each affected dimension.

## Contribute

Fork the repo, run the build and include your loader, game version and test
results in a pull request. Keep common math independent of the loader.
Generate.java translates that math into game functions during the build.
The small loader classes are entry points for future native game integration.
See [design and test plan](DESIGN.md). MIT licensed.
