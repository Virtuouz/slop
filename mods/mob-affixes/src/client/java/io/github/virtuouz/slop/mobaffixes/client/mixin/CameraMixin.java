package io.github.virtuouz.slop.mobaffixes.client.mixin;

import io.github.virtuouz.slop.mobaffixes.client.Footsteps;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow private float xRot;

    @Shadow private float yRot;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"))
    private void slop_mob_affixes$shake(
            BlockGetter level,
            Entity entity,
            boolean detached,
            boolean mirrored,
            float partialTick,
            CallbackInfo info) {
        float shake = Footsteps.shake(partialTick);
        if (shake != 0) {
            setRotation(yRot + shake * 0.4F, xRot + shake);
        }
    }
}
