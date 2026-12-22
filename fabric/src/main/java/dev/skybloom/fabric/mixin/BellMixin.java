package dev.skybloom.fabric.mixin;

import dev.skybloom.fabric.VillageParties;
import net.minecraft.block.BellBlock;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BellBlock.class)
abstract class BellMixin {
    /** By hand or with an arrow; redstone has no player. */
    @Inject(method = "ring(Lnet/minecraft/world/World;Lnet/minecraft/block/BlockState;Lnet/minecraft/util/hit/BlockHitResult;Lnet/minecraft/entity/player/PlayerEntity;Z)Z", at = @At("RETURN"))
    private void skybloom$ring(World world, BlockState state, BlockHitResult hit, PlayerEntity player, boolean checkPlace, CallbackInfoReturnable<Boolean> info) {
        if (info.getReturnValue() && player != null && world instanceof ServerWorld server) VillageParties.ring(server, hit.getBlockPos(), player);
    }
}
