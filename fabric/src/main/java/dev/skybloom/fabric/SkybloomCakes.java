package dev.skybloom.fabric;

import dev.skybloom.Cake;
import dev.skybloom.CakeCodecs;
import dev.skybloom.CakeLoot;
import dev.skybloom.CakeThemes;
import dev.skybloom.Caliber;
import dev.skybloom.Rocket;
import dev.skybloom.Shapes;
import dev.skybloom.Showcase;
import dev.skybloom.Star;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.component.ComponentType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.function.LootFunctionType;
import net.minecraft.loot.provider.number.ConstantLootNumberProvider;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Language;
import net.minecraft.util.math.Direction;

import java.util.List;

/** Firework cakes, the mortar and its shells: registration, items and where cakes are found. */
public final class SkybloomCakes {
    public static final ComponentType<Cake> CAKE = Registry.register(Registries.DATA_COMPONENT_TYPE,
        SkybloomItems.id("cake"), ComponentType.<Cake>builder().codec(CakeCodecs.CAKE).cache().build());

    /** One block per {@link Cake.Size}, in that order. */
    static final List<CakeBlock> CAKES = java.util.Arrays.stream(Cake.Size.values()).map(size ->
        Registry.register(Registries.BLOCK, SkybloomItems.id(size.id()), new CakeBlock(size,
            AbstractBlock.Settings.create().strength(0.5f).sounds(BlockSoundGroup.WOOD).nonOpaque()))).toList();
    private static final List<Item> CAKE_ITEMS = CAKES.stream().<Item>map(block ->
        Registry.register(Registries.ITEM, SkybloomItems.id(block.size.id()), new CakeItem(block))).toList();

    static final Block MORTAR = Registry.register(Registries.BLOCK, SkybloomItems.id("mortar"),
        new MortarBlock(false, AbstractBlock.Settings.create().strength(3).sounds(BlockSoundGroup.COPPER).nonOpaque()));
    private static final Item MORTAR_ITEM = Registry.register(Registries.ITEM, SkybloomItems.id("mortar"),
        new BlockItem(MORTAR, new Item.Settings()));
    static final Block LARGE_MORTAR = Registry.register(Registries.BLOCK, SkybloomItems.id("large_mortar"),
        new MortarBlock(true, AbstractBlock.Settings.create().strength(5).sounds(BlockSoundGroup.COPPER).nonOpaque()));
    private static final Item LARGE_MORTAR_ITEM = Registry.register(Registries.ITEM, SkybloomItems.id("large_mortar"),
        new BlockItem(LARGE_MORTAR, new Item.Settings()));
    /** In the order of {@link Caliber#SHELLS}. Each carries the same data as a rocket. */
    static final List<ShellItem> SHELLS = Caliber.SHELLS.stream().map(caliber ->
        Registry.register(Registries.ITEM, SkybloomItems.id(caliber.item), new ShellItem(caliber))).toList();

