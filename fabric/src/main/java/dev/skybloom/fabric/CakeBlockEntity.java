package dev.skybloom.fabric;

import dev.skybloom.Cake;
import dev.skybloom.CakeCodecs;
import dev.skybloom.CakePlan;
import dev.skybloom.Ignition;
import dev.skybloom.Noise;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.component.ComponentMap;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

/** The design of one cake and, once it is lit, how far its show has come. */
final class CakeBlockEntity extends BlockEntity implements Fuse.Lightable {
    private Cake cake = Cake.PLAIN;
    private UUID owner;
    /** Ticks since it was lit, or -1. */
    private int age = -1;
    private long seed;
    /** Made when first needed; the seed gives the same one after loading. */
    private CakePlan plan;

    CakeBlockEntity(BlockPos pos, BlockState state) {
        super(SkybloomCakes.CAKE_ENTITY, pos, state);
    }

    UUID owner() {
        return owner;
    }

    /** A new box is never burning, whatever data the item carried. */
    void placed(UUID player) {
        owner = player;
        age = -1;
        plan = null;
        markDirty();
    }

    @Override public void light(Ignition.Cause cause, UUID player) {
        if (!(world instanceof ServerWorld server)) return;
        BlockState state = server.getBlockState(pos);
        if (!(state.getBlock() instanceof CakeBlock block) || state.get(CakeBlock.LIT)) return;
        start(server);
        // The new state is what starts the ticker.
        server.setBlockState(pos, state.with(CakeBlock.LIT, true));
        markDirty();
        Fuse.hiss(server, pos, state);
        new Ignition(Ignition.Kind.CAKE, cause, player, block.size.shots, server.getServer().getTicks()).tell();
    }

    private void start(ServerWorld server) {
        age = 0;
        seed = server.random.nextLong();
        plan = null;
    }

    /** Only while lit. */
    void tick(ServerWorld server) {
        BlockState state = getCachedState();
        if (!(state.getBlock() instanceof CakeBlock block)) return;
        // Set to lit by a command.
        if (age < 0) start(server);
        if (plan == null) plan = CakePlan.of(block.size, cake, seed);
        age++;
        server.markDirty(pos);
        double top = block.height() + 0.1;
        if (age < CakePlan.FUSE_TICKS && age % 3 == 0) Fuse.smoke(server, pos, top, 1);
        for (CakePlan.Shot shot : plan.at(age)) {
            Shells.fire(server, () -> shot.fire(pos.getX() + 0.5, pos.getY() + top, pos.getZ() + 0.5,
                state.get(CakeBlock.FACING).asRotation(), server.getTime()));
        }
        if (plan.done(age)) {
            server.removeBlock(pos, false);
            SkybloomSounds.play(server, pos, Noise.BURN_OUT, 0.4f, 0.8f);
            server.spawnParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5,
                8, 0.25, 0.15, 0.25, 0.01);
        }
    }

    @Override protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.writeNbt(nbt, lookup);
        CakeCodecs.CAKE.encodeStart(NbtOps.INSTANCE, cake).result().ifPresent(data -> nbt.put("cake", data));
        if (owner != null) nbt.putUuid("owner", owner);
        nbt.putInt("age", age);
        nbt.putLong("seed", seed);
    }

    @Override protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.readNbt(nbt, lookup);
        cake = CakeCodecs.CAKE.parse(NbtOps.INSTANCE, nbt.getCompound("cake")).result().orElse(Cake.PLAIN);
        owner = nbt.containsUuid("owner") ? nbt.getUuid("owner") : null;
        age = nbt.contains("age", NbtElement.NUMBER_TYPE) ? nbt.getInt("age") : -1;
        seed = nbt.getLong("seed");
        plan = null;
    }

    /** Clients get the design and the name, for pick block, but not who placed it or what comes next. */
    @Override public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup lookup) {
        NbtCompound nbt = createNbt(lookup);
        for (String key : new String[] {"owner", "age", "seed"}) nbt.remove(key);
        return nbt;
    }

    @Override public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override protected void readComponents(ComponentsAccess components) {
        super.readComponents(components);
        cake = components.getOrDefault(SkybloomCakes.CAKE, Cake.PLAIN);
        plan = null;
    }

    @Override protected void addComponents(ComponentMap.Builder components) {
        super.addComponents(components);
        components.add(SkybloomCakes.CAKE, cake);
    }

    /** Already in the item's component. */
    @SuppressWarnings("deprecation")
    @Override public void removeFromCopiedStackNbt(NbtCompound nbt) {
        for (String key : new String[] {"cake", "owner", "age", "seed"}) nbt.remove(key);
    }
}
