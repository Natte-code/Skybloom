# Skybloom
**First Light · 0.1.0-alpha.3 · Minecraft Java 1.21 / 1.21.1 targets**

Craft your own fireworks in Survival: 24 shapes, any dye, and rockets you can
fire by hand, from a dispenser or while gliding. The Pyrotechnic Table adds
multi-stage rockets, more ways to spread the colors and blueprints. The show
editor is on the [roadmap](DESIGN.md). This is an alpha; the textures are
placeholders.

## Craft a rocket

These recipes are shapeless and need no table of their own.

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
| Brocade | Golden carrot |
| Jellyfish | Slime ball |
| Waterfall | Kelp |
| Chrysanthemum | Sunflower |
| Echo | Echo shard |
| Butterfly | Lilac |
| Crown | Golden helmet |
| Vortex | Ender eye |

A bursting rocket hurts whoever is within five blocks, as much as a vanilla rocket
with one star. More stars and stages never add damage. Rockets cannot be loaded into a crossbow yet.
Flat shapes such as the heart turn towards whoever is watching.

## Write in the sky

The **Letters Pattern** is paper + gunpowder + a feather. Name it in an anvil and
make stars with it as with any other pattern: the rocket writes the name in the
sky, readable from every side.

- Up to 16 characters: A-Z, Å, Ä, Ö, Æ, Ø, Ü, É, digits and `! ? . , - + & ' : / # % ( )`,
  hearts and stars. Type a heart as `<3`. Everything becomes capitals.
- Long names wrap to several lines. Several words in one rocket become rows, with
  the first star on top.
- Colors, fades and modifiers work as usual. The gradient runs along the word.
- The **Outline Letters Pattern** (an ink sac instead of the feather) draws thick,
  hollow letters. They look best in short words.
- They are not among the 24 patterns in the journal. Rename it to write something else.

## Draw your own

The **Drawing Pattern** is paper + gunpowder + a painting. Use it to open the
drawing screen: 8, 16 or 32 pixels square, all 16 dyes, fill, mirror, undo and a live
preview. Right-click erases and middle-click picks up a color.

Craft it with gunpowder into a star; it needs no dyes, since every pixel already has
its color. Fades and modifiers work as usual. One star holds one drawing, and
several in one rocket stack from the top down.

## Launch challenges

**Light the Fuse** goes to the player who placed a cake or mortar when redstone
lights it. The owner must be online. **Grand Finale** counts 25 player-launched
Skybloom rockets in 200 game ticks. Each rocket counts once, regardless of its
stars or stages. Cake shots and mortar shells do not count.

## Discoveries

Use a pattern in your hand to read your journal in chat. Your rank changes at
4, 8 and 24 discovered patterns. The collection tracks each pattern separately
through vanilla advancements, so you can put your patterns away.

You can still craft all 24. Shipwreck treasure can contain Jellyfish, ancient
cities Echo and End cities Helix. Apprentice cartographers can offer Flower,
Star or Rain.

Combine up to three distinct modifiers on one star, see the next section.

## Everything a star can do

Any of these goes on a star next to the gunpowder and the dyes, up to three different ones,
at either crafting station. With the Pyrotechnic Table open, point at an item to read what
it does and what it does not go with. The dark window shows the result before you pay.

| Ingredient | Modifier | Effect | Not with |
| --- | --- | --- | --- |
| Diamond | Trail | Sparks leave a trail | Gold Glitter, Honeycomb, Strobe |
| Glowstone dust | Twinkle | Sparks blink as they fade | Strobe |
| Amethyst shard | Amethyst Chime | A soft chime after the blast | Silent |
| Gold nugget | Gold Glitter | A few sparks glitter gold | Trail, Honeycomb |
| Honeycomb | Honeycomb | Sparks last a little longer | Trail, Gold Glitter, Hold |
| Phantom membrane | Phantom Slow-Fall | Sparks fall more slowly | Heavy Fall, Rising, Hold |
| Iron nugget | Small | Opens about half as wide | Large, Giant |
| Iron ingot | Large | Opens half again as wide | Small, Giant |
| Block of iron | Giant | Opens twice as wide | Small, Large |
| Redstone repeater | Late Burst | Hangs dark for a moment, then bursts | - |
| Redstone comparator | Double Burst | Bursts again, smaller, inside itself (not on words) | Piece by Piece |
| Redstone lamp | Strobe | Sparks go dark and flash white (not on words) | Trail, Twinkle |
| Charcoal | Crackle | Sparks end in small golden pops | - |
| Prismarine shard | Color Shift | Sparks run through the colors | - |
| Gravel | Heavy Fall | Sparks open and then droop | Phantom Slow-Fall, Rising, Hold |
| Scaffolding | Rising | Sparks float upwards | Phantom Slow-Fall, Heavy Fall, Hold |
| Wind charge | Wind Drift | Sparks drift west with the clouds | Spin |
| Compass | Spin | Turns around; words swing slowly | Wind Drift, Swarm |
| Tropical fish | Swarm | Sparks swim about like fish (not on words) | Spin, Wave |
| Book | Piece by Piece | Lights up bit by bit, words letter by letter | Double Burst |
| Lily pad | Wave | Ripples like a flag | Swarm |
| Item frame | Hold | Hangs still and stays much longer (words only) | Honeycomb, Phantom Slow-Fall, Heavy Fall, Rising |
| Sand | Scatter | Blows apart at the end (words only) | - |
| White wool | Silent | Bursts without a sound | Amethyst Chime, Whistle, Thunder |
| Clay ball | Whistle | Sparks whistle as they fly | Silent |
| Lightning rod | Thunder | Flashes twice and rolls like thunder | Silent |

