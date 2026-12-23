package dev.skybloom.fabric;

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
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.DispenserBlock;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.item.BlockItem;
import net.minecraft.item.FireworkRocketItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The table, pattern, star, rocket and blueprint items and the design data they carry. */
public final class SkybloomItems {
    public static final ComponentType<Star> STAR_DESIGN = Registry.register(Registries.DATA_COMPONENT_TYPE,
        id("star"), ComponentType.<Star>builder().codec(DesignCodecs.ITEM_STAR).cache().build());
    public static final ComponentType<Rocket> ROCKET_DESIGN = Registry.register(Registries.DATA_COMPONENT_TYPE,
        id("rocket"), ComponentType.<Rocket>builder().codec(DesignCodecs.ITEM_ROCKET).cache().build());

    /** What the player drew on a drawing pattern. */
    public static final ComponentType<String> DRAWING = Registry.register(Registries.DATA_COMPONENT_TYPE,
        id("drawing"), ComponentType.<String>builder().codec(DesignCodecs.DRAWING).cache().build());

    public static final SimpleParticleType SPARK = Registry.register(Registries.PARTICLE_TYPE, id("spark"),
        FabricParticleTypes.simple());

    public static final Item STAR = Registry.register(Registries.ITEM, id("star"), new StarItem());
    /** A vanilla rocket item, so dispensers, racks and elytra treat it like any other rocket. */
    public static final Item ROCKET = Registry.register(Registries.ITEM, id("rocket"), new RocketItem());
    public static final List<Item> PATTERNS = patterns();
    /** Holds the same design data as the star or rocket it describes. */
    public static final Item BLUEPRINT = Registry.register(Registries.ITEM, id("blueprint"), new BlueprintItem());

    public static final Block TABLE = Registry.register(Registries.BLOCK, id(Table.ID),
        new TableBlock(AbstractBlock.Settings.copy(Blocks.CRAFTING_TABLE)));
    public static final Item TABLE_ITEM = Registry.register(Registries.ITEM, id(Table.ID),
        new BlockItem(TABLE, new Item.Settings()));

    /** Named in an anvil; not among the patterns to collect. */
    public static final List<Item> LETTERS = Patterns.WORDS.stream()
        .<Item>map(words -> Registry.register(Registries.ITEM, id(words.key() + "_pattern"), new LettersItem())).toList();

    public static final Item DRAWING_PATTERN = Registry.register(Registries.ITEM, id(Patterns.DRAWING.key() + "_pattern"), new DrawingItem());
    /** Opens the drawing screen; set by the client, since a server has no screens. */
    public static java.util.function.BiConsumer<String, net.minecraft.util.Hand> openDrawing = (drawing, hand) -> {};

    public static final Item GUIDE = Registry.register(Registries.ITEM, id(GuideBook.ID), new GuideItem());
    /** Opens the guide; set by the client. */
    public static Runnable openGuide = () -> {};

    private SkybloomItems() {}

    static Identifier id(String path) {
        return Identifier.of("skybloom", path);
    }

    static void register() {
        DispenserBlock.registerProjectileBehavior(ROCKET);
        Registry.register(Registries.ITEM_GROUP, id("main"), FabricItemGroup.builder()
            .displayName(Text.translatable("itemGroup.skybloom"))
            .icon(() -> rocket(Showcase.rocket(Shapes.HEART), 1))
            .entries((context, entries) -> {
                entries.add(GUIDE);
                entries.add(TABLE_ITEM);
                PATTERNS.forEach(entries::add);
                LETTERS.forEach(entries::add);
                entries.add(DRAWING_PATTERN);
                for (int shape = 0; shape < Shapes.COUNT; shape++) entries.add(star(Showcase.star(shape)));
                for (Patterns.Pattern words : Patterns.OWN) entries.add(star(Showcase.star(words.id())));
                for (int shape = 0; shape < Shapes.COUNT; shape++) entries.add(rocket(Showcase.rocket(shape), 1));
                for (Patterns.Pattern words : Patterns.OWN) entries.add(rocket(Showcase.rocket(words.id()), 1));
                ItemStack finale = rocket(Showcase.FINALE, 1);
                finale.set(DataComponentTypes.ITEM_NAME, Text.translatable("item.skybloom.rocket.finale"));
                entries.add(finale);
                SkybloomCakes.addTo(entries);
                entries.add(SkybloomRack.ITEM);
            }).build());
    }

    public static ItemStack star(Star design) {
        ItemStack stack = new ItemStack(STAR);
        stack.set(STAR_DESIGN, design);
        return stack;
    }

    /** The flight time also goes into vanilla's own data, which is what decides how high it flies. */
    public static ItemStack rocket(Rocket design, int count) {
        ItemStack stack = new ItemStack(ROCKET, count);
        stack.set(ROCKET_DESIGN, design);
        stack.set(DataComponentTypes.FIREWORKS, new FireworksComponent(design.flight(), List.of()));
        return stack;
    }

