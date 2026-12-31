package io.github.virtuouz.slop.combat.client.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.core.client.Limbs;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Limbs of players, and of others through {@link Limbs}. */
class BendingTest {
    private static final float ELBOW = 4;

    @BeforeEach
    void provide() {
        Limbs.provide(Bending.JOINTS);
    }

    private static ModelPart limb() {
        ModelPart part = new ModelPart(List.of(), Map.of());
        assertTrue((Object) part instanceof Bending.Part, "The mixin is missing");
        return part;
    }

    private static Matrix4f hand(ModelPart limb) {
        PoseStack pose = new PoseStack();
        Bending.follow(limb, pose);
        return new Matrix4f(pose.last().pose());
    }

    /** The way to a player's hand as it was before {@link Limbs}. */
    private static Matrix4f before(Bend bend) {
        float end = bend.joint() + Bend.HALF;
        Vector3f at = bend.move(new Vector3f(0, end, 0));
        PoseStack pose = new PoseStack();
        pose.translate(at.x / 16, at.y / 16, at.z / 16);
        pose.mulPose(new Quaternionf().rotationX(bend.angle()).rotateY(bend.twist()));
        pose.translate(0, -end / 16, 0);
        return new Matrix4f(pose.last().pose());
    }

    @Test
    void theGripAndSkinTurnTogetherAboutTheFist() {
        for (float x : new float[] {-1, -.5F, .5F, 1}) {
            var wrist = new Quaternionf().rotateY(.8F).rotateX(1.57F);
            var bend = new Bend(-1, ELBOW, 0, wrist, x);
            ModelPart arm = limb();
            Bending.set(arm, bend);
            for (var point : List.of(new Vector3f(x, 9, 0), new Vector3f(x + 1, 10, 2))) {
                var skin = bend.move(new Vector3f(point)).div(16);
                assertTrue(skin.equals(hand(arm).transformPosition(point.div(16)), 1e-6F));
            }
            assertTrue(
                    bend.move(new Vector3f(x, 9, 0))
                            .equals(new Bend(-1, ELBOW, 0).move(new Vector3f(x, 9, 0)), 1e-5F));
        }
    }

    @Test
    void aSlimGripAccountsForTheModelsShoulderShift() {
        for (float x : new float[] {-.5F, .5F}) {
            ModelPart arm = limb();
            arm.xRot = -.7F;
            arm.yRot = 1.3F;
            Bend bend = new Bend(-.8F, 4, 0, new Quaternionf().rotationX(1), x);
            Bending.set(arm, bend);
            PoseStack stack = new PoseStack();
            stack.translate(-x / 16, 0, 0);
            stack.mulPose(ThirdPerson.turned(arm));
            Bending.hand(arm, stack);
            var held = stack.last().pose().transformPosition(new Vector3f(2 * x, 9, 0).div(16));
            assertTrue(ThirdPerson.fist(arm, x).div(16).equals(held, 1e-6F));
        }
    }

    @Test
    void aPlayersHandIsWhereItWas() {
        for (float angle : new float[] {-2.4F, -1, -0.2F, 0.4F, 1.9F}) {
            for (float twist : new float[] {-0.7F, 0, 0.5F}) {
                Bend bend = new Bend(angle, ELBOW, twist);
                ModelPart arm = limb();
                Bending.set(arm, bend);
                assertTrue(before(bend).equals(hand(arm), 1e-6F), bend.toString());
            }
        }
    }

    @Test
    void bendingOneLimbLeavesOthersAlone() {
        ModelPart player = limb();
        Bend bend = new Bend(-1, ELBOW, 0.3F);
        Bending.set(player, bend);
        ModelPart mob = limb();
        assertTrue(Limbs.bend(mob, ELBOW, -2));
        assertSame(bend, Bending.of(player));
        Limbs.bend(mob, ELBOW, 0);
        assertSame(bend, Bending.of(player));
    }

    @Test
    void aLimbThatIsPutBackIsStraight() {
        ModelPart limb = limb();
        Limbs.bend(limb, ELBOW, -1.5F);
        assertFalse(Bending.of(limb).straight());
        Limbs.bend(limb, ELBOW, 0);
        assertSame(Bend.NONE, Bending.of(limb));
        assertTrue(new Matrix4f().equals(hand(limb), 0));
    }

    @Test
    void whatSitsOnALimbGoesWithItsBend() {
        ModelPart limb = limb();
        float angle = -1.2F;
        Limbs.bend(limb, ELBOW, angle);
        Bend bend = new Bend(angle, ELBOW, 0);
        for (float height = 0; height <= 10; height += 0.5F) {
            PoseStack pose = new PoseStack();
            Limbs.follow(limb, pose, height);
            Vector3f is = pose.last().pose().transformPosition(new Vector3f(0, height / 16, 0));
            Vector3f should = bend.move(new Vector3f(0, height, 0)).div(16);
            assertEquals(0, is.distance(should), 1e-5, "At " + height);
        }
    }
}
