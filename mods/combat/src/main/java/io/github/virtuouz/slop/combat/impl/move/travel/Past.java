package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.engine.Recovery;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where somebody was when the attacker saw them. A player with a slow line strikes where a creature
 * stood up to four ticks ago. PvP uses the current tick. A delayed creature stroke can read the
 * moving parts from its original tick.
 */
public final class Past {
    /** Further than this in a tick is no walking but a jump through space. */
    private static final double WARP = 4;

    static final int MOST_TICKS = 4;

    // A target needs the box before it too, and there is the one of now.
    private static final int KEPT = MOST_TICKS + 2;

    /** Creatures further away than this aren't remembered, nor more of them than so many. */
    private static final double AROUND = 8;

    static final int MOST_CREATURES = 32;

    /** One creature as one attacker saw it, the newest at {@code tick % KEPT}. */
    private static final class Trail {
        final AABB[] boxes = new AABB[KEPT];
        final long[] ticks = new long[KEPT];
        final boolean[] open = new boolean[KEPT];
        long newest;

        void add(long tick, AABB box, boolean clear) {
            int i = (int) (tick % KEPT);
            boxes[i] = box;
            ticks[i] = tick;
            open[i] = clear;
            newest = tick;
        }

        /** Null if it wasn't seen then. */
        AABB at(long tick) {
            int i = (int) Math.floorMod(tick, (long) KEPT);
            return boxes[i] != null && ticks[i] == tick && open[i] ? boxes[i] : null;
        }
    }

    private static final Map<UUID, Map<Integer, Trail>> TRAILS = new HashMap<>();

    private record Pose(long tick, Level level, Vec3 feet, List<AABB> parts) {}

    private static final Map<ServerPlayer, Pose[]> POSES = new WeakHashMap<>();

    static void remember(ServerPlayer player, long tick) {
        var parts = Recovery.drawn(player);
        if (parts.isEmpty() && !POSES.containsKey(player)) return;
        var history = POSES.computeIfAbsent(player, key -> new Pose[KEPT]);
        history[Math.floorMod(tick, KEPT)] =
                parts.isEmpty() ? null : new Pose(tick, player.level(), player.position(), parts);
        if (parts.isEmpty() && Arrays.stream(history).allMatch(Objects::isNull))
            POSES.remove(player);
    }

    private static Pose pose(ServerPlayer player, long tick) {
        var history = POSES.get(player);
        if (history == null) return null;
        Pose pose = history[Math.floorMod(tick, KEPT)];
        return pose != null && pose.tick == tick && pose.level == player.level() ? pose : null;
    }

    public static List<Target> parts(Entity attacker, Entity victim) {
        return victim instanceof ServerPlayer player
                ? parts(attacker, player, player.server.getTickCount())
                : List.of(target(attacker, victim));
    }

    /** A delayed creature stroke uses the pose on its own tick. PvP still uses the current tick. */
    public static List<Target> parts(Entity attacker, ServerPlayer player, long tick) {
        Pose saved = pose(player, tick);
        var now = saved == null ? Recovery.drawn(player) : saved.parts;
        if (now.isEmpty()) return List.of(target(attacker, player));
        var feet = saved == null ? player.position() : saved.feet;
        Pose before = pose(player, (saved == null ? player.server.getTickCount() : tick) - 1);
        var from = before != null && before.feet.closerThan(feet, WARP) ? before.parts : now;
        List<Target> result = new ArrayList<>();
        for (int i = 0; i < now.size(); i++)
            result.add(new Target(player.getId(), from.get(i), now.get(i)));
        return result;
    }

    private Past() {}

    public static Target target(Entity attacker, Entity target) {
        AABB now = Recovery.target(target);
        if (attacker instanceof ServerPlayer player && moves(target)) {
            int ticks = delay(player);
            Trail trail =
                    ticks == 0
                            ? null
                            : TRAILS.getOrDefault(player.getUUID(), Map.of()).get(target.getId());
            Target then = trail == null ? null : back(trail, target.getId(), now, ticks);
            if (then != null) {
                return then;
            }
        }
        Vec3 back = new Vec3(target.xo, target.yo, target.zo).subtract(target.position());
        return new Target(target.getId(), back.length() > WARP ? now : now.move(back), now);
    }

    /** As far back as the creature was in sight and walked all the way to where it is now. */
    private static Target back(Trail trail, int id, AABB now, int ticks) {
        Target best = null;
        AABB later = trail.at(trail.newest);
        if (later == null || !later.getCenter().closerThan(now.getCenter(), WARP)) {
            return null;
        }
        for (int i = 1; i <= ticks + 1; i++) {
            AABB before = trail.at(trail.newest - i);
            if (before == null || !before.getCenter().closerThan(later.getCenter(), WARP)) {
                break;
            }
            best = i == 1 ? null : new Target(id, before, later);
            later = before;
        }
        return best;
    }

    /** Creatures only, and none that is a boss or belongs to one. */
    private static boolean moves(Entity target) {
        return target instanceof LivingEntity creature
                && !(target instanceof Player)
                && !Immovable.is(creature);
    }

    /**
     * How old the picture is that this player acts on, in ticks. The server measures that itself
     * and smooths it, a quarter of the new time with each answer.
     */
    public static int delay(ServerPlayer player) {
        return player.connection == null
                ? 0
                : Math.clamp(Math.round(player.connection.latency() / 50F), 0, MOST_TICKS);
    }

    /** Remembers who is around an attacker, once a tick before their blades are looked at. */
    static void look(ServerPlayer attacker, long tick) {
        if (delay(attacker) == 0) {
            TRAILS.remove(attacker.getUUID());
            return;
        }
        Map<Integer, Trail> trails =
                TRAILS.computeIfAbsent(attacker.getUUID(), id -> new HashMap<>());
        List<LivingEntity> around =
                attacker.level()
                        .getEntitiesOfClass(
                                LivingEntity.class,
                                attacker.getBoundingBox().inflate(AROUND),
                                creature -> creature.isAlive() && moves(creature));
        if (around.size() > MOST_CREATURES) {
            around.sort(Comparator.comparingDouble(attacker::distanceToSqr));
            around = around.subList(0, MOST_CREATURES);
        }
        Vec3 eyes = attacker.getEyePosition();
        for (LivingEntity creature : around) {
            AABB box = creature.getBoundingBox();
            boolean clear =
                    attacker.level()
                                    .clip(
                                            new ClipContext(
                                                    eyes,
                                                    box.getCenter(),
                                                    ClipContext.Block.COLLIDER,
                                                    ClipContext.Fluid.NONE,
                                                    attacker))
                                    .getType()
                            == HitResult.Type.MISS;
            trails.computeIfAbsent(creature.getId(), id -> new Trail()).add(tick, box, clear);
        }
        trails.values().removeIf(trail -> trail.newest < tick);
    }

    /** Between two moves nothing is remembered for long. */
    static void tick(long tick) {
        TRAILS.values()
                .removeIf(trails ->
                        trails.values().stream().allMatch(trail -> trail.newest < tick - KEPT));
    }

    /** How many creatures are remembered for this attacker. */
    static int size(ServerPlayer attacker) {
        return TRAILS.getOrDefault(attacker.getUUID(), Map.of()).size();
    }

    static void forget(ServerPlayer player) {
        POSES.remove(player);
        TRAILS.remove(player.getUUID());
    }

    static void clear() {
        POSES.clear();
        TRAILS.clear();
    }
}
