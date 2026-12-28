package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.bolt.Bolt;
import io.github.virtuouz.slop.bosses.config.LightningSettings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What Celophane remembers from one {@link LightningAttack} to the next: whose turn it is, which
 * hand was the last, where everybody is running, and what still waits to strike.
 */
public final class LightningStrikes {
    // A step this long in one tick is not running, so nobody is led by it.
    private static final double JUMP = 1.5;

    @Nullable private LightningSettings testSettings;
    private boolean changed;
    // Those not struck yet, by the player each was aimed at.
    private final Map<UUID, Bolt> pending = new HashMap<>();
    // Where each was a tick ago, and how far they came since the one before.
    private final Map<UUID, Vec3> last = new HashMap<>();
    private final Map<UUID, Vec3> heading = new HashMap<>();
    @Nullable private UUID aimed;
    private boolean rightHand;
    // Places given by the command, which go first.
    private final Deque<Vec3> asked = new ArrayDeque<>();

    /** Other numbers than her file's, for this one boss. For tests. */
    public void setSettings(@Nullable LightningSettings settings) {
        testSettings = settings;
        changed = true;
    }

    @Nullable
    LightningSettings testSettings() {
        return testSettings;
    }

    /** Once after each {@link #setSettings}. */
    boolean takeChange() {
        boolean now = changed;
        changed = false;
        return now;
    }

    // Places asked for

    /** So many strikes at a place, one after the other, whoever's turn it is: for the command. */
    void ask(Vec3 at, int count) {
        for (int i = 0; i < count; i++) {
            asked.add(at);
        }
    }

    Deque<Vec3> asked() {
        return asked;
    }

    // Whose turn it is

    /** The hand that called the last strikes. */
    boolean rightHand() {
        return rightHand;
    }

    void takeHand(boolean right) {
        rightHand = right;
    }

    void aimedAt(UUID player) {
        aimed = player;
    }

    /** All of them, beginning after the one aimed at last. */
    List<ServerPlayer> inTurn(List<ServerPlayer> targets) {
        List<ServerPlayer> order = new ArrayList<>(targets);
        order.sort(
                Comparator.comparing((ServerPlayer player) ->
                                aimed != null && player.getUUID().compareTo(aimed) <= 0)
                        .thenComparing(ServerPlayer::getUUID));
        return order;
    }

    // What waits to strike

    Map<UUID, Bolt> pending() {
        pending.values().removeIf(bolt -> bolt.struck() || bolt.isRemoved());
        return pending;
    }

    /** What waits to strike is gone, and so is what was asked for. */
    void drop() {
        pending.values().stream().filter(bolt -> !bolt.struck()).forEach(Bolt::discard);
        pending.clear();
        asked.clear();
        last.clear();
        heading.clear();
    }

    /**
     * The same as she leaves the world. While a chunk is unloaded nothing may be taken out of it,
     * so the bolts go a moment later.
     */
    void leave(MinecraftServer server) {
        List<Bolt> bolts = List.copyOf(pending.values());
        pending.clear();
        drop();
        if (bolts.isEmpty()) {
            return;
        }
        server.tell(
                new TickTask(
                        server.getTickCount(),
                        () ->
                                bolts.stream()
                                        .filter(bolt -> !bolt.struck())
                                        .forEach(Bolt::discard)));
    }

    // Where they are running

    /** How far a player came in the last tick, on foot. */
    Vec3 heading(UUID player) {
        return heading.getOrDefault(player, Vec3.ZERO);
    }

    /** Each tick in which lightning could come. */
    void follow(List<ServerPlayer> targets) {
        heading.clear();
        Map<UUID, Vec3> now = new HashMap<>();
        for (ServerPlayer player : targets) {
            Vec3 at = player.position();
            Vec3 before = last.get(player.getUUID());
            if (before != null) {
                Vec3 step = at.subtract(before).multiply(1, 0, 1);
                if (step.lengthSqr() <= JUMP * JUMP) {
                    heading.put(player.getUUID(), step);
                }
            }
            now.put(player.getUUID(), at);
        }
        last.clear();
        last.putAll(now);
    }
}
