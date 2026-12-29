package io.github.virtuouz.slop.occupations.client.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;

/** Draws a mob with an occupation: its body, what it wears and what it carries. */
final class WorkerRenderer extends HumanoidMobRenderer<Mob, WorkerModel> {
    /** As the game draws players and illagers. */
    private static final float SCALE = 0.9375F;

    private final Depths depths;

    WorkerRenderer(EntityRendererProvider.Context context) {
        super(context, new WorkerModel(), 0.5F);
        depths = new Depths(context.getModelManager());
        addLayer(
                new HumanoidArmorLayer<>(
                        this,
                        new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                        new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                        context.getModelManager()));
        addLayer(new Load(this));
    }

    @Override
    public void render(
            Mob mob,
            float yaw,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        Looks.Look look = Workers.look(mob);
        model.show(depths.of(mob), look.body(), look.load());
        super.render(mob, yaw, partialTick, pose, buffers, light);
        model.straighten();
    }

    @Override
    protected void setupRotations(
            Mob mob, PoseStack pose, float age, float yaw, float partialTick, float scale) {
        super.setupRotations(mob, pose, age, yaw, partialTick, scale);
        if (mob.isFallFlying()) {
            float lean = Math.min(1, (mob.getFallFlyingTicks() + partialTick) / 5);
            pose.translate(0, 0.9, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-68 * lean));
            pose.translate(0, -0.9, 0);
        }
    }

    @Override
    protected void scale(Mob mob, PoseStack pose, float partialTick) {
        pose.scale(SCALE, SCALE, SCALE);
    }

    @Override
    protected boolean isShaking(Mob mob) {
        return super.isShaking(mob)
                || mob instanceof AbstractPiglin piglin && piglin.isConverting();
    }

    @Override
    public ResourceLocation getTextureLocation(Mob mob) {
        return Workers.look(mob).bodyPicture();
    }

    /** What tells an occupation, whatever is worn. */
    private static final class Load extends RenderLayer<Mob, WorkerModel> {
        private Load(RenderLayerParent<Mob, WorkerModel> parent) {
            super(parent);
        }

        @Override
        public void render(
                PoseStack pose,
                MultiBufferSource buffers,
                int light,
                Mob mob,
                float walked,
                float speed,
                float partialTick,
                float age,
                float headYaw,
                float headPitch) {
            WorkerModel model = getParentModel();
            BoxModel load = model.load();
            if (load != null && !mob.isInvisible()) {
                model.draw(
                        load,
                        0,
                        pose,
                        buffers.getBuffer(
                                RenderType.entityCutoutNoCull(Workers.look(mob).loadPicture())),
                        light,
                        LivingEntityRenderer.getOverlayCoords(mob, 0),
                        -1);
            }
        }
    }
}
