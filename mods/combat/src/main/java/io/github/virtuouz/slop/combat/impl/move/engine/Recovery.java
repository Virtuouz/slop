package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Profile.Posture;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.travel.Walk;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Only a live, authored visit changes the combat target. Terrain still sees the usual box. */
public final class Recovery {
    private Recovery() {}

    public static void hurt(ServerPlayer player, float lost) {
        if (lost > 0 && Walk.knockedOut(player, lost)) Engine.stop(player, End.FELL);
    }

    static Optional<Posture> current(ServerPlayer player) {
        Posture recovery = Walk.recovering(player);
        if (recovery != null) return Optional.of(recovery);
        if (Walk.fallingOut(player)) return Optional.of(Posture.AIRBORNE);
        var run = Engine.of(player).orElse(null);
        if (run == null || !Rules.trial(run)) return Optional.empty();
        var node = run.plan().profile().rules().orElseThrow().nodes().get(run.node());
        return node.body().isEmpty()
                ? Optional.empty()
                : Optional.of(node.posture(run.tick(PlayerMoves.now(player))));
    }

    private static final List<String> PARTS = List.of("hurt_pelvis", "hurt_chest", "hurt_head");

    /** Empty means to keep the caller's usual hit test. */
    public static List<AABB> drawn(Entity entity) {
        if (!(entity instanceof ServerPlayer player)) return List.of();
        var run = Engine.of(player).orElse(null);
        if (run == null || !Rules.trial(run) || run.track(PARTS.getFirst()) == null)
            return List.of();
        Stand stand = Engine.standing(player).orElseThrow().at(player.position());
        return boxes(run, stand, PlayerMoves.now(player));
    }

    public static List<AABB> boxes(Run run, Stand stand, double time) {
        if (!Rules.trial(run) || PARTS.stream().anyMatch(name -> run.track(name) == null))
            return List.of();
        return PARTS.stream()
                .map(name -> {
                    Vec3 at = run.world(name, Vec3.ZERO, stand, time);
                    return new AABB(at, at).inflate(.25);
                })
                .toList();
    }

    /** If all miss, returning any part preserves the miss in the caller's clip. */
    public static AABB first(List<AABB> parts, Vec3 from, Vec3 to, float margin) {
        double nearest = Double.POSITIVE_INFINITY;
        AABB result = parts.getFirst();
        for (var part : parts) {
            var hit = part.inflate(margin).clip(from, to);
            if (hit.isEmpty()) continue;
            double distance = from.distanceToSqr(hit.get());
            if (distance < nearest) {
                nearest = distance;
                result = part;
            }
        }
        return result;
    }

    public static List<AABB> parts(Entity entity) {
        var parts = drawn(entity);
        return parts.isEmpty() ? List.of(legacy(entity)) : parts;
    }

    public static AABB target(Entity entity) {
        var parts = drawn(entity);
        return parts.isEmpty() ? legacy(entity) : parts.stream().reduce(AABB::minmax).orElseThrow();
    }

    private static AABB legacy(Entity entity) {
        AABB box = entity.getBoundingBox();
        if (!(entity instanceof ServerPlayer player)) return box;
        return current(player).map(state -> lower(box, state)).orElse(box);
    }

    static AABB lower(AABB box, Posture state) {
        return state.height == 1 ? box : box.setMaxY(box.minY + box.getYsize() * state.height);
    }
}
