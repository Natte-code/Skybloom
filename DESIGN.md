# Skybloom · Design and release plan

This is the plan the mod was built from. The paragraphs that start with "Implemented" say how far it has come;
README describes what is there now.

## A player's first evening

Keep ordinary rockets and stars craftable as usual. Craft a Pyrotechnic Table
using paper, gunpowder, paper across the top, copper ingot, crafting table,
copper ingot in the middle and three planks underneath. Use dark wood, copper
corners, rolled paper and a side rack with red rockets. Work in a 16px texture grid.

1. Make a reusable Willow pattern with paper and weeping vines. Start with Ring
   (copper) if the Nether is still out of reach.
2. In Stars, insert a pattern, one gunpowder, one to four dyes, up to four fade
   dyes and up to three distinct modifiers. Preview on a dark background for free.
   Show what each slot accepts and why a combination fails. Consume ingredients
   only when taking a valid result. Return the pattern.
3. Try yellow and orange fading to red with diamond trails and glowstone twinkle.
   Compare mixed, alternating, radial, layered, gradient and core distributions.
4. In Rockets, combine paper, one to three gunpowder and vanilla or custom stars.
   Each row fires together. Start with three rows of three stars, ten ticks apart.
   Continue flying between rows. Produce three rockets per batch. Evaluate a
   five-stage upgrade after testing. Cap damage independently of visual complexity.
5. Save the design on paper with ink. A reusable blueprint lists missing items
   and supports paid repeat crafting. Trading a copy shares the design.
   Server validates costs and inventory changes including shift-click and disconnect.

Implemented so far: the table with both tabs, the free preview, all eight
distributions, three stages, blueprints and server-side validation. 26 modifiers
exist, listed in the README. Damage is fixed at that of a vanilla rocket with one star. The five-stage
upgrade is still open.

## Long-term discovery

Aim for 30+ distinct patterns across classic, geometric, organic and moving families.
Start with Willow, Ring and Palm. Add Peony, Brocade, Saturn, Spiral, Crossette,
Helix, Waterfall and split clusters. Test silhouettes at a distance before
expanding the catalog. Combine 16 dyes, fades, five sizes, eight distributions,
ten particle styles, ten flight profiles, eight sound profiles and 25+ modifiers.
Reject duplicates and visually redundant combinations; Shapes32Test measures how
much two silhouettes differ. There are 32 patterns now, of which Bees, Volcano,
Cluster, Echo and Vortex move. Prototype amethyst chimes,
gold glitter, honeycomb persistence and phantom membrane slow fall.

A journal records discoveries. Add copyable patterns to structures and trading.
Try Jellyfish in shipwrecks, Echo in ancient cities and Helix in end cities.
Keep core recipes available without rare loot. No holiday-exclusive progression.

Implemented: the journal, amethyst chimes, gold glitter, honeycomb persistence and phantom membrane slow fall,
patterns in chests and trading, and a guide book with every recipe. Skybloom's sounds play vanilla's recordings
with subtitles of their own, and thirteen shapes sound like what they show.

## Cakes, mortars and villages

Added to the plan on the way. Cakes are boxes that play a small show of their own, in four sizes and several
rarities, crafted or found in chests. Mortars throw shells of 3, 5, 8, 16 and 32 inches; the two largest need a
large mortar. A shell is seen and heard but hurts nobody and leaves no entity.

A Pyrotechnician trades in fireworks at the Pyrotechnic Table and has a workshop in new villages. Ring the bell in
the evening and the village gathers for a show of about a minute, better with the Pyrotechnician's level, every
third day at most.

Implemented: all of it. Left out on purpose: a remote igniter, fireworks that stay on the ground and light cast on
the ground.

## Writing in the sky

