package dev.skybloom.neoforge;

import dev.skybloom.Ignition;
import dev.skybloom.Rack;
import dev.skybloom.RackRun;
import dev.skybloom.RackView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.stream.IntStream;

/** The rockets in one Launch Rack, its settings and, while it is lit, how far it has come. */
final class RackBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, FuseBlock.Lightable {
    private static final int[] SLOTS = IntStream.range(0, Rack.TUBES).toArray();
    private static final String MODE = "mode", FUSE = "fuse", ANGLE = "angle", RUN = "run", IGNITER = "igniter", SIGNAL = "signal";

    private NonNullList<ItemStack> rockets = NonNullList.withSize(Rack.TUBES, ItemStack.EMPTY);
    private Rack.Settings settings = Rack.Settings.DEFAULT;
    @Nullable
    private UUID owner;
    /** Who lit it; with redstone that is the owner. */
    @Nullable
    private UUID igniter;
    /** What is left to fire. */
    @Nullable
    private RackRun run;
    /** Redstone strength that has just arrived and is acted on in the next tick; 0 for none. */
    private int signal;

    RackBlockEntity(BlockPos pos, BlockState state) {
        super(SkybloomRack.ENTITY.get(), pos, state);
    }

    static boolean isRocket(ItemStack stack) {
        return stack.is(SkybloomItems.ROCKET.get()) || stack.is(Items.FIREWORK_ROCKET);
    }

    @Nullable
    @Override
    public UUID owner() {
        return owner;
    }

    @Override
    public void placed(@Nullable UUID owner) {
        this.owner = owner;
        run = null;
        signal = 0;
        setChanged();
    }

    RackView.State view() {
        return new RackView.State(settings, getBlockState().getValue(RackBlock.WATERPROOF));
    }

    /** A rack that is firing keeps its order and pace; only the angle changes at once. */
    void choose(Rack.Settings settings) {
        this.settings = settings;
        setChanged();
    }

    private boolean lit() {
        BlockState state = level.getBlockState(worldPosition);
        return state.getBlock() instanceof RackBlock && state.getValue(FuseBlock.LIT);
    }

    private void setLit(boolean lit) {
        BlockState state = level.getBlockState(worldPosition);
        // The new state is what starts and stops the ticker.
        if (state.getBlock() instanceof RackBlock) level.setBlock(worldPosition, state.setValue(FuseBlock.LIT, lit), Block.UPDATE_ALL);
        setChanged();
    }

    /** By hand or with an arrow. */
    @Override
    public boolean light(ServerLevel level, Ignition.Cause cause, @Nullable UUID player) {
        return !lit() && loaded() != 0 && begin(level, cause, player, Rack.NO_SIGNAL);
    }

    /**
     * Power has come on. While redstone dust settles its strength can still change within the same
     * tick, so the rack acts on what it is in the next one.
     */
    void signal(int strength) {
        if (lit()) return;
        signal = strength;
        setLit(true);
    }

