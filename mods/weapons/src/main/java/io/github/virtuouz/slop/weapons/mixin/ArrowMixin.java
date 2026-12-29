package io.github.virtuouz.slop.weapons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.weapons.impl.BowWeapon;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractArrow.class)
public abstract class ArrowMixin {
    @WrapOperation(
            method = "onHitEntity",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean slopWeapons$hit(
            Entity entity, DamageSource source, float amount, Operation<Boolean> original) {
        if (!(entity instanceof LivingEntity target)
                || !(source.getEntity() instanceof ServerPlayer shooter))
            return original.call(entity, source, amount);
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        ItemStack weapon = arrow.getWeaponItem();
        if (weapon != null && weapon.getItem() instanceof BowWeapon) {
            var far = BowWeapon.limbs(weapon, shooter.registryAccess()).far();
            var blocks = Volley.flown(arrow, target);
            if (far.isPresent() && blocks.isPresent())
                amount *= (float) far.get().factor(blocks.getAsDouble());
        }
        float before = target.getHealth();
        boolean hit = original.call(entity, source, amount);
        if (hit
                && Volley.hit(arrow, target, before - target.getHealth())
                && target instanceof Mob mob) Stagger.add(mob, shooter, BowWeapon.STAGGER);
        return hit;
    }
}
