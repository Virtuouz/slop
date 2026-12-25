package io.github.virtuouz.slop.bosses.client.hole;

import io.github.virtuouz.slop.bosses.hole.BlackHoles;
import io.github.virtuouz.slop.bosses.hole.Lens;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.Util;
import net.minecraft.client.renderer.entity.NoopRenderer;

/** Draws the black holes. */
public final class HoleClient {
    private HoleClient() {}

    public static void register() {
        // The entity only says where one is; it is drawn after everything else.
        EntityRendererRegistry.register(BlackHoles.type(), NoopRenderer::new);
        // Working out how light bends takes a moment, better now than when the first one opens.
        Util.backgroundExecutor().execute(Lens::get);
        HoleRenderer renderer = new HoleRenderer();
        WorldRenderEvents.LAST.register(renderer::render);
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(renderer::forget));
    }
}
