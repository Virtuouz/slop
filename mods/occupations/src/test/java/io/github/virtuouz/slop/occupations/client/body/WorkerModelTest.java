package io.github.virtuouz.slop.occupations.client.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.core.client.Limbs;
import io.github.virtuouz.slop.occupations.client.clip.Clip;
import io.github.virtuouz.slop.occupations.client.clip.Stance;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class WorkerModelTest {
    private static final String CROUCHED =
            """
            {"length": 1, "keys": [{"at": 0, "body": [-20, 30, 5], "arm_r": [110, 0, 20],
            "elbow_r": 70, "elbow_l": 40, "leg_r": [40, 0, 0], "knee_r": -60,
            "leg_l": [-10, 0, 0], "knee_l": -30}]}
            """;

    private final Map<ModelPart, Float> bent = new IdentityHashMap<>();

    /** Notes what is bent, without bending anything. */
    private void joints() {
        Limbs.provide(
                new Limbs.Joints() {
                    @Override
                    public void bend(ModelPart limb, float joint, float angle) {
                        bent.put(limb, angle);
                    }

                    @Override
                    public void follow(ModelPart limb, PoseStack pose, float height) {}
                });
    }

    @AfterEach
    void forget() {
        Limbs.provide(null);
    }

    private static WorkerModel posed() {
        Stance stance = new Stance();
        Clip.read(JsonParser.parseString(CROUCHED).getAsJsonObject()).onto(stance, 0, 1);
        WorkerModel model = new WorkerModel();
        model.pose(stance, 0, 0);
        return model;
    }

    @Test
    void nothingStaysBentForTheNextMob() {
        joints();
        WorkerModel model = posed();
        assertEquals(4, bent.size());
        assertTrue(bent.values().stream().allMatch(angle -> angle != 0), bent.toString());
        // Elbows forward, knees back.
        assertTrue(bent.get(model.rightArm) < 0 && bent.get(model.rightLeg) > 0);
        model.straighten();
        assertTrue(bent.values().stream().allMatch(angle -> angle == 0), bent.toString());
    }

    @Test
    void straightLegsStandOnTheGroundToo() {
        WorkerModel model = posed();
        float lowest = 0;
        for (ModelPart leg : new ModelPart[] {model.rightLeg, model.leftLeg}) {
            PoseStack pose = new PoseStack();
            leg.translateAndRotate(pose);
            Vector3f foot = pose.last().pose().transformPosition(new Vector3f(0, 12 / 16F, 0));
            lowest = Math.max(lowest, foot.y);
        }
        assertEquals(24 / 16F, lowest, 1e-4);
    }

    @Test
    void theShouldersStayOnALeaningChest() {
        WorkerModel model = posed();
        PoseStack pose = new PoseStack();
        model.body.translateAndRotate(pose);
        Vector3f shoulder =
                pose.last().pose().transformPosition(new Vector3f(-5 / 16F, 2 / 16F, 0));
        Vector3f arm = new Vector3f(model.rightArm.x, model.rightArm.y, model.rightArm.z).div(16);
        assertEquals(0, shoulder.distance(arm), 1e-5);
    }

    /** A head goes through a door on the back if the door doesn't give way. */
    @Test
    void noHeadGoesThroughTheLoad() {
        for (String blow : new String[] {"guard_strike_down", "guard_strike_across"}) {
            for (int time = 0; time <= 12; time++) {
                Stance stance = new Stance();
                clip(blow).onto(stance, time, 1);
                WorkerModel model = new WorkerModel();
                for (float yaw = -40; yaw <= 40; yaw += 20) {
                    model.pose(stance, yaw, 0);
                    Matrix4f toLoad = at(model, Limb.GEAR).invert().mul(at(model, Limb.HEAD));
                    for (int corner = 0; corner < 4; corner++) {
                        Vector3f nape =
                                new Vector3f(corner % 2 == 0 ? 5 : -5, corner < 2 ? -8.5F : 0, 5)
                                        .div(16);
                        float z = toLoad.transformPosition(nape).z * 16;
                        // Where the boards of a guard's door begin, which lean back.
                        float boards = 6.6F - 0.15F * nape.y * 16;
                        assertTrue(z < boards + 0.1F, blow + " " + time + ": " + z);
                    }
                }
            }
        }
    }

    @Test
    void aLoadOnAStraightBackHangsStraight() {
        WorkerModel model = new WorkerModel();
        model.pose(new Stance(), 0, 0);
        assertTrue(at(model, Limb.BODY).equals(at(model, Limb.GEAR), 1e-6F));
    }

    private static Matrix4f at(WorkerModel model, Limb limb) {
        return new Matrix4f(model.place(limb, new PoseStack())[0].pose());
    }

    private static Clip clip(String name) {
        String path = "/assets/slop_occupations/occupied/clip/" + name + ".json";
        try (InputStream in = WorkerModelTest.class.getResourceAsStream(path)) {
            return Clip.read(
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject());
        } catch (IOException e) {
            throw new AssertionError(path, e);
        }
    }
}
