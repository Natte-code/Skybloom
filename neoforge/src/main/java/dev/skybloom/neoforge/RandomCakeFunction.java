package dev.skybloom.neoforge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.skybloom.Cake;
import dev.skybloom.CakeLoot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.LootTableLoadEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Turns an item into a random cake, or usually into nothing. {@link CakeLoot} holds the odds. */
final class RandomCakeFunction extends LootItemConditionalFunction {
    private static final Codec<CakeLoot.Source> SOURCE = Codec.STRING.comapFlatMap(text -> {
        for (CakeLoot.Source source : CakeLoot.Source.values()) {
            if (name(source).equals(text)) return DataResult.success(source);
        }
        return DataResult.error(() -> "Unknown Skybloom loot source " + text);
    }, RandomCakeFunction::name);
    static final MapCodec<RandomCakeFunction> CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i)
            .and(SOURCE.fieldOf("source").forGetter(function -> function.source))
            .apply(i, RandomCakeFunction::new));

    private final CakeLoot.Source source;

    private RandomCakeFunction(List<LootItemCondition> conditions, CakeLoot.Source source) {
        super(conditions);
        this.source = source;
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(LootTableLoadEvent.class, event -> CakeLoot.source(event.getName().toString())
                .ifPresent(source -> event.getTable().addPool(LootPool.lootPool().name("skybloom_cake")
                        .setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(SkybloomCakes.CAKES.get(Cake.Size.SMALL.ordinal()))
                                .apply(simpleBuilder(conditions -> new RandomCakeFunction(conditions, source))))
                        .build())));
    }

    @Override
    public LootItemFunctionType<RandomCakeFunction> getType() {
        return SkybloomCakes.RANDOM_CAKE.get();
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        return CakeLoot.roll(source, CakeSettings.current(), context.getRandom()::nextDouble)
                .map(found -> draw(found, context)).orElse(ItemStack.EMPTY);
    }

    @SuppressWarnings("deprecation")
    private static ItemStack draw(CakeLoot.Found found, LootContext context) {
        ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath("skybloom", "cakes/" + name(found.rarity())));
        List<ItemStack> drawn = new ArrayList<>();
        // As vanilla's own nested tables do it: a table that leads back to itself gives nothing, and
        // other mods' loot modifiers run once, for the chest.
        context.getResolver().get(Registries.LOOT_TABLE, key)
                .ifPresent(table -> table.value().getRandomItemsRaw(context, drawn::add));
        for (ItemStack stack : drawn) {
            Cake cake = stack.get(SkybloomCakes.CAKE_DESIGN.get());
            if (cake != null) return SkybloomCakes.cake(found.size(), cake);
        }
        return ItemStack.EMPTY;
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
