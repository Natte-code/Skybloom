package dev.skybloom.neoforge;

import com.mojang.serialization.MapCodec;
import dev.skybloom.Ignition;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** What cakes, mortars and racks share: who placed them, and being lit by hand, by a projectile or by redstone. */
abstract class FuseBlock extends BaseEntityBlock {
    static final BooleanProperty LIT = BlockStateProperties.LIT;

    /** A block entity with a fuse. */
    interface Lightable {
        /** Lights it, once: false if it is lit already or there is nothing to light. */
        boolean light(ServerLevel level, Ignition.Cause cause, @Nullable UUID player);

        /** Who placed it. */
        @Nullable
        UUID owner();

        /** A new block never burns, whatever data its item carried. */
        void placed(@Nullable UUID owner);
    }

    FuseBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected abstract MapCodec<? extends FuseBlock> codec();

    /** Whether lighting it would do anything; known on both sides. */
    abstract boolean canLight(BlockState state);

    static boolean light(Level level, BlockPos pos, Ignition.Cause cause, @Nullable UUID player) {
        return level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof Lightable fuse
                && fuse.light(server, cause, player);
    }

    static void lightByRedstone(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof Lightable fuse) light(level, pos, Ignition.Cause.REDSTONE, fuse.owner());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Lightable fuse) {
            fuse.placed(placer instanceof Player ? placer.getUUID() : null);
        }
    }

    /**
     * What surrounds a new block is looked at one tick later: a command sets the block before its
     * block entity exists, and only then is it certain who placed it and what is inside.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.FLINT_AND_STEEL) && !stack.is(Items.FIRE_CHARGE)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        // Nothing to light, but do not set fire to the block next to it either.
        if (!canLight(state)) return ItemInteractionResult.CONSUME;
        if (light(level, pos, Ignition.Cause.HAND, player.getUUID())) {
            Item item = stack.getItem();
            if (stack.is(Items.FLINT_AND_STEEL)) {
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            } else {
                stack.consume(1, player);
            }
            player.awardStat(Stats.ITEM_USED.get(item));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        BlockPos pos = hit.getBlockPos();
        if (!level.isClientSide && projectile.isOnFire() && projectile.mayInteract(level, pos)) {
            light(level, pos, Ignition.Cause.PROJECTILE, projectile.getOwner() instanceof Player player ? player.getUUID() : null);
        }
    }
}
