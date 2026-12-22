package dev.skybloom.fabric;

import dev.skybloom.Rack;
import dev.skybloom.RackView;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.Property;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

/** The rockets in a Launch Rack and its settings. The client's copy predicts; the server decides. */
public final class RackMenu extends ScreenHandler {
    private final Inventory rockets;
    /** Null on the client. */
    private final RackBlockEntity rack;
    private RackView.State shown = new RackView.State(Rack.Settings.DEFAULT, false);

    /** On the client. */
    RackMenu(int syncId, PlayerInventory player) {
        this(syncId, player, new SimpleInventory(Rack.TUBES), null);
    }

    RackMenu(int syncId, PlayerInventory player, Inventory rockets, RackBlockEntity rack) {
        super(SkybloomRack.MENU, syncId);
        this.rockets = rockets;
        this.rack = rack;
        for (int tube = 0; tube < Rack.TUBES; tube++) {
            addSlot(new Slot(rockets, tube, RackView.slotX(tube), RackView.slotY(tube)) {
                @Override public boolean canInsert(ItemStack stack) {
                    return RackBlockEntity.isRocket(stack);
                }
            });
        }
        for (int i = 0; i < RackView.PLAYER_SLOTS; i++) {
            int slot = RackView.PLAYER + i;
            // The three rows come first, then the hotbar, which the inventory keeps at 0 to 8.
            addSlot(new Slot(player, i < 27 ? i + 9 : i - 27, RackView.slotX(slot), RackView.slotY(slot)));
        }
        addProperty(new Property() {
            @Override public int get() {
                return state().pack();
            }

            @Override public void set(int value) {
                shown = RackView.State.unpack(value);
            }
        });
    }

    /** What the screen shows. */
    public RackView.State state() {
        return rack == null ? shown : rack.view();
    }

    @Override public boolean onButtonClick(PlayerEntity player, int button) {
        Rack.Settings next = state().settings().press(button);
        if (next == null) return false;
        if (rack != null) rack.choose(next);
        else shown = new RackView.State(next, shown.waterproof());
        return true;
    }

    @Override public ItemStack quickMove(PlayerEntity player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasStack()) return ItemStack.EMPTY;
        ItemStack stack = slot.getStack(), before = stack.copy();
        if (index < RackView.PLAYER ? !insertItem(stack, RackView.PLAYER, slots.size(), true)
            : !insertItem(stack, 0, RackView.PLAYER, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
        else slot.markDirty();
        return before;
    }

    @Override public boolean canUse(PlayerEntity player) {
        return rockets.canPlayerUse(player);
    }
}