Glyphs use A-Z, a-z, digits, punctuation, hearts and other symbols. Let players
draw, erase, mirror and recolor 8, 16 and 32 pixel grids. Reserve 64 for Creative
with density limits. Scatter outward, hold for readability, then dissolve.
Support fixed, audience-facing, billboard and rotating layouts. Sequence words
as bursts, waves or one letter at a time. Consider PNG import later.

Implemented: letters, outlined letters and drawings on 8, 16 and 32 squares. The grid of 64 and PNG import are not.

## Two ways to conduct the same show

Survival tubes take hopper input, face an angle and report fill via comparators.
Racks have nine slots and sequential, simultaneous, random, wave, mirror and
signal-select modes. Trigger once on the rising edge. Define signals 1-9 as
slots and ignore 10-15 initially. Include slow, standard, fast and waterproof
fuses and a multichannel sequencer. Test dispenser compatibility.

Implemented: the launch rack with all six modes, its fuses and angles, and racks that light each other. The
multichannel sequencer is not; the timeline does that.

Creative commands under /skybloom will manage points, presets, launch, explode,
text and show create/add/play/pause/resume/loop/stop. Support RGB, suggestions,
execute, command blocks and datapacks. Store versioned designs and relative
positions with tick offsets. Use the same timeline for graphical editing,
preview, copy and export. Validate permissions, event counts and duration.

Implemented: points, explode, text, shows with every command above, saved per world,
export, import and data packs, and the timeline editor. Presets are not.

## Advancements

One tab with seven tasks, three goals and a challenge, plus a hidden challenge.
All must work in Survival.

| Title | Trigger |
|---|---|
| First Light | Launch a custom rocket |
| The Pyrotechnician | Craft the table |
| True Colors | Four colors in one burst |
| A Little Extra | Three modifiers on one star |
| Weeping Willow | Create a Willow burst |
| Written in the Sky | Write a word in the sky |
| Going Up! | Launch a staged rocket |
| Light the Fuse (goal) | Trigger a redstone launch |
| Grand Finale (goal) | Launch 25 rockets in ten seconds |
| The Whole Village (goal) | Ring a village's bell in the evening where a Pyrotechnician lives |
| Master of the Skies (challenge) | Discover every core pattern |
| A Reason to Celebrate (hidden) | Launch within 12 hours of a celebration |

Hidden reward once per player, 100 XP and a golden burst. Use local time,
21:00 except New Year at midnight. Check adjacent years and daylight changes.
Include March 17, Western Easter, April 30, May 17, June 6, Swedish Midsummer Eve
(Friday June 19-25), June 24, July 1/4/14, August 1, September 16 and November 5.
All regions qualify. On June 6 a blue and yellow rocket adds a blue and yellow
star. No location lookup. In multiplayer treat client time as untrusted and
require a confirmed launch. No gameplay advantage tied to calendar claims.

## Milestones and acceptance

- 0.1 First Light. Verify Willow on both loaders, singleplayer and dedicated.
  Check reload logs, concurrent bursts, particles visible to two players,
  dimension isolation and zero tagged markers after 46 loaded ticks.
- 0.2 Shapes. Move simulation to clients with shared seeds, drag, gravity,
  trails, sound delay, reduced flashes and distance-based particle limits.
- 0.3-0.6 Table, modifiers, flight, journal and discovery. Check dupes,
  dispenser use, crossbows, elytra and blueprint round trips.
- 0.7-0.8 Glyphs and redstone. Test readability and hopper automation.
- 0.9-0.10 Commands and timeline. Verify stop, pause and import across loaders.
- 0.11-0.12 Optional shaders, performance and documented addon API.
  Test vanilla graphics first, then Iris/Sodium and representative shader packs.
- 1.0 Publish tested builds with changelog, screenshots and install notes
  on Modrinth and CurseForge. No automatic release from a push.

Keep content and recipes within Minecraft 1.21. Test 1.21 and 1.21.1 first,
then 1.21.2 and later releases individually. Version adapters may change APIs.
Never advertise an untested loader and game combination as supported.
