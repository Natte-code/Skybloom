# Skybloom for other mods and data packs

Three things can be used from outside: the data in the items, one Java class per loader and
`dev.skybloom.Ignition`. They stay as described here within a major version; everything else in the mod may
change at any time. Shapes from other mods are not supported.

## Designs in items

A design is ordinary item data, so commands, loot tables and recipes can make Skybloom items without any code.

| Component | On | Holds |
| --- | --- | --- |
| `skybloom:star` | `skybloom:star`, `skybloom:blueprint` | one star |
| `skybloom:rocket` | `skybloom:rocket`, `skybloom:three_inch_shell`, `skybloom:five_inch_shell`, `skybloom:eight_inch_shell`, `skybloom:sixteen_inch_shell`, `skybloom:thirty_two_inch_shell`, `skybloom:blueprint` | a rocket |
| `skybloom:cake` | the four cakes, such as `skybloom:small_cake` | a cake |
| `skybloom:drawing` | `skybloom:drawing_pattern` | the pixels as text |

**A star**

| Field | Value |
| --- | --- |
| `shape` | Required. The name in the pattern's id: `willow`, `heart`, `double_ring`, or `letters`, `outline_letters`, `drawing`. |
| `colors` | Required. One to four dyes: `red`, `light_blue`. |
| `fades` | Up to four dyes. |
| `distribution` | `mixed` (default), `alternating`, `gradient`, `radial`, `layered`, `core`, `split`, `spiral`. |
| `modifiers` | Up to three different ones: `trail`, `twinkle`, `amethyst_chime`, `gold_glitter`, `honeycomb_persistence`, `phantom_slow_fall`, `small`, `large`, `giant`, `delayed`, `double_burst`, `strobe`, `crackle`, `color_shift`, `heavy`, `rising`, `wind`, `spin`, `swarm`, `piece_by_piece`, `wave`, `hold`, `scatter`, `silent`, `whistle`, `thunder`. The README says what each does and which do not go together. |
| `text` | For letters what they write, up to 16 characters. For a drawing its pixels, see below. |

A name that does not exist makes the whole item invalid. A text that cannot be written is
corrected instead: letters without a text write a question mark.

A drawing is 64, 256 or 1024 characters, row by row from the top left: `.` for an empty pixel and
`0` to `f` for the dye, in the order of Minecraft's dye numbers (`0` white, `e` red, `f` black).

**A rocket** has `flight`, 1 to 3, and `stages`: up to three lists of one to three stars. The stars of a list burst
together, and each list half a second after the one before.

**A cake** has `stars`, one to four, and optionally `aim` (`up`, `fan`, `zigzag`, `v`), `finale` (`none`, `burst`, `grand`),
`rarity` (`common`, `uncommon`, `rare`, `epic`, `legendary`) and `theme`.

### Examples

Give a rocket. `minecraft:fireworks` decides how long it flies when a player or dispenser fires it:

    /give @s skybloom:rocket[skybloom:rocket={flight:2,stages:[[{shape:"heart",colors:["red","pink"]}],[{shape:"willow",colors:["yellow"],modifiers:["trail"]}]]},minecraft:fireworks={flight_duration:2}] 8

Fire one from a function or command block. It bursts after `LifeTime` ticks, and hurts whoever is close like any rocket:

    /summon minecraft:firework_rocket ~ ~1 ~ {LifeTime:25,FireworksItem:{id:"skybloom:rocket",count:1,components:{"skybloom:rocket":{flight:1,stages:[[{shape:"letters",text:"HELLO",colors:["white","light_blue"],distribution:"gradient"}]]}}}}

Place a cake that is already burning:

    /setblock ~ ~ ~3 skybloom:medium_cake[lit=true]{cake:{stars:[{shape:"peony",colors:["blue"]},{shape:"crown",colors:["yellow"]}],aim:"fan",finale:"burst"}}

Put one in a loot table, with a function on an entry:

```json
{"function": "minecraft:set_components", "components": {"skybloom:star": {"shape": "ring", "colors": ["lime"]}}}
```

Or make it the result of a recipe:

```json
{
  "type": "minecraft:crafting_shapeless",
  "ingredients": [{"item": "minecraft:paper"}, {"item": "minecraft:emerald"}],
  "result": {"id": "skybloom:star", "count": 1, "components": {"skybloom:star": {"shape": "star", "colors": ["green", "white"]}}}
}
```

The loot tables `skybloom:cakes/<rarity>` hold the cakes that are found in chests and can be replaced.

## Java

`dev.skybloom.api.SkybloomApi` has the same methods on both loaders, with each loader's own names for worlds,
positions and items. Call it on the server thread.

| Method | Does |
| --- | --- |
| `burst(world, at, star)` | One star bursts here on the next tick. |
| `burst(world, at, rocket)` | All stages of a rocket burst here, one after the other. |
| `shoot(world, from, star, caliber, height, ticks)` | A shot climbs from here with a glowing tail and bursts. |
| `star(stack)`, `rocket(stack)` | The design in an item, if it has one. |
| `item(star)`, `item(rocket, count)` | Items with a design. |

These fireworks are only seen and heard: nobody is hurt and no entity is made. For a real rocket,
give `item(rocket, 1)` to a vanilla `FireworkRocketEntity`.

`Designs.star` makes a star from the names above, `new Star(...)` from ids. `Star` and `Rocket` cannot be
changed once made, check themselves and throw `IllegalArgumentException` for anything out of range.

Fabric:

```java
Star heart = Designs.star("heart", "red", "pink");
SkybloomApi.burst(serverWorld, new Vec3d(0, 100, 0), heart);
SkybloomApi.shoot(serverWorld, player.getPos(), heart, Caliber.CAKE, 25, 25);
player.giveItemStack(SkybloomApi.item(Rocket.single(2, List.of(heart)), 3));
```

NeoForge:

```java
Star words = Designs.star("letters", List.of("white"), List.of("blue"), "mixed", List.of("trail"), "HELLO");
SkybloomApi.burst(serverLevel, new Vec3(0, 100, 0), words);
```

`Ignition.listen` tells when a cake or mortar is lit, how and by whom. Call it once while your mod starts.

Skybloom is not on a Maven repository. Put its JAR in a folder of your project and compile against it
(`modCompileOnly files("libs/skybloom.jar")` with Loom, `compileOnly files(...)` on NeoForge).
Check that `skybloom` is loaded before you touch any of these classes if your mod also works without it.

## Limits

A server passes on at most 1000 bursts a second for each world, and to each player at most 400
bursts and 128 KiB a second. Everything over that is left out. A client
draws about 12 000 sparks at once whatever it is sent, so more bursts means thinner ones.
