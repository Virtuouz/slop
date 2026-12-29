package io.github.virtuouz.slop.vigils.client.mixin;

import io.github.virtuouz.slop.vigils.client.journey.ClientJourneys;
import io.github.virtuouz.slop.vigils.client.journey.Showing;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever sinks into the water sees less and less far. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow private Vec3 position;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "setup", at = @At("TAIL"))
    private void slop_vigils$sink(
            BlockGetter level,
            Entity entity,
            boolean detached,
            boolean mirrored,
            float partialTick,
            CallbackInfo info) {
        Showing now = detached ? null : ClientJourneys.of(entity);
        float down = now == null ? 0 : now.lowers(entity.getEyeHeight());
        if (down > 0) {
            setPosition(position.add(0, -down, 0));
        }
    }
}
