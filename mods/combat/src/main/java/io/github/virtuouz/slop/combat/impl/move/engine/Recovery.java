package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.impl.move.Profile.Posture;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/** Only a live, authored visit changes the combat target. Terrain still sees the usual box. */
public final class Recovery {
    private Recovery() {}

    static Optional<Posture> current(ServerPlayer player) {
        var run = Engine.of(player).orElse(null);
        if (run == null || !Rules.trial(run)) return Optional.empty();
        var node = run.plan().profile().rules().orElseThrow().nodes().get(run.node());
        return node.body().isEmpty()
                ? Optional.empty()
                : Optional.of(node.posture(run.tick(PlayerMoves.now(player))));
    }

    public static AABB target(Entity entity) {
        AABB box = entity.getBoundingBox();
        if (!(entity instanceof ServerPlayer player)) return box;
        return current(player).map(state -> lower(box, state)).orElse(box);
    }

    static AABB lower(AABB box, Posture state) {
        return state.height == 1 ? box : box.setMaxY(box.minY + box.getYsize() * state.height);
    }
}