    static final BlockEntityType<CakeBlockEntity> CAKE_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE,
        SkybloomItems.id("cake"), BlockEntityType.Builder.create(CakeBlockEntity::new, CAKES.toArray(Block[]::new)).build(null));
    static final BlockEntityType<MortarBlockEntity> MORTAR_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE,
        SkybloomItems.id("mortar"), BlockEntityType.Builder.create(MortarBlockEntity::new, MORTAR, LARGE_MORTAR).build(null));

    static final LootFunctionType<RandomCakeFunction> RANDOM_CAKE = Registry.register(Registries.LOOT_FUNCTION_TYPE,
        SkybloomItems.id("random_cake"), new LootFunctionType<>(RandomCakeFunction.CODEC));

    private SkybloomCakes() {}

    static void register() {
        PayloadTypeRegistry.playS2C().register(ShellPayload.ID, ShellPayload.CODEC);
        // Other mods' pipes follow the same rules as hoppers, also when they do not say from which side.
        ItemStorage.SIDED.registerForBlockEntity((mortar, side) ->
            InventoryStorage.of(mortar, side == null ? Direction.UP : side), MORTAR_ENTITY);
        ServerLifecycleEvents.SERVER_STARTING.register(server -> CakeSettings.load());
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> CakeSettings.load());
        LootTableEvents.MODIFY.register((key, table, from, registries) ->
            CakeLoot.source(key.getValue().toString()).ifPresent(source -> table.pool(LootPool.builder()
                .rolls(ConstantLootNumberProvider.create(1))
                .with(ItemEntry.builder(CAKE_ITEMS.getFirst()).apply(RandomCakeFunction.builder(source))))));
    }

    public static ItemStack cake(Cake.Size size, Cake design) {
        ItemStack stack = new ItemStack(CAKE_ITEMS.get(size.ordinal()));
        stack.set(CAKE, design);
        return stack;
    }

    public static ItemStack shell(Caliber caliber, Rocket design, int count) {
        ItemStack stack = new ItemStack(SHELLS.get(Caliber.SHELLS.indexOf(caliber)), count);
        stack.set(SkybloomItems.ROCKET_DESIGN, design);
        return stack;
    }

    static void addTo(net.minecraft.item.ItemGroup.Entries entries) {
        for (CakeThemes.Theme theme : CakeThemes.ALL) {
            entries.add(cake(switch (theme.cake().rarity()) {
                case COMMON -> Cake.Size.SMALL;
                case UNCOMMON -> Cake.Size.MEDIUM;
                case RARE -> Cake.Size.LARGE;
                case EPIC, LEGENDARY -> Cake.Size.GRAND;
            }, theme.cake()));
        }
        entries.add(MORTAR_ITEM);
        entries.add(LARGE_MORTAR_ITEM);
        for (int shape = 0; shape < Shapes.COUNT; shape++) {
            for (Caliber caliber : Caliber.SHELLS) entries.add(shell(caliber, Rocket.single(Rocket.MAX_FLIGHT, List.of(Showcase.star(shape))), 1));
        }
    }

    private static Formatting color(Cake.Rarity rarity) {
        return switch (rarity) {
            case COMMON -> Formatting.WHITE;
            case UNCOMMON -> Formatting.YELLOW;
            case RARE -> Formatting.AQUA;
            case EPIC -> Formatting.LIGHT_PURPLE;
            case LEGENDARY -> Formatting.GOLD;
        };
    }

    private static final class CakeItem extends BlockItem {
        private final Cake.Size size;

        CakeItem(CakeBlock block) {
            super(block, new Item.Settings().maxCount(16));
            size = block.size;
        }

        @Override public Text getName(ItemStack stack) {
            Text plain = super.getName(stack);
            // A box without a design plays the plain one.
            Cake cake = stack.getOrDefault(CAKE, Cake.PLAIN);
            // A data pack can add shows that nobody has translated.
            boolean named = !cake.theme().isEmpty() && Language.getInstance().hasTranslation(cake.themeKey());
            return (named ? Text.translatable("cake.skybloom.named", Text.translatable(cake.themeKey()), plain) : plain.copy())
                .formatted(color(cake.rarity()));
        }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> lines, TooltipType type) {
            super.appendTooltip(stack, context, lines, type);
            Cake cake = stack.getOrDefault(CAKE, Cake.PLAIN);
            lines.add(Text.translatable(Cake.key(cake.rarity())).formatted(color(cake.rarity())));
            lines.add(Text.translatable("tooltip.skybloom.cake.shots", size.shots).formatted(Formatting.GRAY));
            lines.add(Text.translatable(Cake.key(cake.aim())).formatted(Formatting.GRAY));
            lines.add(Text.translatable(Cake.key(cake.finale())).formatted(Formatting.GRAY));
            for (Star star : cake.stars()) lines.add(SkybloomItems.brief(star));
        }
    }

    static final class ShellItem extends Item {
        final Caliber caliber;

        ShellItem(Caliber caliber) {
            super(new Item.Settings());
            this.caliber = caliber;
        }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> lines, TooltipType type) {
            Rocket rocket = stack.get(SkybloomItems.ROCKET_DESIGN);
            if (rocket != null) SkybloomItems.describe(rocket, lines::add);
        }
    }
}
