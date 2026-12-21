package dev.skybloom.fabric;

import dev.skybloom.Ignition;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

import java.util.UUID;

/** What cakes and mortars have in common: how they are lit, following vanilla's TNT. */
final class Fuse {
    /** A block entity with a fuse. */
    interface Lightable {
        /** Lights it once. Does nothing if it is burning already or there is nothing to fire. */
        void light(Ignition.Cause cause, UUID player);
    }

    private Fuse() {}

    static boolean isLighter(ItemStack stack) {
        return stack.isOf(Items.FLINT_AND_STEEL) || stack.isOf(Items.FIRE_CHARGE);
    }

    /**
     * Using a lighter on the block. Nothing is spent if it cannot be lit, and the click still
     * counts as used, or the lighter would set fire to the air beside it.
     */
    static ItemActionResult use(ItemStack stack, World world, BlockPos pos, PlayerEntity player, Hand hand, boolean ready) {
        if (!ready) return ItemActionResult.CONSUME;
        if (world.getBlockEntity(pos) instanceof Lightable fuse) fuse.light(Ignition.Cause.HAND, player.getUuid());
        Item item = stack.getItem();
        if (stack.isOf(Items.FLINT_AND_STEEL)) stack.damage(1, player, LivingEntity.getSlotForHand(hand));
        else stack.decrementUnlessCreative(1, player);
        player.incrementStat(Stats.USED.getOrCreateStat(item));
        return ItemActionResult.success(world.isClient);
    }

    static void hit(World world, BlockHitResult hit, ProjectileEntity projectile) {
        BlockPos pos = hit.getBlockPos();
        if (!world.isClient && projectile.isOnFire() && projectile.canModifyAt(world, pos)
                && world.getBlockEntity(pos) instanceof Lightable fuse) {
            fuse.light(Ignition.Cause.PROJECTILE, projectile.getOwner() instanceof PlayerEntity player ? player.getUuid() : null);
        }
    }

    static void hiss(World world, BlockPos pos, BlockState state) {
        world.playSound(null, pos, SoundEvents.ENTITY_TNT_PRIMED, SoundCategory.BLOCKS, 1, 1);
        world.emitGameEvent(GameEvent.PRIME_FUSE, pos, GameEvent.Emitter.of(state));
    }

    static void smoke(ServerWorld world, BlockPos pos, double height, int count) {
        world.spawnParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + height, pos.getZ() + 0.5, count, 0.05, 0.02, 0.05, 0.01);
    }
}