Words here means letters and drawings. They stay readable with everything, until Scatter
blows them apart or Crackle ends them. A giant burst is wider, not denser: it costs the game
no more particles than any other. Several sizes, shells and cakes included, never add up to
more than four times the width of a rocket's burst.

The table also has eight color layouts. Side by Side puts the colors next to each other as
you see them, and Swirl winds them around the burst.

Bursts are heard as in vanilla: from 16 blocks away with the distant recordings, late, softer
and duller the further away they are. Larger ones are louder and deeper and roll back from the hills.

## The Pyrotechnic Table

| | | |
| --- | --- | --- |
| Paper | Gunpowder | Paper |
| Copper ingot | Crafting table | Copper ingot |
| Any planks | Any planks | Any planks |

The dark window previews your design for free. Point at an empty slot to see what
it takes; under the window it says what is missing. Items are only used
when you take the result, and whatever is left comes back when you close the table.

- **Stars**: a pattern, one gunpowder and one to four dyes, plus up to four fade
  dyes and up to three different modifiers. You keep the pattern. See the modifier list above.
- **Rockets**: paper, one to three gunpowder and up to three rows of three stars.
  Each row bursts together, half a second after the one above, while the rocket flies on.
  Makes three. Vanilla stars work too, except creeper faces and stars with more than four colors.
- **Color layout**: mixed, alternating, gradient, radial (slices), layered
  (top to bottom), core (the first color as a smaller burst inside the others), side by side or swirl.
- **Blueprints**: paper and an ink sac save the design you see. Put a blueprint in
  its slot and press Fill to lay out the ingredients from your inventory. Press again
  for another set, or point at Fill to see what you lack. A blueprint is never used
  up, and a copy shares the design with a friend. Crafting from one costs the same as by hand.

## Firework cakes

A cake is a box of tubes that plays a whole show by itself: a calm start, a rising
tempo and, if you like, a short silence before the finale. Place it, light it with
flint and steel, a fire charge, a burning arrow or redstone, and step back. A cake
is used up when its show ends.

The recipe is shapeless: string + one box material + one to four stars.

| Box material | Shots | Length |
| --- | --- | --- |
| Paper | 9 | 10 s |
| Copper ingot | 16 | 18 s |
| Gold ingot | 25 | 28 s |
| Diamond | 49 | 45 s |

Add one of these to aim the tubes, as you see them when you place the box: feather for a
fan, redstone for a zigzag, flint for a V. Add one blaze powder for a finale or two for a
grand one. More different stars make a rarer cake.

Finished cakes, from common to legendary, are found in village, shipwreck, mineshaft,
dungeon, temple, stronghold, bastion, end city and ancient city chests. Legendary ones
are only found. `config/skybloom.properties` sets how often, for each rarity, size and
kind of place; it applies to chests nobody has opened yet. Data packs can replace the
loot tables `skybloom:cakes/<rarity>`.

## The mortar

The mortar fires an eight-inch shell, almost three times as wide as a rocket, and can be loaded again.

- **Mortar**: four copper ingots and two iron ingots around smooth stone, see the recipe book.
- **Shell**: paper + string + TNT + one to three stars. Makes two.

Use a shell on the mortar or let a hopper load it, then light it like a cake. Redstone
fires once each time the signal turns on. A comparator shows whether it is loaded.

Cakes and shells hurt nobody and break nothing. All bursts share one limit on how many
sparks burn at once, so big shows get thinner instead of slower. Frame rates have not been
measured in game yet, so larger shells wait until they have.

With cheats on, `/skybloom show` plays a choreographed show in front of you and
`/skybloom launch <shape>` shows a single one; `/skybloom launch letters <text>`
and `outline_letters <text>` write a text, and `drawing` shows a picture. The Skybloom creative tab has a
finished star, rocket and shell for every shape, and every cake that can be found.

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

## Releases

Skybloom is planned for release on Modrinth, and possibly other mod sites. It is not
published on any of them yet; this repository is the only official source for now.

## Credits

**Skybloom is created by Natte-code**: idea, creative direction, design decisions and releases.

Built with AI tools as assistants: Claude, Codex and the AI in VS Code wrote most of
the code and made the placeholder textures under Natte-code's direction.

## Contribute

Fork the repo, run the build and include your loader, game version and test
results in a pull request. Keep common math independent of the loader.
Generate.java translates that math into game functions during the build.
Code in shared/ needs the game's libraries but is the same for both loaders.
art/ holds the item and block textures and models and the programs that drew them.
The loader projects in fabric/ and neoforge/ compile common/ alongside a small
entry point and package the generated data pack.
See [design and test plan](DESIGN.md). Contributions are shared under the same license as Skybloom.

## License

You may change Skybloom, share it and make your own version, under the
[Skybloom License](LICENSE):

- **Give credit**: link to the original and mention @Natte-code.
- **Keep it free**: the mod and versions of it may not cost money.
- **Keep these rules** in your version too.

Versions published before this license was added stay available under MIT.

## Desktop renderer preview

After building, run `java -jar build/preview.jar` with Java 21 or later.
Press Space to toggle the show. Click in each labeled quarter to launch
that shape at the cursor. The preview uses a local clock and a Java2D
projection. Keep it outside the Minecraft mods directory.
