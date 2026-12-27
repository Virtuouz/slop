package io.github.virtuouz.slop.mobaffixes.client.mixin;

import io.github.virtuouz.slop.mobaffixes.client.model.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An enderman boss that steps through the world is there at once, and doesn't slide across. */
@Mixin(LivingEntity.class)
abstract class LivingEntityStepMixin {
    // Farther than any of them walks between two updates.
    private static final double STEP = 2;

    @Shadow protected int lerpSteps;

    @Inject(method = "lerpTo", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$step(
            double x, double y, double z, float yRot, float xRot, int steps, CallbackInfo info) {
        if (!((Object) this instanceof EnderMan mob) || mob.distanceToSqr(x, y, z) < STEP * STEP) {
            return;
        }
        BossPoses.Pose pose = VisibleBosses.pose(mob);
        if (pose == null || pose.title().isEmpty()) {
            return;
        }
        mob.absMoveTo(x, y, z, yRot, xRot);
        mob.setYBodyRot(yRot);
        mob.yBodyRotO = yRot;
        lerpSteps = 0;
        info.cancel();
    }
}
