package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import java.util.function.IntConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.Level;

/**
 * In the End she is never a shadow against its dark: she is lit at least as by the starlight from
 * the hole in its sky, fully while her beam's light is on her, and the fog leaves her be, which at a
 * short render distance would paint her black from a little over fifty blocks.
 */
final class CelophaneLight {
    private static final int STARLIGHT = 13;
    private static final float NO_FOG = 1_000_000;

    private CelophaneLight() {}

    static boolean applies(Boss boss) {
        return boss.getType() == Bosses.type("celophane") && boss.level().dimension() == Level.END;
    }

    static void render(Boss boss, MultiBufferSource buffers, int light, IntConsumer draw) {
        int floor = boss.animation().startsWith("beam") ? 15 : STARLIGHT;
        int lit =
                LightTexture.pack(
                        Math.max(LightTexture.block(light), 6),
                        Math.max(LightTexture.sky(light), floor));
        // The fog is set when a batch is drawn: hers is drawn alone, between two ends of batches.
        if (!(buffers instanceof MultiBufferSource.BufferSource batch)) {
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
