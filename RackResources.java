import dev.skybloom.*;
import java.nio.file.Path;
import java.util.*;
import java.util.jar.JarFile;

/** Files for the Launch Rack, and what PackTest checks about them. Only the mod jars carry them. */
class RackResources {
    static final String ID = "skybloom:" + Rack.ID;
    static final String[][] TEXTS = {
        {"block.skybloom.launch_rack", "Launch Rack"},
        {"rack.skybloom.fuse", "Fuse"},
        {"rack.skybloom.angle", "Angle"},
        {"rack.skybloom.waterproof", "Waterproof fuse"},
        {"rack.skybloom.not_waterproof", "Rain stops it: use honeycomb"},
        {"rack.skybloom.tube", "Tube %s"},
        {"rack.skybloom.tube.hint", "Any firework rocket"},
        {"rack.skybloom.mode.sequential", "Sequential"},
        {"rack.skybloom.mode.sequential.hint", "One tube after another"},
        {"rack.skybloom.mode.simultaneous", "Simultaneous"},
        {"rack.skybloom.mode.simultaneous.hint", "All tubes at once"},
        {"rack.skybloom.mode.random", "Random"},
        {"rack.skybloom.mode.random.hint", "One tube at a time in a new order"},
        {"rack.skybloom.mode.wave", "Wave"},
        {"rack.skybloom.mode.wave.hint", "Three at a time, from left to right"},
        {"rack.skybloom.mode.mirror", "Mirror"},
        {"rack.skybloom.mode.mirror.hint", "Opposite pairs, from the middle outwards"},
        {"rack.skybloom.mode.signal", "Signal strength"},
        {"rack.skybloom.mode.signal.hint", "Signal 1 to 9 fires that tube, 10 to 15 none"},
        {"rack.skybloom.fuse.slow", "Slow"},
        {"rack.skybloom.fuse.slow.hint", "One second between shots"},
        {"rack.skybloom.fuse.standard", "Standard"},
        {"rack.skybloom.fuse.standard.hint", "Half a second between shots"},
        {"rack.skybloom.fuse.fast", "Fast"},
        {"rack.skybloom.fuse.fast.hint", "Five shots a second"},
        {"rack.skybloom.angle.straight", "Straight up"},
        {"rack.skybloom.angle.straight.hint", "As a rocket fired by hand"},
        {"rack.skybloom.angle.slight", "Slight"},
        {"rack.skybloom.angle.slight.hint", "Leans a little towards the arrow"},
        {"rack.skybloom.angle.wide", "Wide"},
        {"rack.skybloom.angle.wide.hint", "Leans far towards the arrow"},
    };

    static void write(Path root) throws Exception {
        Generate.write(root, "data/skybloom/recipe/launch_rack.json",
            "{\"type\":\"minecraft:crafting_shaped\",\"category\":\"redstone\",\"pattern\":[\"PPP\",\"WRW\",\"CWC\"],\"key\":{"
                + "\"P\":{\"item\":\"minecraft:paper\"},\"W\":{\"tag\":\"minecraft:planks\"},\"R\":{\"item\":\"minecraft:redstone\"},"
                + "\"C\":{\"item\":\"minecraft:copper_ingot\"}},\"result\":{\"id\":\"" + ID + "\",\"count\":1}}");
        Generate.write(root, "data/skybloom/advancement/recipes/launch_rack.json",
            "{\"parent\":\"minecraft:recipes/root\",\"criteria\":{\"has_gunpowder\":{\"trigger\":"
                + "\"minecraft:inventory_changed\",\"conditions\":{\"items\":[{\"items\":\"minecraft:gunpowder\"}]}}},"
                + "\"requirements\":[[\"has_gunpowder\"]],\"rewards\":{\"recipes\":[\"" + ID + "\"]}}");
        // The name stays, and a waterproof rack gives its honeycomb back.
        Generate.write(root, "data/skybloom/loot_table/blocks/launch_rack.json", "{\"type\":\"minecraft:block\",\"pools\":["
            + pool(ID, ",\"functions\":[{\"function\":\"minecraft:copy_components\",\"source\":\"block_entity\",\"include\":[\"minecraft:custom_name\"]}]", "") + ","
            + pool("minecraft:honeycomb", "", ",{\"condition\":\"minecraft:block_state_property\",\"block\":\"" + ID + "\",\"properties\":{\"waterproof\":\"true\"}}") + "]}");
        StringJoiner variants = new StringJoiner(",");
        for (String[] turn : new String[][] {{"north", "0"}, {"east", "90"}, {"south", "180"}, {"west", "270"}})
            for (boolean loaded : new boolean[] {false, true})
                variants.add("\"facing=" + turn[0] + ",loaded=" + loaded + "\":{\"model\":\"skybloom:block/launch_rack" + (loaded ? "_loaded" : "") + "\",\"y\":" + turn[1] + "}");
        Generate.write(root, "assets/skybloom/blockstates/launch_rack.json", "{\"variants\":{" + variants + "}}");
    }

