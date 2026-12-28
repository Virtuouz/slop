package io.github.virtuouz.slop.events.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;

/** Draws the figures: their own models, the borrowed skin, and the light the lanterns give. */
public final class FigureRenderer extends EntityRenderer<LivingEntity> {
    private static final ResourceLocation HALO =
            ResourceLocation.fromNamespaceAndPath("slop_events", "textures/figure/halo.png");
    private static final List<String> LOOKS =
            List.of(
                    "lantern_bearer_a",
                    "lantern_bearer_b",
                    "buried_bell_a",
                    "buried_bell_b",
                    "borrowed_face_a",
                    "borrowed_face_b");
    private static final float FAR = 176;

    private final Map<String, FigureModel> models = new HashMap<>();
    private final PlayerModel<LivingEntity> wide;
    private final PlayerModel<LivingEntity> slim;
    private final ModelPart mask;

    FigureRenderer(EntityRendererProvider.Context context) {
        super(context);
        for (var look : LOOKS)
            models.put(look, FigureModel.load(context.getResourceManager(), look));
        wide = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false);
        slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        // The front of a skin's head, as thin as skin.
        mask = new ModelPart(List.of(front(7, 7, 0), front(39, 7, 0.35F)), Map.of());
    }

    private static ModelPart.Cube front(int u, int v, float wider) {
        return new ModelPart.Cube(
                u,
                v,
                -4,
                -4,
                -0.5F,
                8,
                8,
                1,
                wider,
                wider,
                wider,
                false,
                64,
                64,
                EnumSet.of(Direction.NORTH, Direction.SOUTH));
    }

    @Override
    public ResourceLocation getTextureLocation(LivingEntity entity) {
        var model = models.get(Figures.of(entity).now.look());
        return model == null ? HALO : model.texture;
    }

    // Their lights are seen from farther than a mob, and their limbs reach out of its box.
    @Override
    public boolean shouldRender(
            LivingEntity entity, Frustum frustum, double x, double y, double z) {
        return entity.distanceToSqr(x, y, z) < FAR * FAR
                && frustum.isVisible(entity.getBoundingBox().inflate(3));
    }

    @Override
    public void render(
            LivingEntity entity,
            float yaw,
            float partial,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        var seen = Figures.of(entity);
        if (seen == null || seen.now.state().equals("unlit")) return;
        float age = seen.age(partial);
        float time = entity.tickCount + partial;
        var look = seen.now.look();
        if (look.equals("lantern_light")) {
            float lit = Math.min(1, age / 12);
            glow(stack, buffers, 0.55F, 1.15F, 0.1F, 1.2F * lit, flicker(time, 7));
            pool(stack, buffers, 2.6F * lit, flicker(time, 7));
            return;
        }
        float turned = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - turned));
        if (look.equals("disguised"))
            disguised(entity, seen, age, partial, turned, stack, buffers, light);
        else {
            var model = models.get(look);
            if (model != null) {
                boolean burns =
                        look.startsWith("lantern")
                                && !seen.now.state().equals("dark")
                                && !seen.now.state().equals("out");
                float lit = burns ? seen.now.state().equals("walk") ? Math.min(1, age / 16) : 1 : 0;
                if (burns)
                    light =
                            LightTexture.pack(
                                    Math.max(LightTexture.block(light), Math.round(9 * lit)),
                                    LightTexture.sky(light));
                bare(entity, seen, model, age, partial, turned, stack, buffers, light, lit);
            }
        }
        stack.popPose();
    }

    private void bare(
            LivingEntity entity,
            Figures.Seen seen,
            FigureModel model,
            float age,
            float partial,
            float turned,
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            float lit) {
        var look = seen.now.look();
        float time = entity.tickCount + partial;
        float stride = entity.walkAnimation.position(partial);
        float pace = entity.walkAnimation.speed(partial);
        String state = seen.now.state();
        String before = seen.before.isEmpty() ? state : seen.before;
        float beforeAge = seen.beforeAge;
        float blend = age / 5;
        if (entity.deathTime > 0) {
            before = state;
            beforeAge = age;
            state = "dying";
            age = entity.deathTime + partial;
            blend = age / 4;
        }
        model.reset();
        FigurePoses.of(new FigurePoses.Moment(look, state, age, time, stride, pace))
                .apply(
                        model,
                        FigurePoses.of(
                                new FigurePoses.Moment(
                                        look, before, beforeAge, time, stride, pace)),
                        blend);
        if (!look.startsWith("buried")) {
            float head = Mth.rotLerp(partial, entity.yHeadRotO, entity.yHeadRot) - turned;
            head = Mth.clamp(Mth.wrapDegrees(head), -78, 78);
            float pitch = Mth.clamp(entity.getViewXRot(partial), -40, 40);
            model.add("head", new float[] {-pitch, -head, 0, 0, 0, 0});
        }
        stack.pushPose();
        stack.scale(-1, -1, 1);
        stack.translate(0, -1.5F, 0);
        int overlay = OverlayTexture.pack(0, entity.hurtTime > 0 || entity.deathTime > 0);
        model.root.render(
                stack,
                buffers.getBuffer(RenderType.entityCutoutNoCull(model.texture)),
                light,
                overlay);
        if (lit > 0) {
            float shine = lit * flicker(time, entity.getId());
            int level = Math.round(255 * Mth.clamp(shine, 0, 1));
            model.root.render(
                    stack,
                    buffers.getBuffer(RenderType.eyes(model.glow)),
                    LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,
                    0xFF000000 | level << 16 | level << 8 | level);
        }
        if (model.has("mask") && seen.now.face().isPresent() && entity.deathTime == 0) {
            stack.pushPose();
            model.moveTo(stack, "mask");
            mask.render(
                    stack,
                    buffers.getBuffer(RenderType.entityCutoutNoCull(skin(seen).texture())),
                    light,
                    overlay);
            stack.popPose();
        }
        stack.popPose();
        if (lit > 0) {
            float shine = flicker(time, entity.getId());
            boolean hood = look.endsWith("b");
            if (hood) glow(stack, buffers, 0, 2.05F, 0.45F, 1.5F * lit, shine);
            else glow(stack, buffers, 0.36F, 0.72F, 0.92F, 1.7F * lit, shine);
            pool(stack, buffers, 3.1F * lit, shine);
        }
    }

    private static PlayerSkin skin(Figures.Seen seen) {
        return Minecraft.getInstance()
                .getSkinManager()
                .getInsecureSkin(seen.now.face().orElseThrow());
    }

    private void disguised(
            LivingEntity entity,
            Figures.Seen seen,
            float age,
            float partial,
            float turned,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        if (seen.now.face().isEmpty()) return;
        var skin = skin(seen);
        var model = skin.model() == PlayerSkin.Model.SLIM ? slim : wide;
        var state = seen.now.state();
        float time = entity.tickCount + partial;
        float pace = Math.min(1, entity.walkAnimation.speed(partial));
        float stride = entity.walkAnimation.position(partial);
        float head =
                Mth.wrapDegrees(Mth.rotLerp(partial, entity.yHeadRotO, entity.yHeadRot) - turned);
        model.young = false;
        model.attackTime = entity.getAttackAnim(partial);
        model.crouching = entity.getPose() == Pose.CROUCHING;
        model.prepareMobModel(entity, stride, pace, partial);
        model.setupAnim(entity, stride, pace, time, head, entity.getViewXRot(partial));
        float slip = 0;
        if (state.equals("wave")) {
            float up = Mth.clamp(age / 8, 0, 1);
            model.rightArm.xRot = Mth.lerp(up, model.rightArm.xRot, -0.15F);
            model.rightArm.zRot =
                    Mth.lerp(up, model.rightArm.zRot, 2.62F + 0.32F * Mth.sin(time * 0.42F));
        } else if (state.equals("slip")) {
            // It has begun to do the same, and doesn't know how.
            float start = Mth.clamp(age / 6, 0, 1);
            float shake = Mth.sin(time * 2.9F) * 0.05F * start;
            model.rightArm.xRot = -0.95F * start + shake;
            model.rightArm.yRot = -0.5F * start;
            model.leftArm.xRot = -0.5F * start - shake;
            model.head.zRot = 0.75F * Mth.clamp((age - 6) / 14, 0, 1) + shake;
            slip = Mth.clamp((age - 24) / 20, 0, 1);
        }
        model.hat.copyFrom(model.head);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        if (slip > 0) {
            // What wore it stays standing while the skin goes down.
            var body = models.get("borrowed_face_a");
            body.reset();
            FigurePoses.of(new FigurePoses.Moment("borrowed_face_a", "stalk", 0, time, 0, 0))
                    .apply(body, new FigurePoses(), 1);
            stack.pushPose();
            stack.scale(-1, -1, 1);
            stack.translate(0, -1.5F, 0);
            float size = 0.72F + 0.28F * slip;
            stack.translate(0, 1.5F * (1 - size), 0);
            stack.scale(size, size, size);
            body.root.render(
                    stack,
                    buffers.getBuffer(RenderType.entityCutoutNoCull(body.texture)),
                    light,
                    OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }
        stack.pushPose();
        stack.scale(-0.9375F, -0.9375F, 0.9375F);
        stack.translate(0, -1.501F, 0);
        // It crumples: lower and wider, down to nothing.
        if (slip > 0) {
            float left = 1 - slip * slip;
            stack.translate(0, 1.501F * (1 - left), 0);
            stack.scale(1 + 0.25F * slip, Math.max(0.02F, left), 1 + 0.25F * slip);
        }
        model.renderToBuffer(
                stack,
                buffers.getBuffer(RenderType.entityTranslucent(skin.texture())),
                light,
                OverlayTexture.pack(0, entity.hurtTime > 0));
        stack.popPose();
    }

    /** Never quite still, and each lantern on its own. */
    private static float flicker(float time, int whose) {
        double t = time * 0.31 + whose * 17.3;
        return (float)
                (0.86
                        + 0.07 * Math.sin(t)
                        + 0.05 * Math.sin(t * 2.63 + 1)
                        + 0.05 * Math.sin(t * 5.17 + whose));
    }

    /** The glow in the air around a flame. It faces whoever looks. */
    private void glow(
            PoseStack stack,
            MultiBufferSource buffers,
            float right,
            float up,
            float front,
            float size,
            float shine) {
        stack.pushPose();
        stack.translate(right, up, -front);
        // Undo the figure's own turn, then face the camera.
        var now = stack.last().pose();
        var at = now.transformPosition(new org.joml.Vector3f());
        stack.last().pose().identity().translate(at);
        stack.mulPose(entityRenderDispatcher.cameraOrientation());
        float half = size * (0.92F + 0.08F * shine);
        // Whoever walks right beside a lantern would otherwise look through its glow at the sky.
        shine *= Mth.clamp((at.length() - 1) / 3, 0, 1);
        quad(
                stack,
                buffers.getBuffer(RenderType.eyes(HALO)),
                shine,
                new float[][] {
                    {-half, -half, 0}, {half, -half, 0}, {half, half, 0}, {-half, half, 0}
                });
        stack.popPose();
    }

    /** The light on the ground around the feet. */
    private void pool(PoseStack stack, MultiBufferSource buffers, float half, float shine) {
        float y = 0.03F;
        quad(
                stack,
                buffers.getBuffer(RenderType.eyes(HALO)),
                shine * 0.6F,
                new float[][] {
                    {-half, y, half}, {half, y, half}, {half, y, -half}, {-half, y, -half}
                });
    }

    private static void quad(
            PoseStack stack, VertexConsumer buffer, float shine, float[][] corners) {
        float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        var pose = stack.last();
        for (int i = 0; i < 4; i++)
            buffer.addVertex(pose, corners[i][0], corners[i][1], corners[i][2])
                    .setColor(shine, shine, shine, 1)
                    .setUv(uv[i][0], uv[i][1])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT)
                    .setNormal(pose, 0, 1, 0);
    }
}
