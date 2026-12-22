package dev.skybloom.neoforge;

import com.mojang.logging.LogUtils;
import dev.skybloom.Cake;
import dev.skybloom.CakeCodecs;
import dev.skybloom.CakePlan;
import dev.skybloom.Ignition;
import dev.skybloom.Noise;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.UUID;

/** The design of a cake and, once it is lit, how far its show has come. */
final class CakeBlockEntity extends FuseBlockEntity {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String CAKE = "cake", AGE = "age", SEED = "seed";
    private static final int NOT_LIT = -1;

    private Cake cake = Cake.PLAIN;
    /** Ticks since it was lit. Everything up to and including this tick has been fired. */
    private int age = NOT_LIT;
    private long seed;
    /** The same for the whole show, so it is made once and again after loading. */
    @Nullable
    private CakePlan plan;

    CakeBlockEntity(BlockPos pos, BlockState state) {
        super(SkybloomCakes.CAKE_ENTITY.get(), pos, state);
    }

    private CakeBlock block() {
        return (CakeBlock) getBlockState().getBlock();
    }

    @Override
    public boolean light(ServerLevel level, Ignition.Cause cause, @Nullable UUID player) {
        if (lit()) return false;
        start(level);
        ignite(level, Ignition.Kind.CAKE, cause, player, block().size.shots);
        return true;
    }

    private void start(ServerLevel level) {
        age = 0;
        seed = level.random.nextLong();
        plan = null;
    }

    @Override
    public void placed(@Nullable UUID owner) {
        age = NOT_LIT;
        plan = null;
        super.placed(owner);
    }

    void tick(ServerLevel level) {
        // Set to lit by a command.
        if (age < 0) start(level);
        if (plan == null) plan = CakePlan.of(block().size, cake, seed);
        age++;
        // Only that it must be saved; nothing around it needs to know.
        level.blockEntityChanged(worldPosition);
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + block().height() + 0.1, z = worldPosition.getZ() + 0.5;
        double yaw = getBlockState().getValue(CakeBlock.FACING).toYRot();
        long now = Math.max(0L, level.getGameTime());
        for (CakePlan.Shot shot : plan.at(age)) Shells.fire(level, () -> shot.fire(x, y, z, yaw, now));
        if (plan.done(age)) {
            level.removeBlock(worldPosition, false);
            SkybloomSounds.play(level, worldPosition, Noise.BURN_OUT, 0.4f, 0.8f);
            smoke(level, x, y, z, 12);
        } else if (age < CakePlan.FUSE_TICKS && age % 3 == 0) {
            smoke(level, x, y, z, 1);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        cake = tag.contains(CAKE) ? read(tag.get(CAKE), lookup) : Cake.PLAIN;
        age = tag.contains(AGE, Tag.TAG_ANY_NUMERIC) ? tag.getInt(AGE) : NOT_LIT;
        seed = tag.getLong(SEED);
        plan = null;
    }

    private static Cake read(Tag tag, HolderLookup.Provider lookup) {
        try {
            return CakeCodecs.CAKE.parse(lookup.createSerializationContext(NbtOps.INSTANCE), tag)
                    .resultOrPartial(error -> LOGGER.warn("Skybloom: malformed cake: {}", error)).orElse(Cake.PLAIN);
        } catch (IllegalArgumentException malformed) {
            LOGGER.warn("Skybloom: malformed cake: {}", malformed.getMessage());
            return Cake.PLAIN;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put(CAKE, CakeCodecs.CAKE.encodeStart(lookup.createSerializationContext(NbtOps.INSTANCE), cake).getOrThrow());
        tag.putInt(AGE, age);
        tag.putLong(SEED, seed);
    }

    /** The client needs the design and the name for pick block, but not who placed it or what comes next. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        CompoundTag tag = saveWithoutMetadata(lookup);
        tag.remove(OWNER);
        tag.remove(AGE);
        tag.remove(SEED);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Cake design = input.get(SkybloomCakes.CAKE_DESIGN.get());
        if (design != null) cake = design;
        plan = null;
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(SkybloomCakes.CAKE_DESIGN.get(), cake);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(CAKE);
    }
}
