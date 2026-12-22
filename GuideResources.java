import dev.skybloom.*;
import java.nio.file.Path;
import java.util.*;

/**
 * The guide: a vanilla written book with every recipe, so it needs no screen of its own. The lists
 * come from the tables the recipes use. A player gets it with their first gunpowder.
 */
class GuideResources {
    /** What a page of a written book holds, in pixels and lines. */
    static final int WIDTH = 114, LINES = 14;
    static final String TITLE = "Skybloom Guide";
    private static final String NEW_PAGE = "\f";
    private static final String KEY = "guide.skybloom.";

    /** What throws each shell. */
    static final Map<Caliber, List<String>> LIFTS = new EnumMap<>(Map.of(
        Caliber.THREE_INCH, List.of(Crafting.GUNPOWDER),
        Caliber.FIVE_INCH, Collections.nCopies(3, Crafting.GUNPOWDER),
        Caliber.EIGHT_INCH, List.of(CakeCrafting.CHARGE),
        Caliber.SIXTEEN_INCH, Collections.nCopies(3, CakeCrafting.CHARGE),
        Caliber.THIRTY_TWO_INCH, List.of(CakeCrafting.CHARGE, CakeCrafting.CHARGE, CakeCrafting.CHARGE, CakeCrafting.CORE)));

    /** Item ids that say something else than the game does. */
    private static final Map<String, String> NAMES = Map.ofEntries(Map.entry("vine", "vines"), Map.entry("ender_eye", "eye of ender"),
        Map.entry("slime_ball", "slimeball"), Map.entry("dragon_breath", "dragon's breath"), Map.entry("tnt", "TNT"),
        Map.entry("iron_block", "block of iron"));

    /** @param body one paragraph, recipe row or list entry each; split over as many pages as it takes */
    private record Section(String key, String title, List<String> body) {}

    /** @param key translation key of the text, or null for the contents */
    record Page(String key, String section, String title, String text) {}

    private static final List<Section> SECTIONS = sections();
    static final List<Page> PAGES = pages();
    static final List<String[]> TEXTS = texts();

    private static List<Section> sections() {
        List<String> patterns = new ArrayList<>(List.of("Paper, gunpowder and one of these. You keep the pattern.", ""));
        for (Patterns.Pattern p : Patterns.ALL) patterns.add(p.displayName().replace(" Pattern", "") + ": " + name(p.clueItemId()));
        List<String> effects = new ArrayList<>(List.of("Add up to three to a star:", "", "Trail: diamond", "Twinkle: glowstone dust"));
        for (var spec : ModifierCatalog.entries()) effects.add(spec.label() + ": " + name(spec.ingredient()));
        List<String> shells = new ArrayList<>(List.of("Paper, string, 1 to 3 stars and:", ""));
        for (Caliber caliber : Caliber.SHELLS) {
            Map<String, Integer> parts = new LinkedHashMap<>();
            LIFTS.get(caliber).forEach(item -> parts.merge(name(item), 1, Integer::sum));
            StringJoiner lift = new StringJoiner(", ");
            parts.forEach((item, count) -> lift.add(count + " " + item));
            shells.add(caliber.inches() + " inch: " + lift);
        }
        shells.addAll(List.of("", "Makes two, or one of the two largest."));
        List<String> cakes = new ArrayList<>(List.of("String, 1 to 4 stars and a box:", ""));
        CakeCrafting.BOXES.entrySet().stream().sorted(Map.Entry.comparingByValue())
            .forEach(box -> cakes.add(capital(name(box.getKey())) + ": " + box.getValue().shots + " shots"));
        cakes.addAll(List.of("", "Fan: feather", "Zigzag: redstone", "V shape: flint", "Finale: 1-2 blaze powder"));
        return List.of(
            new Section("start", "First Firework", List.of("1. Pattern: paper, gunpowder and a peony.", "2. Star: the pattern, gunpowder and a dye.",
                "3. Rocket: paper, gunpowder and the star.", "", "A crafting table is enough.")),
            new Section("patterns", "Patterns", patterns),
            new Section("stars", "Stars", List.of("A pattern, 1 gunpowder and 1 to 4 dyes.", "", "Effects go in at the same time.", "",
                "To fade into other colors, craft the star with 1 to 4 more dyes.")),
            new Section("effects", "Effects", effects),
            new Section("rockets", "Rockets", List.of("Paper, 1 to 3 gunpowder and 1 to 3 stars. Makes three.", "", "More gunpowder flies higher.", "",
                "For hand, dispenser, crossbow and elytra.")),
            new Section("table", "Pyrotechnic Table", List.of("Paper, gunpowder, paper", "Copper, crafting table, copper", "Three planks", "",
                "See your firework before you craft it, stack stages and save blueprints.")),
            new Section("shells", "Mortar Shells", shells),
            new Section("mortar", "Mortar", List.of("Copper, empty, copper", "Copper, empty, copper", "Iron, smooth stone, iron", "",
                "Takes shells up to 8 inch. Light it with flint and steel or redstone, and step back!",
                NEW_PAGE, "Large mortar, for every shell:", "", "Copper block, empty, copper block", "Copper block, mortar, copper block", "Three iron ingots")),
            new Section("cakes", "Firework Cakes", cakes),
            new Section("rack", "Launch Rack", List.of("Three paper", "Planks, redstone, planks", "Copper, planks, copper", "",
                "Fires nine tubes of rockets by redstone, in the order you choose. Honeycomb keeps it dry.")),
            new Section("words", "Words and Art", List.of("Paper, gunpowder and:", "", "Letters: feather", "Outline: ink sac", "Drawing: painting", "",
                "Name letters in an anvil. Use the drawing to draw. Then craft a star with it.")),
            new Section("more", "And More", List.of("Pyrotechnicians in villages trade in fireworks.", "",
                "Ring the bell there in the evening, and the village will celebrate.", "",
                "With cheats on, /skybloom show plays every shape.", "",
                "Lost this book? Craft a book with gunpowder.")));
    }

