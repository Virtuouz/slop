package io.github.virtuouz.slop.bosses.client.celophane;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.client.sky.SkyLayers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Her face behind the hole in the sky: the head of her own model, very large and close behind it,
 * so that the edges of the hole cut it off. It comes near, turns and looks about, finds who stands
 * under it, and draws back into the dark before she comes down. Calm all the while, its crack
 * closed.
 *
 * <p>Only loaded with GeckoLib.
 */
public final class CelophaneFace {
    private static final ResourceLocation MODEL = SlopBosses.id("geo/entity/celophane.geo.json");
    private static final ResourceLocation TEXTURE = SlopBosses.id("textures/entity/celophane.png");
    // Her texture once more, for the sky alone: once she has been seen herself, GeckoLib has cut
    // what glows out of the one her model wears, her face with it.
    private static final ResourceLocation WHOLE = SlopBosses.id("celophane_face_texture");

    // In blocks of her model: the head's pivot, the middle of her face and how far it reaches
    // ahead of the pivot.
    private static final float PIVOT = 513 / 16F;
    private static final float MIDDLE = 537 / 16F;
    private static final float AHEAD = 2;
    // A block of her in the measure of the hole, from its middle to the longest cracks.
    private static final float SIZE = 0.19F;

    /**
     * When it does what, in seconds since the sky broke.
     *
     * @param looks where it turns to before it has found anyone: when, degrees right, degrees up
     */
    private record Timing(float near, float[][] looks, float found, float leaves, float gone) {}

    private static final Timing FIRST =
            new Timing(
                    2,
                    new float[][] {{1.6F, -26, 3}, {3, 22, -7}, {4.6F, -10, 9}, {5.8F, 18, -3}},
                    7,
                    9.8F,
                    11.6F);
    private static final Timing LATER =
            new Timing(1.2F, new float[][] {{2, -24, 2}, {3.2F, 20, -6}}, 4.4F, 5, 5.9F);

    private CelophaneFace() {}

    public static void register() {
        SkyLayers.register(SlopBosses.id("celophane_face"), frame -> render(frame, FIRST));
        SkyLayers.register(SlopBosses.id("celophane_face_brief"), frame -> render(frame, LATER));
    }

    private static void render(SkyLayers.Frame frame, Timing timing) {
        float time = frame.seconds();
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(MODEL);
        if (model == null || time >= timing.gone) {
            return;
        }
        GeoBone head = model.getBone("head").orElse(null);
        if (head == null) {
            return;
        }
        float near = smooth(time / timing.near);
        float away = smooth((time - timing.leaves) / (timing.gone - timing.leaves));
        float depth = -0.12F - 1.6F * (1 - near) - 2 * away;
        float bright = (0.25F + 0.75F * near) * (1 - 0.8F * away);
        float alpha = 1 - smooth((away - 0.5F) * 2);

        // To whom it looks at: the camera, seen from the middle of the face.
        Vector3f viewer = new Matrix4f(frame.matrix()).invert().transformPosition(new Vector3f());
        viewer.sub(0, 0, depth);
        float toYaw = Mth.clamp((float) Math.toDegrees(Math.atan2(viewer.x, viewer.z)), -25, 25);
        float toPitch =
                Mth.clamp(
                        (float)
                                Math.toDegrees(
                                        Math.atan2(viewer.y, Math.hypot(viewer.x, viewer.z))),
                        -28,
                        28);
        float yaw = turn(timing, time, 1, toYaw, 0.7F);
        float pitch = turn(timing, time, 2, toPitch, 0.7F);
        // The eyes go first and the head follows.
        float eyes = Mth.clamp((turn(timing, time + 0.3F, 1, toYaw, 0.25F) - yaw) / 14, -1, 1);

        PoseStack pose = new PoseStack();
        pose.mulPose(frame.matrix());
        pose.translate(0, 0.03F, depth);
        pose.scale(SIZE, SIZE, SIZE);
        pose.translate(0, PIVOT - MIDDLE, -AHEAD);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(3 * Mth.sin(time * 0.35F)));
        // Her model looks away from whoever looks into the hole until it is turned about.
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(0, -PIVOT, 0);

        Vector3f light =
                frame.matrix().transformDirection(new Vector3f(0.25F, 0.5F, 1)).normalize();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, alpha);
        BufferBuilder buffer =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        bone(buffer, pose, head, light, bright, -eyes * 1.4F / 16);
        MeshData mesh = buffer.build();
        if (mesh != null) {
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, texture());
            BufferUploader.drawWithShader(mesh);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private static int texture() {
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        if (textures.getTexture(WHOLE, null) == null) {
            textures.register(WHOLE, new SimpleTexture(TEXTURE));
        }
        return textures.getTexture(WHOLE).getId();
    }

    /** Where the head is turned: from one look to the next, and at last to whom it has found. */
    private static float turn(Timing timing, float time, int axis, float found, float takes) {
        float at = 0;
        for (float[] look : timing.looks) {
            at = Mth.lerp(smooth((time - look[0]) / takes), at, look[axis]);
        }
        return Mth.lerp(smooth((time - timing.found) / takes), at, found);
    }

    private static float smooth(float share) {
        float s = Mth.clamp(share, 0, 1);
        return s * s * (3 - 2 * s);
    }

    /** The bone as it stands in the model, with all on it. Its eyes are moved to the side. */
    private static void bone(
            BufferBuilder buffer,
            PoseStack pose,
            GeoBone bone,
            Vector3f light,
            float bright,
            float eyes) {
        pose.pushPose();
        if (bone.getName().startsWith("eye_")) {
            pose.translate(eyes, 0, 0);
        }
        for (GeoCube cube : bone.getCubes()) {
            cube(buffer, pose, cube, light, bright);
        }
        for (GeoBone child : bone.getChildBones()) {
            bone(buffer, pose, child, light, bright, eyes);
        }
        pose.popPose();
    }

    private static void cube(
            BufferBuilder buffer, PoseStack pose, GeoCube cube, Vector3f light, float bright) {
        pose.pushPose();
        RenderUtil.translateToPivotPoint(pose, cube);
        RenderUtil.rotateMatrixAroundCube(pose, cube);
        RenderUtil.translateAwayFromPivotPoint(pose, cube);
        Vector3f normal = new Vector3f();
        Vector3f at = new Vector3f();
        for (GeoQuad quad : cube.quads()) {
            if (quad == null) {
                continue;
            }
            pose.last().normal().transform(quad.normal(), normal).normalize();
            // Fully lit: the light only gives it its shape.
            float shade = bright * (0.8F + 0.2F * Math.abs(normal.dot(light)));
            int value = (int) (255 * Math.min(1, shade));
            int color = 0xFF000000 | value << 16 | value << 8 | value;
            for (GeoVertex vertex : quad.vertices()) {
                pose.last().pose().transformPosition(vertex.position(), at);
                buffer.addVertex(at.x, at.y, at.z)
                        .setUv(vertex.texU(), vertex.texV())
                        .setColor(color);
            }
        }
        pose.popPose();
    }
}
