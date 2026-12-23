package dev.skybloom.neoforge;

import dev.skybloom.DesignCodecs;
import dev.skybloom.Distribution;
import dev.skybloom.Drawing;
import dev.skybloom.DrawingEdit;
import dev.skybloom.Dyes;
import dev.skybloom.GuideBook;
import dev.skybloom.Letters;
import dev.skybloom.Modifier;
import dev.skybloom.Patterns;
import dev.skybloom.PatternJournal;
import dev.skybloom.Rocket;
import dev.skybloom.Shapes;
import dev.skybloom.Showcase;
import dev.skybloom.Star;
import dev.skybloom.Table;
import dev.skybloom.TableView;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The Pyrotechnic Table, the pattern, star, rocket and blueprint items and the design data they carry. */
public final class SkybloomItems {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, "skybloom");
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("skybloom");
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("skybloom");
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "skybloom");

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Star>> STAR_DESIGN =
            COMPONENTS.registerComponentType("star", builder -> builder.persistent(DesignCodecs.ITEM_STAR).cacheEncoding());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Rocket>> ROCKET_DESIGN =
            COMPONENTS.registerComponentType("rocket", builder -> builder.persistent(DesignCodecs.ITEM_ROCKET).cacheEncoding());

    /** What the player drew on a drawing pattern. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> DRAWING =
            COMPONENTS.registerComponentType("drawing", builder -> builder.persistent(DesignCodecs.DRAWING).cacheEncoding());

    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, "skybloom");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPARK =
            PARTICLES.register("spark", () -> new SimpleParticleType(false));

    public static final DeferredBlock<TableBlock> TABLE = BLOCKS.register(Table.ID,
            () -> new TableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE)));
    public static final DeferredItem<BlockItem> TABLE_ITEM = ITEMS.registerSimpleBlockItem(TABLE);

    public static final DeferredItem<Item> STAR = ITEMS.register("star", StarItem::new);
    /** A vanilla rocket item, so dispensers, racks and elytra treat it like any other rocket. */
    public static final DeferredItem<Item> ROCKET = ITEMS.register("rocket", RocketItem::new);
    /** Carries the design of a star or a rocket, in the same data as those items. */
    public static final DeferredItem<Item> BLUEPRINT = ITEMS.register("blueprint", BlueprintItem::new);
    public static final List<DeferredItem<Item>> PATTERNS = patterns();

    /** Named in an anvil; not among the patterns to collect. */
    public static final List<DeferredItem<Item>> LETTERS = Patterns.WORDS.stream()
            .map(words -> ITEMS.<Item>register(words.key() + "_pattern", LettersItem::new)).toList();

    public static final DeferredItem<Item> DRAWING_PATTERN = ITEMS.register(Patterns.DRAWING.key() + "_pattern", DrawingItem::new);
    /** Opens the drawing screen; set by the client, since a server has no screens. */
    public static java.util.function.BiConsumer<String, net.minecraft.world.InteractionHand> openDrawing = (drawing, hand) -> {};

    public static final DeferredItem<Item> GUIDE = ITEMS.register(GuideBook.ID, GuideItem::new);
    /** Opens the guide; set by the client. */
    public static Runnable openGuide = () -> {};

    private SkybloomItems() {}

    static void register(IEventBus modEventBus) {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.skybloom"))
                .icon(() -> rocket(Showcase.rocket(Shapes.HEART), 1))
                .displayItems((parameters, output) -> {
                    output.accept(GUIDE);
                    output.accept(TABLE_ITEM);
                    PATTERNS.forEach(output::accept);
                    LETTERS.forEach(output::accept);
                    output.accept(DRAWING_PATTERN);
                    for (int shape = 0; shape < Shapes.COUNT; shape++) output.accept(star(Showcase.star(shape)));
                    for (Patterns.Pattern words : Patterns.OWN) output.accept(star(Showcase.star(words.id())));
                    for (int shape = 0; shape < Shapes.COUNT; shape++) output.accept(rocket(Showcase.rocket(shape), 1));
                    for (Patterns.Pattern words : Patterns.OWN) output.accept(rocket(Showcase.rocket(words.id()), 1));
                    ItemStack finale = rocket(Showcase.FINALE, 1);
                    finale.set(DataComponents.ITEM_NAME, Component.translatable("item.skybloom.rocket.finale"));
                    output.accept(finale);
                    SkybloomCakes.show(output);
                    output.accept(SkybloomRack.ITEM);
                }).build());
        COMPONENTS.register(modEventBus);
        PARTICLES.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        TABS.register(modEventBus);
        modEventBus.addListener(FMLCommonSetupEvent.class,
                event -> event.enqueueWork(() -> DispenserBlock.registerProjectileBehavior(ROCKET.get())));
    }

    public static ItemStack star(Star design) {
        ItemStack stack = new ItemStack(STAR.get());
        stack.set(STAR_DESIGN.get(), design);
        return stack;
    }

    /** The flight time also goes into vanilla's own data, which is what decides how high it flies. */
    public static ItemStack rocket(Rocket design, int count) {
        ItemStack stack = new ItemStack(ROCKET.get(), count);
        stack.set(ROCKET_DESIGN.get(), design);
        stack.set(DataComponents.FIREWORKS, new Fireworks(design.flight(), List.of()));
        return stack;
    }

    /** @param design a {@link Star} or a {@link Rocket} */
    public static ItemStack blueprint(Object design) {
        ItemStack stack = new ItemStack(BLUEPRINT.get());
        if (design instanceof Star star) {
            stack.set(STAR_DESIGN.get(), star);
        } else {
            stack.set(ROCKET_DESIGN.get(), (Rocket) design);
        }
        return stack;
    }

    private static List<DeferredItem<Item>> patterns() {
        List<DeferredItem<Item>> items = new ArrayList<>();
        for (Patterns.Pattern pattern : Patterns.ALL) {
            items.add(ITEMS.register(pattern.key() + "_pattern", PatternItem::new));
        }
        return List.copyOf(items);
    }

    private static void describe(Star star, String indent, Consumer<Component> lines) {
        lines.accept(Component.literal(indent).append(shape(star))
                .withStyle(ChatFormatting.GRAY));
        lines.accept(Component.literal(indent + "  ").append(dyes(star.colors())).withStyle(ChatFormatting.GRAY));
        if (!star.fades().isEmpty()) {
            lines.accept(Component.literal(indent + "  ").append(Component.translatable("item.minecraft.firework_star.fade_to"))
                    .append(" ").append(dyes(star.fades())).withStyle(ChatFormatting.GRAY));
        }
        if (star.colors().size() > 1 && star.distribution() != Distribution.MIXED) {
            lines.accept(Component.literal(indent + "  ").append(Component.translatable(TableView.key(star.distribution())))
                    .withStyle(ChatFormatting.GRAY));
        }
        for (Modifier modifier : star.modifiers()) {
            lines.accept(Component.literal(indent + "  ").append(Component.translatable(modifier.translation()))
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    static void describe(Rocket rocket, Consumer<Component> lines) {
        boolean staged = rocket.stages().size() > 1;
        for (int stage = 0; stage < rocket.stages().size(); stage++) {
            if (staged) lines.accept(Component.translatable("tooltip.skybloom.stage", stage + 1).withStyle(ChatFormatting.GRAY));
            for (Star star : rocket.stages().get(stage)) describe(star, staged ? "  " : "", lines);
        }
    }

    /** The shape, and for letters what they write or for a drawing its size. */
    static MutableComponent shape(Star star) {
        MutableComponent shape = Component.translatable("shape.skybloom." + Shapes.key(star.shape()));
        if (star.shape() == Shapes.DRAWING) return shape.append(" " + Drawing.size(star.text()) + " x " + Drawing.size(star.text()));
        return star.text().isEmpty() ? shape : shape.append(" \"" + star.text() + "\"");
    }

    static boolean isLetters(ItemStack stack) {
        return stack.getItem() instanceof LettersItem;
    }

    /** What the player put on a pattern: the text of a letters pattern or a drawing. Empty for everything else. */
    static String own(ItemStack stack) {
        return stack.is(DRAWING_PATTERN.get()) ? stack.getOrDefault(DRAWING.get(), "") : letters(stack);
    }

    /** Puts the drawing on the pattern in that hand, if there still is one. */
    public static void draw(net.minecraft.world.entity.player.Player player, DrawingEdit edit) {
        ItemStack stack = player.getItemInHand(edit.offHand()
                ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
        if (!stack.is(DRAWING_PATTERN.get())) return;
        if (edit.drawing().isEmpty()) stack.remove(DRAWING.get());
        else stack.set(DRAWING.get(), edit.drawing());
    }

    /** What a letters pattern writes: its name from the anvil. Empty for everything else. */
    static String letters(ItemStack stack) {
        Component name = isLetters(stack) ? stack.get(DataComponents.CUSTOM_NAME) : null;
        return name == null ? "" : Letters.clean(name.getString());
    }

    static MutableComponent dyes(List<Integer> ids) {
        MutableComponent text = Component.empty();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) text.append(", ");
            text.append(Component.translatable("item.minecraft.firework_star." + Dyes.name(ids.get(i))));
        }
        return text;
    }

    private static PatternJournal found(net.minecraft.server.level.ServerPlayer player) {
        var entry = player.server.getAdvancements().get(net.minecraft.resources.ResourceLocation
                .fromNamespaceAndPath("skybloom", PatternJournal.COLLECTION));
        return PatternJournal.read(entry == null ? List.of() : player.getAdvancements().getOrStartProgress(entry).getCompletedCriteria());
    }

    private static final class GuideItem extends Item {
        GuideItem() {
            super(new Item.Properties().stacksTo(1));
        }

        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,
                net.minecraft.world.entity.player.Player user, net.minecraft.world.InteractionHand hand) {
            if (level.isClientSide) {
                openGuide.run();
            } else if (user instanceof net.minecraft.server.level.ServerPlayer player
                    && NetworkRegistry.hasChannel(player.connection, GuidePayload.TYPE.id())) {
                PacketDistributor.sendToPlayer(player, new GuidePayload(found(player).bits()));
            }
            return net.minecraft.world.InteractionResultHolder.success(user.getItemInHand(hand));
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("guide.skybloom.open").withStyle(ChatFormatting.GRAY));
        }
    }

    private static final class PatternItem extends Item {
        @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,
                net.minecraft.world.entity.player.Player user, net.minecraft.world.InteractionHand hand) {
            if (user instanceof net.minecraft.server.level.ServerPlayer player) journal(player, found(player));
            return net.minecraft.world.InteractionResultHolder.success(user.getItemInHand(hand));
        }

        private void journal(net.minecraft.server.level.ServerPlayer player, PatternJournal journal) {
            var page = Component.translatable("journal.skybloom.title", journal.discovered().size(), Patterns.ALL.size(),
                Component.translatable("journal.skybloom." + journal.rank())).withStyle(ChatFormatting.GOLD);
            for (var pattern : Patterns.ALL) {
                boolean known = journal.discovered().contains(pattern.key());
                page.append(Component.literal(pattern.id() % 2 == 0 ? "\n" : "   "))
                    .append(Component.literal(known ? "[+] " : "[-] ").append(Component.translatable("shape.skybloom." + pattern.key()))
                    .withStyle(known ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            }
            player.sendSystemMessage(page);
        }

        PatternItem() {
            super(new Item.Properties().stacksTo(1));
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("journal.skybloom.open").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("tooltip.skybloom.reusable").withStyle(ChatFormatting.GRAY));
        }
    }

    private static final class LettersItem extends Item {
        LettersItem() {
            super(new Item.Properties().stacksTo(1));
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            String text = letters(stack);
            lines.add((text.isEmpty() ? Component.translatable("tooltip.skybloom.letters.name")
                    : Component.translatable("tooltip.skybloom.letters.writes", text)).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("tooltip.skybloom.reusable").withStyle(ChatFormatting.GRAY));
        }
    }

    private static final class DrawingItem extends Item {
        DrawingItem() {
            super(new Item.Properties().stacksTo(1));
        }

        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,
                net.minecraft.world.entity.player.Player user, net.minecraft.world.InteractionHand hand) {
            ItemStack stack = user.getItemInHand(hand);
            if (level.isClientSide) openDrawing.accept(own(stack), hand);
            return net.minecraft.world.InteractionResultHolder.success(stack);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.skybloom.drawing.open").withStyle(ChatFormatting.GOLD));
            int size = Drawing.size(own(stack));
            if (size > 0) lines.add(Component.translatable("drawing.skybloom.size.hint", size, size).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("tooltip.skybloom.reusable").withStyle(ChatFormatting.GRAY));
        }
    }

    private static final class StarItem extends Item {
        StarItem() {
            super(new Item.Properties());
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            Star star = stack.get(STAR_DESIGN.get());
            if (star != null) describe(star, "", lines::add);
        }
    }

    private static final class RocketItem extends FireworkRocketItem {
        RocketItem() {
            super(new Item.Properties().component(DataComponents.FIREWORKS, new Fireworks(1, List.of())));
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, context, lines, flag);
            Rocket rocket = stack.get(ROCKET_DESIGN.get());
            if (rocket != null) describe(rocket, lines::add);
        }
    }

    private static final class BlueprintItem extends Item {
        BlueprintItem() {
            super(new Item.Properties().stacksTo(16));
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            Star star = stack.get(STAR_DESIGN.get());
            Rocket rocket = stack.get(ROCKET_DESIGN.get());
            if (star != null) {
                describe(star, "", lines::add);
            } else if (rocket != null) {
                describe(rocket, lines::add);
            }
        }
    }
}
