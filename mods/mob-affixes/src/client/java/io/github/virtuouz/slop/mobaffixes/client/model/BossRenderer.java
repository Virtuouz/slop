package io.github.virtuouz.slop.mobaffixes.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

final class BossRenderer extends GeoReplacedEntityRenderer<Mob, BossAnimations> {
    BossRenderer(EntityRendererProvider.Context context, BossModels.Look look) {
        // GeckoLib only uses the type for its own messages, which we don't.
        super(
                context,
                new BossGeoModel(look.title()),
                new BossAnimations(EntityType.CREEPER, look));
        addRenderLayer(new Glow(this));
        withScale(1 / look.size());
        shadowRadius = 0.6F;
    }

    /** The glowing parts from the _glowmask texture, as bright as the server says. */
    private static final class Glow extends AutoGlowingGeoLayer<BossAnimations> {
        private static final int FULL_LIGHT = 0xF000F0;
        // Dark, but the parts must not turn into black holes.
        private static final float DARKEST = 0.15F;

        private final BossRenderer boss;

        private Glow(BossRenderer boss) {
            super(boss);
            this.boss = boss;
        }

        @Override
        public void render(
                PoseStack stack,
                BossAnimations animatable,
                BakedGeoModel model,
                RenderType baseType,
                MultiBufferSource buffers,
                VertexConsumer base,
                float partialTick,
                int light,
                int overlay) {
            RenderType type = getRenderType(animatable, buffers);
            if (type == null) {
                return;
            }
            BossPoses.Pose pose = VisibleBosses.pose(boss.getCurrentEntity());
            float glow = pose == null ? 1 : pose.glow();
            float bright = DARKEST + (1 - DARKEST) * glow;
            int color = boss.getRenderColor(animatable, partialTick, light).argbInt();
            boss.reRender(
                    model,
                    stack,
                    buffers,
                    animatable,
                    type,
                    buffers.getBuffer(type),
                    partialTick,
                    FULL_LIGHT,
                    overlay,
                    FastColor.ARGB32.color(
                            FastColor.ARGB32.alpha(color),
                            (int) (FastColor.ARGB32.red(color) * bright),
                            (int) (FastColor.ARGB32.green(color) * bright),
                            (int) (FastColor.ARGB32.blue(color) * bright)));
        }
    }

    /** The death animation already ends on the ground. */
    @Override
    protected float getDeathMaxRotation(BossAnimations boss) {
        return 0;
    }
}
