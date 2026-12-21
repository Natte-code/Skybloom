package dev.skybloom.fabric;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.skybloom.Cake;
import dev.skybloom.CakeLoot;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.condition.LootCondition;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.function.ConditionalLootFunction;
import net.minecraft.loot.function.LootFunctionType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Replaces the item with a random cake, or with nothing. {@link CakeLoot} decides how rare and big,
 * the loot table {@code skybloom:cakes/<rarity>} what is inside.
 */
final class RandomCakeFunction extends ConditionalLootFunction {
    private static final Codec<CakeLoot.Source> SOURCE = Codec.STRING.comapFlatMap(text -> {
        for (CakeLoot.Source source : CakeLoot.Source.values()) {
            if (name(source).equals(text)) return DataResult.success(source);
        }
        return DataResult.error(() -> "Unknown Skybloom loot source " + text);
    }, RandomCakeFunction::name);

    static final MapCodec<RandomCakeFunction> CODEC = RecordCodecBuilder.mapCodec(i -> addConditionsField(i)
        .and(SOURCE.fieldOf("source").forGetter(function -> function.source)).apply(i, RandomCakeFunction::new));

    private final CakeLoot.Source source;

    private RandomCakeFunction(List<LootCondition> conditions, CakeLoot.Source source) {
        super(conditions);
        this.source = source;
    }

    static ConditionalLootFunction.Builder<?> builder(CakeLoot.Source source) {
        return builder(conditions -> new RandomCakeFunction(conditions, source));
    }

    @Override public LootFunctionType<RandomCakeFunction> getType() {
        return SkybloomCakes.RANDOM_CAKE;
    }

    @Override protected ItemStack process(ItemStack stack, LootContext context) {
        return CakeLoot.roll(source, CakeSettings.current(), context.getRandom()::nextDouble)
            .map(found -> draw(found, context)).orElse(ItemStack.EMPTY);
    }

    /** With the same context, where a table already being drawn from gives nothing, so tables calling each other always end. */
    private static ItemStack draw(CakeLoot.Found found, LootContext context) {
        LootTable table = context.getWorld().getServer().getReloadableRegistries().getLootTable(
            RegistryKey.of(RegistryKeys.LOOT_TABLE, SkybloomItems.id("cakes/" + name(found.rarity()))));
        List<Cake> cakes = new ArrayList<>();
        table.generateUnprocessedLoot(context, drawn -> {
            Cake cake = drawn.get(SkybloomCakes.CAKE);
            if (cake != null) cakes.add(cake);
        });
        return cakes.isEmpty() ? ItemStack.EMPTY : SkybloomCakes.cake(found.size(), cakes.getFirst());
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
