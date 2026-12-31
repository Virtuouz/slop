package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** S039 and S040. The two figures and their marks share the stage camera clock. */
final class CrossingReply {
    private record Drawing(float[][] runner, float[][] knight) {}

    private static final int LIGHT = LightTexture.FULL_BRIGHT;
    private final ModelPart model =
            PlayerModel.createMesh(CubeDeformation.NONE, false).getRoot().bake(64, 64);
    private final Drawing drawing;

    private CrossingReply() {
        try (var reader =
                new InputStreamReader(
                        Objects.requireNonNull(
                                CrossingReply.class.getResourceAsStream("/stage/s16.json")),
                        StandardCharsets.UTF_8)) {
            drawing = new Gson().fromJson(reader, Drawing.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final class Stand {
        static final CrossingReply INSTANCE = new CrossingReply();
    }

    static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            double time = Stage.timeFor("s16");
            if (time >= 0) Stand.INSTANCE.draw(context, (float) (1395 + 1.5 * time));
        });
    }

    // Nonuniform Hermite tangents, stopped at reversals to keep the low plants.
    private static float tangent(float[][] keys, int i, int c) {
        if (i == 0 || i == keys.length - 1) return 0;
        var a = keys[i - 1];
        var b = keys[i];
        var d = keys[i + 1];
        float left = (b[c] - a[c]) / (b[0] - a[0]);
        float right = (d[c] - b[c]) / (d[0] - b[0]);
        return left * right <= 0 ? 0 : 2 * left * right / (left + right);
    }

    private static float[] sample(float[][] keys, float frame) {
        int i = 0;
        while (i + 2 < keys.length && keys[i + 1][0] < frame) i++;
        var a = keys[i];
        var b = keys[i + 1];
        float span = b[0] - a[0];
        float u = Math.clamp((frame - a[0]) / span, 0f, 1f);
        float v = 1 - u;
        float[] p = new float[a.length];
        for (int c = 1; c < p.length; c++) {
            p[c] =
                    a[c]
                            + u * u * (3 - 2 * u) * (b[c] - a[c])
                            + span
                                    * u
                                    * v
                                    * (v * tangent(keys, i, c) - u * tangent(keys, i + 1, c));
        }
        return p;
    }

    private void draw(WorldRenderContext context, float frame) {
        PoseStack pose = context.matrixStack();
        var eye = context.camera().getPosition();
        pose.pushPose();
        pose.translate(-eye.x, 80 - eye.y, -eye.z);
        var buffers = context.consumers();
        new Player(pose, buffers, true).perform(sample(drawing.knight, frame), frame);
        new Player(pose, buffers, false).perform(sample(drawing.runner, frame), frame);
        if (!Stage.takeName().equals("clean")) marks(pose, buffers, frame);
        pose.popPose();
    }

