package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.EvadeGrant;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.ability.States;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Projectiles fly past a rolling player, instead of bouncing off or bursting on them. */
@Mixin(Projectile.class)
abstract class RollProjectileMixin implements EvadeGrant.Flight {
    @Unique private boolean slop_combat$tracing;

    @com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method = "onHit")
    private void slop_combat$impact(
            HitResult result,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
        if (result instanceof EntityHitResult hit && hit.getEntity() instanceof ServerPlayer player)
            io.github.virtuouz.slop.combat.impl.weapon.ProjectileContact.around(
                    player,
                    (Projectile) (Object) this,
                    hit.getLocation(),
                    () -> original.call(result));
        else original.call(result);
    }

    /** Let the game's own sweep choose the nearest collision before filtering out rolls. */
    @Override
    public <T extends HitResult> T slop_combat$trace(Supplier<T> sweep) {
        Projectile shot = (Projectile) (Object) this;
        if (shot.level().isClientSide() || slop_combat$tracing) {
            return sweep.get();
        }
        T hit;
        slop_combat$tracing = true;
        try {
            hit = sweep.get();
        } finally {
            slop_combat$tracing = false;
        }
        if (hit instanceof EntityHitResult contact && Rolls.protects(contact.getEntity())) {
            if (contact.getEntity() instanceof ServerPlayer player) {
                Rolls.intercepted(player, "projectile");
                EvadeGrant.projectile(player, shot);
            }
            return sweep.get();
        }
        return hit;
    }

    @Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
    private void slop_combat$fliesPast(Entity target, CallbackInfoReturnable<Boolean> result) {
        if (slop_combat$tracing
                && target instanceof ServerPlayer player
                && !States.untouchable(player)) {
            return;
        }
        if (Rolls.protects(target)) {
            result.setReturnValue(false);
        }
    }
}
