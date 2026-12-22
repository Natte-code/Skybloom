import dev.skybloom.Workshop;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/**
 * Builds the pyrotechnician's workshop in the wood and stone of each village and writes it in the
 * game's structure format. The door faces north; a village turns the building towards its street.
 *
 * <p>As in vanilla houses the lowest layer replaces the ground, and the jigsaw block that meets the
 * street stands one layer up, right in front of the door. Blocks left out keep what is there.
 */
class WorkshopTemplates {
    /** Minecraft 1.21. Later versions update the blocks themselves. */
    static final int DATA_VERSION = 3953;
    /** Width and depth with eaves. The walls stand one block in. */
    static final int SIZE = 9;
    private static final int IN = 1, OUT = SIZE - 2, MIDDLE = SIZE / 2;

    /** @param stairs and slab the roof's, or null for a flat roof of {@code wall} */
    private record Style(String floor, String base, String wall, String post, String gable, String stairs, String slab, String door, String window) {}

    private static final Map<String, Style> STYLES = Map.of(
        "plains", new Style("oak_planks", "cobblestone", "white_terracotta", "oak_log[axis=y]", "oak_planks", "oak_stairs", "oak_slab", "oak_door", "glass_pane"),
        "savanna", new Style("acacia_planks", "orange_terracotta", "acacia_planks", "acacia_log[axis=y]", "acacia_planks", "acacia_stairs", "acacia_slab", "acacia_door", "glass_pane"),
        "snowy", new Style("spruce_planks", "diorite", "spruce_planks", "stripped_spruce_log[axis=y]", "spruce_planks", "spruce_stairs", "spruce_slab", "spruce_door", "glass_pane"),
        "taiga", new Style("spruce_planks", "cobblestone", "spruce_planks", "spruce_log[axis=y]", "spruce_planks", "cobblestone_stairs", "cobblestone_slab", "spruce_door", "glass_pane"),
        "desert", new Style("smooth_sandstone", "cut_sandstone", "smooth_sandstone", "cut_sandstone", "smooth_sandstone", null, "smooth_sandstone_slab", "jungle_door", "iron_bars"));

    record Pos(int x, int y, int z) {}

    /** Block states as the game writes them, without {@code minecraft:}, in the order they are placed. */
    static Map<Pos, String> build(String village) {
        Style style = STYLES.get(village);
        Map<Pos, String> blocks = new LinkedHashMap<>();
        for (int x = IN; x <= OUT; x++) for (int z = IN; z <= OUT; z++) {
            boolean edgeX = x == IN || x == OUT, edgeZ = z == IN || z == OUT;
            blocks.put(new Pos(x, 0, z), edgeX || edgeZ ? style.base : style.floor);
            for (int y = 1; y <= 3; y++)
                blocks.put(new Pos(x, y, z), edgeX && edgeZ ? style.post : !edgeX && !edgeZ ? "air" : y == 1 ? style.base : style.wall);
        }
        if (style.stairs == null) flatRoof(style, blocks);
        else gableRoof(style, blocks);

        for (int x : new int[] {2, 6}) blocks.put(new Pos(x, 2, IN), window(style, true));
        blocks.put(new Pos(MIDDLE, 2, OUT), window(style, true));
        for (int x : new int[] {IN, OUT}) for (int z : new int[] {3, 5}) blocks.put(new Pos(x, 2, z), window(style, false));
        for (String half : List.of("lower", "upper"))
            blocks.put(new Pos(MIDDLE, half.equals("lower") ? 1 : 2, IN), style.door + "[facing=south,half=" + half + ",hinge=left,open=false,powered=false]");
        blocks.put(new Pos(MIDDLE, 1, 0), "jigsaw[orientation=north_up]");
        for (int x : new int[] {MIDDLE - 1, MIDDLE + 1}) blocks.put(new Pos(x, 2, 0), "wall_torch[facing=north]");
        blocks.put(new Pos(2, 2, MIDDLE), "wall_torch[facing=east]");
        blocks.put(new Pos(6, 2, MIDDLE), "wall_torch[facing=west]");

        // The table under the back window, the chest beside it and a place to roll paper.
        blocks.put(new Pos(MIDDLE, 1, 6), "skybloom:pyrotechnic_table");
        blocks.put(new Pos(6, 1, 6), "chest[facing=north,type=single,waterlogged=false]");
        blocks.put(new Pos(2, 1, 6), "bookshelf");
        blocks.put(new Pos(2, 2, 6), "bookshelf");
        blocks.put(new Pos(2, 1, 5), "crafting_table");
        for (int x = 3; x <= 5; x++) for (int z = 3; z <= 4; z++) blocks.put(new Pos(x, 1, z), "red_carpet");
        return blocks;
    }

    private static String window(Style style, boolean alongX) {
        return style.window + "[east=" + alongX + ",north=" + !alongX + ",south=" + !alongX + ",waterlogged=false,west=" + alongX + "]";
    }

