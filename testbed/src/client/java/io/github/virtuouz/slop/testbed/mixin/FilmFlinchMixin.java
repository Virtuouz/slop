package io.github.virtuouz.slop.testbed.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.testbed.Film;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class FilmFlinchMixin {
    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void flinch(
            LivingEntity body,
            PoseStack pose,
            float age,
            float yaw,
            float partial,
            float scale,
            CallbackInfo info) {
        if (Film.daylight && body instanceof net.minecraft.world.entity.Mob && body.hurtTime > 3)
            body.hurtTime = 3;
        if (!Film.daylight
                || !(body instanceof Zombie)
                || !body.isAlive()
                || body.hurtTime < 1
                || body.hurtTime > 3
                || io.github.virtuouz.slop.combat.impl.Knockdown.active(body)) return;
        // Let the hit take the shoulders back over planted heels.
        double progress = (3 - body.hurtTime + partial) / 3;
        pose.mulPose(Axis.XP.rotationDegrees((float) (11 * Math.sin(Math.PI * progress))));
    }
}