    private static String pool(String item, String functions, String condition) {
        return "{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"" + item + "\"" + functions
            + "}],\"conditions\":[{\"condition\":\"minecraft:survives_explosion\"}" + condition + "]}";
    }

    static void texts(StringJoiner lang) {
        for (String[] text : TEXTS) lang.add("  " + Generate.quote(text[0]) + ": " + Generate.quote(text[1]));
    }

    /** Every file the block needs, and a text that fits for everything on its screen. */
    static void check(JarFile jar) throws Exception {
        for (String file : List.of("recipe/", "advancement/recipes/", "loot_table/blocks/"))
            assert PackTest.text(jar, "data/skybloom/" + file + "launch_rack.json").contains("\"" + ID + "\"") : file;
        assert PackTest.text(jar, "data/skybloom/loot_table/blocks/launch_rack.json").contains("minecraft:custom_name");
        String axe = PackTest.text(jar, "data/minecraft/tags/block/mineable/axe.json");
        assert axe.contains("\"" + ID + "\"") && axe.contains("\"skybloom:pyrotechnic_table\"") : axe;
        assert jar.getEntry("skybloom.mixins.json") != null : "crossbows and elytra need the mixins";
        assert PackTest.text(jar, "assets/skybloom/models/item/launch_rack.json").contains("\"skybloom:block/launch_rack\"");
        String states = PackTest.text(jar, "assets/skybloom/blockstates/launch_rack.json");
        for (String model : List.of("launch_rack", "launch_rack_loaded")) {
            assert states.split("\"skybloom:block/" + model + "\"", -1).length == 5 : model;
            var textures = java.util.regex.Pattern.compile("\"skybloom:(block/[a-z_]+)\"").matcher(PackTest.text(jar, "assets/skybloom/models/block/" + model + ".json"));
            while (textures.find()) PackTest.texture(jar, textures.group(1));
        }

        Map<String, String> texts = PackTest.texts(jar, "en_us");
        Set<String> used = new HashSet<>(List.of("block.skybloom.launch_rack"));
        var canvas = new TableView.Canvas() {
            public void fill(int x, int y, int w, int h, int color) {
                assert w > 0 && h > 0 && x >= 0 && y >= 0 && x + w <= RackView.WIDTH && y + h <= RackView.HEIGHT : x + " " + y;
            }
            public void text(TableView.Line line, int x, int y) {
                used.add(line.key());
                // The words "Fuse" and "Angle" stand to the left of their buttons.
                int room = line.key().matches("rack.skybloom.(fuse|angle)") ? 38 : RackView.WIDTH - 7 - x;
                assert width(line) <= room : PackTest.say(texts, line) + " is wider than " + room;
            }
            public void wrapped(TableView.Line line, int x, int y, int width) { throw new AssertionError(); }
            public int width(TableView.Line line) { return PackTest.glyphs(PackTest.say(texts, line)); }
            public void ghost(String id, int x, int y) { throw new AssertionError(); }
            public void batch(Runnable fills) { fills.run(); }
        };
        for (int data = 0; data < 256; data++) RackView.paint(canvas, RackView.State.unpack(data), data % RackView.WIDTH, 40);
        for (int slot = -1; slot < Rack.TUBES; slot++) for (int x = 0; x < RackView.WIDTH; x += 3) for (int y = 0; y < RackView.HEIGHT; y += 3)
            for (TableView.Line line : RackView.tooltip(slot, x, y)) {
                used.add(line.key());
                assert canvas.width(line) < 280 : line.key();
            }
        for (String[] text : TEXTS) assert used.contains(text[0]) : text[0] + " is never shown";
    }
}
