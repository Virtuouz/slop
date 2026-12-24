package io.github.virtuouz.slop.mobaffixes.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.mobaffixes.client.ClientSettings;
import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * The glowing parts from the _glowmask texture, as bright as the server says. It draws the model
 * again, so for anything but a boss's own model only near by.
 */
final class GlowLayer extends AutoGlowingGeoLayer<BossAnimations> {
    private static final int FULL_LIGHT = 0xF000F0;
    // Dark, but the parts must not turn into black holes.
    private static final float DARKEST = 0.15F;

    private final BossRenderer renderer;
    private final LookSpec look;

    GlowLayer(BossRenderer renderer, LookSpec look) {
        super(renderer);
        this.renderer = renderer;
        this.look = look;
    }

    @Override
    public void render(
            PoseStack pose,
            BossAnimations boss,
            BakedGeoModel model,
            RenderType baseType,
            MultiBufferSource buffers,
            VertexConsumer base,
            float partialTick,
            int light,
            int overlay) {
        Mob mob = renderer.getCurrentEntity();
        if (!look.boss() && tooFar(mob)) {
            return;
        }
        RenderType type = getRenderType(boss, buffers);
        if (type == null) {
            return;
        }
        BossPoses.Pose said = VisibleBosses.pose(mob);
        float glow = said == null ? 1 : said.glow();
        float bright = DARKEST + (1 - DARKEST) * glow;
        int color = renderer.getRenderColor(boss, partialTick, light).argbInt();
        renderer.reRender(
                model,
                pose,
                buffers,
                boss,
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

    private static boolean tooFar(Mob mob) {
        // Bigger mobs are seen from further.
        double range = ClientSettings.get().glowDistance() * Math.max(1, mob.getScale());
        return Minecraft.getInstance()
                        .gameRenderer
                        .getMainCamera()
                        .getPosition()
                        .distanceToSqr(mob.position())
                > range * range;
    }
}
