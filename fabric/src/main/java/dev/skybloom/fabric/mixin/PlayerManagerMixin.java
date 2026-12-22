package dev.skybloom.fabric.mixin;

import dev.skybloom.fabric.Skybloom;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerManager.class)
abstract class PlayerManagerMixin {
    @Inject(method = "remove", at = @At("HEAD"))
    private void skybloom$leave(ServerPlayerEntity player, CallbackInfo info) {
        Skybloom.leaving.accept(player);
    }
}
