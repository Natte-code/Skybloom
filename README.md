# Skybloom
**First Light · 0.1.0-alpha.3 · Minecraft Java 1.21 / 1.21.1 targets**

Craft your own fireworks in Survival: 16 shapes, any dye, and rockets you can
fire by hand, from a dispenser or while gliding. The Pyrotechnic Table and the
show editor are on the [roadmap](DESIGN.md). This is an alpha; the item textures
are placeholders.

## Craft a rocket

All recipes are shapeless.

1. **Pattern**: paper + gunpowder + the clue item below. You keep the pattern
   when you use it, so each one is crafted once.
2. **Star**: pattern + gunpowder + one to four dyes. Add a diamond for a trail
   or glowstone dust for a twinkle.
3. **Fade** (optional): star + one to four dyes.
4. **Rocket**: paper + one to three gunpowder + one to three stars. Makes three.

| Pattern | Clue item |
| --- | --- |
| Willow | Vine |
| Ring | Gold nugget |
| Palm | Sugar cane |
| Peony | Peony |
| Spiral | Nautilus shell |
| Saturn | Ender pearl |
| Double Ring | Chain |
| Helix | Twisting vines |
| Comet | Fire charge |
| Crossette | Flint |
| Star | Glow ink sac |
| Flower | Oxeye daisy |
| Rain | Pointed dripstone |
| Snowflake | Snowball |
| Dandelion | Dandelion |
| Heart | Pink petals |

Rockets do no damage yet and cannot be loaded into a crossbow.
Flat shapes such as the heart turn towards whoever is watching.

With cheats on, `/skybloom show` plays a choreographed show in front of you and
`/skybloom launch <shape>` shows a single one. The Skybloom creative tab has a
finished star and rocket for every shape.

The mod must be installed on both sides to see these bursts. The four effects
below also exist as a data pack that works without the mod.

| Effect | Motion | Color | Ticks |
| --- | --- | --- | --- |
| Palm | Twelve arching fronds in two layers | Gold through orange to red | 44 |
| Peony | A drifting sphere of 64 sparks | Pink, violet and blue fading to blush | 36 |
| Ring | A horizontal circle expanding to seven blocks | Alternating blue and gold | 32 |
| Willow | A falling crown of 24 branches | Gold to amber | 46 |

## Try the prototype

Build with JDK 21 or newer and PowerShell 7.4+ from the project root.

    pwsh -File ./build.ps1

The script runs the trajectory and pack tests, generates the data pack and builds
two JARs in build/libs: fabric/ with Loom and neoforge/ with NeoGradle, each through
its own Gradle wrapper. The first build downloads Gradle, Minecraft and the loader
toolchains, so it needs a network connection and takes several minutes.
Install just the matching one in mods. Use Fabric Loader 0.16.14+ with
Fabric API for resource loading, or NeoForge for your game version.
Use a disposable test world with commands enabled.

Stand outside and run one command. Look up to see the horizontal ring from below.

    /function skybloom:palm
    /function skybloom:peony
    /function skybloom:ring
    /function skybloom:willow

For a three-part finale, put these commands in separate impulse command blocks.
Connect a button to the first, then delay the next two by four redstone ticks each.

    execute positioned ~-9 ~ ~ run function skybloom:ring
    execute positioned ~9 ~ ~ run function skybloom:ring
    execute positioned ~ ~5 ~ run function skybloom:willow

Each burst originates 18 blocks above its command position. The preview
uses server functions and vanilla dust. Avoid rapid clocks and large shows.
Use the Overworld, Nether or End. Launch functions skip other dimensions.
Run `/function skybloom:clear` to stop all four effects in loaded chunks
in the current dimension. Repeat in each affected dimension before uninstalling.

The shared engine caches tip positions, supports fractional ticks and accepts
a per-call tip budget. The current generator uses full frames at whole ticks.
Clients with the mod draw the data pack's bursts themselves instead.

With the mod, every burst is made of real particles that follow vanilla's firework
sparks: same pictures, drag, gravity, fading, blinking and trails. common/Sparks.java
only decides how each spark is thrown.

## Contribute

Fork the repo, run the build and include your loader, game version and test
results in a pull request. Keep common math independent of the loader.
Generate.java translates that math into game functions during the build.
Code in shared/ needs the game's libraries but is the same for both loaders.
art/ holds the item textures and models and the programs that drew them.
The loader projects in fabric/ and neoforge/ compile common/ alongside a small
entry point and package the generated data pack.
See [design and test plan](DESIGN.md). MIT licensed.

## Desktop renderer preview

After building, run `java -jar build/preview.jar` with Java 21 or later.
Press Space to toggle the show. Click in each labeled quarter to launch
that shape at the cursor. The preview uses a local clock and a Java2D
projection. Keep it outside the Minecraft mods directory.
