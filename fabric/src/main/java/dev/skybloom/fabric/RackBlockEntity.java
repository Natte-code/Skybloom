package dev.skybloom.fabric;

import dev.skybloom.Ignition;
import dev.skybloom.Rack;
import dev.skybloom.RackRun;
import dev.skybloom.RackView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.LockableContainerBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.UUID;
import java.util.stream.IntStream;

/** The rockets in one Launch Rack, its settings and, while it is lit, how far it has come. */
final class RackBlockEntity extends LockableContainerBlockEntity implements SidedInventory, Fuse.Lightable {
    private static final int[] SLOTS = IntStream.range(0, Rack.TUBES).toArray();

    private DefaultedList<ItemStack> rockets = DefaultedList.ofSize(Rack.TUBES, ItemStack.EMPTY);
    private Rack.Settings settings = Rack.Settings.DEFAULT;
    private UUID owner;
    /** Who lit it; with redstone that is the owner. */
    private UUID igniter;
    /** What is left to fire, or null. */
    private RackRun run;
    /** Redstone strength that has just arrived and is acted on in the next tick; 0 for none. */
    private int signal;

    RackBlockEntity(BlockPos pos, BlockState state) {
        super(SkybloomRack.ENTITY, pos, state);
    }

    static boolean isRocket(ItemStack stack) {
        return stack.isOf(SkybloomItems.ROCKET) || stack.isOf(Items.FIREWORK_ROCKET);
    }

    /** A new rack is never burning, whatever data the item carried. */
    void placed(UUID player) {
        owner = player;
        run = null;
        signal = 0;
        markDirty();
    }

    RackView.State view() {
        return new RackView.State(settings, getCachedState().get(RackBlock.WATERPROOF));
    }

    /** A rack that is firing keeps its order and pace; only the angle changes at once. */
    void choose(Rack.Settings settings) {
        this.settings = settings;
        markDirty();
    }

    private boolean isLit() {
        BlockState state = world.getBlockState(pos);
        return state.isOf(SkybloomRack.BLOCK) && state.get(RackBlock.LIT);
    }

    private void setLit(boolean lit) {
        BlockState state = world.getBlockState(pos);
        // The new state is what starts and stops the ticker.
        if (state.isOf(SkybloomRack.BLOCK)) world.setBlockState(pos, state.with(RackBlock.LIT, lit));
        markDirty();
    }

    /** Lights it by hand or with an arrow. */
    @Override public void light(Ignition.Cause cause, UUID player) {
        if (world instanceof ServerWorld server && !isLit() && loaded() != 0) begin(server, cause, player, Rack.NO_SIGNAL);
    }

    /**
     * Power has come on. While redstone dust settles its strength can still change within the same
     * tick, so the rack acts on what it is in the next one.
     */
    void signal(int strength) {
        if (isLit()) return;
        signal = strength;
        setLit(true);
    }

    private void begin(ServerWorld server, Ignition.Cause cause, UUID player, int strength) {
        BlockState state = server.getBlockState(pos);
        if (RackBlock.wet(server, pos, state)) {
            fizzle(server, pos);
        } else {
            igniter = player;
            run = RackRun.start(settings, loaded(), strength, server.random.nextLong());
        }
        setLit(run != null);
        if (run == null || run.shots() == 0) return;
        Fuse.hiss(server, pos, state);
        new Ignition(Ignition.Kind.RACK, cause, player, run.shots(), server.getServer().getTicks()).tell();
    }

    static void fizzle(World world, BlockPos pos) {
        world.playSound(null, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 0.5f, 1.5f);
    }

    /** Only while lit. */
    void tick(ServerWorld server) {
        if (signal > 0) {
            int now = RackBlock.power(server, pos, server.getBlockState(pos)), then = signal;
            signal = 0;
            begin(server, Ignition.Cause.REDSTONE, owner, now > 0 ? now : then);
            return;
        }
        if (run == null) {
            setLit(false);
            return;
        }
        int due = run.tick();
        boolean done = run.done();
        if (done) run = null;
        server.markDirty(pos);
        for (int tube = 0; tube < Rack.TUBES; tube++) if ((due >> tube & 1) != 0) fire(server, tube);
        if (due == 0 && server.getTime() % 3 == 0) Fuse.smoke(server, pos, RackBlock.HEIGHT, 1);
        if (!done) return;
        setLit(false);
        if (server.getBlockState(pos).getBlock() instanceof RackBlock block) block.pulse(server, pos, true);
    }

