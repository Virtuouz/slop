package io.github.virtuouz.slop.bosses.client.render;

import io.github.virtuouz.slop.bosses.client.celophane.CelophaneFace;
import io.github.virtuouz.slop.bosses.client.move.MoveSounds;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.follower.FollowerKind;
import io.github.virtuouz.slop.bosses.follower.FollowerKinds;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** Only loaded with GeckoLib, as everything in this package needs it. */
public final class BossRenderers {
    private BossRenderers() {}

    public static void register() {
        CelophaneFace.register();
        ClientTickEvents.END_WORLD_TICK.register(MoveSounds::tick);
        EntityRendererRegistry.register(Bosses.propType(), PropRenderer::new);
        for (FollowerKind kind : FollowerKinds.kinds()) {
            EntityRendererRegistry.register(
                    FollowerKinds.type(kind.name()),
                    context -> new FollowerRenderer(context, kind));
        }
        for (BossKind kind : Bosses.kinds()) {
            EntityRendererRegistry.register(
                    Bosses.type(kind.name()), context -> new BossRenderer(context, kind));
        }
    }
}
