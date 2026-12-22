package dev.skybloom.neoforge;

import dev.skybloom.Ignition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Remembers who placed a cake or a mortar, who is then responsible when redstone lights it. */
abstract class FuseBlockEntity extends BlockEntity implements FuseBlock.Lightable {
    static final String OWNER = "owner";
    @Nullable
    private UUID owner;

    FuseBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Nullable
    @Override
    public UUID owner() {
        return owner;
    }

    @Override
    public void placed(@Nullable UUID owner) {
        this.owner = owner;
        setChanged();
    }

    boolean lit() {
        return getBlockState().getValue(FuseBlock.LIT);
    }

    /** The visible part of lighting it. What the ticker needs must be set before. */
    void ignite(ServerLevel level, Ignition.Kind kind, Ignition.Cause cause, @Nullable UUID player, int shots) {
        level.setBlock(worldPosition, getBlockState().setValue(FuseBlock.LIT, true), Block.UPDATE_ALL);
        setChanged();
        burn(level, worldPosition, kind, cause, player, shots);
    }

    /** The hiss, and telling everyone who wants to know. */
    static void burn(ServerLevel level, BlockPos pos, Ignition.Kind kind, Ignition.Cause cause, @Nullable UUID player, int shots) {
        level.playSound(null, pos, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1, 1);
        level.gameEvent(GameEvent.PRIME_FUSE, pos, GameEvent.Context.of(level.getBlockState(pos)));
        new Ignition(kind, cause, player, shots, level.getServer().getTickCount()).tell();
    }

    static void smoke(ServerLevel level, double x, double y, double z, int count) {
        level.sendParticles(ParticleTypes.SMOKE, x, y, z, count, 0.1, 0.05, 0.1, 0.01);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        owner = tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        if (owner != null) tag.putUUID(OWNER, owner);
    }
}
