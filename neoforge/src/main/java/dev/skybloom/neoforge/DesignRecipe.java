package dev.skybloom.neoforge;

import dev.skybloom.CakeCrafting;
import dev.skybloom.Crafting;
import dev.skybloom.Star;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The recipes whose result depends on the grid. {@link Crafting} and {@link CakeCrafting} hold the rules. */
public final class DesignRecipe extends CustomRecipe {
    enum Kind {
        STAR, STAR_FADE, ROCKET, CAKE, SHELL;

        final RecipeSerializer<DesignRecipe> serializer =
                new SimpleCraftingRecipeSerializer<>(category -> new DesignRecipe(category, this));
    }

    private final Kind kind;

    private DesignRecipe(CraftingBookCategory category, Kind kind) {
        super(category);
        this.kind = kind;
    }

    static void register(IEventBus modEventBus) {
        DeferredRegister<RecipeSerializer<?>> serializers = DeferredRegister.create(Registries.RECIPE_SERIALIZER, "skybloom");
        for (Kind kind : Kind.values()) {
            serializers.register(kind.name().toLowerCase(Locale.ROOT), () -> kind.serializer);
        }
        serializers.register(modEventBus);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !result(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider lookup) {
        return result(input);
    }

    private ItemStack result(CraftingInput input) {
        List<Crafting.Slot> grid = grid(input);
        return switch (kind) {
            case STAR -> Crafting.star(grid).map(SkybloomItems::star).orElse(ItemStack.EMPTY);
            case STAR_FADE -> Crafting.fade(grid).map(SkybloomItems::star).orElse(ItemStack.EMPTY);
            case ROCKET -> Crafting.rocket(grid)
                    .map(rocket -> SkybloomItems.rocket(rocket, Crafting.ROCKETS_PER_CRAFT)).orElse(ItemStack.EMPTY);
            case CAKE -> CakeCrafting.cake(grid).map(made -> SkybloomCakes.cake(made.size(), made.cake())).orElse(ItemStack.EMPTY);
            case SHELL -> CakeCrafting.shell(grid)
                    .map(made -> SkybloomCakes.shell(made.caliber(), made.design(), CakeCrafting.SHELLS_PER_CRAFT)).orElse(ItemStack.EMPTY);
        };
    }

    /** The pattern stays in the grid; everything else is used up. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remainder = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        int kept = kind == Kind.STAR ? Crafting.keptSlot(grid(input)) : -1;
        if (kept >= 0) remainder.set(kept, input.getItem(kept).copyWithCount(1));
        return remainder;
    }

    private static List<Crafting.Slot> grid(CraftingInput input) {
        List<Crafting.Slot> grid = new ArrayList<>(input.size());
        for (ItemStack stack : input.items()) {
            Star star = stack.get(SkybloomItems.STAR_DESIGN.get());
            grid.add(stack.isEmpty() ? null : stack.is(SkybloomItems.STAR.get()) && star != null
                    ? Crafting.Slot.star(star)
                    : SkybloomItems.isLetters(stack)
                    ? Crafting.Slot.letters(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), SkybloomItems.letters(stack))
                    : stack.is(SkybloomItems.DRAWING_PATTERN.get()) ? Crafting.Slot.drawing(SkybloomItems.own(stack))
                    : Crafting.Slot.of(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()));
        }
        return grid;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return kind.serializer;
    }
}
