package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.client.render.WornRenderer.Shine;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** The light of a model with worn parts, and a glow about the instruments that are awake. */
final class WornLight extends GeoRenderLayer<BossAnimatable> {
    private static final RenderType GLOW =
            RenderType.eyes(SlopBosses.id("textures/entity/bula_aura.png"));
    // The glow is drawn this far before what it is about, in blocks, or half of it would be in it.
    private static final float BEFORE = 1.6F;
    private static final float GLOW_STRENGTH = 0.55F;

    private final LookRenderer<?> renderer;
    private final WornRenderer worn;
    private final RenderType type;

    WornLight(LookRenderer<?> renderer, WornRenderer worn, ResourceLocation texture) {
        super(renderer);
        this.renderer = renderer;
        this.worn = worn;
        // Light fades in and out by its alpha, and the fog dims it.
        type =
                RenderType.entityTranslucentEmissive(
                        texture.withPath(path -> path.replace(".png", "_light.png")), false);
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
        if (baseType == null) {
            return;
        }
        worn.light(true);
        renderer.drawEvenly(true);
        renderer.reRender(
                model,
                pose,
                buffers,
                animatable,
                type,
                buffers.getBuffer(type),
                partialTick,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                0xFFFFFFFF);
        renderer.drawEvenly(false);
        List<Shine> shines = List.copyOf(worn.shines());
        worn.light(false);
        if (!shines.isEmpty()) {
            VertexConsumer glow = buffers.getBuffer(GLOW);
            shines.forEach(shine -> shine(shine, renderer.shownScale(), glow));
        }
    }

    private static void shine(Shine shine, float scale, VertexConsumer glow) {
        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        float size = shine.aura().radius() * scale;
        Vector3f middle = new Vector3f(shine.at());
        middle.sub(new Vector3f(shine.at()).normalize(BEFORE * Math.min(2, size)));
        float strength = shine.strength() * GLOW_STRENGTH;
        int color =
                FastColor.ARGB32.colorFromFloat(
                        1,
                        shine.aura().red() * strength,
                        shine.aura().green() * strength,
                        shine.aura().blue() * strength);
        for (int corner = 0; corner < 4; corner++) {
            float right = corner == 0 || corner == 3 ? -1 : 1;
            float up = corner < 2 ? -1 : 1;
            Vector3f at =
                    new Vector3f(right * size, up * size, 0)
                            .rotate(dispatcher.cameraOrientation())
                            .add(middle);
            glow.addVertex(
                    at.x,
                    at.y,
                    at.z,
                    color,
                    (right + 1) / 2,
                    (1 - up) / 2,
                    OverlayTexture.NO_OVERLAY,
                    LightTexture.FULL_BRIGHT,
                    0,
                    1,
                    0);
        }
    }
}
