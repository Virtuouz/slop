package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import java.util.function.IntConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.Level;

/**
 * She is never a shadow against the dark. The fog leaves her be wherever she is: at a short render
 * distance it would paint her black from a little over fifty blocks, her head first, as that is the
 * farthest. In the End she is also lit at least as by the starlight from the hole in its sky, and
 * fully while her beam's light is on her.
 */
final class CelophaneLight {
    private static final int STARLIGHT = 13;
    private static final float NO_FOG = 1_000_000;
    // Fog that ends nearer than this blinds, and hides her as everything else.
    private static final float BLINDING = 24;

    private CelophaneLight() {}

    static boolean applies(Boss boss) {
        return boss.getType() == Bosses.type("celophane");
    }

    static void render(Boss boss, MultiBufferSource buffers, int light, IntConsumer draw) {
        int floor = boss.animation().startsWith("beam") ? 15 : STARLIGHT;
        int lit =
                boss.level().dimension() == Level.END
                        ? LightTexture.pack(
                                Math.max(LightTexture.block(light), 6),
                                Math.max(LightTexture.sky(light), floor))
                        : light;
        // The fog is set when a batch is drawn: hers is drawn alone, between two ends of batches.
        if (!(buffers instanceof MultiBufferSource.BufferSource batch)
                || RenderSystem.getShaderFogEnd() < BLINDING) {
            draw.accept(lit);
            return;
        }
        batch.endBatch();
        float start = RenderSystem.getShaderFogStart();
        float end = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(NO_FOG);
        RenderSystem.setShaderFogEnd(NO_FOG + 1);
        try {
            draw.accept(lit);
            batch.endBatch();
        } finally {
            RenderSystem.setShaderFogStart(start);
            RenderSystem.setShaderFogEnd(end);
        }
    }
}