    /** Two slopes that meet over the middle. */
    private static void gableRoof(Style style, Map<Pos, String> blocks) {
        for (int step = 0; step < MIDDLE; step++) for (int x = 0; x < SIZE; x++) {
            int y = 3 + step;
            blocks.put(new Pos(x, y, step), stairs(style, "south"));
            blocks.put(new Pos(x, y, SIZE - 1 - step), stairs(style, "north"));
            if (step == 0 || x == 0 || x == SIZE - 1) continue;
            for (int z = step + 1; z < SIZE - 1 - step; z++) blocks.put(new Pos(x, y, z), x == IN || x == OUT ? style.gable : "air");
        }
        for (int x = 0; x < SIZE; x++) blocks.put(new Pos(x, 3 + MIDDLE, MIDDLE), style.slab + "[type=bottom,waterlogged=false]");
    }

    private static String stairs(Style style, String facing) {
        return style.stairs + "[facing=" + facing + ",half=bottom,shape=straight,waterlogged=false]";
    }

    /** A roof with a low edge, as desert houses have. */
    private static void flatRoof(Style style, Map<Pos, String> blocks) {
        for (int x = IN; x <= OUT; x++) for (int z = IN; z <= OUT; z++) {
            boolean edgeX = x == IN || x == OUT, edgeZ = z == IN || z == OUT;
            blocks.put(new Pos(x, 4, z), edgeX || edgeZ ? style.base : style.wall);
            if (edgeX && edgeZ) blocks.put(new Pos(x, 5, z), style.wall);
            else if (edgeX || edgeZ) blocks.put(new Pos(x, 5, z), style.slab + "[type=bottom,waterlogged=false]");
        }
    }

    static void write(Path root) throws IOException {
        for (String village : Workshop.VILLAGES) {
            Path file = root.resolve("data/skybloom/structure/" + Workshop.template(village).split(":")[1] + ".nbt");
            Files.createDirectories(file.getParent());
            Files.write(file, encode(build(village)));
        }
    }

    static byte[] encode(Map<Pos, String> blocks) throws IOException {
        // A building without eaves is narrower and fits more places.
        int left = blocks.keySet().stream().mapToInt(Pos::x).min().orElseThrow(), front = blocks.keySet().stream().mapToInt(Pos::z).min().orElseThrow();
        List<String> palette = blocks.values().stream().distinct().toList();
        List<Object> placed = new ArrayList<>();
        int width = 0, height = 0, depth = 0;
        for (var entry : blocks.entrySet()) {
            Pos pos = new Pos(entry.getKey().x - left, entry.getKey().y, entry.getKey().z - front);
            width = Math.max(width, pos.x + 1);
            height = Math.max(height, pos.y + 1);
            depth = Math.max(depth, pos.z + 1);
            // Sorted, so every build writes the same bytes.
            Map<String, Object> block = new TreeMap<>(Map.of("pos", List.of(pos.x, pos.y, pos.z), "state", palette.indexOf(entry.getValue())));
            Map<String, Object> data = data(entry.getValue());
            if (data != null) block.put("nbt", data);
            placed.add(block);
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("DataVersion", DATA_VERSION);
        root.put("size", List.of(width, height, depth));
        root.put("palette", palette.stream().map(WorkshopTemplates::state).toList());
        root.put("blocks", placed);
        root.put("entities", List.of());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
            out.writeByte(10);
            out.writeUTF("");
            write(out, root);
        }
        return bytes.toByteArray();
    }

    private static Map<String, Object> data(String state) {
        if (state.startsWith("chest")) return new TreeMap<>(Map.of("id", "minecraft:chest", "LootTable", Workshop.CHEST));
        // The same as on vanilla houses: it answers the street's own block and leaves nothing behind.
        return !state.startsWith("jigsaw") ? null : new TreeMap<>(Map.of("id", "minecraft:jigsaw", "name", "minecraft:building_entrance",
            "target", "minecraft:building_entrance", "pool", "minecraft:empty", "joint", "aligned", "final_state", "minecraft:structure_void"));
    }

    private static Map<String, Object> state(String text) {
        String[] parts = text.replace("]", "").split("\\[");
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("Name", parts[0].contains(":") ? parts[0] : "minecraft:" + parts[0]);
        if (parts.length > 1) {
            Map<String, Object> properties = new TreeMap<>();
            for (String property : parts[1].split(",")) properties.put(property.split("=")[0], property.split("=")[1]);
            state.put("Properties", properties);
        }
        return state;
    }

    private static int type(Object value) {
        return value instanceof Integer ? 3 : value instanceof String ? 8 : value instanceof List ? 9 : 10;
    }

    /** The few kinds of data a building needs: numbers, texts, lists and maps. */
    private static void write(DataOutputStream out, Object value) throws IOException {
        switch (value) {
            case Integer number -> out.writeInt(number);
            case String text -> out.writeUTF(text);
            case List<?> list -> {
                out.writeByte(list.isEmpty() ? 0 : type(list.getFirst()));
                out.writeInt(list.size());
                for (Object entry : list) write(out, entry);
            }
            case Map<?, ?> map -> {
                for (var entry : map.entrySet()) {
                    out.writeByte(type(entry.getValue()));
                    out.writeUTF((String) entry.getKey());
                    write(out, entry.getValue());
                }
                out.writeByte(0);
            }
            default -> throw new IllegalArgumentException("cannot write " + value);
        }
    }
}
