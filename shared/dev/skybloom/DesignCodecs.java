package dev.skybloom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

/**
 * How stars and rockets are stored in items, on both loaders. Readable names rather than ids, so
 * designs can be written by hand: {@code {shape:"heart",colors:["red","pink"]}}, or
 * {@code {shape:"letters",text:"HI",colors:["red"]}}. Kept apart from
 * {@code common/} because Mojang's serialization library only exists inside the game.
 */
public final class DesignCodecs {
    private static final Codec<Integer> SHAPE = named("shape", Shapes.COUNT + 3, id -> Shapes.key(shape(id)))
        .xmap(DesignCodecs::shape, id -> Shapes.isWord(id) ? id - Shapes.LETTERS + Shapes.COUNT : id);
    private static final Codec<Integer> DYE = named("dye", Dyes.COUNT, Dyes::name);
    private static final Codec<Distribution> DISTRIBUTION = constant("distribution", Distribution.values());
    private static final Codec<Modifier> MODIFIER = constant("modifier", Modifier.values());

    /** Fails for a modifier there is none of, so that whoever reads a whole show can say what is wrong with it. */
    public static final Codec<Star> STAR = star(MODIFIER.listOf(0, Star.MAX_MODIFIERS).xmap(Set::copyOf, List::copyOf));
    /**
     * What items hold: modifiers from a newer version are left out, since the game deletes an item it
     * cannot read. Otherwise the same.
     */
    public static final Codec<Star> ITEM_STAR = star(Codec.STRING.listOf().xmap(DesignCodecs::known,
        modifiers -> modifiers.stream().map(DesignCodecs::name).toList()));

    public static final Codec<Rocket> ROCKET = rocket(STAR), ITEM_ROCKET = rocket(ITEM_STAR);

    private static Set<Modifier> known(List<String> names) {
        return names.stream().flatMap(name -> Arrays.stream(Modifier.values()).filter(m -> name(m).equals(name))).distinct()
            .limit(Star.MAX_MODIFIERS).collect(Collectors.toUnmodifiableSet());
    }

    private static Codec<Star> star(Codec<Set<Modifier>> modifiers) {
        return RecordCodecBuilder.create(i -> i.group(
            SHAPE.fieldOf("shape").forGetter(Star::shape),
            DYE.listOf(1, Star.MAX_COLORS).fieldOf("colors").forGetter(Star::colors),
            DYE.listOf(0, Star.MAX_FADES).optionalFieldOf("fades", List.of()).forGetter(Star::fades),
            DISTRIBUTION.optionalFieldOf("distribution", Distribution.MIXED).forGetter(Star::distribution),
            modifiers.optionalFieldOf("modifiers", Set.of()).forGetter(Star::modifiers),
            Codec.STRING.optionalFieldOf("text", "").forGetter(Star::text)
        ).apply(i, Star::lenient));
    }

    private static Codec<Rocket> rocket(Codec<Star> star) {
        return RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(Rocket.MIN_FLIGHT, Rocket.MAX_FLIGHT).fieldOf("flight").forGetter(Rocket::flight),
            star.listOf(1, Rocket.MAX_STARS_PER_STAGE).listOf(0, Rocket.MAX_STAGES).fieldOf("stages").forGetter(Rocket::stages)
        ).apply(i, Rocket::new));
    }

    /** What is on a drawing pattern. */
    public static final Codec<String> DRAWING = Codec.STRING.validate(text -> Drawing.isDrawing(text)
        ? DataResult.success(text) : DataResult.error(() -> "Not a Skybloom drawing"));

    private DesignCodecs() {}

    /** Words come right after the ordinary shapes here. */
    private static int shape(int index) {
        return index < Shapes.COUNT ? index : index - Shapes.COUNT + Shapes.LETTERS;
    }

    private static Codec<Integer> named(String kind, int count, IntFunction<String> name) {
        return Codec.STRING.comapFlatMap(text -> {
            for (int id = 0; id < count; id++) {
                if (name.apply(id).equals(text)) return DataResult.success(id);
            }
            return DataResult.error(() -> "Unknown Skybloom " + kind + " " + text);
        }, name::apply);
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    static <E extends Enum<E>> Codec<E> constant(String kind, E[] values) {
        return Codec.STRING.comapFlatMap(text -> {
            for (E value : values) {
                if (name(value).equals(text)) return DataResult.success(value);
            }
            return DataResult.error(() -> "Unknown Skybloom " + kind + " " + text);
        }, DesignCodecs::name);
    }
}
