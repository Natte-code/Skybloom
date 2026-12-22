import dev.skybloom.*;
import java.nio.file.*;
import java.util.*;

/** The guide says what the recipes do, and every page fits in the book. */
public final class GuideTest {
    public static void main(String[] args) throws Exception {
        assert GuideResources.TITLE.length() <= 32 && GuideResources.PAGES.size() <= 30 : GuideResources.PAGES.size();
        Set<String> sections = new LinkedHashSet<>();
        for (GuideResources.Page page : GuideResources.PAGES) {
            assert GuideResources.width(page.title(), true) <= GuideResources.WIDTH : page;
            int lines = 2 + page.text().lines().mapToInt(GuideResources::lines).sum();
            assert lines <= GuideResources.LINES : lines + " lines: " + page;
            assert page.text().matches("[\\x20-\\x7e\\n]*") && !page.text().contains("%") && !page.text().contains("\"") : page;
            if (page.key() != null) sections.add(page.section());
        }
        assert sections.size() + 2 <= GuideResources.LINES : "contents take one page: " + sections;

        String patterns = all("patterns"), effects = all("effects"), cakes = all("cakes"), shells = all("shells");
        for (Patterns.Pattern p : Patterns.ALL)
            assert patterns.contains(p.displayName().replace(" Pattern", "") + ": " + GuideResources.name(p.clueItemId()) + "\n") : p;
        for (var spec : ModifierCatalog.entries()) assert effects.contains(spec.label() + ": " + GuideResources.name(spec.ingredient()) + "\n") : spec;
        for (Cake.Size size : Cake.Size.values()) assert cakes.contains(": " + size.shots + " shots\n") : size;

        // What the book says about shells goes through the real recipe.
        assert GuideResources.LIFTS.keySet().equals(Set.copyOf(Caliber.SHELLS));
        for (Caliber caliber : Caliber.SHELLS) {
            List<Crafting.Slot> grid = new ArrayList<>(List.of(Crafting.Slot.of(Crafting.PAPER), Crafting.Slot.of(CakeCrafting.FUSE), Crafting.Slot.star(Showcase.star(3))));
            GuideResources.LIFTS.get(caliber).forEach(item -> grid.add(Crafting.Slot.of(item)));
            var made = CakeCrafting.shell(grid).orElseThrow();
            assert made.caliber() == caliber && made.count() == (caliber.ordinal() >= Caliber.SIXTEEN_INCH.ordinal() ? 1 : 2) : made;
            assert shells.contains(GuideResources.inches(caliber) + " inch: ") : caliber;
        }

        Path root = Files.createTempDirectory("guide");
        try {
            GuideResources.write(root);
            String recipe = Files.readString(root.resolve("data/skybloom/recipe/guide.json")), loot = Files.readString(root.resolve("data/skybloom/loot_table/guide.json"));
            String book = recipe.substring(recipe.indexOf("{\"minecraft:written_book_content\""), recipe.lastIndexOf("}}"));
            assert loot.contains(book) : "crafted and given books are the same";
            for (String[] text : GuideResources.TEXTS) assert book.contains("\\\"" + text[0] + "\\\"") : text[0];
            for (String section : sections) assert book.contains("\\\"value\\\":\\\"" + GuideResources.page(section) + "\\\"") : section;
        } finally {
            try (var files = Files.walk(root)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
        System.out.println("GuideTest passed: " + GuideResources.PAGES.size() + " pages");
    }

    private static String all(String section) {
        StringBuilder text = new StringBuilder();
        for (GuideResources.Page page : GuideResources.PAGES) if (page.section().equals(section)) text.append(page.text()).append('\n');
        return text.toString();
    }
}
