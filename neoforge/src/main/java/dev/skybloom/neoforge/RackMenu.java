package dev.skybloom.neoforge;

import dev.skybloom.Rack;
import dev.skybloom.RackView;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The rockets in a Launch Rack and its settings. The client's copy predicts; the server decides. */
public final class RackMenu extends AbstractContainerMenu {
    private final Container rockets;
    /** Null on the client. */
    @Nullable
    private final RackBlockEntity rack;
    private RackView.State shown = new RackView.State(Rack.Settings.DEFAULT, false);

    /** On the client. */
    RackMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(Rack.TUBES), null);
    }

    RackMenu(int id, Inventory inventory, Container rockets, @Nullable RackBlockEntity rack) {
        super(SkybloomRack.MENU.get(), id);
        this.rockets = rockets;
        this.rack = rack;
        for (int tube = 0; tube < Rack.TUBES; tube++) {
            addSlot(new Slot(rockets, tube, RackView.slotX(tube), RackView.slotY(tube)) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return RackBlockEntity.isRocket(stack);
                }
            });
        }
        for (int i = 0; i < RackView.PLAYER_SLOTS; i++) {
            int slot = RackView.PLAYER + i;
            // The three rows come first, then the hotbar, which the inventory keeps at 0 to 8.
            addSlot(new Slot(inventory, i < 27 ? i + 9 : i - 27, RackView.slotX(slot), RackView.slotY(slot)));
        }
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return state().pack();
            }

            @Override
            public void set(int value) {
                shown = RackView.State.unpack(value);
            }
        });
    }

    /** What the screen shows. */
    public RackView.State state() {
        return rack == null ? shown : rack.view();
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        Rack.Settings next = state().settings().press(button);
        if (next == null) return false;
        if (rack != null) rack.choose(next);
        else shown = new RackView.State(next, shown.waterproof());
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        if (index < RackView.PLAYER ? !moveItemStackTo(stack, RackView.PLAYER, slots.size(), true)
                : !moveItemStackTo(stack, 0, RackView.PLAYER, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return rockets.stillValid(player);
    }
}
