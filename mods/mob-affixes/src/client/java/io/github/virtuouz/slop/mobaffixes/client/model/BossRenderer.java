package io.github.virtuouz.slop.mobaffixes.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.client.BossFlash;
import io.github.virtuouz.slop.core.client.MobRecoil;
import io.github.virtuouz.slop.mobaffixes.body.BodyPose;
import io.github.virtuouz.slop.mobaffixes.client.ClientSettings;
import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.mob.DetailDistance;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Draws one model. A boss's own model is drawn as GeckoLib does it; the other looks also show what
 * the normal mob would.
 */
final class BossRenderer extends GeoReplacedEntityRenderer<Mob, BossAnimations> {
    private static final float BABY = 0.5F;
    // A little more than the game takes to glide a mob to its new place.
    private static final int GLIDE_TICKS = 4;

    private final LookSpec look;
    // Reused for every face drawn. All drawing is on one thread.
    private final Vector3f normal = new Vector3f();
    // The mobs that were last drawn without their small detail, and whether the one now drawn is.
    private final Set<Mob> farAway = Collections.newSetFromMap(new WeakHashMap<>());
    private boolean withoutDetail;
    // The mobs last drawn lying, and until which tick one that lay down or got up is moved.
    private final Set<Mob> lying = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<Mob, Integer> moved = new WeakHashMap<>();
    // While the glow is drawn, the faces that have any of it. Null to draw every face.
    @Nullable private Map<GeoCube, GeoQuad[]> glowing;
    // How the mob now drawn gives way to a hit, or null.
    @Nullable private MobRecoil recoil;

    BossRenderer(EntityRendererProvider.Context context, LookSpec look) {
        this(context, look, new BossGeoModel(look));
    }

    private BossRenderer(
            EntityRendererProvider.Context context, LookSpec look, BossGeoModel model) {
        // GeckoLib only uses the type for its own messages, which we don't.
        super(context, model, new BossAnimations(EntityType.CREEPER, look, model));
        this.look = look;
        if (look.glow()) {
            addRenderLayer(new GlowLayer(this, look));
        }
        if (!look.boss()) {
            addRenderLayer(new ChargedLayer(this));
            addRenderLayer(new HeldLayer(this, look));
        }
        withScale(1 / look.size());
        shadowRadius = look.shadow();
    }

    /**
     * The game glides a mob to where it now is. A body that lies down or gets up is at once where
     * its animation has it.
     */
    @Override
    public void render(
            Mob mob,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        boolean down = mob.hasPose(Pose.SLEEPING);
        if (down ? lying.add(mob) : lying.remove(mob)) {
            moved.put(mob, mob.tickCount + GLIDE_TICKS);
        }
        Integer until = moved.get(mob);
        pose.pushPose();
        if (until != null && mob.tickCount < until) {
            pose.translate(
                    mob.lerpTargetX() - Mth.lerp(partialTick, mob.xOld, mob.getX()),
                    mob.lerpTargetY() - Mth.lerp(partialTick, mob.yOld, mob.getY()),
                    mob.lerpTargetZ() - Mth.lerp(partialTick, mob.zOld, mob.getZ()));
        }
        recoil = look.boss() ? null : MobRecoil.of(mob, partialTick);
        super.render(mob, yaw, partialTick, pose, buffers, light);
        pose.popPose();
    }

