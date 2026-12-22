package dev.skybloom.fabric.mixin;

import dev.skybloom.fabric.BoostingRocket;
import dev.skybloom.fabric.SkybloomItems;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A rocket with vanilla stars bursts when it hits a block. So does one with ours. */
@Mixin(FireworkRocketEntity.class)
abstract class FireworkMixin implements BoostingRocket {
    @Shadow private int life;

    @Shadow private boolean wasShotByEntity() {
        throw new AssertionError();
    }

    @Override public boolean skybloom$boosting() {
        return wasShotByEntity();
    }

    @Override public int skybloom$life() {
        return life;
    }

    /** Not while it pushes someone gliding, who would lose the rest of the boost by brushing the ground. */
    @Inject(method = "hasExplosionEffects", at = @At("RETURN"), cancellable = true)
    private void skybloom$burst(CallbackInfoReturnable<Boolean> info) {
        var rocket = ((FireworkRocketEntity) (Object) this).getStack().get(SkybloomItems.ROCKET_DESIGN);
        if (rocket != null && !rocket.stages().isEmpty() && !wasShotByEntity()) info.setReturnValue(true);
    }
}
