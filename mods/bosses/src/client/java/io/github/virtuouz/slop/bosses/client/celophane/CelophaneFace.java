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
import io.github.virtuouz.slop.bosses.beam.BeamPhase;
import io.github.virtuouz.slop.bosses.client.beam.BeamTextures;
import io.github.virtuouz.slop.bosses.client.beam.ClientBeams;
import io.github.virtuouz.slop.bosses.client.beam.SkyLight;
import io.github.virtuouz.slop.bosses.client.sky.SkyLayers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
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
 * under it, and draws back into the dark before she comes down. If a beam falls through this hole,
 * it opens along its crack for it, the light gathers in there, and it turns after what it strikes.
 *
 * <p>Only loaded with GeckoLib.
 */
public final class CelophaneFace {
    /**
     * The head of one of her forms.
     *
     * @param whole her texture once more, for the sky alone: once she has been seen herself,
     *     GeckoLib has cut what glows out of the one her model wears, her face with it
     * @param parted how far the halves of her face are swung open at rest, in degrees,
     *     and below 0 how far they are swung shut
     * @param closer how much closer than in her model the halves stand, each, in its pixels: from
     *     below, through a hole, a face far apart is only two bars
     */
    private record Head(
            ResourceLocation model,
            ResourceLocation texture,
            ResourceLocation whole,
            float parted,
            float closer) {
        static Head of(String name, float parted, float closer) {
            return new Head(
                    SlopBosses.id("geo/entity/" + name + ".geo.json"),
                    SlopBosses.id("textures/entity/" + name + ".png"),
                    SlopBosses.id(name + "_face_texture"),
                    parted,
                    closer);
        }
    }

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

    // The beam falls through the hole: the scene's clock stands at 10 while it does.
    private static final Timing STRIKES =
            new Timing(
                    2,
                    new float[][] {{1.6F, -26, 3}, {3, 22, -7}, {4.6F, -10, 9}, {5.8F, 18, -3}},
                    7,
                    11,
                    13.4F);
    // She only looks, and comes down to strike.
    private static final Timing LOOKS =
            new Timing(STRIKES.near, STRIKES.looks, STRIKES.found, 9.8F, 11.6F);

    // The crack as it stands beside the middle of her face, and how wide its halves swing.
    private static final float CRACK = 0.03F;
    private static final float SWING = 34;
    // How far before her opened face its light is drawn.
    private static final float FRONT = 0.7F;

    private CelophaneFace() {}

    public static void register() {
        register("celophane_face", Head.of("celophane", 0, 0));
        // How they are drawn is told by art/scripts/celophane_rig.mjs.
        register("celophane_face_veil", Head.of("celophane_veil", 3, 0));
        register("celophane_face_cosmos", Head.of("celophane_cosmos", -3, 8));
    }

    private static void register(String layer, Head of) {
        SkyLayers.register(SlopBosses.id(layer), frame -> render(frame, LOOKS, of));
        SkyLayers.register(SlopBosses.id(layer + "_strikes"), frame -> render(frame, STRIKES, of));
    }

