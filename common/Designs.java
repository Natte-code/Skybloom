package dev.skybloom;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Stars from names, for other mods; see docs/API.md. The names are those of the item components and
 * never change: {@code heart}, {@code light_blue}, {@code layered}, {@code twinkle}.
 */
public final class Designs {
    private Designs() {}

    /** A plain star in these colors. */
    public static Star star(String shape, String... colors) {
        return star(shape, List.of(colors), List.of(), "mixed", List.of(), "");
    }

    /**
     * @param text what a star of letters writes, or the pixels of a drawing; empty for every other shape
     * @throws IllegalArgumentException for a name that does not exist and for anything {@link Star} does not allow
     */
    public static Star star(String shape, List<String> colors, List<String> fades, String distribution,
                            List<String> modifiers, String text) {
        Set<Modifier> set = EnumSet.noneOf(Modifier.class);
        for (String modifier : modifiers) set.add(constant(Modifier.values(), modifier));
        return new Star(shape(shape), dyes(colors), dyes(fades), constant(Distribution.values(), distribution), set, text);
    }

    /** The id of a shape. */
    public static int shape(String name) {
        for (int id = 0; id < Shapes.COUNT; id++) if (Shapes.key(id).equals(name)) return id;
        for (Patterns.Pattern own : Patterns.OWN) if (own.key().equals(name)) return own.id();
        throw new IllegalArgumentException("no Skybloom shape " + name);
    }

    private static List<Integer> dyes(List<String> names) {
        List<Integer> ids = new ArrayList<>();
        for (String name : names) {
            int id = 0;
            while (id < Dyes.COUNT && !Dyes.name(id).equals(name)) id++;
            if (id == Dyes.COUNT) throw new IllegalArgumentException("no dye " + name);
            ids.add(id);
        }
        return ids;
    }

    private static <E extends Enum<E>> E constant(E[] values, String name) {
        for (E value : values) if (value.name().toLowerCase(Locale.ROOT).equals(name)) return value;
        throw new IllegalArgumentException("nothing in Skybloom is called " + name);
    }
}
