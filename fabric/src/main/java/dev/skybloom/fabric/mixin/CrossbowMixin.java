package dev.skybloom.fabric.mixin;

import dev.skybloom.fabric.SkybloomItems;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/** Crossbows only know vanilla's rocket item, in four places. In each, ours is treated the same. */
@Mixin(CrossbowItem.class)
abstract class CrossbowMixin {
    /** May be loaded from the hand, as vanilla's. */
    @Inject(method = "getHeldProjectiles", at = @At("RETURN"), cancellable = true)
    private void skybloom$load(CallbackInfoReturnable<Predicate<ItemStack>> info) {
        info.setReturnValue(info.getReturnValue().or(stack -> stack.isOf(SkybloomItems.ROCKET)));
    }

    @Inject(method = "getSpeed", at = @At("RETURN"), cancellable = true)
    private static void skybloom$speed(ChargedProjectilesComponent loaded, CallbackInfoReturnable<Float> info) {
        if (loaded.contains(SkybloomItems.ROCKET)) info.setReturnValue(1.6f);
    }

    /** Otherwise it would leave as an arrow. */
    @Inject(method = "createArrowEntity", at = @At("HEAD"), cancellable = true)
    private void skybloom$shoot(World world, LivingEntity shooter, ItemStack weapon, ItemStack projectile, boolean critical,
                                CallbackInfoReturnable<ProjectileEntity> info) {
        if (projectile.isOf(SkybloomItems.ROCKET)) {
            info.setReturnValue(new FireworkRocketEntity(world, projectile, shooter, shooter.getX(), shooter.getEyeY() - 0.15f, shooter.getZ(), true));
        }
    }

    @Inject(method = "getWeaponStackDamage", at = @At("HEAD"), cancellable = true)
    private void skybloom$wear(ItemStack projectile, CallbackInfoReturnable<Integer> info) {
        if (projectile.isOf(SkybloomItems.ROCKET)) info.setReturnValue(3);
    }
}
