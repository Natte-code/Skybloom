package dev.skybloom.fabric;

import dev.skybloom.Crafting;
import dev.skybloom.Noise;
import dev.skybloom.Rocket;
import dev.skybloom.Star;
import dev.skybloom.Table;
import dev.skybloom.TableView;
import dev.skybloom.TableWork;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworkExplosionComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.CraftingResultInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.Property;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerContext;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.Slot;

import java.util.ArrayList;
import java.util.List;

/**
 * One player's view of a Pyrotechnic Table. {@link Table} has the rules and {@link TableWork} moves
 * the items; this class connects them to the game's slots. It runs on both sides, but only the
 * server's copy counts: the client's is a prediction that the server corrects.
 */
public final class TableMenu extends ScreenHandler {
    public static final ScreenHandlerType<TableMenu> TYPE = Registry.register(Registries.SCREEN_HANDLER,
        SkybloomItems.id(Table.ID), new ScreenHandlerType<>(TableMenu::new, FeatureFlags.VANILLA_FEATURES));

    private static final TableWork<ItemStack> WORK = new TableWork<>(new TableWork.Stacks<>() {
        @Override public Table.Item look(ItemStack stack) {
            return TableMenu.look(stack);
        }

        @Override public int max(ItemStack stack) {
            return stack.getMaxCount();
        }

        @Override public boolean same(ItemStack a, ItemStack b) {
            return ItemStack.areItemsAndComponentsEqual(a, b);
        }

        @Override public ItemStack copy(ItemStack stack, int count) {
            return count == 0 ? ItemStack.EMPTY : stack.copyWithCount(count);
        }

        @Override public ItemStack empty() {
            return ItemStack.EMPTY;
        }
    }, design -> design instanceof Star star ? SkybloomItems.star(star)
        : SkybloomItems.rocket((Rocket) design, Crafting.ROCKETS_PER_CRAFT), SkybloomItems::blueprint);

    private final ScreenHandlerContext context;
    private final PlayerInventory player;
    private final SimpleInventory inputs = new SimpleInventory(Table.INPUTS) {
        @Override public void markDirty() {
            super.markDirty();
            refresh();
        }
    };
    /** These always hand out the whole stack, so nobody takes two rockets of a batch of three. */
    private final CraftingResultInventory result = new CraftingResultInventory();
    private final CraftingResultInventory copy = new CraftingResultInventory();
    private Table.Settings settings = Table.Settings.DEFAULT;
    /** Set while several slots change together, so the results are worked out once, at the end. */
    private boolean busy;
    /** When something was last taken; many things taken at once are heard once. */
    private long heard = -1;

    /** On the client. */
    TableMenu(int syncId, PlayerInventory player) {
        this(syncId, player, ScreenHandlerContext.EMPTY);
    }

    TableMenu(int syncId, PlayerInventory player, ScreenHandlerContext context) {
        super(TYPE, syncId);
        this.context = context;
        this.player = player;
        for (int slot = 0; slot < Table.INPUTS; slot++) addSlot(new InputSlot(slot));
        addSlot(new ResultSlot(result, Table.RESULT));
        addSlot(new ResultSlot(copy, Table.COPY));
        for (int i = 0; i < Table.PLAYER_SLOTS; i++) {
            int slot = Table.PLAYER + i;
            // The three rows come first, then the hotbar, which the inventory keeps at 0 to 8.
            addSlot(new Slot(player, i < 27 ? i + 9 : i - 27, TableView.slotX(slot), TableView.slotY(slot)));
        }
        addProperty(new Property() {
            @Override public int get() {
                return settings.pack();
            }

            @Override public void set(int value) {
                settings = Table.Settings.unpack(value);
                refresh();
            }
        });
    }

    /** Loads this class, which registers the menu. */
    static void register() {}

    private static Table.Item look(ItemStack stack) {
        if (stack.isEmpty()) return Table.Item.EMPTY;
        Star star = null;
        Rocket rocket = null;
        if (stack.isOf(SkybloomItems.STAR)) {
            star = stack.get(SkybloomItems.STAR_DESIGN);
        } else if (stack.isOf(SkybloomItems.BLUEPRINT)) {
            star = stack.get(SkybloomItems.STAR_DESIGN);
            rocket = stack.get(SkybloomItems.ROCKET_DESIGN);
        } else if (stack.isOf(Items.FIREWORK_STAR)) {
            FireworkExplosionComponent vanilla = stack.get(DataComponentTypes.FIREWORK_EXPLOSION);
            if (vanilla != null) {
                star = Table.vanillaStar(vanilla.shape().asString(), vanilla.colors(), vanilla.fadeColors(),
                    vanilla.hasTrail(), vanilla.hasTwinkle()).orElse(null);
            }
        }
        return new Table.Item(Registries.ITEM.getId(stack.getItem()).toString(), stack.getCount(), star, rocket,
            SkybloomItems.own(stack));
    }

    /** What the screen shows. */
    public TableView.State state() {
        return new TableView.State(WORK.look(table()), WORK.look(player.main), settings);
    }

    private List<ItemStack> table() {
        List<ItemStack> table = new ArrayList<>(Table.INPUTS);
        for (int slot = 0; slot < Table.INPUTS; slot++) table.add(inputs.getStack(slot));
        return table;
    }

