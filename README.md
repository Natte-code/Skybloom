# Skybloom
**1.0.0 · Minecraft Java 1.21.1 · Fabric and NeoForge**

Craft your own fireworks in Survival: 32 shapes, words and your own drawings, in any
dye, from rockets, cakes and a mortar. The Pyrotechnic Table adds multi-stage rockets,
more ways to spread the colors and blueprints. Launch racks and redstone fire whole rows,
and operators can [conduct shows](#conduct-a-show) with commands or on a timeline.

Skybloom has been played in singleplayer on Fabric. The NeoForge version passes the same automatic
tests but has not been tried in the game yet, and multiplayer is untested.

[Install](docs/INSTALL.md) · [Changes](CHANGELOG.md) · [For mods and data packs](docs/API.md) · [Design](DESIGN.md)

## Craft a rocket

These recipes are shapeless and need no table of their own. The **Skybloom Guide**, crafted from
a book and gunpowder, has them all, plays every burst and shows which patterns you have found.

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
| Cube | Glass |
| Spruce | Spruce sapling |
| Moon | Calcite |
| Lightning | Lightning rod |
| Dragon | Dragon's breath |
| Cluster | Glow berries |
| Volcano | Magma block |
| Bees | Honey bottle |

A bursting rocket hurts whoever is within five blocks, as much as a vanilla rocket
with one star. More stars and stages never add damage. A crossbow takes them as it takes vanilla rockets.
While you glide a rocket bursts well behind you, or above you if you have stopped, and does not hurt you.
Flat shapes such as the heart turn towards whoever is watching.

Some shapes move. Bees swarm out and each flies its own crooked way, the Volcano keeps
erupting for a second and a half, and the Cluster throws out eight shells that each open
into a ball of their own. You get the bottle back from the honey and the dragon's breath.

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
- They are not among the 32 patterns in the journal. Rename it to write something else.

## Draw your own

The **Drawing Pattern** is paper + gunpowder + a painting. Use it to open the
drawing screen: 8, 16 or 32 pixels square, all 16 dyes, fill, mirror, undo and a live
preview. Right-click erases and middle-click picks up a color.

Craft it with gunpowder into a star; it needs no dyes, since every pixel already has
its color. Fades and modifiers work as usual. One star holds one drawing, and
several in one rocket stack from the top down.

## Launch challenges

**Light the Fuse** goes to the player who placed a cake, mortar or launch rack when redstone
lights it. The owner must be online. **Grand Finale** counts 25 player-launched
Skybloom rockets in 200 game ticks. Each rocket counts once, regardless of its
stars or stages. Rockets from a launch rack count for whoever placed it, if they are
online. Cake shots and mortar shells do not count.

## Discoveries

Use a pattern in your hand to read your journal in chat. Your rank changes at
4, 8, 24 and 32 discovered patterns. The collection tracks each pattern separately
through vanilla advancements, so you can put your patterns away.

You can still craft all 32. Shipwreck treasure can contain Jellyfish, ancient
cities Echo, End cities Helix, stronghold libraries Dragon, Nether fortresses
Volcano and desert pyramids Moon. Apprentice cartographers can offer Flower,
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
| TNT | Thunder | Flashes twice and rolls like thunder | Silent |

Words here means letters and drawings. They stay readable with everything, until Scatter
blows them apart or Crackle ends them. A giant burst is wider, not denser: it costs the game
no more particles than any other. Several sizes, shells and cakes included, never add up to
more than four times the width of a rocket's burst, or than the largest shells have by themselves.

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

A mortar can be loaded again and again. The small one fires shells up to eight inches, the large one
all five sizes.

| Shell | Thrown by | Width against a rocket | Height |
|---|---|---|---|
| Three-inch | 1 gunpowder | 1.4 times | 38 blocks |
| Five-inch | 3 gunpowder | 2 times | 49 blocks |
| Eight-inch | 1 TNT | 2.8 times | 60 blocks |
| Sixteen-inch | 3 TNT | 4.2 times | 80 blocks |
| Thirty-two-inch | 3 TNT + 1 diamond | 6.5 times | 110 blocks |

- **Mortar**: four copper ingots and two iron ingots around smooth stone, see the recipe book.
- **Large mortar**: four copper blocks around a mortar, on three iron ingots. A block and a half tall.
- **Shell**: paper + string + one to three stars + what throws it, above. Makes two, or one of the two largest.

Use a shell on the mortar or let a hopper load it, then light it like a cake. Redstone
fires once each time the signal turns on. A comparator shows whether it is loaded.

Cakes and shells hurt nobody and break nothing. All bursts share one limit on how many
sparks burn at once, so big shows get thinner instead of slower.

With cheats on, `/skybloom show` plays a choreographed show in front of you and
`/skybloom launch <shape>` shows a single one; `/skybloom launch letters <text>`
and `outline_letters <text>` write a text, and `drawing` shows a picture. The Skybloom creative tab has a
finished star, rocket and shell of each size for every shape, and every cake that can be found.

## Conduct a show

A show is a list of events, each at its own time and place: a rocket takes off, a star
bursts, a mortar shell of any size goes up, or a word or drawing lights up. Build one with commands or in the editor; both
change the same show. Everything here needs cheats (permission level 2) and also works in
command blocks, functions and `execute`.

Four finished shows come with the mod: `skybloom:opening_night` (28 s), `skybloom:winter_sky`
(34 s), `skybloom:grand_finale` (22 s, with a sixteen-inch shell at the end) and `skybloom:gallery`, every shape once. Try
`/skybloom show play skybloom:opening_night`; it plays in front of you, the way you look. Where a
hill, trees or a house are in the way, rockets start above them and shells still burst where they were meant to.

**Your first show**: stand where the audience will be, look at the sky they will see and type
`/skybloom show create party`. Then `/skybloom show edit party` in Creative opens the editor.
Hold a star, rocket or shell, click a time and press *Add held*. Drag the marks along the time axis,
drag the dots in the dark window, or click a number and type. Space previews from the cursor;
*Play in world* does it for real. Several people can edit the same show at once.

| Command (after `/skybloom`) | What it does |
| --- | --- |
| `point set <name> [<pos>]`, `point remove <name>`, `point list` | Remember places by name |
| `launch <shape>` | A burst 12 blocks above you, see above |
| `explode <shape or hand> [<pos> or at <point>]` | A burst exactly there. `hand` is the star, rocket, shell or blueprint you hold |
| `text [<colors>] <words>` | Writes up to 16 characters: `text HELLO`, `text red,yellow HELLO`, `text #ff8800 HELLO` |
| `show` | The gallery, in front of you |
| `show create <name> [<pos> or at <point>]` | An empty show for an audience there, facing your way (to the nearest quarter turn) |
| `show add <name> <time> <shape or hand> [<pos> or at <point>]` | Adds a burst, or lets the held rocket or shell take off, where you stand or there. Time is `2.5s` or `50t` |
| `show add <name> <time> aimed [<pos> or at <point>]` | The held rocket, flying straight the way you look |
| `show add <name> <time> text [<colors>] <words>` | Adds words where you stand |
| `show remove <name> <number>`, `show info <name> [<page>]`, `show list` | Numbers are those `info` shows |
| `show play <name> [here or <pos> or at <point>]` | Plays where the show was made, or for an audience somewhere else |
| `show pause <name>`, `resume`, `seek <name> <time>`, `loop <name> [false]`, `stop [<name>]` | While it plays. `stop` alone stops all |
| `show copy <name> <new name> [<pos> or at <point>]`, `show delete <name>` | Copy a finished show to change it |
| `show export <name> [overwrite]`, `show import <name> [overwrite]` | A readable file in the world's folder: `skybloom/shows/<name>.json` |
| `show edit <name>` | Opens the editor. Creative only |

- Names use a-z, 0-9, `_` and `-`, at most 32. A show has up to 1000 events in ten minutes, within
  128 blocks of its place.
- Up to four shows play at once. Together they send at most 48 stars a second; if there are more,
  bursts wait up to half a second and are then left out.
- A playing show is saved with the world and goes on where it was. Changes are seen while it plays.
- The same show plays in one place at a time; playing it again starts it over there.
- Rockets in shows hurt nobody and always fly equally long. They only take off where the world is active, near players.
- Stars know the 16 dyes, so `#rrggbb` becomes the one or two dyes that look most like it.
- In a data pack, put the same file in `data/<namespace>/skybloom_show/<name>.json` and play it as
  `<namespace>:<name>`. Whatever cannot be read is named in the log and left out.

```json
{"version": 1, "events": [
  {"tick": 20, "at": [0, 25, 30], "star": {"shape": "heart", "colors": ["red", "pink"]}},
  {"tick": 60, "at": [-10, 0, 30], "rocket": {"flight": 2, "stages": [[{"shape": "ring", "colors": ["blue"]}]]}, "velocity": [0.2, 0.8, 0]},
  {"tick": 90, "at": [0, 0, 40], "rocket": {"flight": 3, "stages": [[{"shape": "peony", "colors": ["yellow"]}]]}, "shell": "sixteen_inch", "lean": 10}
]}
```

`at` is right, up and forward from the audience, in blocks. Without a `velocity` a rocket climbs as if lit by hand.
With a `shell`, `three_inch` to `thirty_two_inch`, it is thrown as by a mortar and can `lean` up to 60 degrees to the right, or to
the left with a minus. No mortar has to stand there.

## Your settings

`/skybloomclient settings` opens them; you can also choose a key under Controls, and on
NeoForge use the Config button in the list of mods. They are kept in
`config/skybloom-client.properties` and only change what you see and hear.

- **Reduced Flashes**, off by default, for players who are sensitive to light: no flash when
  something bursts, no blinking sparks and gentler colors.
- **Particles**: as in Video Settings, or low, medium or high. With fewer sparks words and
  drawings get coarser and lose their trails, but never a part.
- **Burst Distance**, **Burst Volume** and **Sound Delay**, which lets you hear distant bursts late.

Skybloom's own sounds play vanilla's recordings and have subtitles. A resource pack can replace them in
`assets/skybloom/sounds.json`.

## Playing together

The server and everyone who joins need the mod, in the same version. Bursts are seen within 160 blocks, those
of big shells within 256 to 512, and still arrive when the server runs as slowly as 7 ticks a second.
A server passes on at most 1000 bursts a second for each world, half of them from one place, and 400 to
each player. That is far more than the largest shows use, and nobody can use up everyone else's. None of this has been tried on a real server with many players yet.

## The data pack's effects

The four effects below also exist as a data pack that works without the mod.

| Effect | Motion | Color | Ticks |
| --- | --- | --- | --- |
| Palm | Twelve arching fronds in two layers | Gold through orange to red | 44 |
| Peony | A drifting sphere of 64 sparks | Pink, violet and blue fading to blush | 36 |
| Ring | A horizontal circle expanding to seven blocks | Alternating blue and gold | 32 |
| Willow | A falling crown of 24 branches | Gold to amber | 46 |

## The launch rack

The launch rack holds nine stacks of rockets, Skybloom's or vanilla's, and fires them with redstone.

| | | |
| --- | --- | --- |
| Paper | Paper | Paper |
| Any planks | Redstone dust | Any planks |
| Copper ingot | Any planks | Copper ingot |

It fires once each time the signal turns on, one rocket from every loaded tube. Flint and steel,
a fire charge or a burning arrow light it too. Hoppers fill the tubes evenly and empty them from
below, and a comparator shows how full it is. Choose on its screen:

- **Order**: *Sequential* fires tube 1 to 9. *Simultaneous* fires all at once. *Random* takes a new
  order each time. *Wave* fires three tubes at a time from left to right. *Mirror* starts in the
  middle and fires opposite pairs outwards. *Signal strength* fires a single tube: 1 to 9 choose
  which, 10 to 15 do nothing.
- **Fuse**: slow, standard or fast, which is 20, 10 or 4 ticks before the first shot and between shots.
- **Angle**: straight up, slight (15 degrees) or wide (35 degrees). Rockets lean away from where you
  stood when you placed it. Turn racks different ways to fan out.

**Chains**: the red contact on its right side gives a short redstone pulse with the last shot. Place
racks next to each other, all facing the same way, and they fire from left to right without a break.
That side takes no signals. An empty rack passes the signal on after one beat; one set to signal
strength only does so after a shot.

Rain or water on top puts the fuse out, and then nothing is used up. Use a honeycomb on the rack to
make it waterproof. You get the honeycomb back when you break it.

## The Pyrotechnician

A villager without a job who finds a Pyrotechnic Table becomes a **Pyrotechnician** and
trades in fireworks. A zombie villager keeps the job, also after it is cured. In a village
you have defended from a raid the pyrotechnician throws stars to you.

| Level | Buys | Sells |
| --- | --- | --- |
| Novice | 24 paper, 10 gunpowder | 2 plain stars for 1 emerald |
| Apprentice | 12 of one dye | 3 rockets for 1, a small cake for 3 |
| Journeyman | | A star with a modifier for 2, a medium cake for 7, a pattern for 6 |
| Expert | | The mortar for 10, 2 eight-inch shells for 3 |
| Master | | A grand cake for 24, 3 finale rockets for 6 |

Everything bought pays one emerald. A villager offers two of the entries at each level, as
in vanilla. Legendary cakes are never sold.

**Village parties**: ring the bell in the evening, after sunset, in a village where a Pyrotechnician lives.
The villagers come out to the bell and watch fireworks over the roofs for about a minute, more and bigger ones the
more skilled the Pyrotechnician is; a master ends with a sixteen-inch shell. Nothing can hurt the villagers meanwhile,
and the fireworks hurt nobody. A village celebrates every third day at most. When you win a raid, the villagers' own rockets
become Skybloom's too, if a Pyrotechnician lives there. A data pack can replace the shows `skybloom:village_party_1` to `5`.

**Workshops** with a table and a chest appear in new villages of all five kinds, about as
often as other workshops. The chest holds firework supplies, sometimes a cake and rarely a
diamond or a pattern. `loot.in.workshop` in `config/skybloom.properties` turns the cakes
there off. Villages that already exist do not change, but a table you place works everywhere.

## Build it

Build with JDK 21 or newer and PowerShell 7.4+ from the project root.

    pwsh -File ./build.ps1

The script runs the trajectory and pack tests, generates the data pack and builds
two JARs in build/libs: fabric/ with Loom and neoforge/ with NeoGradle, each through
its own Gradle wrapper. The first build downloads Gradle, Minecraft and the loader
toolchains, so it needs a network connection and takes several minutes.
See [how to install](docs/INSTALL.md) the matching one. Use a disposable test world with
commands enabled for the data pack's effects.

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

Finished versions are on the [releases page](https://github.com/Natte-code/Skybloom/releases) of this
repository. Skybloom is also planned for Modrinth, and possibly other mod sites. Until they are
linked here, this repository is the only official source.

## Credits

**Skybloom is made by tortib** ([Natte-code](https://github.com/Natte-code) on GitHub), who came up with it, designed it,
decided every feature, playtested it and runs the releases. AI tools were used for code, textures and
brainstorming.

## Contribute

Fork the repo, run the build and include your loader, game version and test
results in a pull request. Keep common math independent of the loader.
Generate.java translates that math into game functions during the build.
Code in shared/ needs the game's libraries but is the same for both loaders.
art/ holds the item and block textures and models. The programs beside them write the models
and the first, simpler textures to build/art.
The loader projects in fabric/ and neoforge/ compile common/ alongside a small
entry point and package the generated data pack.
See [design and test plan](DESIGN.md). Contributions are shared under the same license as Skybloom.

## License

You may change Skybloom, share it and make your own version, under the
[Skybloom License](LICENSE):

- **Give credit**: write that it is based on Skybloom by tortib and link to the original. On GitHub, mention @Natte-code.
- **Keep it free**: the mod and versions of it may not cost money.
- **Keep these rules** in your version too.

Versions published before this license was added stay available under MIT.

## Desktop renderer preview

After building, run `java -jar build/preview.jar` with Java 21 or later.
Press Space to toggle the show. Click in each labeled quarter to launch
that shape at the cursor. The preview uses a local clock and a Java2D
projection. Keep it outside the Minecraft mods directory.
