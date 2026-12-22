package dev.skybloom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntFunction;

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

    public static final Codec<Star> STAR = RecordCodecBuilder.create(i -> i.group(
        SHAPE.fieldOf("shape").forGetter(Star::shape),
        DYE.listOf(1, Star.MAX_COLORS).fieldOf("colors").forGetter(Star::colors),
        DYE.listOf(0, Star.MAX_FADES).optionalFieldOf("fades", List.of()).forGetter(Star::fades),
        DISTRIBUTION.optionalFieldOf("distribution", Distribution.MIXED).forGetter(Star::distribution),
        MODIFIER.listOf(0, Star.MAX_MODIFIERS).<Set<Modifier>>xmap(Set::copyOf, List::copyOf)
            .optionalFieldOf("modifiers", Set.of()).forGetter(Star::modifiers),
        Codec.STRING.optionalFieldOf("text", "").forGetter(Star::text)
    ).apply(i, Star::lenient));

    public static final Codec<Rocket> ROCKET = RecordCodecBuilder.create(i -> i.group(
        Codec.intRange(Rocket.MIN_FLIGHT, Rocket.MAX_FLIGHT).fieldOf("flight").forGetter(Rocket::flight),
        STAR.listOf(1, Rocket.MAX_STARS_PER_STAGE).listOf(0, Rocket.MAX_STAGES).fieldOf("stages").forGetter(Rocket::stages)
    ).apply(i, Rocket::new));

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

    static <E extends Enum<E>> Codec<E> constant(String kind, E[] values) {
        Function<E, String> name = value -> value.name().toLowerCase(Locale.ROOT);
        return Codec.STRING.comapFlatMap(text -> {
            for (E value : values) {
                if (name.apply(value).equals(text)) return DataResult.success(value);
            }
            return DataResult.error(() -> "Unknown Skybloom " + kind + " " + text);
        }, name);
    }
}
