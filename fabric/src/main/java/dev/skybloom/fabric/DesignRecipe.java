package dev.skybloom.fabric;

import dev.skybloom.CakeCrafting;
import dev.skybloom.Crafting;
import dev.skybloom.Star;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.SpecialCraftingRecipe;
import net.minecraft.recipe.SpecialRecipeSerializer;
import net.minecraft.recipe.book.CraftingRecipeCategory;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** The recipes whose result depends on the grid. {@link Crafting} and {@link CakeCrafting} hold the rules. */
public final class DesignRecipe extends SpecialCraftingRecipe {
    enum Kind {
        STAR, STAR_FADE, ROCKET, CAKE, SHELL;

        final RecipeSerializer<DesignRecipe> serializer =
            new SpecialRecipeSerializer<>(category -> new DesignRecipe(category, this));
    }

    private final Kind kind;

    private DesignRecipe(CraftingRecipeCategory category, Kind kind) {
        super(category);
        this.kind = kind;
    }

    static void register() {
        for (Kind kind : Kind.values()) {
            Registry.register(Registries.RECIPE_SERIALIZER,
                SkybloomItems.id(kind.name().toLowerCase(java.util.Locale.ROOT)), kind.serializer);
        }
    }

    @Override public boolean matches(CraftingRecipeInput input, World world) {
        return !result(input).isEmpty();
    }

    @Override public ItemStack craft(CraftingRecipeInput input, RegistryWrapper.WrapperLookup lookup) {
        return result(input);
    }

    private ItemStack result(CraftingRecipeInput input) {
        List<Crafting.Slot> grid = grid(input);
        return switch (kind) {
            case STAR -> Crafting.star(grid).map(SkybloomItems::star).orElse(ItemStack.EMPTY);
            case STAR_FADE -> Crafting.fade(grid).map(SkybloomItems::star).orElse(ItemStack.EMPTY);
            case ROCKET -> Crafting.rocket(grid)
                .map(rocket -> SkybloomItems.rocket(rocket, Crafting.ROCKETS_PER_CRAFT)).orElse(ItemStack.EMPTY);
            case CAKE -> CakeCrafting.cake(grid)
                .map(made -> SkybloomCakes.cake(made.size(), made.cake())).orElse(ItemStack.EMPTY);
            case SHELL -> CakeCrafting.shell(grid)
                .map(made -> SkybloomCakes.shell(made.caliber(), made.design(), CakeCrafting.SHELLS_PER_CRAFT)).orElse(ItemStack.EMPTY);
        };
    }

    /** The pattern stays in the grid; everything else is used up. */
    @Override public DefaultedList<ItemStack> getRemainder(CraftingRecipeInput input) {
        DefaultedList<ItemStack> remainder = DefaultedList.ofSize(input.getSize(), ItemStack.EMPTY);
        int kept = kind == Kind.STAR ? Crafting.keptSlot(grid(input)) : -1;
        if (kept >= 0) remainder.set(kept, input.getStackInSlot(kept).copyWithCount(1));
        return remainder;
    }

    private static List<Crafting.Slot> grid(CraftingRecipeInput input) {
        List<Crafting.Slot> grid = new ArrayList<>(input.getSize());
        for (ItemStack stack : input.getStacks()) {
            Star star = stack.get(SkybloomItems.STAR_DESIGN);
            grid.add(stack.isEmpty() ? null : stack.isOf(SkybloomItems.STAR) && star != null
                ? Crafting.Slot.star(star) : SkybloomItems.isLetters(stack)
                ? Crafting.Slot.letters(Registries.ITEM.getId(stack.getItem()).toString(), SkybloomItems.letters(stack))
                : stack.isOf(SkybloomItems.DRAWING_PATTERN) ? Crafting.Slot.drawing(SkybloomItems.own(stack))
                : Crafting.Slot.of(Registries.ITEM.getId(stack.getItem()).toString()));
        }
        return grid;
    }

    @Override public boolean fits(int width, int height) {
        return width * height >= 2;
    }

    @Override public RecipeSerializer<?> getSerializer() {
        return kind.serializer;
    }
}
