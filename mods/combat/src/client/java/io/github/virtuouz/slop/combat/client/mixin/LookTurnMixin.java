package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.move.LookTurn;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A move that turns the look does so with every picture, before the camera reads the look. */
@Mixin(Camera.class)
abstract class LookTurnMixin {
    @Inject(method = "setup", at = @At("HEAD"))
    private void slop_combat$turn(
            BlockGetter level,
            Entity entity,
            boolean detached,
            boolean mirrored,
            float partialTick,
            CallbackInfo info) {
        if (entity == Minecraft.getInstance().player) {
            LookTurn.frame(partialTick);
        }
    }
}
