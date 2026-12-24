package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Projectile.class)
abstract class ProjectileMixin {
    /** What hits a part of a body hits the mob. */
    @ModifyVariable(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), argsOnly = true)
    private HitResult slop_mob_affixes$hitTheMob(HitResult hit) {
        if (hit instanceof EntityHitResult entity) {
            Mob mob = Bodies.owner(entity.getEntity());
            if (mob != null) {
                System.out.println(
                        +mob.getHealth() + " " + mob.invulnerableTime + " " + mob.tickCount);
                return new EntityHitResult(mob, hit.getLocation());
            }
        }
        return hit;
    }

    /** A boss's own arrows don't hit its parts. */
    @ModifyReturnValue(method = "canHitEntity", at = @At("RETURN"))
    private boolean slop_mob_affixes$passOwnParts(boolean can, Entity target) {
        Mob mob = can ? Bodies.owner(target) : null;
        return can && (mob == null || mob != ((Projectile) (Object) this).getOwner());
    }
}
