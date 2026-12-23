import dev.skybloom.*;
import dev.skybloom.GuideBook.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** The guide says what the recipes do, everything fits on its pages and nothing lies on top of anything else. */
public final class GuideTest {
    private static final Map<String, String> TEXTS = new HashMap<>();
    private static final Set<String> SEEN = new TreeSet<>();
    private static Path root;
    private static int states;

    private static String say(TableView.Line line) {
        SEEN.add(line.key());
        // The game has no hints of its own.
        assert !line.key().contains("minecraft") || !line.key().endsWith(".hint") : line.key();
        return PackTest.say(TEXTS, line);
    }

    private static int lines(String text) {
        int lines = 1, at = 0;
        for (String word : text.split(" ")) {
            int wide = PackTest.glyphs(word);
            assert wide <= GuideBook.TEXT_WIDTH : word + " is too wide";
            if (at > 0 && at + 4 + wide > GuideBook.TEXT_WIDTH) {
                lines++;
                at = 0;
            }
            at += (at > 0 ? 4 : 0) + wide;
        }
        return lines;
    }

    private static final TableView.Canvas CANVAS = new TableView.Canvas() {
        public void fill(int x, int y, int w, int h, int color) {
            assert w > 0 && h > 0 && x >= 0 && y >= 0 && x + w <= GuideBook.WIDTH && y + h <= GuideBook.HEIGHT : x + " " + y + " " + w + " " + h;
        }
        public void text(TableView.Line line, int x, int y) {
            assert width(line) <= GuideBook.TEXT_WIDTH : say(line) + " is too wide";
        }
        public void wrapped(TableView.Line line, int x, int y, int width) { lines(say(line)); }
        public int width(TableView.Line line) { return PackTest.glyphs(say(line)); }
        public int height(TableView.Line line, int width) { return 9 * lines(say(line)); }
        public void batch(Runnable fills) { fills.run(); }
        public void ghost(String id, int x, int y) { item(id, 1, x, y); }
        public void item(String id, int count, int x, int y) {
            assert count > 0 && (id.startsWith("minecraft:") || id.equals(GuideResources.ITEM) || Files.exists(Path.of("art/models/item", id.substring("skybloom:".length()) + ".json"))) : id;
        }
    };

    private static void look(GuideBook book) {
        states++;
        book.paint(CANVAS, 100, 100, 0);
        List<Part> parts = book.parts();
        for (int i = 0; i < parts.size(); i++) {
            Part a = parts.get(i);
            int left = a.x() < 160 ? 32 : 174;
            assert a.x() >= left && a.x() + a.width() <= left + GuideBook.TEXT_WIDTH && a.y() >= GuideBook.TOP && a.y() + a.height() <= GuideBook.BOTTOM
                : "off the page: " + GuideBook.spread() + " " + a;
            if (a instanceof Text text && !text.middle()) assert 9 * lines(say(text.line())) <= text.height() : a;
            for (Part b : parts.subList(0, i))
                assert a.x() >= b.x() + b.width() || b.x() >= a.x() + a.width() || a.y() >= b.y() + b.height() || b.y() >= a.y() + a.height() : a + " covers " + b;
            for (TableView.Line line : book.tooltip(a.x() + 5, a.y() + 5)) assert PackTest.glyphs(say(line)) <= 240 : line;
            if (a instanceof Slot slot && !slot.items().isEmpty() || a instanceof Choice) assert !book.tooltip(a.x() + 5, a.y() + 5).isEmpty() : a;
            if (a instanceof Arrow) {
                int first = i;
                while (first > 0 && parts.get(first - 1) instanceof Slot) first--;
                recipe(parts.subList(first, i).stream().map(part -> ((Slot) part).items()).toList(), (Slot) parts.get(i + 1));
            }
        }
    }

    /** What the page shows goes through the real recipe. */
    private static void recipe(List<List<String>> grid, Slot result) {
        String made = result.items().getFirst().substring("skybloom:".length());
        List<String> items = grid.stream().filter(slot -> !slot.isEmpty()).map(List::getFirst).toList();
        // A crafting table must have room for it.
        assert items.size() <= 9 : items;
        List<Crafting.Slot> slots = items.stream().map(id -> id.equals(Crafting.STAR_ITEM) ? Crafting.Slot.star(Showcase.star(Shapes.PEONY))
            : id.equals(Patterns.LETTERS.itemId()) ? Crafting.Slot.letters(id, "Hello") : Crafting.Slot.of(id)).toList();
        int count = 1;
        boolean works;
        if (made.equals("star")) {
            works = Crafting.star(slots).isPresent() || Crafting.fade(slots).isPresent();
        } else if (made.equals("rocket")) {
            works = Crafting.rocket(slots).isPresent();
            count = Crafting.ROCKETS_PER_CRAFT;
        } else if (made.endsWith("_shell")) {
            var shell = CakeCrafting.shell(slots).orElseThrow();
            works = shell.caliber().item.equals(made);
            count = shell.count();
        } else if (made.endsWith("_cake")) {
            works = CakeCrafting.cake(slots).orElseThrow().size().id().equals(made);
        } else {
            works = same(grid, made);
        }
        assert works && count == result.count() : made + " from " + items;
    }