    /** Puts changed lists back in the slots; {@link TableWork} replaces every stack it changes. */
    private void write(List<ItemStack> table, List<ItemStack> items) {
        busy = true;
        try {
            for (int slot = 0; slot < Table.INPUTS; slot++) {
                if (table.get(slot) != inputs.getStack(slot)) inputs.setStack(slot, table.get(slot));
            }
            for (int i = 0; items != null && i < items.size(); i++) {
                if (items.get(i) != player.main.get(i)) player.setStack(i, items.get(i));
            }
        } finally {
            busy = false;
        }
        refresh();
    }

    private void refresh() {
        if (busy) return;
        List<ItemStack> table = table();
        result.setStack(0, WORK.result(table, settings));
        copy.setStack(0, WORK.blueprint(table, settings));
    }

    @Override public ItemStack quickMove(PlayerEntity player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasStack() || !slot.canTakeItems(player)) return ItemStack.EMPTY;
        if (index >= Table.INPUTS && index < Table.PLAYER) {
            craft(player, index == Table.COPY, slot.getStack().copy());
        } else if (index < Table.INPUTS) {
            shift(slot, Table.PLAYER, Table.PLAYER + Table.PLAYER_SLOTS, true);
        } else {
            List<ItemStack> table = table(), items = new ArrayList<>(this.player.main);
            if (WORK.moveIn(table, items, slot.getIndex(), settings)) {
                write(table, items);
            } else if (index < Table.PLAYER + 27) {
                shift(slot, Table.PLAYER + 27, Table.PLAYER + Table.PLAYER_SLOTS, false);
            } else {
                shift(slot, Table.PLAYER, Table.PLAYER + 27, false);
            }
        }
        // Everything that could move has moved, so vanilla need not call again.
        return ItemStack.EMPTY;
    }

    /** Only the server's menu knows where the table is. */
    private void heard() {
        context.run((world, pos) -> {
            if (heard != world.getTime()) SkybloomSounds.play(world, pos, Noise.CRAFT, 1, 1);
            heard = world.getTime();
        });
    }

    private void craft(PlayerEntity player, boolean blueprint, ItemStack made) {
        List<ItemStack> table = table(), items = new ArrayList<>(this.player.main);
        int crafts = blueprint ? WORK.copyOne(table, items, settings) ? 1 : 0 : WORK.craftAll(table, items, settings);
        if (crafts == 0) return;
        write(table, items);
        made.onCraftByPlayer(player.getWorld(), player, made.getCount() * crafts);
        heard();
    }

    private void shift(Slot slot, int from, int to, boolean backwards) {
        ItemStack stack = slot.getStack();
        if (!insertItem(stack, from, to, backwards)) return;
        if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
        else slot.markDirty();
    }

    @Override public boolean onButtonClick(PlayerEntity player, int button) {
        if (button == Table.BUTTON_FILL) {
            if (player.getWorld().isClient) return true;
            List<ItemStack> table = table(), items = new ArrayList<>(this.player.main);
            Table.Settings filled = WORK.fill(table, items, settings);
            if (filled == null) return false;
            settings = filled;
            write(table, items);
            return true;
        }
        Table.Settings next = settings.press(button);
        if (next == null) return false;
        settings = next;
        refresh();
        return true;
    }

    /** Double-click gathers from what the player sees, but never from the results. */
    @Override public boolean canInsertIntoSlot(ItemStack stack, Slot slot) {
        return !(slot instanceof ResultSlot) && slot.isEnabled();
    }

    @Override public boolean canUse(PlayerEntity player) {
        return canUse(context, player, SkybloomItems.TABLE);
    }

    @Override public void onClosed(PlayerEntity player) {
        super.onClosed(player);
        busy = true;
        context.run((world, pos) -> dropInventory(player, inputs));
    }

    /**
     * For a player who disconnects: vanilla saves them first and then throws the table's contents on
     * the ground. Called before that, this keeps the items in their inventory instead.
     */
    void giveBack(PlayerEntity player) {
        // A dead player's inventory is lost on respawn, so leave those items to vanilla.
        if (!player.isAlive()) return;
        busy = true;
        for (int slot = 0; slot < Table.INPUTS; slot++) player.getInventory().offerOrDrop(inputs.removeStack(slot));
        ItemStack carried = getCursorStack();
        setCursorStack(ItemStack.EMPTY);
        player.getInventory().offerOrDrop(carried);
        busy = false;
        refresh();
    }

    private final class InputSlot extends Slot {
        InputSlot(int slot) {
            super(inputs, slot, TableView.slotX(slot), TableView.slotY(slot));
        }

        @Override public boolean canInsert(ItemStack stack) {
            return isEnabled() && Table.accepts(getIndex(), look(stack));
        }

        @Override public boolean isEnabled() {
            return Table.shown(getIndex(), settings.tab());
        }
    }

    private final class ResultSlot extends Slot {
        private final boolean blueprint;

        ResultSlot(CraftingResultInventory inventory, int slot) {
            super(inventory, 0, TableView.slotX(slot), TableView.slotY(slot));
            blueprint = slot == Table.COPY;
        }

        @Override public boolean canInsert(ItemStack stack) {
            return false;
        }

        @Override public boolean canTakeItems(PlayerEntity player) {
            ItemStack now = blueprint ? WORK.blueprint(table(), settings) : WORK.result(table(), settings);
            return !now.isEmpty() && ItemStack.areEqual(now, getStack());
        }

        /** The item leaves the slot only here, so this is where it is paid for. */
        @Override public void onTakeItem(PlayerEntity player, ItemStack stack) {
            List<ItemStack> table = table();
            if (!WORK.pay(table, settings, blueprint)) {
                stack.setCount(0);
                return;
            }
            stack.onCraftByPlayer(player.getWorld(), player, stack.getCount());
            heard();
            write(table, null);
        }
    }
}
