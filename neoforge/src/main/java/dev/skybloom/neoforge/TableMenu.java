package dev.skybloom.neoforge;

import dev.skybloom.Crafting;
import dev.skybloom.Noise;
import dev.skybloom.Rocket;
import dev.skybloom.Star;
import dev.skybloom.Table;
import dev.skybloom.TableView;
import dev.skybloom.TableWork;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

/**
 * The slots of the Pyrotechnic Table. {@link Table} holds the rules and {@link TableWork} moves the
 * items. The client runs the same code to predict clicks; the server's answer always wins.
 */
public final class TableMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "skybloom");
    public static final DeferredHolder<MenuType<?>, MenuType<TableMenu>> TYPE =
            MENUS.register(Table.ID, () -> new MenuType<>(TableMenu::new, FeatureFlags.VANILLA_SET));

    private static final TableWork<ItemStack> WORK = new TableWork<>(new TableWork.Stacks<>() {
        @Override
        public Table.Item look(ItemStack stack) {
            return TableMenu.look(stack);
        }

        @Override
        public int max(ItemStack stack) {
            return stack.getMaxStackSize();
        }

        @Override
        public boolean same(ItemStack a, ItemStack b) {
            return ItemStack.isSameItemSameComponents(a, b);
        }

        @Override
        public ItemStack copy(ItemStack stack, int count) {
            return stack.copyWithCount(count);
        }

        @Override
        public ItemStack empty() {
            return ItemStack.EMPTY;
        }
    }, design -> design instanceof Star star ? SkybloomItems.star(star)
            : SkybloomItems.rocket((Rocket) design, Crafting.ROCKETS_PER_CRAFT), SkybloomItems::blueprint);

    private final SimpleContainer inputs = new SimpleContainer(Table.INPUTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            refresh();
        }
    };
    /** Vanilla's result containers only ever give away the whole stack. */
    private final ResultContainer result = new ResultContainer();
    private final ResultContainer copy = new ResultContainer();
    private final Inventory inventory;
    private final ContainerLevelAccess access;
    private Table.Settings settings = Table.Settings.DEFAULT;
    /** Set while several slots change together, so the results are worked out once, at the end. */
    private boolean busy;
    /** When something was last taken; many things taken at once are heard once. */
    private long heard = -1;

    private TableMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    TableMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(TYPE.get(), id);
        this.inventory = inventory;
        this.access = access;
        for (int slot = 0; slot < Table.INPUTS; slot++) addSlot(new InputSlot(slot));
        addSlot(new ResultSlot(result, Table.RESULT, false));
        addSlot(new ResultSlot(copy, Table.COPY, true));
        for (int i = 0; i < Table.PLAYER_SLOTS; i++) {
            int slot = Table.PLAYER + i;
            addSlot(new Slot(inventory, i < 27 ? i + 9 : i - 27, TableView.slotX(slot), TableView.slotY(slot)));
        }
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return settings.pack();
            }

            @Override
            public void set(int value) {
                settings = Table.Settings.unpack(value);
                refresh();
            }
        });
    }

    static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }

    /** Everything the screen shows. */
    public TableView.State state() {
        return new TableView.State(WORK.look(inputs()), WORK.look(mine()), settings);
    }

    private static Table.Item look(ItemStack stack) {
        if (stack.isEmpty()) return Table.Item.EMPTY;
        Star star = null;
        Rocket rocket = null;
        if (stack.is(SkybloomItems.STAR.get())) {
            star = stack.get(SkybloomItems.STAR_DESIGN.get());
        } else if (stack.is(SkybloomItems.BLUEPRINT.get())) {
            star = stack.get(SkybloomItems.STAR_DESIGN.get());
            rocket = stack.get(SkybloomItems.ROCKET_DESIGN.get());
        } else if (stack.is(Items.FIREWORK_STAR)) {
            var explosion = stack.get(DataComponents.FIREWORK_EXPLOSION);
            if (explosion != null) {
                star = Table.vanillaStar(explosion.shape().getSerializedName(), explosion.colors(),
                        explosion.fadeColors(), explosion.hasTrail(), explosion.hasTwinkle()).orElse(null);
            }
        }
        return new Table.Item(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), star, rocket,
                SkybloomItems.own(stack));
    }

    private List<ItemStack> inputs() {
        List<ItemStack> stacks = new ArrayList<>(Table.INPUTS);
        for (int i = 0; i < Table.INPUTS; i++) stacks.add(inputs.getItem(i));
        return stacks;
    }

    /** The player's hotbar and main inventory, by inventory index; not armor or offhand. */
    private List<ItemStack> mine() {
        List<ItemStack> stacks = new ArrayList<>(Table.PLAYER_SLOTS);
        for (int i = 0; i < Table.PLAYER_SLOTS; i++) stacks.add(inventory.getItem(i));
        return stacks;
    }

    /** Puts changed stacks back in their slots. {@code mine} may be null if only the table changed. */
    private void write(List<ItemStack> table, List<ItemStack> mine) {
        busy = true;
        try {
            for (int i = 0; i < Table.INPUTS; i++) {
                if (table.get(i) != inputs.getItem(i)) inputs.setItem(i, table.get(i));
            }
            for (int i = 0; mine != null && i < Table.PLAYER_SLOTS; i++) {
                if (mine.get(i) != inventory.getItem(i)) inventory.setItem(i, mine.get(i));
            }
        } finally {
            busy = false;
        }
        refresh();
    }

    private void refresh() {
        if (busy) return;
        List<ItemStack> table = inputs();
        result.setItem(0, WORK.result(table, settings));
        copy.setItem(0, WORK.blueprint(table, settings));
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button == Table.BUTTON_FILL) {
            // Only the server moves items here; the client waits for the new contents.
            if (player.level().isClientSide) return true;
            List<ItemStack> table = inputs(), mine = mine();
            Table.Settings filled = WORK.fill(table, mine, settings);
            if (filled == null) return false;
            settings = filled;
            write(table, mine);
            return true;
        }
        Table.Settings pressed = settings.press(button);
        if (pressed == null) return false;
        settings = pressed;
        refresh();
        return true;
    }

    /** Only the server's menu knows where the table is. */
    private void heard() {
        access.execute((level, pos) -> {
            if (heard != level.getGameTime()) SkybloomSounds.play(level, pos, Noise.CRAFT, 1, 1);
            heard = level.getGameTime();
        });
    }

    /** Always returns empty: one shift-click is one action, which vanilla must not repeat. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        if (index == Table.RESULT || index == Table.COPY) {
            ItemStack made = slot.getItem().copy();
            List<ItemStack> table = inputs(), mine = mine();
            int crafts = index == Table.RESULT ? WORK.craftAll(table, mine, settings)
                    : WORK.copyOne(table, mine, settings) ? 1 : 0;
            if (crafts == 0) return ItemStack.EMPTY;
            write(table, mine);
            made.onCraftedBy(player.level(), player, made.getCount() * crafts);
            heard();
            return ItemStack.EMPTY;
        }
        if (index >= Table.PLAYER) {
            List<ItemStack> table = inputs(), mine = mine();
            if (WORK.moveIn(table, mine, slot.getContainerSlot(), settings)) {
                write(table, mine);
                return ItemStack.EMPTY;
            }
        }
        int hotbar = Table.PLAYER + 27, end = Table.PLAYER + Table.PLAYER_SLOTS;
        ItemStack stack = slot.getItem();
        if (index < Table.PLAYER) {
            moveItemStackTo(stack, Table.PLAYER, end, true);
        } else if (index < hotbar) {
            moveItemStackTo(stack, hotbar, end, false);
        } else {
            moveItemStackTo(stack, Table.PLAYER, hotbar, false);
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof ResultSlot) && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, SkybloomItems.TABLE.get());
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, inputs));
    }

    /**
     * Returns the table's contents and the carried stack to a player who is about to be saved. Without
     * this, vanilla would drop them on the ground after saving. A dead player's items are left to
     * {@link #removed}, since a new life starts with an empty inventory.
     */
    public void giveBack(Player player) {
        if (!player.isAlive()) return;
        for (int i = 0; i < Table.INPUTS; i++) {
            player.getInventory().placeItemBackInInventory(inputs.removeItemNoUpdate(i), false);
        }
        ItemStack carried = getCarried();
        setCarried(ItemStack.EMPTY);
        player.getInventory().placeItemBackInInventory(carried, false);
        refresh();
    }

    private final class InputSlot extends Slot {
        InputSlot(int slot) {
            super(inputs, slot, TableView.slotX(slot), TableView.slotY(slot));
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isActive() && Table.accepts(getContainerSlot(), look(stack));
        }

        @Override
        public boolean isActive() {
            return Table.shown(getContainerSlot(), settings.tab());
        }
    }

    private final class ResultSlot extends Slot {
        private final boolean blueprint;

        ResultSlot(ResultContainer container, int slot, boolean blueprint) {
            super(container, 0, TableView.slotX(slot), TableView.slotY(slot));
            this.blueprint = blueprint;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            ItemStack now = blueprint ? WORK.blueprint(inputs(), settings) : WORK.result(inputs(), settings);
            return !now.isEmpty() && ItemStack.matches(now, getItem());
        }

        /** Taking the result is what costs the ingredients. */
        @Override
        public void onTake(Player player, ItemStack stack) {
            List<ItemStack> table = inputs();
            if (WORK.pay(table, settings, blueprint)) {
                stack.onCraftedBy(player.level(), player, stack.getCount());
                heard();
            } else {
                stack.setCount(0);
            }
            write(table, null);
        }
    }
}
