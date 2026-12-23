import dev.skybloom.*;
import java.nio.file.Path;
import java.util.*;

/** The guide's texts and files. What is on its pages is in {@link GuideBook}. A player gets it with their first gunpowder. */
class GuideResources {
    static final String ITEM = "skybloom:" + GuideBook.ID;
    static final String[][] TEXTS = {
        {"item.skybloom.guide", "Skybloom Guide"},
        {"guide.skybloom.open", "Use to read"},
        {"guide.skybloom.any.dye", "Any dye"},
        {"guide.skybloom.any.planks", "Any planks"},
        {"guide.skybloom.nothing", "-"},
        {"guide.skybloom.tab.start", "Start"},
        {"guide.skybloom.tab.patterns", "Patterns"},
        {"guide.skybloom.tab.effects", "Effects"},
        {"guide.skybloom.tab.rockets", "Rockets"},
        {"guide.skybloom.tab.shells", "Shells"},
        {"guide.skybloom.tab.cakes", "Cakes"},
        {"guide.skybloom.tab.launching", "Launching"},
        {"guide.skybloom.tab.shows", "Shows"},
        {"guide.skybloom.tab.villages", "Villages"},

        {"guide.skybloom.start", "Your First Rocket"},
        {"guide.skybloom.start.text", "Three steps at any crafting table."},
        {"guide.skybloom.start.pattern", "1. Pattern: the shape"},
        {"guide.skybloom.start.star", "2. Star: the colors"},
        {"guide.skybloom.start.rocket", "3. Rocket: makes three"},
        {"guide.skybloom.start.light", "Use the rocket on the ground and look up!"},
        {"guide.skybloom.start.tabs", "Point at an item to see its name. The tabs show the rest."},
        {"guide.skybloom.start.lost", "Lost this book?"},

        {"guide.skybloom.patterns", "Patterns"},
        {"guide.skybloom.patterns.found", "%s of %s found"},
        {"guide.skybloom.patterns.known", "You have found it"},
        {"guide.skybloom.patterns.unknown", "Not found yet"},
        {"guide.skybloom.patterns.keep", "You keep the pattern when you craft a star."},
        {"guide.skybloom.patterns.trade", "Cartographers may sell it."},
        {"guide.skybloom.patterns.letters", "Name it in an anvil: that is what it writes in the sky."},
        {"guide.skybloom.patterns.drawing", "Use it to draw your own firework. The star needs no dyes."},

        {"guide.skybloom.effects", "Effects"},
        {"guide.skybloom.effects.text", "Add up to three when you craft a star."},

        {"guide.skybloom.stars", "Stars"},
        {"guide.skybloom.stars.text", "Use one to four dyes. Effects go in at the same time."},
        {"guide.skybloom.stars.fade", "Fading colors"},
        {"guide.skybloom.stars.fade.text", "Craft a star with one to four more dyes, and it fades into them."},
        {"guide.skybloom.rockets", "Rockets"},
        {"guide.skybloom.rockets.stars", "One to three stars burst together."},
        {"guide.skybloom.rockets.flight", "One to three gunpowder: more flies higher."},
        {"guide.skybloom.rockets.use", "For hand, dispenser, crossbow and elytra."},
        {"guide.skybloom.table.text", "Shows the burst before you craft it. Nothing is used until you take it."},
        {"guide.skybloom.table.colors", "Also lays out the colors in eight ways, from gradient to swirl."},
        {"guide.skybloom.stages", "Stages"},
        {"guide.skybloom.stages.text", "At the table, up to three rows of stars burst one after another."},
        {"guide.skybloom.blueprints", "Blueprints"},
        {"guide.skybloom.blueprints.text", "Paper and an ink sac save a design. Press Fill to lay it out again."},

        {"guide.skybloom.shells", "Mortar Shells"},
        {"guide.skybloom.shells.text", "Use one to three stars. Pick a size:"},
        {"guide.skybloom.shells.size", "Bursts %s blocks up, %s times as wide as a rocket."},
        {"guide.skybloom.shells.any", "Fits both mortars."},
        {"guide.skybloom.shells.large", "Needs the large mortar."},
        {"guide.skybloom.mortar.text", "Fires shells up to eight inches, again and again."},
        {"guide.skybloom.mortar.use", "Use a shell on it, or let a hopper load it. Then light it with flint and steel or redstone."},
        {"guide.skybloom.mortar.large", "Fires shells of every size."},
        {"guide.skybloom.mortar.safe", "Shells and cakes hurt nobody and break nothing. Still, step back for the best view!"},

        {"guide.skybloom.cakes", "Firework Cakes"},
        {"guide.skybloom.cakes.text", "A whole show in a box. Build one here:"},
        {"guide.skybloom.cakes.box", "Box"},
        {"guide.skybloom.cakes.aim", "Aim"},
        {"guide.skybloom.cakes.finale", "Finale"},
        {"guide.skybloom.cakes.stars", "%s shots. Takes one to four stars."},

        {"guide.skybloom.rack.text", "Load up to nine rockets and give it redstone."},
        {"guide.skybloom.rack.dry", "Use honeycomb on it, and rain cannot put out the fuse."},
        {"guide.skybloom.rack.order", "Firing Order"},

        {"guide.skybloom.shows", "Shows"},
        {"guide.skybloom.shows.text", "Fireworks on a timeline. They need cheats."},
        {"guide.skybloom.shows.all", "/skybloom show"},
        {"guide.skybloom.shows.all.text", "Every shape, in front of you."},
        {"guide.skybloom.shows.play", "/skybloom show play skybloom:winter_sky"},
        {"guide.skybloom.shows.play.text", "A finished show. There are more: press Tab after play."},
        {"guide.skybloom.shows.own", "Make Your Own"},
        {"guide.skybloom.shows.create", "/skybloom show create party"},
        {"guide.skybloom.shows.create.text", "Stand where the audience will be."},
        {"guide.skybloom.shows.edit", "/skybloom show edit party"},
        {"guide.skybloom.shows.edit.text", "Opens the editor, in Creative."},

        {"guide.skybloom.village", "Pyrotechnician"},
        {"guide.skybloom.village.buys", "Works at a Pyrotechnic Table and sells:"},
        {"guide.skybloom.village.level", "From level %s"},
        {"guide.skybloom.village.patterns", "At level 3, patterns too."},
        {"guide.skybloom.treasure", "Patterns in chests"},
        {"guide.skybloom.treasure.helix", "Also in End cities"},
        {"guide.skybloom.treasure.jellyfish", "Also in shipwreck treasure"},
        {"guide.skybloom.treasure.echo", "Also in ancient cities"},
        {"guide.skybloom.treasure.dragon", "Also in stronghold libraries"},
        {"guide.skybloom.treasure.volcano", "Also in Nether fortresses"},
        {"guide.skybloom.treasure.moon", "Also in desert pyramids"},
        {"guide.skybloom.party", "Village Party"},
        {"guide.skybloom.party.text", "Ring the bell in the evening where a pyrotechnician lives, and the village celebrates."},
        {"guide.skybloom.party.rest", "Then it rests for %s days."},
    };

