package io.github.virtuouz.slop.armor.impl.effect;

import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Spots on the ground that players left behind them, and what those do to who follows. */
final class Trails {
    private static final double RADIUS = 1.25;
    private static final int INTERVAL = 10;
    private static final List<Spot> SPOTS = new ArrayList<>();

    private Trails() {}

    private record Spot(
            EffectContext context, ServerLevel level, Vec3 at, List<Action> actions, int until) {}

    static void leave(EffectContext context, List<Action> actions, double seconds) {
        SPOTS.add(
                new Spot(
                        context,
                        context.owner().serverLevel(),
                        context.owner().position(),
                        actions,
                        context.owner().server.getTickCount() + (int) Math.round(seconds * 20)));
    }

    static void tick(int now) {
        if (SPOTS.isEmpty()) {
            return;
        }
        SPOTS.removeIf(spot -> now > spot.until || spot.context.owner().hasDisconnected());
        if (now % INTERVAL != 0) {
            return;
        }
        for (Spot spot : SPOTS) {
            spot.level.sendParticles(
                    ParticleTypes.SNOWFLAKE,
                    spot.at.x,
                    spot.at.y + 0.1,
                    spot.at.z,
                    3,
                    0.4,
                    0.05,
                    0.4,
                    0);
            for (LivingEntity foe :
                    Foes.near(
                            spot.context.owner(), spot.level, spot.at, RADIUS, Optional.empty())) {
                EffectContext on = ArmorEffects.against(spot.context, foe);
                spot.actions.forEach(action -> action.run(on));
            }
        }
    }

    static void clear() {
        SPOTS.clear();
    }
}
