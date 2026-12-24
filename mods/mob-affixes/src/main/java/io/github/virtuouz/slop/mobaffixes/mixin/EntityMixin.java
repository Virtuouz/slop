package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.HitProxy;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityMixin {
    /** A giant doesn't fit in a boat or a minecart. */
    @ModifyReturnValue(method = "canRide", at = @At("RETURN"))
    private boolean slop_mob_affixes$giantsStayOut(boolean can, Entity vehicle) {
        if (can
                && (vehicle instanceof Boat || vehicle instanceof AbstractMinecart)
                && (Object) this instanceof Mob mob
                && AffixedMobs.get(mob).tier() != Tier.NONE) {
            return mob.getScale() <= 1.3F && Sizes.width(mob) == 0;
        }
        return can;
    }

    /**
     * Explosions and the like reach parts too. The mob's own time of safety after a hit keeps only
     * the strongest of them.
     */
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$partsPassOnDamage(
            DamageSource source, float amount, CallbackInfoReturnable<Boolean> result) {
        Mob mob = Bodies.owner((Entity) (Object) this);
        // Not /kill, and not a boss's own blast.
        if (mob != null
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && source.getEntity() != mob) {
            result.setReturnValue(mob.hurt(source, amount));
        }
    }

    /** Parts of a body are made again as needed, so none is left behind. */
    @ModifyReturnValue(method = "shouldBeSaved", at = @At("RETURN"))
    private boolean slop_mob_affixes$forgetParts(boolean save) {
        return save && Bodies.owner((Entity) (Object) this) == null;
    }

    /** They are made again as needed, so none is left behind without the mod. */
    @ModifyReturnValue(method = "saveAsPassenger", at = @At("RETURN"))
    private boolean slop_mob_affixes$forgetHitProxies(boolean save) {
        return save && !HitProxy.is((Entity) (Object) this);
    }
}