    static void write(Path root) throws Exception {
        Generate.write(root, "data/skybloom/recipe/guide.json", "{\"type\":\"minecraft:crafting_shapeless\",\"category\":\"misc\",\"ingredients\":["
            + "{\"item\":\"minecraft:book\"},{\"item\":\"" + Crafting.GUNPOWDER + "\"}],\"result\":{\"id\":\"" + ITEM + "\",\"count\":1}}");
        Generate.write(root, "data/skybloom/loot_table/guide.json", "{\"type\":\"minecraft:advancement_reward\",\"pools\":[{\"rolls\":1,\"entries\":[{"
            + "\"type\":\"minecraft:item\",\"name\":\"" + ITEM + "\"}]}]}");
        // Without a display nobody sees it; it only hands out the book, once for each player.
        Generate.write(root, "data/skybloom/advancement/guide.json", "{\"criteria\":{\"has_gunpowder\":{\"trigger\":\"minecraft:inventory_changed\","
            + "\"conditions\":{\"items\":[{\"items\":\"" + Crafting.GUNPOWDER + "\"}]}}},\"requirements\":[[\"has_gunpowder\"]],"
            + "\"rewards\":{\"loot\":[\"skybloom:guide\"],\"recipes\":[\"skybloom:guide\"]}}");
        // Vanilla's picture of a book until it has its own.
        Generate.write(root, "assets/skybloom/models/item/guide.json", "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"minecraft:item/written_book\"}}");
    }

    static void texts(StringJoiner lang) {
        for (String[] text : TEXTS) lang.add("  " + Generate.quote(text[0]) + ": " + Generate.quote(text[1]));
    }
}
