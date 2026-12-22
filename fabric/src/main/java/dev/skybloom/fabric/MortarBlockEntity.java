package dev.skybloom.fabric;

import dev.skybloom.Caliber;
import dev.skybloom.Ignition;
import dev.skybloom.Rocket;
import dev.skybloom.ShellEvent;
import dev.skybloom.Star;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.inventory.SingleStackInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.UUID;

/** The shell in one mortar and its fuse. Hoppers may fill it but never empty it. */
final class MortarBlockEntity extends BlockEntity
        implements SingleStackInventory.SingleStackBlockEntityInventory, SidedInventory, Fuse.Lightable {
    private static final int FUSE_TICKS = 30;
    private static final int[] SLOTS = {0};

    private ItemStack shell = ItemStack.EMPTY;
    private UUID owner;
    /** Ticks left before it fires, while lit. */
    private int fuse;

    MortarBlockEntity(BlockPos pos, BlockState state) {
        super(SkybloomCakes.MORTAR_ENTITY, pos, state);
    }

    static boolean isShell(ItemStack stack) {
        if (!(stack.getItem() instanceof SkybloomCakes.ShellItem)) return false;
        Rocket rocket = stack.get(SkybloomItems.ROCKET_DESIGN);
        return rocket != null && rocket.totalStars() > 0;
    }

    UUID owner() {
        return owner;
    }

    /** A new mortar is never burning, whatever data the item carried. */
    void placed(UUID player) {
        owner = player;
        fuse = 0;
        markDirty();
    }

    private boolean isLit() {
        BlockState state = world == null ? getCachedState() : world.getBlockState(pos);
        return state.isOf(SkybloomCakes.MORTAR) && state.get(MortarBlock.LIT);
    }

    @Override public void light(Ignition.Cause cause, UUID player) {
        if (!(world instanceof ServerWorld server) || isLit() || !isShell(shell)) return;
        BlockState state = server.getBlockState(pos);
        if (!state.isOf(SkybloomCakes.MORTAR)) return;
        int shots = shell.get(SkybloomItems.ROCKET_DESIGN).totalStars();
        fuse = FUSE_TICKS;
        // The new state is what starts the ticker.
        server.setBlockState(pos, state.with(MortarBlock.LIT, true));
        markDirty();
        Fuse.hiss(server, pos, state);
        new Ignition(Ignition.Kind.MORTAR, cause, player, shots, server.getServer().getTicks()).tell();
    }

    /** Only while lit. */
    void tick(ServerWorld server) {
        double top = MortarBlock.HEIGHT + 0.1;
        if (--fuse > 0) {
            server.markDirty(pos);
            if (fuse % 3 == 0) Fuse.smoke(server, pos, top, 1);
            return;
        }
        // Emptied before anything else happens, so nothing can fire or drop the same shell again.
        ItemStack fired = shell;
        shell = ItemStack.EMPTY;
        fuse = 0;
        server.setBlockState(pos, server.getBlockState(pos).with(MortarBlock.LIT, false).with(MortarBlock.LOADED, false));
        markDirty();
        Rocket rocket = isShell(fired) ? fired.get(SkybloomItems.ROCKET_DESIGN) : null;
        if (rocket == null) return;
        long now = server.getTime();
        Caliber caliber = ((SkybloomCakes.ShellItem) fired.getItem()).caliber;
        for (int s = 0; s < rocket.stages().size(); s++) {
            int stage = s;
            for (Star star : rocket.stages().get(s)) {
                Shells.fire(server, () -> ShellEvent.fire(caliber, star, pos.getX() + 0.5, pos.getY() + top,
                    pos.getZ() + 0.5, 0, 0, caliber.height + 6 * stage, now, caliber.rise + stage * Rocket.STAGE_GAP_TICKS));
            }
        }
    }

    @Override public ItemStack getStack() {
        return shell;
    }

    /**
     * Callers ask {@link #isValid} first. Taking the shell out this way is never refused, not even
     * while lit, or a caller that trusts it would end up with a second one.
     */
    @Override public void setStack(ItemStack stack) {
        if (!stack.isEmpty() && !isShell(stack)) return;
        shell = stack;
        shell.capCount(getMaxCount(shell));
        markDirty();
    }

    @Override public ItemStack decreaseStack(int count) {
        if (isLit() || count < 1) return ItemStack.EMPTY;
        ItemStack taken = shell;
        shell = ItemStack.EMPTY;
        markDirty();
        return taken;
    }

    /** For commands that replace the block; also while lit. */
    @Override public void clear() {
        shell = ItemStack.EMPTY;
        markDirty();
    }

    @Override public int getMaxCountPerStack() {
        return 1;
    }

    @Override public boolean isValid(int slot, ItemStack stack) {
        return shell.isEmpty() && !isLit() && isShell(stack);
    }

    @Override public int[] getAvailableSlots(Direction side) {
        return SLOTS;
    }

    @Override public boolean canInsert(int slot, ItemStack stack, Direction side) {
        return isValid(slot, stack);
    }

    @Override public boolean canExtract(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override public boolean canTransferTo(Inventory hopper, int slot, ItemStack stack) {
        return false;
    }

    @Override public BlockEntity asBlockEntity() {
        return this;
    }

    /** The block shows whether there is a shell, and comparators read it from there. */
    void showLoaded() {
        if (world != null && !world.isClient && !isRemoved()) {
            BlockState state = world.getBlockState(pos);
            if (state.isOf(SkybloomCakes.MORTAR) && state.get(MortarBlock.LOADED) == shell.isEmpty()) {
                world.setBlockState(pos, state.with(MortarBlock.LOADED, !shell.isEmpty()));
            }
        }
    }

    @Override public void markDirty() {
        // A pipe may only be trying what fits. The block changes when it means it, which is told last.
        var transfer = Transaction.getLifecycle();
        if (transfer != Transaction.Lifecycle.OPEN && transfer != Transaction.Lifecycle.CLOSING) showLoaded();
        super.markDirty();
    }

    @Override protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.writeNbt(nbt, lookup);
        if (!shell.isEmpty()) nbt.put("shell", shell.encode(lookup));
        if (owner != null) nbt.putUuid("owner", owner);
        nbt.putInt("fuse", fuse);
    }

    @Override protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.readNbt(nbt, lookup);
        shell = nbt.contains("shell", NbtElement.COMPOUND_TYPE)
            ? ItemStack.fromNbt(lookup, nbt.getCompound("shell")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        owner = nbt.containsUuid("owner") ? nbt.getUuid("owner") : null;
        fuse = nbt.getInt("fuse");
    }
}