    private static void render(SkyLayers.Frame frame, Timing timing, Head of) {
        float time = frame.seconds();
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(of.model);
        if (model == null || time >= timing.gone) {
            return;
        }
        GeoBone head = model.getBone("head").orElse(null);
        if (head == null) {
            return;
        }
        float near = smooth(time / timing.near);
        float away = smooth((time - timing.leaves) / (timing.gone - timing.leaves));
        SkyLight beam = ClientBeams.through(frame.pane(), frame.partialTick()).orElse(null);
        float open = beam == null ? 0 : open(beam);
        // She leans into the hole for it.
        float depth = -0.12F - 1.6F * (1 - near) - 2 * away + 0.06F * open;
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
        if (beam != null) {
            // From whom she has found to what she strikes.
            double across =
                    beam.toward()
                            .subtract(camera())
                            .dot(Vec3.directionFromRotation(0, frame.pane().yaw() + 90));
            float strikes = Mth.clamp((float) Math.toDegrees(Math.atan2(across, 150)), -15, 15);
            toYaw = Mth.lerp(open, toYaw, strikes);
            toPitch = Mth.lerp(open, toPitch, -10);
        }
        float yaw = turn(timing, time, 1, toYaw, 0.7F);
        float pitch = turn(timing, time, 2, toPitch, 0.7F);
        // The eyes go first and the head follows.
        float eyes = Mth.clamp((turn(timing, time + 0.3F, 1, toYaw, 0.25F) - yaw) / 14, -1, 1);

        PoseStack pose = new PoseStack();
        pose.mulPose(frame.matrix());
        pose.translate(0, 0.03F, depth);
        pose.scale(SIZE, SIZE, SIZE);
        pose.translate(0, PIVOT - MIDDLE, -AHEAD);
        // Open, she turns about the light in her face, which stays where the beam comes from.
        Quaternionf turned = Axis.YP.rotationDegrees(yaw).mul(Axis.XP.rotationDegrees(-pitch));
        Vector3f slit = new Vector3f(0, MIDDLE - PIVOT, AHEAD * 0.5F);
        // What is seen of it in front of her face doesn't turn with her.
        Matrix4f front =
                new Matrix4f(pose.last().pose()).translate(slit.x, slit.y, slit.z + AHEAD * 0.5F);
        Vector3f moved = turned.transform(new Vector3f(slit)).sub(slit).mul(open);
        pose.translate(-moved.x, -moved.y, -moved.z);
        pose.mulPose(turned);
        // By the world's clock, as the scene's may stand.
        float sway = (Minecraft.getInstance().level.getGameTime() % 72_000 + frame.partialTick());
        pose.mulPose(Axis.ZP.rotationDegrees(3 * Mth.sin(sway * 0.0175F)));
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
        bone(buffer, pose, head, light, bright, -eyes * 1.4F / 16, open, of);
        MeshData mesh = buffer.build();
        if (mesh != null) {
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, texture(of));
            BufferUploader.drawWithShader(mesh);
        }
        if (beam != null) {
            light(pose, front, beam, open, sway);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private static Vec3 camera() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    /** How far her face is open for a beam. Slowly, and the last of it only as it closes again. */
    private static float open(SkyLight beam) {
        return switch (beam.phase()) {
            // A gap first, through which light shows, and then all of it.
            case CHARGE ->
                    0.12F * smooth((beam.seconds() - 0.6F) / 1.2F)
                            + 0.88F * smooth((beam.seconds() - 2.4F) / 4.6F);
            case SILENCE, LINE, COLUMN, FADE -> 1;
            case FIRE -> 1 - smooth(beam.seconds() / 2.6F);
        };
    }

    /** The light in her opened face: a slit that widens with it, and what is drawn into it. */
    private static void light(
            PoseStack pose, Matrix4f front, SkyLight beam, float open, float now) {
        float strength = beam.strength();
        float lit = Math.max(strength, 0.35F * open);
        if (lit <= 0.01F) {
            return;
        }
        // One hard point in the silence.
        float point = beam.phase() == BeamPhase.SILENCE ? beam.share() : 0;
        pose.pushPose();
        pose.translate(-CRACK, MIDDLE, 0);
        Matrix4f at = pose.last().pose();
        RenderSystem.blendFunc(770, 1);
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(
                0,
                Minecraft.getInstance()
                        .getTextureManager()
                        .getTexture(BeamTextures.glow())
                        .getId());
        BufferBuilder buffer =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float tall = Mth.lerp(point, 0.9F, 0.16F) * (0.55F + 0.45F * lit);
        float wide = Mth.lerp(point, 0.05F + 0.42F * open * lit, 0.16F);
        // Just before what is behind her face, and then over all of it.
        glow(buffer, at, 0, 0, -0.35F, wide * 2.2F, tall * 1.25F, argb(0.75F * lit, 0xC060FF));
        glow(buffer, at, 0, 0, -0.4F, wide * 1.3F, tall, argb(Math.min(1, 1.4F * lit), 0xFF8AE0));
        float heart = Math.max(point, Math.min(1, 1.6F * lit));
        glow(buffer, at, 0, 0, -0.45F, wide * 0.7F, tall * 0.8F, argb(heart, 0xFFFFFF));
        // And before her face, where the halves can't hide it when she turns. Once the column
        // stands it is that which shines, and her face is to be seen.
        float shown = lit * (beam.phase() == BeamPhase.COLUMN ? 0.6F : 1);
        float slit = Mth.lerp(point, 0.07F + 0.13F * open, 0.3F);
        float high = Mth.lerp(point, 1.25F * (0.4F + 0.6F * open), 0.3F);
        glow(buffer, front, 0, 0, FRONT, slit * 3, high * 1.2F, argb(0.6F * shown, 0x9A3CFF));
        glow(buffer, front, 0, 0, FRONT, slit * 1.5F, high, argb(0.8F * shown, 0xFF6AD8));
        glow(
                buffer,
                front,
                0,
                0,
                FRONT,
                slit * 0.6F,
                high * 0.85F,
                argb(Math.max(point, Math.min(1, 1.3F * shown)), 0xFFFFFF));
        float spread = 1.4F + 1.6F * strength;
        glow(buffer, front, 0, 0, FRONT, spread, spread, argb(0.22F * shown, 0xA050FF));
        BufferUploader.drawWithShader(buffer.buildOrThrow());

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // Rays out of the crack, turning so slowly that one hardly sees it.
        for (int i = 0; i < 9; i++) {
            float angle = i * Mth.TWO_PI / 9 + now * 0.0022F * (i % 2 == 0 ? 1 : -1);
            float length = (1 + 0.7F * Mth.sin(now * 0.03F + i * 2)) * 4.5F * strength;
            ray(buffer, front, angle, 0.1F, 0.3F + length, 0.09F, argb(0.4F * strength, 0xFFC8F0));
        }
        // Light runs together there from all over the sky while it gathers.
        if (beam.phase() == BeamPhase.CHARGE) {
            float drawn = smooth((beam.share() - 0.12F) / 0.3F);
            for (int i = 0; i < 90; i++) {
                float seed = i * 0.61803F;
                float life = Mth.frac(now * (0.006F + 0.004F * Mth.frac(seed * 7)) + seed);
                float away = 5.5F * (1 - life * life);
                float angle = Mth.frac(seed * 13) * Mth.TWO_PI + life * 0.9F;
                int rgb = i % 4 == 0 ? 0xFFCC55 : i % 2 == 0 ? 0xFF7AD6 : 0xE8D8FF;
                ray(
                        buffer,
                        front,
                        angle,
                        away,
                        away + 0.15F + 0.6F * life,
                        0.05F,
                        argb(drawn * Math.min(1, life * 3), rgb));
            }
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        pose.popPose();
    }

    private static int argb(float alpha, int rgb) {
        return (int) (255 * Mth.clamp(alpha, 0, 1)) << 24 | rgb;
    }

    private static void glow(
            BufferBuilder buffer,
            Matrix4f at,
            float x,
            float y,
            float z,
            float wide,
            float tall,
            int color) {
        buffer.addVertex(at, x - wide, y - tall, z).setUv(0, 1).setColor(color);
        buffer.addVertex(at, x - wide, y + tall, z).setUv(0, 0).setColor(color);
        buffer.addVertex(at, x + wide, y + tall, z).setUv(1, 0).setColor(color);
        buffer.addVertex(at, x + wide, y - tall, z).setUv(1, 1).setColor(color);
    }

    /** A thin line of light away from the crack, gone at its far end. */
    private static void ray(
            BufferBuilder buffer,
            Matrix4f at,
            float angle,
            float from,
            float to,
            float wide,
            int color) {
        float x = Mth.cos(angle);
        float y = Mth.sin(angle);
        float dx = -y * wide / 2;
        float dy = x * wide / 2;
        float z = FRONT;
        int gone = color & 0xFFFFFF;
        buffer.addVertex(at, x * from + dx, y * from + dy, z).setColor(color);
        buffer.addVertex(at, x * from - dx, y * from - dy, z).setColor(color);
        buffer.addVertex(at, x * to - dx, y * to - dy, z).setColor(gone);
        buffer.addVertex(at, x * to + dx, y * to + dy, z).setColor(gone);
    }

    private static int texture(Head of) {
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        if (textures.getTexture(of.whole, null) == null) {
            textures.register(of.whole, new SimpleTexture(of.texture));
        }
        return textures.getTexture(of.whole).getId();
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

    /**
     * The bone as it stands in the model, with all on it. Its eyes are moved to the side, and its
     * halves swung open as the model's own animation {@code face_open} does it.
     */
    private static void bone(
            BufferBuilder buffer,
            PoseStack pose,
            GeoBone bone,
            Vector3f light,
            float bright,
            float eyes,
            float open,
            Head of) {
        String name = bone.getName();
        if (open > 0.03F && name.equals("crack_line")) {
            return;
        }
        pose.pushPose();
        if (name.startsWith("eye_")) {
            pose.translate(eyes, 0, 0);
        } else if ((open > 0 || of.parted != 0) && name.startsWith("face_")) {
            int side = name.equals("face_left") ? -1 : 1;
            pose.translate(
                    -side * (0.8F * Math.min(1, open * 4) + 2.7F * open + of.closer) / 16, 0, 0);
            RenderUtil.translateToPivotPoint(pose, bone);
            pose.mulPose(Axis.YP.rotationDegrees(-side * (of.parted + SWING * open)));
            RenderUtil.translateAwayFromPivotPoint(pose, bone);
        } else if (open > 0 && name.equals("nose")) {
            // It stands out from its half and would swing over the light.
            pose.translate(4.6F * open / 16, 0, 1.6F * open / 16);
        }
        for (GeoCube cube : bone.getCubes()) {
            cube(buffer, pose, cube, light, bright);
        }
        for (GeoBone child : bone.getChildBones()) {
            bone(buffer, pose, child, light, bright, eyes, open, of);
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
