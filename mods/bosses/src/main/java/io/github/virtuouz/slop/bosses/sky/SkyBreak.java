package io.github.virtuouz.slop.bosses.sky;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** One break made from code, seen by the players near it. Made by {@link SkyBreaks#open}. */
public final class SkyBreak {
    private final UUID id = UUID.randomUUID();
    private final ServerLevel level;
    private final SkyPane pane;
    private final Vec3 around;
    private final double radius;
    private final Set<ServerPlayer> watchers = Collections.newSetFromMap(new IdentityHashMap<>());
    private SkyTimes times = SkyTimes.NONE;
    private boolean removed;

    SkyBreak(ServerLevel level, SkyPane pane, Vec3 around, double radius) {
        this.level = level;
        this.pane = pane;
        this.around = around;
        this.radius = radius;
    }

    ServerLevel level() {
        return level;
    }

    public SkyPane pane() {
        return pane;
    }

    public SkyTimes times() {
        return times;
    }

    public boolean isRemoved() {
        return removed;
    }

    /** The first blow: cracks grow from the middle. */
    public void crack() {
        times = times.crackedAt(level.getGameTime());
        tell();
    }

    /** The second blow: the middle falls out. */
    public void breakOpen() {
        times = times.brokenAt(level.getGameTime());
        tell();
    }

    /** It heals over this many ticks, 0 for at once, and is then removed. */
    public void close(int ticks) {
        times = times.closedAt(level.getGameTime(), ticks);
        tell();
    }

    /** Gone without a trace, now. */
    public void remove() {
        removed = true;
        watchers.forEach(player -> send(player, true));
        watchers.clear();
    }

    /** Whether it is over and can be forgotten. */
    boolean tick() {
        if (removed || times.over(level.getGameTime())) {
            removed = true;
            return true;
        }
        List<ServerPlayer> present = level.players();
        watchers.removeIf(player -> {
            boolean left =
                    !present.contains(player) || player.position().distanceTo(around) > radius + 16;
            if (left) {
                send(player, true);
            }
            return left;
        });
        for (ServerPlayer player : present) {
            if (player.position().distanceTo(around) <= radius && watchers.add(player)) {
                send(player, false);
            }
        }
        return false;
    }

    private void tell() {
        watchers.forEach(player -> send(player, false));
    }

    private void send(ServerPlayer player, boolean remove) {
        if (!ServerPlayNetworking.canSend(player, SkyMessage.TYPE)) {
            return;
        }
        long now = level.getGameTime();
        ServerPlayNetworking.send(
                player,
                new SkyMessage(
                        id,
                        remove,
                        pane,
                        now - times.crack(),
                        now - times.broken(),
                        now - times.close(),
                        times.closeTicks()));
    }
}
