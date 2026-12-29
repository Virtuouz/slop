package io.github.virtuouz.slop.weapons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.weapons.impl.BowWeapon;
import io.github.virtuouz.slop.weapons.impl.Shot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractArrow.class)
public abstract class ArrowMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void slopWeapons$fly(CallbackInfo info) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        if (arrow.level() instanceof ServerLevel level) Shot.fly(arrow, level);
    }

    /** Power adds the same to every arrow, so each of several gets its part. */
    @WrapOperation(
            method = "onHitEntity",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;modifyDamage(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float slopWeapons$enchanted(
            ServerLevel level,
            ItemStack weapon,
            Entity target,
            DamageSource source,
            float damage,
            Operation<Float> original) {
        float more = original.call(level, weapon, target, source, damage) - damage;
        return damage
                + (weapon.getItem() instanceof BowWeapon
                        ? more
                                * Shot.share(
                                        (AbstractArrow) (Object) this,
                                        BowWeapon.limbs(weapon, level.registryAccess()))
                        : more);
    }

    @WrapOperation(
            method = "onHitEntity",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/projectile/AbstractArrow;doKnockback(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private void slopWeapons$punchOnce(
            AbstractArrow arrow,
            LivingEntity target,
            DamageSource source,
            Operation<Void> original,
            @Share("again") LocalBooleanRef again) {
        if (!again.get()) original.call(arrow, target, source);
    }

    @WrapOperation(
            method = "onHitEntity",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean slopWeapons$hit(
            Entity entity,
            DamageSource source,
            float amount,
            Operation<Boolean> original,
            @Share("again") LocalBooleanRef again) {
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
        again.set(Shot.again(arrow, target));
        if (again.get()) target.invulnerableTime = 0;
        float before = target.getHealth();
        boolean hit = original.call(entity, source, amount);
        if (hit
                && Shot.hit(arrow, target, before - target.getHealth())
                && target instanceof Mob mob) Stagger.add(mob, shooter, BowWeapon.STAGGER);
        return hit;
    }
}
