package io.github.virtuouz.slop.vigils.client.journey;

import io.github.virtuouz.slop.vigils.client.Noise;
import io.github.virtuouz.slop.vigils.journey.JourneyMessage.Stage;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

/** Sits down at the fire and holds the hands to it. */
final class RestPicture implements JourneyPicture {
    // How far the body sinks until it sits, in pixels.
    private static final float DOWN = 10;
    private static final int GETS_UP = 10;

    private double sat;

    private float sits(Showing now) {
        if (now.stage() == Stage.DONE || now.stage() == Stage.STOPPED) {
            return (float) sat * (1 - Noise.step(0, GETS_UP, now.age()));
        }
        // It takes the same time however long the rest is.
        sat = Math.min(1, Math.max(sat, Noise.step(0, 12, now.age())));
        return (float) sat;
    }

    @Override
    public boolean holds(Showing now) {
        return false;
    }

    @Override
    public void pose(Showing now, PlayerModel<?> model) {
        float by = sits(now);
        float breath = (float) Math.sin(ClientJourneys.now() * 0.09) * 0.04F;
        legs(model.rightLeg, by, 0.32F);
        legs(model.leftLeg, by, -0.32F);
        arm(model.rightArm, by, -0.95F + breath, -0.22F);
        arm(model.leftArm, by, -1.05F + breath, 0.22F);
        model.body.xRot = Noise.mix(model.body.xRot, 0.08F, by);
        model.head.xRot = Noise.mix(model.head.xRot, 0.35F, by);
        for (ModelPart part :
                new ModelPart[] {
                    model.head,
                    model.body,
                    model.rightArm,
                    model.leftArm,
                    model.rightLeg,
                    model.leftLeg
                }) {
            part.y += DOWN * by;
        }
        follow(model);
    }

    private static void legs(ModelPart leg, float by, float apart) {
        leg.xRot = Noise.mix(leg.xRot, -1.45F, by);
        leg.yRot = Noise.mix(leg.yRot, apart, by);
        leg.zRot = Noise.mix(leg.zRot, 0, by);
    }

    private static void arm(ModelPart arm, float by, float lifted, float inward) {
        arm.xRot = Noise.mix(arm.xRot, lifted, by);
        arm.yRot = Noise.mix(arm.yRot, inward, by);
        arm.zRot = Noise.mix(arm.zRot, 0, by);
    }

    /** The second layer of the skin goes where the first is. */
    static void follow(PlayerModel<?> model) {
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    @Override
    public float view(Showing now) {
        return 1 - 0.08F * sits(now);
    }

    @Override
    public float flare(Showing now) {
        return 0.15F * sits(now);
    }

    @Override
    public int lasts(Showing now) {
        return GETS_UP;
    }
}