    /** Fires what is in the tube now, if anything. The rocket leaves the rack before it enters the world. */
    private void fire(ServerWorld server, int tube) {
        if (!isRocket(getStack(tube))) return;
        ItemStack rocket = removeStack(tube, 1);
        Direction front = getCachedState().get(RackBlock.FACING);
        double[] at = Rack.tube(tube, front.getOffsetX(), front.getOffsetZ());
        double x = pos.getX() + 0.5 + at[0], y = pos.getY() + RackBlock.HEIGHT, z = pos.getZ() + 0.5 + at[1];
        Entity shooter = igniter == null ? null : server.getServer().getPlayerManager().getPlayer(igniter);
        FireworkRocketEntity firework;
        if (settings.angle() == Rack.Angle.STRAIGHT) {
            firework = new FireworkRocketEntity(server, shooter, x, y, z, rocket);
        } else {
            firework = new FireworkRocketEntity(server, rocket, shooter, x, y, z, true);
            double[] way = Rack.direction(settings.angle(), front.getOffsetX(), front.getOffsetZ());
            FireworksComponent powder = rocket.get(DataComponentTypes.FIREWORKS);
            firework.setVelocity(way[0], way[1], way[2], (float) Rack.speed(powder == null ? 0 : powder.flightDuration()), 0);
        }
        server.spawnEntity(firework);
        Fuse.smoke(server, pos, RackBlock.HEIGHT, 3);
    }

    /** The tubes with a rocket. */
    private int loaded() {
        int loaded = 0;
        for (int tube = 0; tube < Rack.TUBES; tube++) if (isRocket(getStack(tube))) loaded |= 1 << tube;
        return loaded;
    }

    @Override public int size() {
        return Rack.TUBES;
    }

    @Override public boolean isValid(int slot, ItemStack stack) {
        return isRocket(stack);
    }

    @Override public int[] getAvailableSlots(Direction side) {
        return SLOTS;
    }

    /** Hoppers and pipes. */
    @Override public boolean canInsert(int slot, ItemStack stack, Direction side) {
        int[] same = new int[Rack.TUBES];
        for (int tube = 0; tube < Rack.TUBES; tube++) {
            ItemStack held = getStack(tube);
            same[tube] = held.isEmpty() ? 0 : ItemStack.areItemsAndComponentsEqual(held, stack) ? held.getCount() : Rack.OTHER;
        }
        return Rack.spreads(same, slot);
    }

    @Override public boolean canExtract(int slot, ItemStack stack, Direction side) {
        return true;
    }

    @Override public void clear() {
        super.clear();
        markDirty();
    }

    @Override protected DefaultedList<ItemStack> getHeldStacks() {
        return rockets;
    }

    @Override protected void setHeldStacks(DefaultedList<ItemStack> stacks) {
        rockets = stacks;
    }

    @Override protected Text getContainerName() {
        return Text.translatable("block.skybloom." + Rack.ID);
    }

    @Override protected ScreenHandler createScreenHandler(int syncId, PlayerInventory player) {
        return new RackMenu(syncId, player, this, this);
    }

    void showLoaded() {
        if (world == null || world.isClient || isRemoved()) return;
        BlockState state = world.getBlockState(pos);
        if (state.isOf(SkybloomRack.BLOCK) && state.get(RackBlock.LOADED) == isEmpty()) {
            world.setBlockState(pos, state.with(RackBlock.LOADED, !isEmpty()), Block.NOTIFY_LISTENERS);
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
        Inventories.writeNbt(nbt, rockets, lookup);
        nbt.putString("mode", Rack.name(settings.mode()));
        nbt.putString("fuse", Rack.name(settings.fuse()));
        nbt.putString("angle", Rack.name(settings.angle()));
        if (owner != null) nbt.putUuid("owner", owner);
        if (run != null) nbt.putIntArray("run", run.save());
        if (run != null && igniter != null) nbt.putUuid("igniter", igniter);
        if (signal > 0) nbt.putInt("signal", signal);
    }

    @Override protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.readNbt(nbt, lookup);
        rockets = DefaultedList.ofSize(Rack.TUBES, ItemStack.EMPTY);
        Inventories.readNbt(nbt, rockets, lookup);
        settings = Rack.Settings.named(nbt.getString("mode"), nbt.getString("fuse"), nbt.getString("angle"));
        owner = nbt.containsUuid("owner") ? nbt.getUuid("owner") : null;
        run = RackRun.load(nbt.getIntArray("run"));
        igniter = nbt.containsUuid("igniter") ? nbt.getUuid("igniter") : owner;
        signal = Math.clamp(nbt.getInt("signal"), 0, 15);
    }
}
