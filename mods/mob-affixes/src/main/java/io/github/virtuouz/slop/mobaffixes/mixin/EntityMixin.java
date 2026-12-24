package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.HitProxy;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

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

    /** They are made again as needed, so none is left behind without the mod. */
    @ModifyReturnValue(method = "saveAsPassenger", at = @At("RETURN"))
    private boolean slop_mob_affixes$forgetHitProxies(boolean save) {
        return save && !HitProxy.is((Entity) (Object) this);
    }
}