    static String name(String item) {
        String id = item.substring(item.indexOf(':') + 1);
        return NAMES.getOrDefault(id, id.replace('_', ' '));
    }

    private static String capital(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static List<Page> pages() {
        List<Page> pages = new ArrayList<>(List.of(new Page(null, "contents", TITLE, "")));
        for (Section section : SECTIONS) {
            List<String> rest = new ArrayList<>(section.body);
            for (char part = 'a'; !rest.isEmpty(); part++) {
                StringJoiner text = new StringJoiner("\n");
                // The title and an empty line come first.
                for (int room = LINES - 2; !rest.isEmpty() && lines(rest.getFirst()) <= room; ) {
                    if (rest.getFirst().equals(NEW_PAGE)) {
                        rest.removeFirst();
                        break;
                    }
                    room -= lines(rest.getFirst());
                    text.add(rest.removeFirst());
                }
                if (text.length() == 0) throw new IllegalStateException("too long for a page: " + rest.getFirst());
                pages.add(new Page(KEY + section.key + "." + part, section.key, section.title, text.toString()));
            }
        }
        return List.copyOf(pages);
    }

    private static List<String[]> texts() {
        List<String[]> texts = new ArrayList<>();
        texts.add(new String[] {KEY + "contents", TITLE});
        for (Section section : SECTIONS) texts.add(new String[] {KEY + section.key, section.title});
        for (Page page : PAGES) if (page.key != null) texts.add(new String[] {page.key, page.text});
        return texts;
    }

    /** Lines this takes in the book, broken between words as the game does. */
    static int lines(String text) {
        int lines = 1, at = 0;
        for (String word : text.split(" ")) {
            int wide = width(word, false);
            if (wide > WIDTH) throw new IllegalStateException("too wide: " + word);
            if (at > 0 && at + 4 + wide > WIDTH) {
                lines++;
                at = 0;
            }
            at += (at > 0 ? 4 : 0) + wide;
        }
        return lines;
    }

    /** Pixels in the game's own font. */
    static int width(String text, boolean bold) {
        int width = 0;
        for (char c : text.toCharArray()) {
            width += switch (c) {
                case 'i', '.', ',', ':', ';', '!', '\'', '|' -> 2;
                case 'l' -> 3;
                case 't', 'I', ' ', '(', ')', '[', ']' -> 4;
                case 'f', 'k', '<', '>' -> 5;
                default -> 6;
            } + (bold ? 1 : 0);
        }
        return width;
    }

    /** First page of a section, counted from 1 as the book does. */
    static int page(String section) {
        for (int i = 0; i < PAGES.size(); i++) if (PAGES.get(i).section.equals(section)) return i + 1;
        throw new IllegalArgumentException(section);
    }

    private static String json(Page page) {
        String title = "{\"translate\":\"" + KEY + page.section + "\",\"bold\":true,\"color\":\"dark_blue\"}";
        if (page.key != null) return "[\"\"," + title + ",\"\\n\\n\",{\"translate\":\"" + page.key + "\"}]";
        StringJoiner links = new StringJoiner(",\"\\n\",");
        for (Section section : SECTIONS)
            links.add("{\"translate\":\"" + KEY + section.key + "\",\"color\":\"dark_aqua\",\"clickEvent\":{\"action\":\"change_page\",\"value\":\"" + page(section.key) + "\"}}");
        return "[\"\"," + title + ",\"\\n\\n\"," + links + "]";
    }

    static void write(Path root) throws Exception {
        StringJoiner pages = new StringJoiner(",");
        for (Page page : PAGES) pages.add("\"" + json(page).replace("\\", "\\\\").replace("\"", "\\\"") + "\"");
        String book = "{\"minecraft:written_book_content\":{\"title\":\"" + TITLE + "\",\"author\":\"Skybloom\",\"pages\":[" + pages + "],\"resolved\":true}}";
        Generate.write(root, "data/skybloom/recipe/guide.json", "{\"type\":\"minecraft:crafting_shapeless\",\"category\":\"misc\",\"ingredients\":["
            + "{\"item\":\"minecraft:book\"},{\"item\":\"" + Crafting.GUNPOWDER + "\"}],\"result\":{\"id\":\"minecraft:written_book\",\"count\":1,\"components\":" + book + "}}");
        Generate.write(root, "data/skybloom/loot_table/guide.json", "{\"type\":\"minecraft:advancement_reward\",\"pools\":[{\"rolls\":1,\"entries\":[{"
            + "\"type\":\"minecraft:item\",\"name\":\"minecraft:written_book\",\"functions\":[{\"function\":\"minecraft:set_components\",\"components\":" + book + "}]}]}]}");
        // Without a display nobody sees it; it only hands out the book, once for each player.
        Generate.write(root, "data/skybloom/advancement/guide.json", "{\"criteria\":{\"has_gunpowder\":{\"trigger\":\"minecraft:inventory_changed\","
            + "\"conditions\":{\"items\":[{\"items\":\"" + Crafting.GUNPOWDER + "\"}]}}},\"requirements\":[[\"has_gunpowder\"]],"
            + "\"rewards\":{\"loot\":[\"skybloom:guide\"],\"recipes\":[\"skybloom:guide\"]}}");
    }

    static void texts(StringJoiner lang) {
        for (String[] text : TEXTS) lang.add("  " + Generate.quote(text[0]) + ": " + Generate.quote(text[1]).replace("\n", "\\n"));
    }
}
