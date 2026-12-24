package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.body.Hover;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A floating boss follows its path in its own way. The navigation itself stays. */
@Mixin(PathNavigation.class)
abstract class PathNavigationMixin {
    @Shadow @Final protected Mob mob;
    @Shadow protected @Nullable Path path;
    @Shadow protected double speedModifier;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$float(CallbackInfo info) {
        if (Bodies.of(mob) instanceof Hover hover) {
            hover.follow(mob, path, speedModifier);
            info.cancel();
        }
    }
}