    /** @param design a {@link Star} or a {@link Rocket} */
    public static ItemStack blueprint(Object design) {
        ItemStack stack = new ItemStack(BLUEPRINT);
        if (design instanceof Star star) stack.set(STAR_DESIGN, star);
        else stack.set(ROCKET_DESIGN, (Rocket) design);
        return stack;
    }

    private static List<Item> patterns() {
        List<Item> items = new ArrayList<>();
        for (Patterns.Pattern pattern : Patterns.ALL) {
            items.add(Registry.register(Registries.ITEM, id(pattern.key() + "_pattern"), new PatternItem()));
        }
        return List.copyOf(items);
    }

    private static void describe(Star star, String indent, Consumer<Text> lines) {
        lines.accept(Text.literal(indent).append(shape(star))
            .formatted(Formatting.GRAY));
        lines.accept(Text.literal(indent + "  ").append(dyes(star.colors())).formatted(Formatting.GRAY));
        if (!star.fades().isEmpty()) {
            lines.accept(Text.literal(indent + "  ").append(Text.translatable("item.minecraft.firework_star.fade_to"))
                .append(" ").append(dyes(star.fades())).formatted(Formatting.GRAY));
        }
        if (star.colors().size() > 1 && star.distribution() != Distribution.MIXED) {
            lines.accept(Text.literal(indent + "  ").append(Text.translatable(TableView.key(star.distribution())))
                .formatted(Formatting.GRAY));
        }
        for (Modifier modifier : star.modifiers()) {
            lines.accept(Text.literal(indent + "  ").append(Text.translatable(modifier.translation())).formatted(Formatting.GRAY));
        }
    }

    static void describe(Rocket rocket, Consumer<Text> lines) {
        boolean staged = rocket.stages().size() > 1;
        for (int stage = 0; stage < rocket.stages().size(); stage++) {
            if (staged) lines.accept(Text.translatable("tooltip.skybloom.stage", stage + 1).formatted(Formatting.GRAY));
            for (Star star : rocket.stages().get(stage)) describe(star, staged ? "  " : "", lines);
        }
    }

    /** The shape, and for letters what they write or for a drawing its size. */
    private static MutableText shape(Star star) {
        MutableText shape = Text.translatable("shape.skybloom." + Shapes.key(star.shape()));
        if (star.shape() == Shapes.DRAWING) return shape.append(" " + Drawing.size(star.text()) + " x " + Drawing.size(star.text()));
        return star.text().isEmpty() ? shape : shape.append(" \"" + star.text() + "\"");
    }

    static boolean isLetters(ItemStack stack) {
        return stack.getItem() instanceof LettersItem;
    }

    /** What the player put on a pattern: the text of a letters pattern or a drawing. Empty for everything else. */
    static String own(ItemStack stack) {
        return stack.isOf(DRAWING_PATTERN) ? stack.getOrDefault(DRAWING, "") : letters(stack);
    }

    /** Puts the drawing on the pattern in that hand, if there still is one. */
    public static void draw(net.minecraft.entity.player.PlayerEntity player, DrawingEdit edit) {
        ItemStack stack = player.getStackInHand(edit.offHand() ? net.minecraft.util.Hand.OFF_HAND : net.minecraft.util.Hand.MAIN_HAND);
        if (!stack.isOf(DRAWING_PATTERN)) return;
        if (edit.drawing().isEmpty()) stack.remove(DRAWING);
        else stack.set(DRAWING, edit.drawing());
    }

    /** What a letters pattern writes: its name from the anvil. Empty for everything else. */
    static String letters(ItemStack stack) {
        Text name = isLetters(stack) ? stack.get(DataComponentTypes.CUSTOM_NAME) : null;
        return name == null ? "" : Letters.clean(name.getString());
    }

    /** One line: the shape and its colors. */
    static Text brief(Star star) {
        return shape(star).append(": ").append(dyes(star.colors()))
            .formatted(Formatting.GRAY);
    }

