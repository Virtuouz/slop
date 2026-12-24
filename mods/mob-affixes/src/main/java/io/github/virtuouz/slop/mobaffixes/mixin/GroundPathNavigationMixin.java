package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.body.Hover;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GroundPathNavigation.class)
abstract class GroundPathNavigationMixin extends PathNavigation {
    private GroundPathNavigationMixin(net.minecraft.world.entity.Mob mob, Level level) {
        super(mob, level);
    }

    /** It finds paths although it never stands on anything. */
    @ModifyReturnValue(method = "canUpdatePath", at = @At("RETURN"))
    private boolean slop_mob_affixes$pathsInTheAir(boolean can) {
        return can || Bodies.of(mob) instanceof Hover;
    }
}
