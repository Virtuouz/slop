package io.github.virtuouz.slop.bosses.called;

import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.core.api.combat.Downed;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * All that one boss has called, on the server. It belongs to the running fight: nothing of it is
 * saved, and it is gone when the boss dies, gives up or leaves the world.
 */
public final class Calls {
    /** So many of one boss live at once, whatever its file says. */
    public static final int MOST = 30;

    private Boss boss;
    // Its boss is between two lives, and another body will take over.
    private boolean waiting;
    private final List<Call> calls = new ArrayList<>();
    private final List<CalledCreature> creatures = new ArrayList<>();
    private long tickedAt = Long.MIN_VALUE / 2;
    private long endedAt = Long.MIN_VALUE / 2;
    private long askedAt = Long.MIN_VALUE;
    private List<ServerPlayer> prey = List.of();
    private int players = 1;

    public Calls(Boss boss) {
        this.boss = boss;
    }

    Boss boss() {
        return boss;
    }

    // What there is

    /** The creatures that live now, without those that are just going. */
    public List<CalledCreature> creatures() {
        return creatures.stream().filter(Calls::lives).toList();
    }

    public List<CalledPortal> portals() {
        return calls.stream()
                .map(Call::portal)
                .filter(portal -> portal != null && !portal.isRemoved() && !portal.isGoing())
                .toList();
    }

    private static boolean lives(CalledCreature creature) {
        return !creature.isRemoved() && !creature.isGoing();
    }

    int count() {
        return creatures().size();
    }

    int count(Call call) {
        return (int) creatures().stream().filter(one -> one.call() == call).count();
    }

    int holding(ServerPlayer player) {
        return (int)
                creatures.stream()
                        .filter(one -> lives(one) && one.isHolding() && one.prey() == player)
                        .count();
    }

    // Calling

    /** Whether these would be called now, if the boss decided to. */
    public boolean isReady(CallSettings settings) {
        return calls.size() < settings.mostSources()
                && boss.level().getGameTime() - endedAt >= settings.restSeconds() * 20;
    }

    /** One that can begin now, or null: too many go on, or a creature's file is missing. */
    @Nullable
    Call prepare(CallSettings settings) {
        return calls.size() < settings.mostSources() ? Call.of(this, settings) : null;
    }

    void begin(Call call, @Nullable Vec3 at) {
        calls.add(call);
        call.begin(at);
    }

    void missing(ResourceLocation creature) {
        SlopBosses.LOGGER.error(
                "{} calls {}, but no creature of that name could be read",
                boss.kind().name(),
                creature);
    }

    void add(CalledCreature creature) {
        creatures.add(creature);
    }

    // Each tick

    /** Called by the boss as long as it is in the world. */
    public void tick() {
        tickedAt = boss.level().getGameTime();
        creatures.removeIf(CalledCreature::isRemoved);
        if (calls.isEmpty() || !boss.isAlive()) {
            return;
        }
        Parts.CALLED.enter();
        try {
            for (Call call : List.copyOf(calls)) {
                call.tick();
            }
        } finally {
            Parts.CALLED.exit();
        }
        if (calls.removeIf(Call::isOver)) {
            endedAt = tickedAt;
        }
    }

    /** There is no boss any more that it belongs to. */
    boolean isAbandoned() {
        return boss.isRemoved() && !waiting;
    }

    /** From now on it stands still, until the boss's next body takes over what is left. */
    public void await() {
        waiting = true;
    }

    /** The boss has a new body. */
    public void belongTo(Boss next) {
        boss = next;
        waiting = false;
    }

    /** Whether they may do anything: the boss goes on. */
    boolean isActing() {
        return boss.isAlive() && !boss.isRemoved() && boss.level().getGameTime() - tickedAt <= 1;
    }

    // Whom they are after

    /** Those in the fight who stand, or all if nobody does. Asked by many, so worked out once. */
    List<ServerPlayer> prey() {
        ask();
        return prey;
    }

    /** How many players the fight has now, those who are down too; at least 1. */
    int players() {
        ask();
        return players;
    }

    private void ask() {
        long now = boss.level().getGameTime();
        if (askedAt != now) {
            askedAt = now;
            List<ServerPlayer> all =
                    boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL);
            players = Math.max(1, all.size());
            prey = Downed.standingFirst(all);
        }
    }

    /**
     * Whom a creature goes for: they spread over the players, and among those who have as few after
     * them it takes the nearest. It only leaves someone who has clearly more than another.
     */
    @Nullable
    ServerPlayer choose(CalledCreature creature) {
        ServerPlayer now = creature.prey();
        ServerPlayer best =
                prey().stream()
                        .min(
                                Comparator.<ServerPlayer>comparingInt(one -> others(creature, one))
                                        .thenComparingDouble(creature::distanceToSqr))
                        .orElse(null);
        boolean keeps =
                now != null
                        && prey().contains(now)
                        && (creature.isHolding()
                                || others(creature, now) <= others(creature, best));
        return keeps ? now : best;
    }

    private int others(CalledCreature creature, ServerPlayer player) {
        int count = 0;
        for (CalledCreature other : creatures) {
            if (other != creature && other.prey() == player && lives(other)) {
                count++;
            }
        }
        return count;
    }

    // Its end

    void sendAway(Call call) {
        creatures.stream().filter(one -> one.call() == call).forEach(CalledCreature::go);
    }

    /** Closes every portal and sends every creature away, so that players see them go. */
    public void end() {
        calls.forEach(Call::end);
        creatures.forEach(CalledCreature::go);
        if (!calls.isEmpty()) {
            endedAt = boss.level().getGameTime();
        }
        calls.clear();
    }

    /**
     * The boss goes on to its next life. What was called in this one goes, unless its file says
     * that it stays.
     */
    public void nextLife() {
        for (Call call : List.copyOf(calls)) {
            if (!call.settings().staysInNextLife()) {
                call.end();
                calls.remove(call);
                endedAt = boss.level().getGameTime();
            }
        }
        creatures.stream()
                .filter(one -> !one.call().settings().staysInNextLife())
                .forEach(CalledCreature::go);
    }

    /** Takes all of it out of the world at once. */
    public void dismiss() {
        calls.stream()
                .map(Call::portal)
                .filter(portal -> portal != null)
                .forEach(CalledPortal::discard);
        creatures.forEach(CalledCreature::discard);
        calls.clear();
        creatures.clear();
        endedAt = Long.MIN_VALUE / 2;
    }

    /** A line about each portal and one about the creatures, for operators. */
    public List<String> describe() {
        List<String> lines = new ArrayList<>();
        for (CalledPortal portal : portals()) {
            lines.add(
                    "portal, "
                            + Math.round(portal.getHealth())
                            + " of "
                            + Math.round(portal.getMaxHealth())
                            + " health");
        }
        lines.add(count() + " of at most " + MOST + " creatures");
        return lines;
    }
}
