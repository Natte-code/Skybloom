import dev.skybloom.*;
import java.util.*;
import java.util.jar.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

class PackTest {
    static List<String> read(JarFile jar, String name) throws Exception {
        String path = "data/skybloom/function/" + name + ".mcfunction";
        var entry = Objects.requireNonNull(jar.getEntry(path), path);
        try (var in = jar.getInputStream(entry)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
    }

    static void check(JarFile jar, String name, String prefix, int ticks, int count) throws Exception {
        String objective = "sb." + name;
        String tag = "skybloom." + name;
        assert read(jar, "load").contains("scoreboard objectives add " + objective + " dummy");
        assert read(jar, "load").getLast().equals("tag @a remove skybloom.client");
        var launch = read(jar, name);
        assert launch.size() == 3;
        for (String dim : List.of("overworld", "the_nether", "the_end"))
            assert launch.contains("execute if dimension minecraft:" + dim
                + " positioned ~ ~18 ~ summon minecraft:marker run function skybloom:" + prefix + "start");
        assert read(jar, "clear").contains("kill @e[type=minecraft:marker,tag=" + tag + ",distance=0..]");
        var start = read(jar, prefix + "start");
        assert start.get(0).equals("tag @s add " + tag);
        assert start.get(1).equals("scoreboard players set @s " + objective + " 0");
        assert start.get(2).equals("tag @s add skybloom.burst");
        // Modded clients play the blast themselves, late by distance.
        assert start.get(3).startsWith("playsound minecraft:entity.firework_rocket.")
            && start.get(3).contains(" ambient @a[distance=..64,tag=!skybloom.client] ~ ~ ~ 4 ") : start.get(3);
        // One selector per tick for every effect and dimension; each marker is routed by its tag.
        assert read(jar, "tick").equals(List.of(
            "execute as @e[type=minecraft:marker,tag=skybloom.burst] at @s run function skybloom:advance"));
        assert read(jar, "advance").contains(
            "execute if entity @s[tag=" + tag + "] run function skybloom:" + prefix + "step");
        // Markers launched by an older pack get the shared tag on load so they still finish.
        assert read(jar, "load").contains(
            "tag @e[type=minecraft:marker,tag=" + tag + "] add skybloom.burst");
        var step = read(jar, prefix + "step");
        assert step.size() == ticks + 2;
        assert step.getFirst().equals("scoreboard players add @s " + objective + " 1");
        String condition = "execute if score @s " + objective + " matches ";
        for (int t = 1; t <= ticks; t++) {
            String path = prefix + "frame/" + t;
            assert step.get(t).equals(condition + t + " run function skybloom:" + path);
            var frame = read(jar, path);
            assert frame.size() == count : path;
            Set<String> points = new HashSet<>();
            for (int i = 0; i < count; i++) {
                String line = frame.get(i);
                assert line.startsWith("particle minecraft:dust{color:[") : line;
                assert line.endsWith(" 0 0 0 0 1 force @a[distance=..80,tag=!skybloom.client]") : line;
                String[] parts = line.split(" ");
                assert points.add(String.join(" ", parts[2], parts[3], parts[4])) : path;
                for (int j = 2; j <= 4; j++)
                    assert Double.isFinite(Double.parseDouble(parts[j].substring(1)));
                if (name.equals("ring"))
                    assert line.contains(i % 2 == 0 ? "[0.08f,0.42f,1.0f]" : "[1.0f,0.8f,0.1f]");
            }
        }
        assert step.getLast().equals(condition + ticks + ".. run kill @s");
    }

    static String text(JarFile jar, String path) throws Exception {
        var entry = Objects.requireNonNull(jar.getEntry(path), path);
        try (var in = jar.getInputStream(entry)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** Pattern recipes and item names, which only the mod jars carry. */
    static void modResources(JarFile jar) throws Exception {
        Set<String> recipes = new TreeSet<>();
        jar.stream().map(JarEntry::getName)
            .filter(n -> n.startsWith("data/skybloom/recipe/") && !n.endsWith("/"))
            .forEach(recipes::add);
        List<Patterns.Pattern> patterns = new ArrayList<>(Patterns.ALL);
        patterns.addAll(Patterns.OWN);
        assert recipes.size() == patterns.size() + 4 + 3 + 3 : recipes; // the last three are the large mortar, the launch rack and the guide
        for (Patterns.Pattern p : patterns) {
            String recipe = text(jar, "data/skybloom/recipe/" + p.key() + "_pattern.json").strip();
            assert recipe.equals("{\"type\":\"minecraft:crafting_shapeless\",\"category\":\"misc\",\"ingredients\":["
                + "{\"item\":\"minecraft:paper\"},{\"item\":\"minecraft:gunpowder\"},{\"item\":\"" + p.clueItemId()
                + "\"}],\"result\":{\"id\":\"skybloom:" + p.key() + "_pattern\",\"count\":1}}") : recipe;
        }
        for (String kind : List.of("star", "star_fade", "rocket"))
            assert text(jar, "data/skybloom/recipe/" + kind + ".json").strip()
                .equals("{\"type\":\"skybloom:" + kind + "\",\"category\":\"misc\"}") : kind;
        String unlock = text(jar, "data/skybloom/advancement/recipes/patterns.json");
        Set<String> english = lang(jar, "en_us");
        assert jar.stream().filter(e -> e.getName().startsWith("assets/skybloom/lang/") && !e.isDirectory()).count() == 1 : "English only";
        for (Patterns.Pattern p : patterns) {
            assert unlock.contains("\"" + p.itemId() + "\"") : p;
            assert english.contains("item.skybloom." + p.key() + "_pattern") && english.contains("shape.skybloom." + p.key()) : p;
            item(jar, p.key() + "_pattern", p.key() + "_pattern");
        }
        assert text(jar, "assets/skybloom/lang/en_us.json")
            .contains("  \"item.skybloom.double_ring_pattern\": \"Double Ring Pattern\",");
        item(jar, "star", "star", "star_overlay");
        item(jar, "rocket", "rocket");
        table(jar, english);
        cakes(jar, english);
        VillagerTest.pack(jar, english);
        shows(jar, texts(jar, "en_us"));
        assert text(jar, "assets/skybloom/particles/spark.json").contains("[\"minecraft:spark_7\",");
        assert jar.getEntry("assets/skybloom/PatternIcons.java") == null && jar.getEntry("assets/skybloom/preview") == null;
    }

    /** The Pyrotechnic Table: its block files, and texts that exist and fit where the screen puts them. */
    static void table(JarFile jar, Set<String> keys) throws Exception {
        String id = "\"skybloom:pyrotechnic_table\"";
        String recipe = text(jar, "data/skybloom/recipe/pyrotechnic_table.json");
        assert recipe.contains("\"pattern\":[\"PGP\",\"CTC\",\"WWW\"]") && recipe.contains("\"T\":{\"item\":\"minecraft:crafting_table\"}")
            && recipe.contains("\"W\":{\"tag\":\"minecraft:planks\"}") && recipe.contains("\"result\":{\"id\":" + id + ",\"count\":1}") : recipe;
        for (String path : List.of("data/skybloom/advancement/recipes/pyrotechnic_table.json",
                "data/skybloom/loot_table/blocks/pyrotechnic_table.json", "data/minecraft/tags/block/mineable/axe.json"))
            assert text(jar, path).contains(id) : path;
        assert text(jar, "assets/skybloom/blockstates/pyrotechnic_table.json").contains("\"skybloom:block/pyrotechnic_table\"");
        assert text(jar, "assets/skybloom/models/item/pyrotechnic_table.json").contains("\"skybloom:block/pyrotechnic_table\"");
        String model = text(jar, "assets/skybloom/models/block/pyrotechnic_table.json");
        for (String face : List.of("top", "bottom", "front", "side")) {
            assert model.contains("\"skybloom:block/pyrotechnic_table_" + face + "\"") : model;
            texture(jar, "block/pyrotechnic_table_" + face);
        }
        item(jar, "blueprint", "blueprint");
        assert keys.containsAll(List.of("block.skybloom.pyrotechnic_table", "container.skybloom.pyrotechnic_table"));
        screen(texts(jar, "en_us"));
        RackResources.check(jar);
    }

    /** Cakes and the mortar: every file a block needs, names for everything, and tables with all finished shows. */
    static void cakes(JarFile jar, Set<String> keys) throws Exception {
        for (String kind : List.of("cake", "shell"))
            assert text(jar, "data/skybloom/recipe/" + kind + ".json").contains("\"skybloom:" + kind + "\"");
        List<String> blocks = new ArrayList<>(List.of("mortar", "large_mortar"));
        for (String mortar : blocks) for (String file : List.of("recipe/", "advancement/recipes/"))
            assert text(jar, "data/skybloom/" + file + mortar + ".json").contains("\"skybloom:" + mortar + "\"") : mortar;
        for (String mortar : blocks) assert text(jar, "data/minecraft/tags/block/mineable/pickaxe.json").contains("\"skybloom:" + mortar + "\"");
        for (Cake.Size size : Cake.Size.values()) blocks.add(size.id());
        for (String block : blocks) {
            assert keys.contains("block.skybloom." + block);
            String drop = text(jar, "data/skybloom/loot_table/blocks/" + block + ".json");
            assert drop.contains("\"name\":\"skybloom:" + block + "\"") : drop;
            assert block.endsWith("mortar") || drop.contains("\"lit\":\"false\"") && drop.contains("\"skybloom:cake\"") : drop;
            assert text(jar, "assets/skybloom/models/item/" + block + ".json").contains("\"skybloom:block/" + block + "\"");
            var models = java.util.regex.Pattern.compile("\"model\":\"skybloom:(block/[a-z_]+)\"")
                .matcher(text(jar, "assets/skybloom/blockstates/" + block + ".json"));
            int found = 0;
            for (; models.find(); found++) {
                var textures = java.util.regex.Pattern.compile("\"skybloom:(block/[a-z_]+)\"")
                    .matcher(text(jar, "assets/skybloom/models/" + models.group(1) + ".json"));
                while (textures.find()) texture(jar, textures.group(1));
            }
            assert found == (block.endsWith("mortar") ? 2 : 4) : block;
        }
        for (Caliber caliber : Caliber.SHELLS) {
            item(jar, caliber.item, caliber.item);
            assert keys.contains("item.skybloom." + caliber.item) : caliber;
        }
        for (Enum<?>[] parts : List.<Enum<?>[]>of(Cake.Rarity.values(), Cake.Aim.values(), Cake.Finale.values()))
            for (Enum<?> part : parts) assert keys.contains(Cake.key(part)) : part;
        for (CakeThemes.Theme theme : CakeThemes.ALL) {
            assert keys.contains(theme.cake().themeKey()) : theme;
            assert text(jar, "data/skybloom/loot_table/cakes/" + theme.cake().rarity().name().toLowerCase(Locale.ROOT) + ".json")
                .contains(CakeResources.json(theme.cake())) : theme;
        }
    }

    /** Draws the screen in every state and checks each text it asks for. */
    static void screen(Map<String, String> texts) {
        var canvas = new TableView.Canvas() {
            public void fill(int x, int y, int width, int height, int color) {}
            public void ghost(String id, int x, int y) {}
            public void batch(Runnable fills) { fills.run(); }
            public int width(TableView.Line line) { return glyphs(say(texts, line)); }
            public void text(TableView.Line line, int x, int y) {
                int room = line.key().contains(".tab.") ? 56 : line.key().endsWith(".fill") ? 36 : x < 86 ? 76 : 62;
                assert width(line) <= room : say(texts, line) + " is wider than " + room;
            }
            public void wrapped(TableView.Line line, int x, int y, int width) { fits(say(texts, line), width, width == 64 ? 3 : 4); }
        };
        // The drawing screen, at every place the mouse can be.
        for (String drawing : List.of("", Drawing.EXAMPLES.getLast())) {
            DrawingBoard board = new DrawingBoard(drawing);
            board.paint(new TableView.Canvas() {
                public void fill(int x, int y, int w, int h, int color) {
                    assert w > 0 && h > 0 && x >= 0 && y >= 0 && x + w <= DrawingBoard.WIDTH && y + h <= DrawingBoard.HEIGHT : x + " " + y;
                }
                public void text(TableView.Line line, int x, int y) {
                    int room = line.key().endsWith("title") ? 232 : line.key().endsWith("example") ? 56 : 42;
                    assert width(line) <= room : say(texts, line) + " is wider than " + room;
                }
                public void wrapped(TableView.Line line, int x, int y, int width) {}
                public int width(TableView.Line line) { return glyphs(say(texts, line)); }
                public void ghost(String id, int x, int y) {}
                public void batch(Runnable fills) { fills.run(); }
            }, 10, 30, 0);
            for (int x = 0; x < DrawingBoard.WIDTH; x += 3) for (int y = 0; y < DrawingBoard.HEIGHT; y += 3)
                for (TableView.Line line : board.tooltip(x, y)) say(texts, line);
        }
        for (String id : Crafting.MODIFIER_ITEMS.keySet()) {
            assert TableView.modifierTooltip(id).size() >= 2 : id;
            for (TableView.Line line : TableView.modifierTooltip(id)) assert glyphs(say(texts, line)) <= 240 : say(texts, line);
        }
        for (Distribution layout : Distribution.values()) assert texts.containsKey(TableView.key(layout)) && texts.containsKey(TableView.key(layout) + ".hint") : layout;
        for (Table.Problem problem : Table.Problem.values())
            canvas.wrapped(TableView.Line.of(problem.key(), 0), 0, 0, 64);
        Star star = new Star(Shapes.DOUBLE_RING, List.of(14), List.of(3), Distribution.CORE, EnumSet.of(Modifier.TRAIL, Modifier.TWINKLE, Modifier.AMETHYST_CHIME));
        List<Table.Item> none = Collections.nCopies(Table.INPUTS, Table.Item.EMPTY);
        List<Table.Item> plenty = new ArrayList<>(List.of(new Table.Item(Crafting.STAR_ITEM, 64, star, null)));
        for (String id : List.of(Crafting.PAPER, Crafting.GUNPOWDER, "skybloom:double_ring_pattern", "minecraft:red_dye", "minecraft:light_blue_dye"))
            plenty.add(Table.Item.of(id, 64));
        Crafting.MODIFIER_ITEMS.keySet().forEach(id -> plenty.add(Table.Item.of(id, 64)));
        for (Table.Item blueprint : List.of(Table.Item.EMPTY, new Table.Item(Table.BLUEPRINT_ITEM, 1, star, null),
                new Table.Item(Table.BLUEPRINT_ITEM, 1, null, new Rocket(3, List.of(List.of(star)))))) {
            List<Table.Item> table = new ArrayList<>(none);
            table.set(Table.BLUEPRINT, blueprint);
            for (Table.Tab tab : Table.Tab.values()) for (List<Table.Item> player : List.of(List.<Table.Item>of(), plenty)) {
                var state = new TableView.State(table, player, new Table.Settings(tab, Distribution.MIXED, 1));
                TableView.paint(canvas, state, new TablePreview(), 0, 0, 0);
                for (int slot = 0; slot < Table.PLAYER; slot++)
                    for (TableView.Line line : TableView.tooltip(state, slot, 0, 0)) say(texts, line);
                for (int x = 0; x < TableView.WIDTH; x += 3) for (int y = 0; y < TableView.HEIGHT; y += 3)
                    for (TableView.Line line : TableView.tooltip(state, -1, x, y)) say(texts, line);
            }
        }
    }

    /** The show editor in every state, and the shows that come with the mod. */
    static void shows(JarFile jar, Map<String, String> texts) throws Exception {
        for (var show : ShowResources.SHOWS.entrySet()) {
            assert text(jar, "data/skybloom/skybloom_show/" + show.getKey() + ".json").strip().equals(ShowResources.json(show.getValue())) : show.getKey();
            for (ShowPlan plan : List.of(show.getValue(), ShowPlan.EMPTY)) {
                ShowBoard board = new ShowBoard(new ShowMessage(ShowMessage.Kind.OPEN, "x".repeat(ShowNames.MAX_LENGTH), 0, new ShowDraft(plan).all()), () -> Showcase.FINALE);
                for (int x = 0; x < ShowBoard.WIDTH; x += 3) for (int y = 0; y < ShowBoard.HEIGHT; y += 3) {
                    if (y > 140 && x > 52) board.press(x, y, 0, false);
                    board.release();
                    for (TableView.Line line : board.tooltip(x, y)) say(texts, line);
                    if (x % 9 == 0) board.paint(new TableView.Canvas() {
                        public void fill(int fx, int fy, int w, int h, int color) {}
                        public void text(TableView.Line line, int tx, int ty) {
                            int room = line.key().contains(".track.") ? 43 : line.key().contains(".field.") ? 41 : line.key().endsWith(".perform") ? 80
                                : line.key().endsWith(".add") ? 56 : line.key().endsWith(".stop") ? 46 : line.key().endsWith(".copy") || line.key().endsWith(".delete") ? 53
                                : line.key().endsWith("title") ? 235 : tx == 190 ? 114 : ShowBoard.WIDTH - 6 - tx;
                            assert width(line) <= room : say(texts, line) + " is wider than " + room;
                        }
                        public void wrapped(TableView.Line line, int wx, int wy, int width) { fits(say(texts, line), width, 8); }
                        public int width(TableView.Line line) { return glyphs(say(texts, line)); }
                        public void ghost(String id, int gx, int gy) {}
                        public void batch(Runnable fills) { fills.run(); }
                    }, x, y, 0);
                }
            }
        }
    }

    /** The finished text. Vanilla's own names are not ours to check; the end of the key is about as long as the name. */
    static String say(Map<String, String> texts, TableView.Line line) {
        String text = line.key().matches("(item|block)\\.minecraft\\..*") ? line.key().substring(line.key().lastIndexOf('.') + 1) : texts.get(line.key());
        assert text != null : "no text for " + line.key();
        Object[] args = line.args().stream().map(a -> a instanceof TableView.Line l ? say(texts, l) : a).toArray();
        assert text.split("%s", -1).length - 1 == args.length : line.key() + " takes " + args.length;
        return text.formatted(args);
    }

    /** Breaks text at spaces as the game does. */
    static void fits(String text, int width, int most) {
        int lines = 1, at = 0;
        for (String word : text.split(" ")) {
            int w = glyphs(word);
            assert w <= width : word + " is wider than " + width;
            if (at > 0 && at + 4 + w > width) {
                lines++;
                at = w;
            } else {
                at += (at > 0 ? 4 : 0) + w;
            }
        }
        assert lines <= most : text + " takes " + lines + " lines";
    }

    /** Width in the game's font. */
    static int glyphs(String text) {
        int width = 0;
        for (char c : text.toCharArray())
            width += "i!.,:;'|".indexOf(c) >= 0 ? 2 : c == 'l' ? 3 : "tI []".indexOf(c) >= 0 ? 4 : "fk()".indexOf(c) >= 0 ? 5 : 6;
        return width;
    }

    static Map<String, String> texts(JarFile jar, String code) throws Exception {
        Map<String, String> texts = new HashMap<>();
        for (String line : text(jar, "assets/skybloom/lang/" + code + ".json").lines().toList()) {
            String[] parts = line.strip().split("\"", -1);
            if (parts.length == 5) texts.put(parts[1], parts[3]);
        }
        return texts;
    }

    static void texture(JarFile jar, String name) throws Exception {
        try (var in = jar.getInputStream(Objects.requireNonNull(
                jar.getEntry("assets/skybloom/textures/" + name + ".png"), name))) {
            var image = javax.imageio.ImageIO.read(in);
            assert image.getWidth() == 16 && image.getHeight() == 16 : name;
        }
    }

    static Set<String> lang(JarFile jar, String code) throws Exception {
        List<String> lines = text(jar, "assets/skybloom/lang/" + code + ".json").strip().lines().toList();
        assert lines.getFirst().equals("{") && lines.getLast().equals("}") : lines;
        Set<String> keys = new TreeSet<>();
        for (int i = 1; i < lines.size() - 1; i++) {
            String line = lines.get(i).strip();
            assert line.matches("\"[A-Za-z_.]+\": \"[^\"]+\"" + (i < lines.size() - 2 ? "," : "")) : line;
            assert keys.add(line.substring(1, line.indexOf("\":"))) : "duplicate " + line;
        }
        assert keys.size() == 6 + (Patterns.COUNT + Patterns.OWN.size()) * 2 + 2 + Generate.DRAWING.length + 52 + EffectResources.TEXTS.size() + 7 + 2 * AdvancementResources.ALL.size()
            + SettingsResources.TEXTS.length + CakeResources.TEXTS.length + RackResources.TEXTS.length + ShowResources.TEXTS.length + GuideResources.TEXTS.size() + CakeThemes.ALL.size() + VillagerResources.TEXTS.length + dev.skybloom.Noise.values().length : keys;
        String sounds = text(jar, "assets/skybloom/sounds.json");
        for (var noise : dev.skybloom.Noise.values()) assert keys.contains(noise.subtitleKey()) && sounds.contains("\"" + noise.path + "\"") : noise;
        for (var entry : AdvancementResources.ALL) {
            String prefix = "advancements.skybloom." + entry.key();
            assert keys.contains(prefix + ".title") && keys.contains(prefix + ".description") : prefix;
            assert text(jar, "data/skybloom/advancement/" + entry.key() + ".json").contains(prefix);
        }
        for (String[] entry : GuideResources.TEXTS) assert keys.contains(entry[0]) : entry[0];
        for (String file : List.of("advancement", "loot_table", "recipe")) assert text(jar, "data/skybloom/" + file + "/guide.json").contains("guide") : file;
        assert text(jar, "data/skybloom/function/celebrate.mcfunction").contains("minecraft:dust");
        return keys;
    }

    /** An item without its model or texture shows up as a black and purple square. */
    static void item(JarFile jar, String model, String... textures) throws Exception {
        String json = text(jar, "assets/skybloom/models/item/" + model + ".json");
        for (String texture : textures) {
            assert json.contains("\"skybloom:item/" + texture + "\"") : json;
            texture(jar, "item/" + texture);
        }
    }

    /** The standalone data pack must load on a vanilla server: nothing may name Skybloom items. */
    static void vanillaPack(Path pack) throws Exception {
        assert Files.isRegularFile(pack.resolve("pack.mcmeta")) : pack;
        assert !Files.exists(pack.resolve("assets")) : "assets in the data pack";
        try (var files = Files.walk(pack)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String rel = pack.relativize(file).toString().replace('\\', '/');
                assert !rel.contains("/recipe/") && !rel.contains("/recipes/") : rel;
                assert !rel.contains("/lang/") : rel;
                // Function ids such as skybloom:ring/start are fine; item ids in JSON are not.
                String content = Files.readString(file);
                assert !content.contains("\"skybloom:star\"") && !content.contains("\"skybloom:rocket\"")
                    && !content.contains("_pattern\"") && !content.contains("pyrotechnic_table")
                    && !content.contains("skybloom:blueprint") && !content.contains(" skybloom:star ")
                    && !content.contains(" skybloom:rocket ")
                    && !content.contains("_cake") && !content.contains("skybloom:mortar") && !content.contains("large_mortar") && !content.contains("launch_rack") && !content.contains("_shell") : rel;
            }
        }
    }

    /** Usage: {@code PackTest <mod jar> [<generated data pack dir>]}. */
    public static void main(String[] args) throws Exception {
        if (args.length > 1) vanillaPack(Path.of(args[1]));
        try (var jar = new JarFile(args[0])) {
            modResources(jar);
            check(jar, "willow", "", 46, 24);
            check(jar, "ring", "ring/", 32, 32);
            check(jar, "palm", "palm/", 44, 12);
            check(jar, "peony", "peony/", 36, 64);
            assert read(jar, "advance").size() == 4;
        }
    }
}
