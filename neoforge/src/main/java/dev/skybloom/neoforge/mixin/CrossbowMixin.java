package dev.skybloom.neoforge.mixin;

import dev.skybloom.neoforge.SkybloomItems;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/** Crossbows only know vanilla's rocket item, in four places. In each, ours is treated the same. */
@Mixin(CrossbowItem.class)
abstract class CrossbowMixin {
    /** May be loaded from the hand, as vanilla's. */
    @Inject(method = "getSupportedHeldProjectiles", at = @At("RETURN"), cancellable = true)
    private void skybloom$load(CallbackInfoReturnable<Predicate<ItemStack>> info) {
        info.setReturnValue(info.getReturnValue().or(stack -> stack.is(SkybloomItems.ROCKET.get())));
    }

    @Inject(method = "getShootingPower", at = @At("RETURN"), cancellable = true)
    private static void skybloom$speed(ChargedProjectiles loaded, CallbackInfoReturnable<Float> info) {
        if (loaded.contains(SkybloomItems.ROCKET.get())) info.setReturnValue(1.6f);
    }

    /** Otherwise it would leave as an arrow. */
    @Inject(method = "createProjectile", at = @At("HEAD"), cancellable = true)
    private void skybloom$shoot(Level level, LivingEntity shooter, ItemStack weapon, ItemStack projectile, boolean critical,
                                CallbackInfoReturnable<Projectile> info) {
        if (projectile.is(SkybloomItems.ROCKET.get())) {
            info.setReturnValue(new FireworkRocketEntity(level, projectile, shooter, shooter.getX(), shooter.getEyeY() - 0.15f, shooter.getZ(), true));
        }
    }

    @Inject(method = "getDurabilityUse", at = @At("HEAD"), cancellable = true)
    private void skybloom$wear(ItemStack projectile, CallbackInfoReturnable<Integer> info) {
        if (projectile.is(SkybloomItems.ROCKET.get())) info.setReturnValue(3);
    }
}
