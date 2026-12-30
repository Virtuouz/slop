package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.api.fx.Inputs;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What a layer is given to draw one picture, or to take one tick. */
public final class FxDraw {
    /** Null in a tick. */
    @Nullable public MultiBufferSource buffers;

    public ClientLevel world;

    /** Material supplied by the impact, if any. */
    @Nullable public BlockState surface;

    /** Whether the attachment requests ground projection. */
    public boolean ground;

    public Vec3 eye = Vec3.ZERO;

    /** Where the layer hangs now. */
    public Frame at;

    /** The far end of a layer between two points, or null. */
    @Nullable public Frame to;

    public Inputs in = name -> 0;

    /** 0 everything, 2 the plain form. */
    public int level;

    /** How much of the effect is there, with its strength: 0 to 1 and beyond. */
    public float alpha = 1;

    /** What added light is multiplied by on top: less for players who turned flashes down. */
    public float added = 1;

    /** Ticks that never stop. */
    public float time;

    public float partialTick;
    int number, layer, burstPieces;
    int vertices;
    float width, height;

    /** What paints over what is behind it, as bright as painted. Seen from both sides. */
    public VertexConsumer cover(ResourceLocation texture) {
        return buffers.getBuffer(RenderType.entityTranslucentEmissive(texture, false));
    }

    /** What adds light. Seen from the side its corners go round clockwise: draw both. */
    public VertexConsumer light(ResourceLocation texture) {
        return buffers.getBuffer(RenderType.eyes(texture));
    }

    /** A corner of what covers, at a place in the world. */
    public void cover(VertexConsumer out, Vec3 p, int rgb, float alpha, float u, float v) {
        vertices++;
        out.addVertex((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z))
                .setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, byteOf(alpha))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0, 1, 0);
    }

    /** A corner of added light: it has no opacity, it gets darker instead. */
    public void light(VertexConsumer out, Vec3 p, int rgb, float strength, float u, float v) {
        vertices++;
        float k = Math.clamp(strength * added, 0, 1);
        out.addVertex((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z))
                .setColor(
                        (int) ((rgb >> 16 & 255) * k),
                        (int) ((rgb >> 8 & 255) * k),
                        (int) ((rgb & 255) * k),
                        255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0, 1, 0);
    }

    private static int byteOf(float share) {
        return Math.clamp((int) (share * 255), 0, 255);
    }
}