    private boolean begin(ServerLevel level, Ignition.Cause cause, @Nullable UUID player, int strength) {
        if (RackBlock.wet(level, worldPosition, level.getBlockState(worldPosition))) {
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.5f);
        } else {
            igniter = player;
            run = RackRun.start(settings, loaded(), strength, level.random.nextLong());
        }
        setLit(run != null);
        if (run == null) return false;
        if (run.shots() > 0) FuseBlockEntity.burn(level, worldPosition, Ignition.Kind.RACK, cause, player, run.shots());
        return true;
    }

    /** Only while lit. */
    void tick(ServerLevel level) {
        if (signal > 0) {
            int now = RackBlock.power(level, worldPosition, level.getBlockState(worldPosition)), then = signal;
            signal = 0;
            begin(level, Ignition.Cause.REDSTONE, owner, now > 0 ? now : then);
            return;
        }
        if (run == null) {
            setLit(false);
            return;
        }
        int due = run.tick();
        boolean done = run.done();
        if (done) run = null;
        level.blockEntityChanged(worldPosition);
        for (int tube = 0; tube < Rack.TUBES; tube++) if ((due >> tube & 1) != 0) fire(level, tube);
        if (due == 0 && level.getGameTime() % 3 == 0) smoke(level, 1);
        if (!done) return;
        setLit(false);
        if (level.getBlockState(worldPosition).getBlock() instanceof RackBlock block) block.pulse(level, worldPosition, true);
    }

    private void smoke(ServerLevel level, int count) {
        FuseBlockEntity.smoke(level, worldPosition.getX() + 0.5, worldPosition.getY() + RackBlock.HEIGHT, worldPosition.getZ() + 0.5, count);
    }

    /** Fires what is in the tube now, if anything. The rocket leaves the rack before it enters the world. */
    private void fire(ServerLevel level, int tube) {
        if (!isRocket(getItem(tube))) return;
        ItemStack rocket = removeItem(tube, 1);
        Direction front = getBlockState().getValue(RackBlock.FACING);
        double[] at = Rack.tube(tube, front.getStepX(), front.getStepZ());
        double x = worldPosition.getX() + 0.5 + at[0], y = worldPosition.getY() + RackBlock.HEIGHT, z = worldPosition.getZ() + 0.5 + at[1];
        Entity shooter = igniter == null ? null : level.getServer().getPlayerList().getPlayer(igniter);
        FireworkRocketEntity firework;
        if (settings.angle() == Rack.Angle.STRAIGHT) {
            firework = new FireworkRocketEntity(level, shooter, x, y, z, rocket);
        } else {
            firework = new FireworkRocketEntity(level, rocket, shooter, x, y, z, true);
            double[] way = Rack.direction(settings.angle(), front.getStepX(), front.getStepZ());
            Fireworks powder = rocket.get(DataComponents.FIREWORKS);
            firework.shoot(way[0], way[1], way[2], (float) Rack.speed(powder == null ? 0 : powder.flightDuration()), 0);
        }
        level.addFreshEntity(firework);
        smoke(level, 3);
    }

    /** The tubes with a rocket. */
    private int loaded() {
        int loaded = 0;
        for (int tube = 0; tube < Rack.TUBES; tube++) if (isRocket(getItem(tube))) loaded |= 1 << tube;
        return loaded;
    }

    @Override
    public int getContainerSize() {
        return Rack.TUBES;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isRocket(stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOTS;
    }

    /** Hoppers and pipes. */
    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        int[] same = new int[Rack.TUBES];
        for (int tube = 0; tube < Rack.TUBES; tube++) {
            ItemStack held = getItem(tube);
            same[tube] = held.isEmpty() ? 0 : ItemStack.isSameItemSameComponents(held, stack) ? held.getCount() : Rack.OTHER;
        }
        return Rack.spreads(same, slot);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return true;
    }

    @Override
    public void clearContent() {
        super.clearContent();
        setChanged();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return rockets;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        rockets = items;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.skybloom." + Rack.ID);
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new RackMenu(id, inventory, this, this);
    }

    /** Makes the block look like what is inside. */
    void showLoaded() {
        if (level == null || level.isClientSide || isRemoved()) return;
        BlockState state = level.getBlockState(worldPosition);
        if (state.getBlock() instanceof RackBlock && state.getValue(RackBlock.LOADED) == isEmpty()) {
            level.setBlock(worldPosition, state.setValue(RackBlock.LOADED, !isEmpty()), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void setChanged() {
        showLoaded();
        super.setChanged();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        rockets = NonNullList.withSize(Rack.TUBES, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, rockets, lookup);
        settings = Rack.Settings.named(tag.getString(MODE), tag.getString(FUSE), tag.getString(ANGLE));
        owner = tag.hasUUID(FuseBlockEntity.OWNER) ? tag.getUUID(FuseBlockEntity.OWNER) : null;
        run = RackRun.load(tag.getIntArray(RUN));
        igniter = tag.hasUUID(IGNITER) ? tag.getUUID(IGNITER) : owner;
        signal = Math.clamp(tag.getInt(SIGNAL), 0, 15);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        ContainerHelper.saveAllItems(tag, rockets, lookup);
        tag.putString(MODE, Rack.name(settings.mode()));
        tag.putString(FUSE, Rack.name(settings.fuse()));
        tag.putString(ANGLE, Rack.name(settings.angle()));
        if (owner != null) tag.putUUID(FuseBlockEntity.OWNER, owner);
        if (run != null) tag.putIntArray(RUN, run.save());
        if (run != null && igniter != null) tag.putUUID(IGNITER, igniter);
        if (signal > 0) tag.putInt(SIGNAL, signal);
    }
}