    private static MutableText dyes(List<Integer> ids) {
        MutableText text = Text.empty();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) text.append(", ");
            text.append(Text.translatable("item.minecraft.firework_star." + Dyes.name(ids.get(i))));
        }
        return text;
    }

    private static PatternJournal found(net.minecraft.server.network.ServerPlayerEntity player) {
        var entry = player.getServer().getAdvancementLoader().get(id(PatternJournal.COLLECTION));
        return PatternJournal.read(entry == null ? List.of() : player.getAdvancementTracker().getProgress(entry).getObtainedCriteria());
    }

    private static final class GuideItem extends Item {
        GuideItem() {
            super(new Item.Settings().maxCount(1));
        }

        @Override public net.minecraft.util.TypedActionResult<ItemStack> use(net.minecraft.world.World world,
                net.minecraft.entity.player.PlayerEntity user, net.minecraft.util.Hand hand) {
            if (world.isClient) openGuide.run();
            else if (user instanceof net.minecraft.server.network.ServerPlayerEntity player && ServerPlayNetworking.canSend(player, GuidePayload.ID)) {
                ServerPlayNetworking.send(player, new GuidePayload(found(player).bits()));
            }
            return net.minecraft.util.TypedActionResult.success(user.getStackInHand(hand));
        }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> lines, TooltipType type) {
            lines.add(Text.translatable("guide.skybloom.open").formatted(Formatting.GRAY));
        }
    }

    private static final class PatternItem extends Item {
        @Override public net.minecraft.util.TypedActionResult<ItemStack> use(net.minecraft.world.World world,
                net.minecraft.entity.player.PlayerEntity user, net.minecraft.util.Hand hand) {
            if (user instanceof net.minecraft.server.network.ServerPlayerEntity player) journal(player, found(player));
            return net.minecraft.util.TypedActionResult.success(user.getStackInHand(hand));
        }

        private void journal(net.minecraft.server.network.ServerPlayerEntity player, PatternJournal journal) {
            var page = Text.translatable("journal.skybloom.title", journal.discovered().size(), Patterns.ALL.size(),
                Text.translatable("journal.skybloom." + journal.rank())).formatted(Formatting.GOLD);
            for (var pattern : Patterns.ALL) {
                boolean known = journal.discovered().contains(pattern.key());
                page.append(Text.literal(pattern.id() % 2 == 0 ? "\n" : "   "))
                    .append(Text.literal(known ? "[+] " : "[-] ").append(Text.translatable("shape.skybloom." + pattern.key()))
                    .formatted(known ? Formatting.GREEN : Formatting.GRAY));
            }
            player.sendMessage(page, false);
        }

        PatternItem() {
            super(new Item.Settings().maxCount(1));
        }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> lines, TooltipType type) {
            lines.add(Text.translatable("journal.skybloom.open").formatted(Formatting.GOLD));
            lines.add(Text.translatable("tooltip.skybloom.reusable").formatted(Formatting.GRAY));
        }
    }

    private static final class LettersItem extends Item {
        LettersItem() {
            super(new Item.Settings().maxCount(1));
        }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> lines, TooltipType type) {
            String text = letters(stack);
            lines.add((text.isEmpty() ? Text.translatable("tooltip.skybloom.letters.name")
                : Text.translatable("tooltip.skybloom.letters.writes", text)).formatted(Formatting.GOLD));
            lines.add(Text.translatable("tooltip.skybloom.reusable").formatted(Formatting.GRAY));
        }
    }

    private static final class DrawingItem extends Item {
        DrawingItem() {
            super(new Item.Settings().maxCount(1));
        }

        @Override public net.minecraft.util.TypedActionResult<ItemStack> use(net.minecraft.world.World world,
                net.minecraft.entity.player.PlayerEntity user, net.minecraft.util.Hand hand) {
            ItemStack stack = user.getStackInHand(hand);
            if (world.isClient) openDrawing.accept(own(stack), hand);
            return net.minecraft.util.TypedActionResult.success(stack);
        }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> lines, TooltipType type) {
            lines.add(Text.translatable("tooltip.skybloom.drawing.open").formatted(Formatting.GOLD));
            int size = Drawing.size(own(stack));
            if (size > 0) lines.add(Text.translatable("drawing.skybloom.size.hint", size, size).formatted(Formatting.GRAY));
            lines.add(Text.translatable("tooltip.skybloom.reusable").formatted(Formatting.GRAY));
        }
    }

    private static final class StarItem extends Item {
        StarItem() {
            super(new Item.Settings());
        }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> lines, TooltipType type) {
            Star star = stack.get(STAR_DESIGN);
            if (star != null) describe(star, "", lines::add);
        }
    }

    private static final class RocketItem extends FireworkRocketItem {
        RocketItem() {
            super(new Item.Settings().component(DataComponentTypes.FIREWORKS, new FireworksComponent(1, List.of())));
        }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> lines, TooltipType type) {
            super.appendTooltip(stack, context, lines, type);
            Rocket rocket = stack.get(ROCKET_DESIGN);
            if (rocket != null) describe(rocket, lines::add);
        }
    }

    private static final class BlueprintItem extends Item {
        BlueprintItem() {
            super(new Item.Settings().maxCount(16));
        }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> lines, TooltipType type) {
            Star star = stack.get(STAR_DESIGN);
            Rocket rocket = stack.get(ROCKET_DESIGN);
            if (star != null) describe(star, "", lines::add);
            else if (rocket != null) describe(rocket, lines::add);
        }
    }
}
