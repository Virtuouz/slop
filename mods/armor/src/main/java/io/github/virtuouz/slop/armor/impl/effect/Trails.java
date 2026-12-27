package io.github.virtuouz.slop.armor.impl.effect;

import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.gear.effect.Foes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Spots on the ground that players left behind them, and what those do to who follows. A spot stays
 * until its time is up, also when its player dies or leaves the world it is in, and goes when they
 * leave the game.
 */
final class Trails {
    private static final double RADIUS = 1.25;
    private static final int INTERVAL = 10;
    private static final List<Spot> SPOTS = new ArrayList<>();

    // The effect whose spot acts just now.
    private static ResourceLocation acting;

    private Trails() {}

    private record Spot(
            EffectContext context, ServerLevel level, Vec3 at, List<Action> actions, int until) {
        /** The player as they are now, who is another entity after a death, or null if gone. */
        private ServerPlayer owner(MinecraftServer server) {
            return server.getPlayerList().getPlayer(context.owner().getUUID());
        }
    }

    static void leave(EffectContext context, List<Action> actions, double seconds) {
        // A trail that leaves itself again would never end, and grow with everyone on it.
        if (context.effect().equals(acting)) {
            return;
        }
        SPOTS.add(
                new Spot(
                        context,
                        context.owner().serverLevel(),
                        context.owner().position(),
                        actions,
                        context.owner().server.getTickCount() + (int) Math.round(seconds * 20)));
    }

    static void tick(MinecraftServer server) {
        if (SPOTS.isEmpty()) {
            return;
        }
        int now = server.getTickCount();
        SPOTS.removeIf(spot -> now > spot.until || spot.owner(server) == null);
        if (now % INTERVAL != 0) {
            return;
        }
        // A copy: what a spot does can set off an effect that leaves another one.
        for (Spot spot : List.copyOf(SPOTS)) {
            act(spot, spot.owner(server));
        }
    }

    private static void act(Spot spot, ServerPlayer owner) {
        // What another spot did may have made them leave.
        if (owner == null) {
            return;
        }
        Effects.cloud(
                spot.level,
                ParticleTypes.SNOWFLAKE,
                spot.at.add(0, 0.1, 0),
                3,
                new Vec3(0.4, 0.05, 0.4),
                0);
        acting = spot.context.effect();
        try {
            for (LivingEntity foe :
                    Foes.near(owner, spot.level, spot.at, RADIUS, Optional.empty())) {
                EffectContext on = against(spot.context, owner, foe);
                spot.actions.forEach(action -> action.run(on));
            }
        } finally {
            acting = null;
        }
    }

    /** The player may be another entity by now, after a death. */
    private static EffectContext against(
            EffectContext context, ServerPlayer owner, LivingEntity foe) {
        return new EffectContext(
                owner,
                Optional.of(foe),
                context.effect(),
                context.event(),
                context.strength(),
                context.damage(),
                context.share());
    }

    static void clear() {
        SPOTS.clear();
    }
}
