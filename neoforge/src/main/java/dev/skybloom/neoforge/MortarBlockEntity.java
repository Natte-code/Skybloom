package dev.skybloom.neoforge;

import dev.skybloom.Caliber;
import dev.skybloom.Ignition;
import dev.skybloom.Rocket;
import dev.skybloom.ShellEvent;
import dev.skybloom.Star;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.ticks.ContainerSingleItem;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Holds one shell. Hoppers may fill it but never empty it, and while the fuse burns nobody may do either. */
final class MortarBlockEntity extends FuseBlockEntity implements WorldlyContainer, ContainerSingleItem.BlockContainerSingleItem {
    private static final int FUSE_TICKS = 30;
    private static final String SHELL = "shell", FUSE = "fuse";
    private static final int[] SLOTS = {0};

    private ItemStack shell = ItemStack.EMPTY;
    /** Ticks left; only while lit. */
    private int fuse;

    MortarBlockEntity(BlockPos pos, BlockState state) {
        super(SkybloomCakes.MORTAR_ENTITY.get(), pos, state);
    }

    static boolean isShell(ItemStack stack) {
        return stack.getItem() instanceof SkybloomCakes.ShellItem && stars(stack) > 0;
    }

    private static int stars(ItemStack stack) {
        Rocket design = stack.get(SkybloomItems.ROCKET_DESIGN.get());
        return design == null ? 0 : design.totalStars();
    }

    @Override
    public boolean light(ServerLevel level, Ignition.Cause cause, @Nullable UUID player) {
        if (lit() || !isShell(shell)) return false;
        fuse = FUSE_TICKS;
        ignite(level, Ignition.Kind.MORTAR, cause, player, stars(shell));
        return true;
    }

    void tick(ServerLevel level) {
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + MortarBlock.HEIGHT + 0.1, z = worldPosition.getZ() + 0.5;
        if (--fuse > 0) {
            level.blockEntityChanged(worldPosition);
            if (fuse % 3 == 0) smoke(level, x, y, z, 1);
            return;
        }
        // Empty before anything is fired or anyone is told, so the shell can never be both used and kept.
        Rocket design = isShell(shell) ? shell.get(SkybloomItems.ROCKET_DESIGN.get()) : null;
        Caliber caliber = design == null ? null : ((SkybloomCakes.ShellItem) shell.getItem()).caliber;
        shell = ItemStack.EMPTY;
        fuse = 0;
        level.setBlock(worldPosition, getBlockState().setValue(FuseBlock.LIT, false).setValue(MortarBlock.LOADED, false), Block.UPDATE_ALL);
        setChanged();
        if (design == null) return;
        long now = Math.max(0L, level.getGameTime());
        for (int s = 0; s < design.stages().size(); s++) {
            int height = caliber.height + 6 * s, rise = caliber.rise + s * Rocket.STAGE_GAP_TICKS;
            for (Star star : design.stages().get(s)) {
                Shells.fire(level, () -> ShellEvent.fire(caliber, star, x, y, z, 0, 0, height, now, rise));
            }
        }
        smoke(level, x, y, z, 12);
    }

    /** Makes the block look like what is inside. */
    void showLoaded() {
        if (level == null || level.isClientSide || isRemoved()) return;
        BlockState state = level.getBlockState(worldPosition);
        if (state.getBlock() instanceof MortarBlock && state.getValue(MortarBlock.LOADED) == shell.isEmpty()) {
            level.setBlock(worldPosition, state.setValue(MortarBlock.LOADED, !shell.isEmpty()), Block.UPDATE_ALL);
        }
    }

    private void changed() {
        showLoaded();
        setChanged();
    }

    @Override
    public BlockEntity getContainerBlockEntity() {
        return this;
    }

    @Override
    public ItemStack getTheItem() {
        return shell;
    }

    /** Callers ask {@link #canPlaceItem} first. Refusing here would make them lose or double the item. */
    @Override
    public void setTheItem(ItemStack stack) {
        shell = stack;
        shell.limitSize(getMaxStackSize());
        changed();
    }

    @Override
    public ItemStack splitTheItem(int count) {
        if (lit() || count <= 0 || shell.isEmpty()) return ItemStack.EMPTY;
        ItemStack taken = shell;
        shell = ItemStack.EMPTY;
        changed();
        return taken;
    }

    /** For commands that replace the block and must not leave a shell behind, so also while lit. */
    @Override
    public void clearContent() {
        shell = ItemStack.EMPTY;
        changed();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == 0 && !lit() && shell.isEmpty() && isShell(stack);
    }

    @Override
    public boolean canTakeItem(Container target, int slot, ItemStack stack) {
        return false;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return false;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        shell = ItemStack.parseOptional(lookup, tag.getCompound(SHELL));
        fuse = tag.getInt(FUSE);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        if (!shell.isEmpty()) tag.put(SHELL, shell.save(lookup));
        tag.putInt(FUSE, fuse);
    }
}
