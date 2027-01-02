package io.github.virtuouz.slop.combat.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.client.pose.DrivenJoin;
import io.github.virtuouz.slop.combat.client.pose.Falls;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.weapon.BodyPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class KnockdownMixin {
    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void slop_combat$fall(
            LivingEntity body,
            PoseStack pose,
            float age,
            float yaw,
            float partial,
            float scale,
            CallbackInfo info) {
        if (BodyPose.renderDeath(body)) {
            // Undo vanilla's roll about the soles. Lie on the back, with the
            // spine centred over the last supported point instead.
            float elapsed = body.deathTime + partial - 1;
            float roll = Mth.sqrt(Math.clamp(elapsed * .08F, 0, 1));
            pose.mulPose(Axis.ZP.rotationDegrees(-90 * roll));
            float t = BodyPose.deathProgress(body, partial);
            float angle = t * t * (3 - 2 * t) * Mth.HALF_PI;
            float size = body.getAgeScale();
            pose.translate(
                    0,
                    .125 * size * Math.sin(angle) + BodyPose.sample(body, partial).x,
                    -.8 * size * Math.sin(angle));
            pose.mulPose(Axis.XP.rotation(angle));
            return;
        }
        if (io.github.virtuouz.slop.combat.impl.weapon.lance.Carry.seat(body) >= 0) return;
        var shift = BodyPose.sample(body, partial);
        if (shift.lengthSqr() > 0 && !(DrivenJoin.releasing(body) && Knockdown.active(body))) {
            double pivot = body.getType().getHeight() * .45 * body.getAgeScale();
            pose.translate(0, pivot + shift.x, 0);
            pose.mulPose(Axis.XP.rotationDegrees((float) shift.y));
            pose.translate(0, -pivot, 0);
            return;
        }
        var motion = Knockdown.motion(body);
        if (!body.isAlive()) return;
        if (Falls.supported(body)) {
            pose.mulPose(
                    Axis.YP.rotationDegrees(
                            Mth.wrapDegrees(yaw - Falls.facing(body, yaw, partial))));
            return;
        }
        if (motion == null) return;
        float time =
                Math.clamp(
                        (body.level().getGameTime() - motion.start() + partial) / motion.ticks(),
                        0,
                        1);
        standIn(pose, motion, time, yaw, body.getType().getHeight() * body.getAgeScale());
    }

    // Creatures without humanoid limbs turn around one axis.
    private static void standIn(
            PoseStack pose, Knockdown.Motion motion, float time, float yaw, float height) {
        float progress =
                switch (motion.phase()) {
                    case FALL, DROP -> time;
                    case LIE -> 1;
                    case RISE -> 1 - time;
                };
        float weight = progress * progress * (3 - 2 * progress);
        float bend = (float) Math.sin(progress * Math.PI);
        float angle = 90 * weight;
        // Turning the camera must not sweep the prone body around its feet.
        pose.mulPose(Axis.YP.rotationDegrees(Mth.wrapDegrees(yaw - motion.facing()) * weight));
        float shift = height * .43F * weight;
        pose.translate(
                0,
                height * (.16 * weight - .09 * bend) + shift * Math.cos(Math.toRadians(angle)),
                0);
        switch (motion.from()) {
            case FRONT -> pose.mulPose(Axis.XP.rotationDegrees(angle));
            case BACK -> pose.mulPose(Axis.XP.rotationDegrees(-angle));
            case LEFT -> pose.mulPose(Axis.ZP.rotationDegrees(-angle));
            case RIGHT -> pose.mulPose(Axis.ZP.rotationDegrees(angle));
        }
        pose.translate(0, -shift, 0);
    }

    @Unique private HumanoidModel<?> slop_combat$posed;

    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
                            shift = At.Shift.AFTER,
                            ordinal = 0))
    private void slop_combat$drawFall(
            LivingEntity entity,
            float yaw,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {

        if (((LivingEntityRenderer<?, ?>) (Object) this).getModel() instanceof HumanoidModel<?> h) {
            try {
                if (io.github.virtuouz.slop.combat.client.pose.LancePose.seat(
                        entity, pose, partial, h)) {
                    slop_combat$posed = h;
                    return;
                }
                if (BodyPose.renderDeath(entity)) {
                    float t = BodyPose.deathProgress(entity, partial);
                    float w = t * t * (3 - 2 * t);
                    for (var part :
                            java.util.List.of(
                                    h.head, h.body, h.rightArm, h.leftArm, h.rightLeg, h.leftLeg)) {
                        part.xRot *= 1 - w;
                        part.yRot *= 1 - w;
                        part.zRot *= 1 - w;
                        Bending.set(part, Bend.NONE);
                    }
                    // Head is eight pixels deep, limbs and trunk four (skeleton limbs two).
                    h.head.z = Mth.lerp(w, h.head.z, -2);
                    h.hat.copyFrom(h.head);
                    if (entity instanceof net.minecraft.world.entity.monster.AbstractSkeleton)
                        for (var limb :
                                java.util.List.of(h.rightArm, h.leftArm, h.rightLeg, h.leftLeg))
                            limb.z = Mth.lerp(w, limb.z, 1);
                    slop_combat$posed = h;
                    return;
                }
                if (io.github.virtuouz.slop.combat.client.effect.DartLine.victim(
                        entity, h, pose, partial)) {
                    slop_combat$posed = h;
                    return;
                }
                float weight = (float) BodyPose.sample(entity, partial).z;
                if (DrivenJoin.releasing(entity) && Knockdown.active(entity)) {
                    if (Falls.pose(entity, h, partial)) slop_combat$posed = h;
                } else if (weight < 0) {
                    Falls.drag(h, -weight);
                    slop_combat$posed = h;
                } else if (weight > 0) {
                    h.head.xRot = Mth.lerp(weight, h.head.xRot, .84F);
                    h.hat.copyFrom(h.head);
                    for (var arm : java.util.List.of(h.leftArm, h.rightArm)) arm.xRot *= 1 - weight;
                    for (var leg : java.util.List.of(h.leftLeg, h.rightLeg)) {
                        leg.xRot *= 1 - weight;
                        Bending.set(leg, new Bend(1.57F * weight, 6, 0));
                    }
                    slop_combat$posed = h;
                } else if (BodyPose.sample(entity, partial).lengthSqr() == 0
                        && Falls.pose(entity, h, partial)) slop_combat$posed = h;
            } finally {
                if (DrivenJoin.join(entity, partial, pose.last().pose(), h)) slop_combat$posed = h;
            }
        }
    }

    // After all knockdown and get-up rotations, immediately before drawing the torso.
    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void slop_combat$anchor(
            LivingEntity entity,
            float yaw,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        if (((LivingEntityRenderer<?, ?>) (Object) this).getModel() instanceof HumanoidModel<?> h)
            io.github.virtuouz.slop.combat.client.effect.HarpoonLine.chest(entity, h, pose);
    }

    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void slop_combat$resetFall(CallbackInfo info) {

        var h = slop_combat$posed;
        if (h == null) return;
        for (var part :
                java.util.List.of(
                        h.head, h.body, h.hat, h.leftArm, h.leftLeg, h.rightArm, h.rightLeg)) {
            part.resetPose();
            Bending.set(part, Bend.NONE);
        }
        slop_combat$posed = null;
    }
}
