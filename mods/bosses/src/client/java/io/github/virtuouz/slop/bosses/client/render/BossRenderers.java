package io.github.virtuouz.slop.bosses.client.render;

import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** Only loaded with GeckoLib, as everything in this package needs it. */
public final class BossRenderers {
    private BossRenderers() {}

    public static void register() {
        EntityRendererRegistry.register(Bosses.propType(), PropRenderer::new);
        for (BossKind kind : Bosses.kinds()) {
            EntityRendererRegistry.register(
                    Bosses.type(kind.name()), context -> new BossRenderer(context, kind));
        }
    }
}
