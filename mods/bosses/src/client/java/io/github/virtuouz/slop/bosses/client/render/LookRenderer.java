package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.entity.Animated;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Look;
import io.github.virtuouz.slop.core.client.BossFlash;
import io.github.virtuouz.slop.core.client.MobRecoil;
import io.github.virtuouz.slop.core.client.fx.FxBones;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** Draws a boss with one look's model. */
final class LookRenderer<E extends Entity & Animated>
        extends GeoReplacedEntityRenderer<E, BossAnimatable> {
    private final Look look;
    private final BossFiles files;
    private final BossModel bossModel;
    // Whether what is drawn now is the second pass. All drawing is on one thread.
    private boolean overlayPass;
    // For a model with worn parts, which draws its boxes by itself; or null.
    @Nullable private final WornRenderer worn;
    private final boolean crumbles;
    // Whether what is drawn now flies about her and must not cross the view close to the eye.
    private boolean orbits;
    // Whether what is drawn now is light that no side of the world dims.
    private boolean evenLight;
    // Whether what is drawn now is the glow in burned cloth, and at what time.
    private boolean embersPass;
    private float embersTime;
    // How the follower now drawn gives way to a hit, or null.
    @Nullable private MobRecoil recoil;
    // The bones effects hang on, while a mob that has such effects is drawn; and where it stands.
    private Set<String> boneNames = Set.of();
    private final Matrix4f drawnAt = new Matrix4f();
    private boolean firstPass;

    static <E extends Entity & Animated> LookRenderer<E> create(
            EntityRendererProvider.Context context,
            EntityType<?> type,
            String name,
            float width,
            float height,
            Look look) {
        BossFiles files = BossFiles.of(name, height, look);
        BossModel model = new BossModel(files, Trails.of(look.model()));
        return new LookRenderer<>(context, type, width, look, files, model);
    }

    private LookRenderer(
            EntityRendererProvider.Context context,
            EntityType<?> type,
            float width,
            Look look,
            BossFiles files,
            BossModel model) {
        // GeckoLib only uses the type for its own messages, which we don't.
        super(context, model, new BossAnimatable(type, look, model));
        this.look = look;
        this.files = files;
        this.bossModel = model;
        if (files.overlay() != null) {
            addRenderLayer(new Overlay(this, files.overlay()));
        }
        if (!files.viewerSkin() && BossFiles.glows(files.texture())) {
            addRenderLayer(new Glow(this, files.texture(), false));
        }
        if (files.overlay() != null && BossFiles.glows(files.overlay())) {
            addRenderLayer(new Glow(this, files.overlay(), true));
        }
        ResourceLocation embers = files.viewerSkin() ? null : BossFiles.embers(files.texture());
        if (embers != null) {
            addRenderLayer(new EmberLayer(this, embers));
        }
        WornParts parts = WornParts.of(look.model());
        worn = parts == null ? null : new WornRenderer(this, parts);
        if (worn != null) {
            addRenderLayer(new WornLight(this, worn, files.texture()));
        }
        crumbles = look.model().equals("aveline");
        withScale(files.drawScale());
        shadowRadius = width * 0.6F;
    }

    /** Where it is drawn, kept so that effects can be told where its bones are. */
    @Override
    public void render(
            E entity,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        boneNames = FxBones.wanted(entity);
        if (!boneNames.isEmpty()) {
            drawnAt.set(pose.last().pose()).invert();
        }
        super.render(entity, yaw, partialTick, pose, buffers, light);
        boneNames = Set.of();
    }

    @Override
    protected float getShadowRadius(E entity) {
        return entity instanceof LivingEntity living ? shadowRadius * living.getScale() : 0;
    }

    /** The viewer's skin may have see-through pixels, as on players. */
    @Override
    public RenderType getRenderType(
            BossAnimatable animatable,
            ResourceLocation texture,
            @Nullable MultiBufferSource buffers,
            float partialTick) {
        return files.viewerSkin()
                ? RenderType.entityTranslucent(texture)
                : super.getRenderType(animatable, texture, buffers, partialTick);
    }

    /** Red when hurt, but a death that is animated shows its own colors. */
    @Override
    public int getPackedOverlay(BossAnimatable animatable, float white, float partialTick) {
        E entity = getCurrentEntity();
        if (entity != null && entity.isDying()) {
            return OverlayTexture.NO_OVERLAY;
        }
        int overlay = super.getPackedOverlay(animatable, white, partialTick);
        return entity instanceof Boss ? BossFlash.overlay(overlay) : overlay;
    }

    /** A death animation already ends where the body is meant to lie. */
    @Override
    protected float getDeathMaxRotation(BossAnimatable animatable) {
        E entity = getCurrentEntity();
        int stage = entity == null ? 0 : entity.stage();
        return bossModel.animation(animatable, "death", stage) == null
                        && bossModel.animation(animatable, "farewell", stage) == null
                ? super.getDeathMaxRotation(animatable)
                : 0;
    }

    /**
     * What the boxes of a model with worn parts depend on is asked once for each time it is drawn.
     */
    @Override
    public void preRender(
            PoseStack pose,
            BossAnimatable animatable,
            BakedGeoModel model,
            @Nullable MultiBufferSource buffers,
            @Nullable VertexConsumer buffer,
            boolean isReRender,
            float partialTick,
            int light,
            int overlay,
            int color) {
        super.preRender(
                pose,
                animatable,
                model,
                buffers,
                buffer,
                isReRender,
                partialTick,
                light,
                overlay,
                color);
        E entity = getCurrentEntity();
        recoil =
                entity instanceof LivingEntity mob && !(entity instanceof Boss)
                        ? MobRecoil.of(mob, partialTick)
                        : null;
        if (worn != null && !isReRender) {
            worn.begin(getCurrentEntity(), partialTick);
        }
    }

    /** How large the model is drawn now. */
    float shownScale() {
        E entity = getCurrentEntity();
        return files.drawScale() * (entity instanceof LivingEntity living ? living.getScale() : 1);
    }

    void drawEvenly(boolean even) {
        evenLight = even;
    }

    /** Bones the stage or the fight hides are left out with all on them. */
    @Override
    public void renderRecursively(
            PoseStack pose,
            BossAnimatable animatable,
            GeoBone bone,
            RenderType type,
            MultiBufferSource buffers,
            VertexConsumer buffer,
            boolean isReRender,
            float partialTick,
            int light,
            int overlay,
            int color) {
        E entity = getCurrentEntity();
        if (entity != null
                && (look.hides(
                                bone.getName(),
                                animatable.blending(getInstanceId(animatable))
                                        ? look.stagesBefore(entity.stage(), entity.animation())
                                        : look.shownStages(
                                                entity.stage(),
                                                entity.animation(),
                                                entity.isDying()))
                        || entity.hiddenBones().contains(bone.getName())
                                != bone.getName().startsWith(Look.EXTRA_BONES))) {
            return;
        }
        firstPass = !isReRender;
        var turn = recoil == null ? null : recoil.turn(bone.getName());
        float x = bone.getRotX(), y = bone.getRotY(), z = bone.getRotZ();
        try {
            if (turn != null) {
                bone.setRotX(x + turn.x);
                bone.setRotY(y + turn.y);
                bone.setRotZ(z + turn.z);
            }
            super.renderRecursively(
                    pose,
                    animatable,
                    bone,
                    type,
                    buffers,
                    buffer,
                    isReRender,
                    partialTick,
                    light,
                    overlay,
                    color);
        } finally {
            if (turn != null) {
                bone.setRotX(x);
                bone.setRotY(y);
                bone.setRotZ(z);
            }
        }
    }

    /** A face that looks up is lit fully, so light drawn as one shows as it was painted. */
    @Override
    public void createVerticesOfQuad(
            GeoQuad quad,
            Matrix4f pose,
            Vector3f normal,
            VertexConsumer buffer,
            int light,
            int overlay,
            int color) {
        if (crumbles && getCurrentEntity() instanceof LivingEntity boss && boss.deathTime > 0) {
            Vector3f middle = Crumble.middle(quad);
            float gone =
                    Crumble.gone(
                            Crumble.share(
                                    boss,
                                    Minecraft.getInstance()
                                            .getTimer()
                                            .getGameTimeDeltaPartialTick(true)),
                            middle);
            if (gone >= 1) {
                return;
            }
            if (gone > 0) {
                quad = Crumble.shrunk(quad, middle, gone);
                color = Crumble.darker(color, gone);
            }
        }
        if (embersPass) {
            Embers.draw(quad, pose, buffer, embersTime);
            return;
        }
        Vector3f lit = evenLight ? new Vector3f(0, 1, 0) : normal;
        if (worn != null && worn.fades()) {
            worn.fadeIn(quad, pose, lit, buffer, light, overlay);
            return;
        }
        super.createVerticesOfQuad(quad, pose, lit, buffer, light, overlay, color);
    }

    /** Each pass draws only its own bones' boxes, and of a skin only what its owner shows. */
    @Override
    public void renderCubesOfBone(
            PoseStack pose,
            GeoBone bone,
            VertexConsumer buffer,
            int light,
            int overlay,
            int color) {
        if (firstPass && boneNames.contains(bone.getName())) {
            // The model looks along -z and has its right at +x; effects count left, up, forward.
            FxBones.put(
                    getCurrentEntity(),
                    bone.getName(),
                    new Matrix4f(drawnAt)
                            .mul(pose.last().pose())
                            .translate(
                                    bone.getPivotX() / 16,
                                    bone.getPivotY() / 16,
                                    bone.getPivotZ() / 16)
                            .rotateY((float) Math.PI));
        }
        if (embersPass && !Embers.glimmers(bone.getName())) {
            return;
        }
        if (worn != null) {
            worn.draw(pose, bone, buffer, light, overlay, color);
        } else if (look.draws(bone.getName(), overlayPass) && !turnedOff(bone.getName())) {
            orbits = NearEye.orbits(bone.getName());
            super.renderCubesOfBone(pose, bone, buffer, light, overlay, color);
            orbits = false;
        }
    }

    /** What orbits a boss is left out piece by piece where it comes too close to the eye. */
    @Override
    public void renderCube(
            PoseStack pose,
            GeoCube cube,
            VertexConsumer buffer,
            int light,
            int overlay,
            int color) {
        if (!orbits || !NearEye.tooClose(pose, cube)) {
            super.renderCube(pose, cube, buffer, light, overlay, color);
        }
    }

    private boolean turnedOff(String bone) {
        if (!files.viewerSkin() || overlayPass) {
            return false;
        }
        PlayerModelPart part =
                switch (bone) {
                    case "hat" -> PlayerModelPart.HAT;
                    case "jacket" -> PlayerModelPart.JACKET;
                    case "sleeve_right" -> PlayerModelPart.RIGHT_SLEEVE;
                    case "sleeve_left" -> PlayerModelPart.LEFT_SLEEVE;
                    case "trouser_right" -> PlayerModelPart.RIGHT_PANTS_LEG;
                    case "trouser_left" -> PlayerModelPart.LEFT_PANTS_LEG;
                    default -> null;
                };
        return part != null && !Minecraft.getInstance().options.isModelPartEnabled(part);
    }

    /** The second pass, with its own texture. */
    private static final class Overlay extends GeoRenderLayer<BossAnimatable> {
        private final LookRenderer<?> renderer;
        private final ResourceLocation texture;

        Overlay(LookRenderer<?> renderer, ResourceLocation texture) {
            super(renderer);
            this.renderer = renderer;
            this.texture = texture;
        }

        @Override
        public void render(
                PoseStack pose,
                BossAnimatable animatable,
                BakedGeoModel model,
                @Nullable RenderType baseType,
                MultiBufferSource buffers,
                @Nullable VertexConsumer base,
                float partialTick,
                int light,
                int overlay) {
            RenderType type = RenderType.entityCutoutNoCull(texture);
            renderer.overlayPass = true;
            renderer.reRender(
                    model,
                    pose,
                    buffers,
                    animatable,
                    type,
                    buffers.getBuffer(type),
                    partialTick,
                    light,
                    overlay,
                    renderer.getRenderColor(animatable, partialTick, light).argbInt());
            renderer.overlayPass = false;
        }
    }

    /** The glow that wanders through burned cloth, added to what is drawn already. */
    private static final class EmberLayer extends GeoRenderLayer<BossAnimatable> {
        private final LookRenderer<?> renderer;
        private final RenderType type;

        EmberLayer(LookRenderer<?> renderer, ResourceLocation texture) {
            super(renderer);
            this.renderer = renderer;
            this.type = RenderType.eyes(texture);
        }

        @Override
        public void render(
                PoseStack pose,
                BossAnimatable animatable,
                BakedGeoModel model,
                @Nullable RenderType baseType,
                MultiBufferSource buffers,
                @Nullable VertexConsumer base,
                float partialTick,
                int light,
                int overlay) {
            Entity entity = renderer.getCurrentEntity();
            // As with the glowmask: what can't be seen has no glow.
            if (entity == null || entity.isInvisible()) {
                return;
            }
            renderer.embersTime = entity.tickCount + partialTick;
            renderer.embersPass = true;
            renderer.reRender(
                    model,
                    pose,
                    buffers,
                    animatable,
                    type,
                    buffers.getBuffer(type),
                    partialTick,
                    light,
                    overlay,
                    -1);
            renderer.embersPass = false;
        }
    }

    /** The glowing pixels of one pass's texture, from its _glowmask. */
    private static final class Glow extends AutoGlowingGeoLayer<BossAnimatable> {
        private final LookRenderer<?> renderer;
        private final ResourceLocation texture;
        private final boolean second;

        Glow(LookRenderer<?> renderer, ResourceLocation texture, boolean second) {
            super(renderer);
            this.renderer = renderer;
            this.texture = texture;
            this.second = second;
        }

        @Override
        protected ResourceLocation getTextureResource(BossAnimatable animatable) {
            return texture;
        }

        @Override
        public void render(
                PoseStack pose,
                BossAnimatable animatable,
                BakedGeoModel model,
                @Nullable RenderType baseType,
                MultiBufferSource buffers,
                @Nullable VertexConsumer base,
                float partialTick,
                int light,
                int overlay) {
            renderer.overlayPass = second;
            // A model with this bone has all its light even, on whichever side it faces.
            renderer.evenLight = model.getBone("even_glow").isPresent();
            super.render(
                    pose,
                    animatable,
                    model,
                    baseType,
                    buffers,
                    base,
                    partialTick,
                    light,
                    // Lights don't turn red with each hit: fast weapons would make them flicker.
                    OverlayTexture.NO_OVERLAY);
            renderer.overlayPass = false;
            renderer.evenLight = false;
        }
    }
}
