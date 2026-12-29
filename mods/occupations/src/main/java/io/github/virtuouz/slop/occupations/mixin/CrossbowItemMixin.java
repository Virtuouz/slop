package io.github.virtuouz.slop.occupations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.occupations.skill.Rockets;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CrossbowItem.class)
abstract class CrossbowItemMixin {
    @ModifyExpressionValue(
            method = "tryLoadProjectiles",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;getProjectile(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack slop_occupations$load(
            ItemStack usual, LivingEntity shooter, ItemStack bow) {
        return Rockets.uses(shooter) ? Rockets.rocket() : usual;
    }

    /** Rockets fly straight. An arrow's high aim would send them over the player's head. */
    @Inject(method = "shootProjectile", at = @At("RETURN"))
    private void slop_occupations$aim(
            LivingEntity shooter,
            Projectile projectile,
            int index,
            float speed,
            float spread,
            float angle,
            LivingEntity target,
            CallbackInfo ci) {
        if (projectile instanceof FireworkRocketEntity && Rockets.uses(shooter)) {
            projectile.setAttached(Rockets.SHOT, true);
            if (target == null) {
                return;
            }
            Vec3 line =
                    target.position()
                            .add(0, target.getBbHeight() * 0.5, 0)
                            .subtract(projectile.position())
                            .yRot((float) Math.toRadians(angle));
            projectile.shoot(line.x, line.y, line.z, 0.7F, 0);
        }
    }
}
