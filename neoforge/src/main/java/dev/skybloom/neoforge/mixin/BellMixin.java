package dev.skybloom.neoforge.mixin;

import dev.skybloom.neoforge.VillageParties;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BellBlock.class)
abstract class BellMixin {
    /** By hand or with an arrow; redstone has no player. */
    @Inject(method = "onHit", at = @At("RETURN"))
    private void skybloom$ring(Level level, BlockState state, BlockHitResult hit, Player player, boolean checkPlace, CallbackInfoReturnable<Boolean> info) {
        if (info.getReturnValue() && player != null && level instanceof ServerLevel server) VillageParties.ring(server, hit.getBlockPos(), player);
    }
}