    /** Against the recipe's file. */
    private static boolean same(List<List<String>> grid, String made) {
        try {
            String json = Files.readString(root.resolve("data/skybloom/recipe/" + made + ".json"));
            assert json.contains("\"result\":{\"id\":\"skybloom:" + made + "\",\"count\":1}") : json;
            Matcher pattern = Pattern.compile("\"pattern\":\\[\"(...)\",\"(...)\",\"(...)\"]").matcher(json);
            if (!pattern.find()) {
                List<String> wanted = Pattern.compile("\\{\"item\":\"([^\"]+)\"}").matcher(json).results().map(m -> m.group(1)).sorted().toList();
                return wanted.equals(grid.stream().map(List::getFirst).sorted().toList());
            }
            String rows = pattern.group(1) + pattern.group(2) + pattern.group(3);
            for (int i = 0; i < 9; i++) {
                List<String> shown = grid.get(i);
                if (rows.charAt(i) == ' ') {
                    if (!shown.isEmpty()) return false;
                    continue;
                }
                Matcher key = Pattern.compile("\"" + rows.charAt(i) + "\":\\{\"(item|tag)\":\"([^\"]+)\"}").matcher(json);
                assert key.find() : json;
                boolean planks = key.group(1).equals("tag") && key.group(2).equals("minecraft:planks") && shown.size() == 11;
                if (!planks && !shown.equals(List.of(key.group(2)))) return false;
            }
            return true;
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** The choices that are there now, each chosen once. */
    private static void choose(GuideBook book) {
        look(book);
        int count = (int) book.parts().stream().filter(Choice.class::isInstance).count();
        for (int i = 0; i < count; i++) {
            Choice choice = (Choice) book.parts().stream().filter(Choice.class::isInstance).toList().get(i);
            assert book.press(choice.x() + 4, choice.y() + 4) == (choice.chosen() ? Heard.NOTHING : Heard.CLICK) : choice;
            look(book);
            assert ((Choice) book.parts().stream().filter(Choice.class::isInstance).toList().get(i)).chosen() : choice;
            for (int t = 0; t < 45; t++) book.tick();
            look(book);
        }
    }

    public static void main(String[] args) throws Exception {
        root = Files.createTempDirectory("guide");
        try {
            Generate.modResources(root);
            for (String line : Files.readAllLines(root.resolve("assets/skybloom/lang/en_us.json"))) {
                String[] parts = line.strip().split("\"", -1);
                if (parts.length == 5) TEXTS.put(parts[1], parts[3]);
            }
            for (int found : new int[] {-2, 0, 0x00f0f00f, -1}) {
                GuideBook book = new GuideBook();
                if (found != -2) GuideBook.found(found);
                assert PatternJournal.of(found).bits() == found;
                while (book.key(GuideBook.KEY_LEFT) == Heard.PAGE);
                assert GuideBook.spread() == 0;
                for (int spread = 0; spread < GuideBook.SPREADS; spread++) {
                    assert GuideBook.spread() == spread;
                    choose(book);
                    assert book.scroll(-1) == (spread < GuideBook.SPREADS - 1 ? Heard.PAGE : Heard.NOTHING);
                }
                // The tabs and arrows, wherever they are.
                Set<Integer> opened = new TreeSet<>();
                for (int y = 0; y < GuideBook.HEIGHT; y++) {
                    if (book.press(8, y) == Heard.PAGE) opened.add(GuideBook.spread());
                    book.paint(CANVAS, 8, y, 0);
                    for (TableView.Line line : book.tooltip(8, y)) say(line);
                }
                assert opened.size() == 9 : opened;
                book.open(3);
                assert book.press(290, 186) == Heard.PAGE && GuideBook.spread() == 4 && book.press(36, 186) == Heard.PAGE && GuideBook.spread() == 3;
                // It opens where it was.
                assert GuideBook.spread() == 3 && new GuideBook().key(0) == Heard.NOTHING && GuideBook.spread() == 3;
            }
            for (String[] text : GuideResources.TEXTS)
                assert SEEN.contains(text[0]) || text[0].equals("guide.skybloom.open") : "never shown: " + text[0];
            // Crafted, never handed out.
            assert !Files.exists(root.resolve("data/skybloom/loot_table/guide.json")) && !Files.readString(root.resolve("data/skybloom/advancement/guide.json")).contains("loot");
        } finally {
            try (var files = Files.walk(root)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
        System.out.println("GuideTest passed: " + GuideBook.SPREADS * 2 + " pages in " + states + " states");
    }
}
