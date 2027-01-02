package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.CombatConfig;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A blow lands after the tracker runs. Match the next tracker pass to the end of travel. */
public final class MobMovement {
    private static final int LIMIT = 6;
    private static final Map<Entity, MobMovement> pending = new IdentityHashMap<>();
    private final ServerLevel level;
    private Vec3 start;
    private int remaining;
    @Nullable private BooleanSupplier send;

    private MobMovement(ServerLevel level, Vec3 start) {
        this.level = level;
        this.start = start;
    }

    static void register() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> pending.clear());
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            // Expire blocked hits too. A later walk must not spend an old hit's update.
            if (pending.isEmpty()) return;
            pending.entrySet()
                    .removeIf(entry -> {
                        var step = entry.getValue();
                        if (step.level != level) return false;
                        return step.finished(entry.getKey());
                    });
        });
    }

    private boolean finished(Entity mob) {
        var update = send;
        send = null;
        if (update == null
                || mob.level() != level
                || !mob.isAlive()
                || mob.isPassenger()
                || start.equals(mob.trackingPosition())
                || !update.getAsBoolean()) return true;
        start = mob.trackingPosition();
        return --remaining == 0;
    }

    public static void watch(Entity target) {
        if (target instanceof Mob
                && target.level() instanceof ServerLevel level
                && !target.isPassenger()
                && CombatConfig.get().earlyMobMovement()) {
            // Several strikes in one tick still produce one position per mob.
            var step =
                    pending.computeIfAbsent(
                            target, mob -> new MobMovement(level, mob.trackingPosition()));
            step.remaining = LIMIT;
        }
    }

    @Nullable
    public static MobMovement pending(Entity entity) {
        return pending.isEmpty() ? null : pending.get(entity);
    }

    /**
     * Once we have sent a step, its position is also the tracker base. Stop when vanilla advances
     * that base. An interval with no new distance cannot take over interpolation.
     */
    public void afterTravel(Vec3 base, BooleanSupplier send) {
        if (remaining < LIMIT && !base.equals(start)) return;
        this.send = send;
    }
}
