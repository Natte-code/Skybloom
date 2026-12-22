package dev.skybloom.neoforge.mixin;

import dev.skybloom.neoforge.BoostingRocket;
import dev.skybloom.neoforge.SkybloomItems;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A rocket with vanilla stars bursts when it hits a block. So does one with ours. */
@Mixin(FireworkRocketEntity.class)
abstract class FireworkMixin implements BoostingRocket {
    @Shadow
    private boolean isAttachedToEntity() {
        throw new AssertionError();
    }

    @Override
    public boolean skybloom$boosting() {
        return isAttachedToEntity();
    }

    /** Not while it pushes someone gliding, who would lose the rest of the boost by brushing the ground. */
    @Inject(method = "hasExplosion", at = @At("RETURN"), cancellable = true)
    private void skybloom$burst(CallbackInfoReturnable<Boolean> info) {
        var rocket = ((FireworkRocketEntity) (Object) this).getItem().get(SkybloomItems.ROCKET_DESIGN.get());
        if (rocket != null && !rocket.stages().isEmpty() && !isAttachedToEntity()) info.setReturnValue(true);
    }
}
