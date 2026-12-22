package dev.skybloom.neoforge;

import dev.skybloom.Cake;
import dev.skybloom.CakeCodecs;
import dev.skybloom.CakeThemes;
import dev.skybloom.Caliber;
import dev.skybloom.Rocket;
import dev.skybloom.Shapes;
import dev.skybloom.Showcase;
import dev.skybloom.Star;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Arrays;
import java.util.List;

/** The four firework cakes, the mortar and its shell. */
public final class SkybloomCakes {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, "skybloom");
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("skybloom");
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("skybloom");
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "skybloom");
    private static final DeferredRegister<LootItemFunctionType<?>> FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, "skybloom");

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Cake>> CAKE_DESIGN =
            COMPONENTS.registerComponentType("cake", builder -> builder.persistent(CakeCodecs.CAKE).cacheEncoding());

    /** In the order of {@link Cake.Size}. */
    static final List<DeferredBlock<CakeBlock>> CAKE_BLOCKS = Arrays.stream(Cake.Size.values())
            .map(size -> BLOCKS.register(size.id(), () -> new CakeBlock(size, BlockBehaviour.Properties.of()
                    .strength(0.5f).sound(SoundType.WOOD).noOcclusion()))).toList();
    static final List<DeferredItem<CakeItem>> CAKES = CAKE_BLOCKS.stream()
            .map(block -> ITEMS.register(block.getId().getPath(), () -> new CakeItem(block.get()))).toList();

    static final DeferredBlock<MortarBlock> MORTAR_BLOCK = BLOCKS.register("mortar", () -> new MortarBlock(false,
            BlockBehaviour.Properties.of().strength(3).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredItem<BlockItem> MORTAR = ITEMS.registerSimpleBlockItem(MORTAR_BLOCK);
    static final DeferredBlock<MortarBlock> LARGE_MORTAR_BLOCK = BLOCKS.register("large_mortar", () -> new MortarBlock(true,
            BlockBehaviour.Properties.of().strength(5).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredItem<BlockItem> LARGE_MORTAR = ITEMS.registerSimpleBlockItem(LARGE_MORTAR_BLOCK);
    /** In the order of {@link Caliber#SHELLS}. Each carries the same data as a rocket. */
    static final List<DeferredItem<ShellItem>> SHELLS = Caliber.SHELLS.stream()
            .map(caliber -> ITEMS.register(caliber.item, () -> new ShellItem(caliber))).toList();

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CakeBlockEntity>> CAKE_ENTITY = ENTITIES.register("cake",
            () -> BlockEntityType.Builder.of(CakeBlockEntity::new, CAKE_BLOCKS.stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MortarBlockEntity>> MORTAR_ENTITY = ENTITIES.register("mortar",
            () -> BlockEntityType.Builder.of(MortarBlockEntity::new, MORTAR_BLOCK.get(), LARGE_MORTAR_BLOCK.get()).build(null));
    static final DeferredHolder<LootItemFunctionType<?>, LootItemFunctionType<RandomCakeFunction>> RANDOM_CAKE =
            FUNCTIONS.register("random_cake", () -> new LootItemFunctionType<>(RandomCakeFunction.CODEC));

    private SkybloomCakes() {}

    static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        ENTITIES.register(modEventBus);
        FUNCTIONS.register(modEventBus);
        // Other mods' pipes follow the same rules as hoppers.
        modEventBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK, MORTAR_ENTITY.get(), SidedInvWrapper::new));
        RandomCakeFunction.register();
        CakeSettings.register();
    }

    public static ItemStack cake(Cake.Size size, Cake design) {
        ItemStack stack = new ItemStack(CAKES.get(size.ordinal()).get());
        stack.set(CAKE_DESIGN.get(), design);
        return stack;
    }

    public static ItemStack shell(Caliber caliber, Rocket design, int count) {
        ItemStack stack = new ItemStack(SHELLS.get(Caliber.SHELLS.indexOf(caliber)).get(), count);
        stack.set(SkybloomItems.ROCKET_DESIGN.get(), design);
        return stack;
    }

    static void show(CreativeModeTab.Output output) {
        for (CakeThemes.Theme theme : CakeThemes.ALL) {
            output.accept(cake(switch (theme.cake().rarity()) {
                case COMMON -> Cake.Size.SMALL;
                case UNCOMMON -> Cake.Size.MEDIUM;
                case RARE -> Cake.Size.LARGE;
                case EPIC, LEGENDARY -> Cake.Size.GRAND;
            }, theme.cake()));
        }
        output.accept(MORTAR);
        output.accept(LARGE_MORTAR);
        for (int shape = 0; shape < Shapes.COUNT; shape++) {
            for (Caliber caliber : Caliber.SHELLS) output.accept(shell(caliber, Rocket.single(Rocket.MAX_FLIGHT, List.of(Showcase.star(shape))), 1));
        }
    }

    private static ChatFormatting color(Cake.Rarity rarity) {
        return switch (rarity) {
            case COMMON -> ChatFormatting.WHITE;
            case UNCOMMON -> ChatFormatting.YELLOW;
            case RARE -> ChatFormatting.AQUA;
            case EPIC -> ChatFormatting.LIGHT_PURPLE;
            case LEGENDARY -> ChatFormatting.GOLD;
        };
    }

    static final class CakeItem extends BlockItem {
        private final Cake.Size size;

        CakeItem(CakeBlock block) {
            super(block, new Item.Properties().stacksTo(16));
            size = block.size;
        }

        @Override
        public Component getName(ItemStack stack) {
            Component plain = super.getName(stack);
            Cake cake = stack.getOrDefault(CAKE_DESIGN.get(), Cake.PLAIN);
            // A data pack can add shows that nobody has translated.
            boolean named = !cake.theme().isEmpty() && Language.getInstance().has(cake.themeKey());
            return (named ? Component.translatable("cake.skybloom.named", Component.translatable(cake.themeKey()), plain) : plain.copy())
                    .withStyle(color(cake.rarity()));
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, context, lines, flag);
            // A box without a design plays the plain one.
            Cake cake = stack.getOrDefault(CAKE_DESIGN.get(), Cake.PLAIN);
            lines.add(Component.translatable(Cake.key(cake.rarity())).withStyle(color(cake.rarity())));
            lines.add(Component.translatable("tooltip.skybloom.cake.shots", size.shots).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(Cake.key(cake.aim())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(Cake.key(cake.finale())).withStyle(ChatFormatting.GRAY));
            for (Star star : cake.stars()) {
                lines.add(SkybloomItems.shape(star).append(": ")
                        .append(SkybloomItems.dyes(star.colors())).withStyle(ChatFormatting.GRAY));
            }
        }
    }

    static final class ShellItem extends Item {
        final Caliber caliber;

        ShellItem(Caliber caliber) {
            super(new Item.Properties());
            this.caliber = caliber;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            Rocket design = stack.get(SkybloomItems.ROCKET_DESIGN.get());
            if (design != null) SkybloomItems.describe(design, lines::add);
        }
    }
}
