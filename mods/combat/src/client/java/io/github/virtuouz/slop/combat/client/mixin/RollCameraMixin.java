package io.github.virtuouz.slop.combat.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.combat.client.ClientImpacts;
import io.github.virtuouz.slop.combat.client.ClientRolls;
import io.github.virtuouz.slop.combat.client.camera.CombatCamera;
import io.github.virtuouz.slop.combat.client.camera.Shoulder;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The optional shoulder view and the first-person dip while rolling. */
@Mixin(Camera.class)
abstract class RollCameraMixin {
    @Shadow private Vec3 position;

    @Inject(
            method = "setup",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/Camera;setPosition(DDD)V",
                            ordinal = 0,
                            shift = At.Shift.AFTER))
    private void slop_combat$drive(
            BlockGetter level,
            Entity entity,
            boolean detached,
            boolean mirrored,
            float partial,
            CallbackInfo info) {
        setPosition(
                position.add(
                        io.github.virtuouz.slop.combat.client.ShieldFrames.offset(
                                entity, partial)));
    }

    @Unique private final Shoulder slop_combat$shoulder = new Shoulder();

    // Leave the rest of setup (including other camera hooks) in place.
    @ModifyExpressionValue(
            method = "setup",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private float slop_combat$shoulderView(
            float vanilla,
            BlockGetter level,
            Entity entity,
            boolean detached,
            boolean mirrored,
            float partial) {
        Minecraft game = Minecraft.getInstance();
        if (!mirrored && entity == game.player && CombatCamera.shoulder(game)) {
            Camera camera = (Camera) (Object) this;
            setPosition(slop_combat$shoulder.position(game.player, camera, partial));
            setRotation(
                    camera.getYRot() + slop_combat$shoulder.yawOffset(),
                    camera.getXRot() + slop_combat$shoulder.pitchOffset());
            return 0;
        }
        return vanilla;
    }

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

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
