package dev.skybloom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** How cakes are stored in items and blocks: {@code {stars:[...],aim:"fan",finale:"grand",rarity:"epic",theme:"love"}}. */
public final class CakeCodecs {
    private static final Codec<String> THEME = Codec.STRING.validate(text ->
        Cake.isTheme(text) ? DataResult.success(text) : DataResult.error(() -> "Bad Skybloom theme " + text));

    public static final Codec<Cake> CAKE = RecordCodecBuilder.create(i -> i.group(
        DesignCodecs.ITEM_STAR.listOf(1, Cake.MAX_STARS).fieldOf("stars").forGetter(Cake::stars),
        DesignCodecs.constant("aim", Cake.Aim.values()).optionalFieldOf("aim", Cake.Aim.UP).forGetter(Cake::aim),
        DesignCodecs.constant("finale", Cake.Finale.values()).optionalFieldOf("finale", Cake.Finale.NONE).forGetter(Cake::finale),
        DesignCodecs.constant("rarity", Cake.Rarity.values()).optionalFieldOf("rarity", Cake.Rarity.COMMON).forGetter(Cake::rarity),
        THEME.optionalFieldOf("theme", "").forGetter(Cake::theme)
    ).apply(i, Cake::new));

    private CakeCodecs() {}
}