    private static float rad(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    private final class Player {
        private final PoseStack stack;
        private final MultiBufferSource buffers;
        private final boolean knight;
        private final RenderType skin;

        Player(PoseStack stack, MultiBufferSource buffers, boolean knight) {
            this.stack = stack;
            this.buffers = buffers;
            this.knight = knight;
            skin = RenderType.entityCutoutNoCull(PropMesh.texture(knight ? "knight" : "runner"));
        }

        void perform(float[] p, float frame) {
            stack.pushPose();
            stack.translate(p[1], p[2], p[3]);
            float scale = .9375f;
            if (knight) stack.scale(scale, -scale, -scale);
            else stack.scale(-scale, -scale, scale);
            Quaternionf chest = new Quaternionf().rotationZYX(rad(p[6]), rad(p[4]), rad(p[5]));
            Vector3f neck = chest.transform(new Vector3f(0, -12, 0));
            part("body", new Limb(neck, chest, Bend.NONE));
            if (knight) prop(PropModels.MAIL, neck, chest);
            Quaternionf gaze =
                    new Quaternionf()
                            .rotationZYX(
                                    rad(p[6] * .55f),
                                    rad(p[4] * .44f),
                                    rad(knight ? 16 + p[5] * .45f : p[5] * .38f - 16));
            part("head", new Limb(neck, gaze, Bend.NONE));
            if (knight) prop(PropModels.MASK, neck, gaze);
            else {
                part("hat", new Limb(neck, gaze, Bend.NONE));
                // Delay the hem on the turn. The shoulder seam stays on the chest.
                float[] previous = sample(drawing.runner, frame - 2);
                var cloth =
                        new Quaternionf(chest)
                                .rotateX(rad(9 + 12 * Math.abs(previous[3] - p[3])))
                                .rotateZ(rad((previous[4] - p[4]) * .25f))
                                .rotateY(rad(180));
                pivot(chest.transform(new Vector3f(0, 0, 2.5f)).add(neck), cloth);
                model.getChild("cloak")
                        .render(
                                stack,
                                buffers.getBuffer(
                                        RenderType.entitySolid(PropMesh.texture("mantle"))),
                                LIGHT,
                                OverlayTexture.NO_OVERLAY);
                stack.popPose();
                prop(
                        PropModels.WAND,
                        chest.transform(new Vector3f(-4, 9, 4)).add(neck),
                        new Quaternionf(chest).rotateZ(rad(13)).rotateX(rad(75)));
            }

            Vector3f shaft = direction(p[10]);
            for (int side : new int[] {-1, 1}) {
                String prefix = side < 0 ? "right_" : "left_";
                Vector3f hip = new Vector3f(side * 2, 0, 0).rotateY(rad(p[4] * .5f));
                float stride = p[(knight ? 12 : 15) + (side < 0 ? 0 : 1)];
                Vector3f boot =
                        knight
                                ? new Vector3f(side * 3, 11 - p[11] + side * 1.5f, -stride)
                                : new Vector3f(side * (4 - p[2] * 2), p[2] * 16 / scale, stride);
                part(
                        prefix + "leg",
                        Limb.reach(hip, boot, 12, 6, false, new Vector3f(side * .4f, 0, -1), 0));
                Vector3f shoulder = chest.transform(new Vector3f(side * 5, 2, 0)).add(neck);
                int j = knight || side < 0 ? 7 : 11;
                Vector3f target = new Vector3f(p[j], p[j + 1], p[j + 2]).add(neck);
                if (knight) target.fma(-side * 4.5f, shaft);
                Limb arm =
                        Limb.reach(
                                shoulder, target, 9, 4, true, new Vector3f(side, .8f, .8f), side);
                part(prefix + "arm", arm);
                Vector3f hand =
                        arm.turn()
                                .transform(arm.bend().move(new Vector3f(side, 9, 0)))
                                .add(shoulder);
                if (!knight || side < 0) {
                    float angle = p[j + 3];
                    float rake =
                            knight
                                    ? -4
                                    : side
                                            * (18
                                                    + 27
                                                            * Math.clamp(
                                                                    Math.min(
                                                                                    frame - 1441,
                                                                                    1470 - frame)
                                                                            / 5,
                                                                    0f,
                                                                    1f));
                    Quaternionf weapon =
                            new Quaternionf()
                                    .rotationZ(rad((knight ? -90 : 90) + (knight ? -angle : angle)))
                                    .rotateX(rad(rake));
                    prop(knight ? PropModels.SCYTHE : PropModels.ARC, hand, weapon);
                }
                if (knight) {
                    float phase = frame * .21f + side;
                    prop(
                            PropModels.JAWS,
                            new Vector3f(
                                    side * (25 + 3 * (float) Math.cos(phase)),
                                    -9 + 4 * (float) Math.sin(phase),
                                    3),
                            new Quaternionf().rotationY(rad(side * 18)));
                }
            }
            stack.popPose();
        }

        private Vector3f direction(float angle) {
            return new Vector3f((float) Math.cos(rad(angle)), -(float) Math.sin(rad(angle)), 0);
        }

        private void part(String name, Limb limb) {
            pivot(limb.at(), limb.turn());
            var part = model.getChild(name);
            part.setPos(0, 0, 0);
            Bending.set(part, limb.bend());
            part.render(stack, buffers.getBuffer(skin), LIGHT, OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }

        private void pivot(Vector3f at, Quaternionf turn) {
            stack.pushPose();
            stack.translate(at.x / 16, at.y / 16, at.z / 16);
            stack.mulPose(turn);
        }

        private void prop(PropMesh mesh, Vector3f at, Quaternionf turn) {
            pivot(at, turn);
            if (mesh == PropModels.JAWS) stack.scale(1.32f, 1.32f, 1.32f);
            mesh.draw(stack, buffers, LIGHT);
            stack.popPose();
        }
    }

    // Temporary survey strokes for X08. The roots stay put when the runner slips.
    private static void marks(PoseStack stack, MultiBufferSource buffers, float frame) {
        for (int side : new int[] {1, -1}) {
            float age = frame - (side > 0 ? 1432 : 1435);
            if (age < 0 || frame >= 1445) continue;
            float life = Math.min(1, (1445 - frame) / 5);
            float width = side > 0 ? .028f + .42f * Math.max(0, 1 - age / 2) : .108f * life;
            float extent = Math.min(1, (age + 1) * .51f);
            var out =
                    buffers.getBuffer(
                            RenderType.entityTranslucentEmissive(PropMesh.texture("halo")));
            for (int strand = -2; strand <= 2; strand++) {
                for (int i = 0; i < 48; i++) {
                    if (frame > 1440 && (i * 17 + strand * 7 + 48) % 23 > life * 23) continue;
                    for (int corner = 0; corner < 4; corner++) {
                        float u = (i + (corner == 1 || corner == 2 ? 1 : 0)) / 48f;
                        float x = (1 - 2 * u * extent) * side;
                        float curve = 1 - x * x;
                        float y = 2.23f + 1.39f * side * x;
                        if (side < 0) y -= .36f * curve;
                        if (strand == 2) y += curve * (side < 0 ? .58f : width * 1.8f);
                        float edge =
                                (corner < 2 ? -1 : 1) * width * curve * (strand == 2 ? .32f : 1);
                        float split =
                                strand * width * (.52f + .21f * (float) Math.sin(15 * u + strand));
                        out.addVertex(
                                        stack.last(),
                                        (side > 0 ? 3.2f : 4.41f) + (side > 0 ? 5.1f : 3.36f) * x,
                                        y + split + edge,
                                        -4.8f + curve * .86f)
                                .setColor(255, 239, 228, strand == 0 ? 255 : 130)
                                .setUv(.5f, .5f)
                                .setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(LIGHT)
                                .setNormal(0, 0, 1);
                    }
                }
            }
        }
    }
}
