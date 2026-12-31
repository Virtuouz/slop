package io.github.virtuouz.slop.combat.impl.move;

import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.move.hit.Sweep;
import io.github.virtuouz.slop.combat.impl.move.travel.Walk;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Server time in ticks. An empty blow denotes the landing of a flight. */
public record GroundContact(
        int attacker,
        String blow,
        Graph.Side side,
        double time,
        double phase,
        double clip,
        Vec3 place,
        Direction normal,
        BlockState state,
        double speed,
        int impact) {
    public static GroundContact at(
            LivingEntity body, Run run, String blow, Graph.Side side, Sweep.BlockTouch hit) {
        int impact = impact(body, run, side, blow.isEmpty());
        double phase = run.tick(hit.time());
        return new GroundContact(
                body.getId(),
                blow,
                side,
                hit.time(),
                phase,
                run.part().from() + phase,
                hit.place(),
                hit.normal(),
                body.level().getBlockState(hit.block()),
                hit.speed(),
                (int) Math.round(impact * Walk.multiplier(body, run, hit.time())));
    }

    public static int impact(LivingEntity body, Run run, Graph.Side side, boolean landingHit) {
        var stack = side == Graph.Side.MAIN ? body.getMainHandItem() : body.getOffhandItem();
        var override = run.part().impact();
        if (landingHit) {
            var landing = run.landingNode();
            override = landing.impact().or(() -> run.part().impact());
        }
        return override.orElseGet(() ->
                Movesets.of(body.level().registryAccess(), stack)
                        .map(kind ->
                                kind.moveset()
                                        .impact()
                                        .orElseGet(() -> fallback(kind.id().getPath())))
                        .orElse(0));
    }

    /** Older packs have no impact field. */
    static int fallback(String kind) {
        return switch (kind) {
            case "hammer", "ultra_greatsword" -> 2;
            case "sword", "axe", "mace" -> 1;
            default -> 0;
        };
    }

    public double strength() {
        return impact * Math.min(1, speed);
    }
}
