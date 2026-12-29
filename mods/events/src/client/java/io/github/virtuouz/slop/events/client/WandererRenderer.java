package io.github.virtuouz.slop.events.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HuskRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Zombie;

/** The usual husk, including its armor layers. Pivot the upper body at the belt. */
final class WandererRenderer extends HuskRenderer {
    private float time;
    private float turn;
    private float partial;

    WandererRenderer(EntityRendererProvider.Context context) {
        super(context);
        model =
                new ZombieModel<>(context.bakeLayer(ModelLayers.HUSK)) {
                    @Override
                    public void setupAnim(
                            Zombie mob,
                            float step,
                            float speed,
                            float age,
                            float yaw,
                            float pitch) {
                        for (var part :
                                java.util.List.of(head, body, leftArm, rightArm, leftLeg, rightLeg))
                            part.resetPose();
                        super.setupAnim(mob, step, speed, age, yaw, pitch);
                        var seen = Figures.of(mob);
                        float swing = seen.now.state().equals("swing") ? seen.age(partial) : 30;
                        float draw = ease(swing, 0, 10) - ease(swing, 10, 15);
                        float cut = ease(swing, 10, 15) - ease(swing, 15, 24);
                        float reach = ease(time, 21, 29) - ease(time, 32, 42);
                        float rise = ease(time, 29, 44);
                        float sit = ease(time, 10, 25);
                        float rest = 1 - rise;
                        float breath = .42f * Mth.sin(age * .105f) * (1 - ease(time, 0, 4));
                        float lean = (1 - sit) * Mth.HALF_PI - .27f * (sit - rise) + breath * .028f;
                        float belt = 12 + 5.9f * rest - breath;
                        float back = 10 * rest;
                        float neck = belt - 12 * Mth.cos(lean);
                        float z = back + 12 * Mth.sin(lean);
                        body.setPos(0, neck, z);
                        body.xRot = -lean;
                        body.yRot = 0;
                        head.setPos(0, neck, z);
                        head.xRot =
                                -lean
                                        + .35f * (ease(time, 6, 14) - ease(time, 42, 50))
                                        + pitch * Mth.DEG_TO_RAD * rise;
                        // As the spine rises the neck turns about Y instead of Z.
                        float glance =
                                Mth.clamp(turn, -1.1f, 1.1f)
                                        * ease(time, 3, 11)
                                        * (1 - ease(time, 35, 49));
                        head.yRot = glance * Mth.cos(lean) + yaw * Mth.DEG_TO_RAD * rise;
                        head.zRot = -glance * Mth.sin(lean);
                        hat.copyFrom(head);
                        for (var arm : java.util.List.of(leftArm, rightArm)) {
                            boolean right = arm == rightArm;
                            arm.setPos(
                                    (right ? -1 : 1) * (4.25f + .75f * sit),
                                    neck + 2 * Mth.cos(lean),
                                    z - 2 * Mth.sin(lean));
                            arm.yRot = right ? -.32f * cut : 0;
                            arm.zRot =
                                    (right ? 1 : -1)
                                            * (.09f * rise
                                                    + (right ? .44f * draw + .3f * reach : 0));
                            arm.xRot =
                                    -lean
                                            - (right
                                                    ? 1.35f * reach
                                                            + .36f * rise
                                                            + 2.55f * draw
                                                            + .45f * cut
                                                    : .45f * draw)
                                            + (right ? -1 : 1)
                                                    * Mth.cos(step * .6662f)
                                                    * speed
                                                    * .5f
                                                    * rise;
                        }
                        for (var leg : java.util.List.of(leftLeg, rightLeg)) {
                            leg.y = belt;
                            leg.z = back;
                            leg.xRot = leg.xRot * rise - Mth.HALF_PI * rest;
                        }
                    }
                };
    }

    private static float ease(float t, float start, float end) {
        float f = Mth.clamp((t - start) / (end - start), 0, 1);
        return f * f * (3 - 2 * f);
    }

    @Override
    protected void setupRotations(
            Zombie mob, PoseStack poses, float age, float yaw, float delta, float scale) {
        partial = delta;
        var seen = Figures.of(mob);
        var state = seen.now.state();
        if (state.isEmpty() || state.startsWith("wake:")) {
            float bed = 270 - yaw;
            time = 0;
            turn = 0;
            if (!state.isEmpty()) {
                String[] parts = state.split(":");
                time = seen.age(delta) * 50 / Integer.parseInt(parts[1]);
                bed = Integer.parseInt(parts[2]);
                turn = Mth.wrapDegrees(Integer.parseInt(parts[3]) - bed) * Mth.DEG_TO_RAD;
            }

            poses.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(ease(time, 35, 49), bed, yaw)));
        } else {
            time = 50;
            turn = 0;
            super.setupRotations(mob, poses, age, yaw, delta, scale);
        }
    }
}