    @Override
    public void renderRecursively(
            PoseStack pose,
            BossAnimations animatable,
            GeoBone bone,
            RenderType type,
            MultiBufferSource buffers,
            VertexConsumer buffer,
            boolean isReRender,
            float partialTick,
            int light,
            int overlay,
            int color) {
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

    /** Sets which faces the next drawing is limited to, or null for all of them. */
    void onlyFaces(@Nullable Map<GeoCube, GeoQuad[]> faces) {
        glowing = faces;
    }

    private boolean isFar(Mob mob) {
        boolean far =
                DetailDistance.far(
                        farAway.contains(mob),
                        Minecraft.getInstance()
                                .gameRenderer
                                .getMainCamera()
                                .getPosition()
                                .distanceToSqr(mob.position()),
                        // Bigger mobs are seen from further, as with the glow.
                        ClientSettings.get().detailDistance() * Math.max(1, mob.getScale()));
        if (far) {
            farAway.add(mob);
        } else {
            farAway.remove(mob);
        }
        return far;
    }

    /** Bones ending in _fine hold small boxes that can't be seen from far away. */
    @Override
    public void renderCubesOfBone(
            PoseStack pose,
            GeoBone bone,
            VertexConsumer buffer,
            int light,
            int overlay,
            int color) {
        if (!withoutDetail || !bone.getName().endsWith("_fine")) {
            super.renderCubesOfBone(pose, bone, buffer, light, overlay, color);
        }
    }

    /**
     * What GeckoLib does, without the new objects it makes for every cube and face. Flat cubes need
     * more care and are left to it.
     */
    @Override
    public void renderCube(
            PoseStack pose,
            GeoCube cube,
            VertexConsumer buffer,
            int light,
            int overlay,
            int color) {
        GeoQuad[] faces = glowing == null ? cube.quads() : glowing.get(cube);
        if (faces == null) {
            return;
        }
        Vec3 size = cube.size();
        if (size.x() == 0 || size.y() == 0 || size.z() == 0) {
            super.renderCube(pose, cube, buffer, light, overlay, color);
            return;
        }
        Vec3 turn = cube.rotation();
        if (turn.x() != 0 || turn.y() != 0 || turn.z() != 0) {
            RenderUtil.translateToPivotPoint(pose, cube);
            RenderUtil.rotateMatrixAroundCube(pose, cube);
            RenderUtil.translateAwayFromPivotPoint(pose, cube);
        }
        PoseStack.Pose last = pose.last();
        for (GeoQuad quad : faces) {
            if (quad != null) {
                last.normal().transform(quad.normal(), normal);
                createVerticesOfQuad(quad, last.pose(), normal, buffer, light, overlay, color);
            }
        }
    }

    /** A boss that swims in the ground is drawn that far under it. */
    @Override
    public Vec3 getRenderOffset(Mob entity, float partialTick) {
        Vec3 offset = super.getRenderOffset(entity, partialTick);
        BodyPose body = VisibleBosses.body(entity);
        float sink = body == null ? 0 : body.sink();
        // A death can interrupt a dive or a breach. The pile rests on the same floor either way.
        if (entity.isDeadOrDying()
                && look.model().equals(LookSpec.geo("look/skeleton/skeleton_nether_star"))) {
            sink =
                    Mth.lerp(
                            Math.min(1, (entity.deathTime + partialTick) / 10),
                            sink,
                            1.5F * entity.getScale() / look.size());
        }
        return offset.add(0, -sink, 0);
    }

    /**
     * How far the body is turned over. GeckoLib asks this for the dying and for the sleeping: a
     * death animation already ends on the ground, but a sleeping body has to be laid down.
     */
    @Override
    protected float getDeathMaxRotation(BossAnimations boss) {
        Mob mob = getCurrentEntity();
        if (mob != null && mob.hasPose(Pose.SLEEPING) && !mob.isDeadOrDying()) {
            return 90;
        }
        return getGeoModel() instanceof BossGeoModel model && model.has(boss, "death") ? 0 : 90;
    }

    /** The shadow follows the size the mob really has, as vanilla shadows do. */
    @Override
    protected float getShadowRadius(Mob mob) {
        if (look.boss()) {
            return super.getShadowRadius(mob);
        }
        return shadowRadius * mob.getScale() / look.size() * (mob.isBaby() ? BABY : 1);
    }

    /** Babies are half size, and a creeper swells as in the normal game. */
    @Override
    public void scaleModelForRender(
            float width,
            float height,
            PoseStack pose,
            BossAnimations boss,
            BakedGeoModel model,
            boolean isReRender,
            float partialTick,
            int light,
            int overlay) {
        super.scaleModelForRender(
                width, height, pose, boss, model, isReRender, partialTick, light, overlay);
        Mob mob = getCurrentEntity();
        if (isReRender) {
            return;
        }
        withoutDetail = !look.boss() && isFar(mob);
        if (look.boss()) {
            return;
        }
        if (mob.isBaby()) {
            pose.scale(BABY, BABY, BABY);
        }
        if (mob instanceof Creeper creeper) {
            float swelling = creeper.getSwelling(partialTick);
            float throb = 1 + Mth.sin(swelling * 100) * swelling * 0.01F;
            float grown = Mth.clamp(swelling, 0, 1);
            grown *= grown * grown * grown;
            // A giant that swelled by the same share would grow by blocks.
            float share = look.size() < 2 ? 1 : 1 / look.size();
            float wide = 1 + ((1 + grown * 0.4F) * throb - 1) * share;
            float high = 1 + ((1 + grown * 0.1F) / throb - 1) * share;
            pose.scale(wide, high, wide);
        }
    }

    /** Red when hurt, and a creeper flashes white while its fuse burns. */
    @Override
    public int getPackedOverlay(BossAnimations boss, float white, float partialTick) {
        Mob mob = getCurrentEntity();
        if (look.boss()) {
            return BossFlash.overlay(super.getPackedOverlay(boss, white, partialTick));
        }
        float flash = white;
        if (mob instanceof Creeper creeper) {
            float swelling = creeper.getSwelling(partialTick);
            flash = (int) (swelling * 10) % 2 == 0 ? 0 : Mth.clamp(swelling, 0.5F, 1);
            // A giant turned wholly white would hide the warnings that build up on it.
            flash *= look.size() < 2 ? 1 : 0.6F;
        }
        return OverlayTexture.pack(
                OverlayTexture.u(flash),
                OverlayTexture.v(look.motion().red(mob.hurtTime, mob.deathTime)));
    }

    /** As the normal mobs do while they turn into another one. */
    @Override
    public boolean isShaking(BossAnimations boss) {
        Mob mob = getCurrentEntity();
        if (look.boss()) {
            return super.isShaking(boss);
        }
        return super.isShaking(boss)
                || mob instanceof Zombie zombie && zombie.isUnderWaterConverting()
                || mob instanceof Skeleton skeleton && skeleton.isFreezeConverting();
    }
}
