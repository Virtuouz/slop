package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.ClientImpacts;
import io.github.virtuouz.slop.combat.client.ClientRolls;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The view sinks a little while rolling, in first person. Off with view bobbing off. */
@Mixin(Camera.class)
abstract class RollCameraMixin {
    @Shadow private Vec3 position;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "setup", at = @At("TAIL"))
    private void slop_combat$dip(
            BlockGetter level,
            Entity entity,
            boolean detached,
            boolean mirrored,
            float partialTick,
            CallbackInfo info) {
        if (!detached && entity == Minecraft.getInstance().player) {
            double dip = ClientRolls.dip(partialTick) - ClientImpacts.shake(partialTick);
            if (dip != 0) {
                setPosition(position.add(0, -dip, 0));
            }
        }
    }
}
