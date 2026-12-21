package dev.skybloom.fabric;

import dev.skybloom.DesignCodecs;
import dev.skybloom.Dyes;
import dev.skybloom.Modifier;
import dev.skybloom.Patterns;
import dev.skybloom.Rocket;
import dev.skybloom.Shapes;
import dev.skybloom.Showcase;
import dev.skybloom.Star;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.block.DispenserBlock;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworksComponent;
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

/** The pattern, star and rocket items and the design data they carry. */
public final class SkybloomItems {
    public static final ComponentType<Star> STAR_DESIGN = Registry.register(Registries.DATA_COMPONENT_TYPE,
        id("star"), ComponentType.<Star>builder().codec(DesignCodecs.STAR).cache().build());
    public static final ComponentType<Rocket> ROCKET_DESIGN = Registry.register(Registries.DATA_COMPONENT_TYPE,
        id("rocket"), ComponentType.<Rocket>builder().codec(DesignCodecs.ROCKET).cache().build());

    public static final SimpleParticleType SPARK = Registry.register(Registries.PARTICLE_TYPE, id("spark"),
        FabricParticleTypes.simple());

    public static final Item STAR = Registry.register(Registries.ITEM, id("star"), new StarItem());
    /** A vanilla rocket item, so dispensers and elytra treat it like any other rocket. */
    public static final Item ROCKET = Registry.register(Registries.ITEM, id("rocket"), new RocketItem());
    public static final List<Item> PATTERNS = patterns();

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
                PATTERNS.forEach(entries::add);
                for (int shape = 0; shape < Shapes.COUNT; shape++) entries.add(star(Showcase.star(shape)));
                for (int shape = 0; shape < Shapes.COUNT; shape++) entries.add(rocket(Showcase.rocket(shape), 1));
                ItemStack finale = rocket(Showcase.FINALE, 1);
                finale.set(DataComponentTypes.ITEM_NAME, Text.translatable("item.skybloom.rocket.finale"));
                entries.add(finale);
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

    private static List<Item> patterns() {
        List<Item> items = new ArrayList<>();
        for (Patterns.Pattern pattern : Patterns.ALL) {
            items.add(Registry.register(Registries.ITEM, id(pattern.key() + "_pattern"), new PatternItem()));
        }
        return List.copyOf(items);
    }

    private static void describe(Star star, String indent, Consumer<Text> lines) {
        lines.accept(Text.literal(indent).append(Text.translatable("shape.skybloom." + Shapes.key(star.shape())))
            .formatted(Formatting.GRAY));
        lines.accept(Text.literal(indent + "  ").append(dyes(star.colors())).formatted(Formatting.GRAY));
        if (!star.fades().isEmpty()) {
            lines.accept(Text.literal(indent + "  ").append(Text.translatable("item.minecraft.firework_star.fade_to"))
                .append(" ").append(dyes(star.fades())).formatted(Formatting.GRAY));
        }
        for (Modifier modifier : star.modifiers()) {
            lines.accept(Text.literal(indent + "  ").append(Text.translatable(modifier == Modifier.TRAIL
                ? "item.minecraft.firework_star.trail" : "item.minecraft.firework_star.flicker")).formatted(Formatting.GRAY));
        }
    }

    private static MutableText dyes(List<Integer> ids) {
        MutableText text = Text.empty();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) text.append(", ");
            text.append(Text.translatable("item.minecraft.firework_star." + Dyes.name(ids.get(i))));
        }
        return text;
    }

    private static final class PatternItem extends Item {
        PatternItem() {
            super(new Item.Settings().maxCount(1));
        }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> lines, TooltipType type) {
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
            if (rocket == null) return;
            boolean staged = rocket.stages().size() > 1;
            for (int stage = 0; stage < rocket.stages().size(); stage++) {
                if (staged) lines.add(Text.translatable("tooltip.skybloom.stage", stage + 1).formatted(Formatting.GRAY));
                for (Star star : rocket.stages().get(stage)) describe(star, staged ? "  " : "", lines::add);
            }
        }
    }
}
