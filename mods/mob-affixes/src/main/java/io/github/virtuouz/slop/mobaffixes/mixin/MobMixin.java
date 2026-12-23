package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Mob.class)
abstract class MobMixin {
    /** Daylight would kill undead minibosses before anyone could fight them. */
    @ModifyReturnValue(method = "isSunBurnTick", at = @At("RETURN"))
    private boolean slop_mob_affixes$minibossesDontBurn(boolean burns) {
        return burns && !AffixedMobs.get((Mob) (Object) this).tier().isMiniboss();
    }
}
