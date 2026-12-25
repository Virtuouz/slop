package io.github.virtuouz.slop.bosses.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Projectile.class)
abstract class ProjectileMixin {
    /**
     * What hits a part hits the boss, so that arrows burn, stick and push as on any living thing.
     */
    @ModifyVariable(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), argsOnly = true)
    private HitResult slop_bosses$hitTheBoss(HitResult hit) {
        if (hit instanceof EntityHitResult result
                && result.getEntity() instanceof BossPart part
                && part.boss() != null) {
            Boss boss = part.boss();
            if (!boss.level().isClientSide) {
                boss.behavior().projectileHit(boss, part.partName(), (Projectile) (Object) this);
            }
            return new EntityHitResult(boss, hit.getLocation());
        }
        return hit;
    }

    /** A boss's own projectiles don't hit its parts. */
    @ModifyReturnValue(method = "canHitEntity", at = @At("RETURN"))
    private boolean slop_bosses$passOwnParts(boolean can, Entity target) {
        return can
                && !(target instanceof BossPart part
                        && part.boss() == ((Projectile) (Object) this).getOwner()
                        && part.boss() != null);
    }
}
