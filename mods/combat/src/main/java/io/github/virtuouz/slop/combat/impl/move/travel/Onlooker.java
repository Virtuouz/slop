package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A creature in a move, as a player's game shows it. The game's own picture of a body comes a few
 * ticks late and smoothed, while its blade goes by the file: the two would part in a leap. So the
 * body goes by the file too, and by the server's word where something held or pushed it. It knows
 * nothing of a client, so that tests can look through it.
 */
public final class Onlooker {
    /** How much of a difference is still left after a tick. */
    private static final double KEPT = 0.7;

    /** Further than this is no difference but another place. */
    private static final double ELSEWHERE = 2;

    private final Seen seen;
    private Run run;
    private double yaw;
    private double pitch;
    // While the last move still has a bit to go here.
    @Nullable private Run last;
    private double lastYaw;
    // Where the body is by the server's last word and the file, and how far it is drawn from there.
    private Vec3 place;
    private Vec3 slip;
    private double yawOff;
    private double pitchOff;
    private long now;
    private boolean jumped;

    private Onlooker(Run run, RunMessage message, Vec3 shown, long now) {
        this.run = run;
        this.now = now;
        yaw = message.at().yaw();
        pitch = message.at().pitch();
        place = place(message);
        slip = shown.subtract(place);
        snap();
        seen = new Seen(run, new Stand(place.add(slip), yaw, pitch), now);
    }

    /**
     * What a player's game makes of the server's word.
     *
     * @param before what it knew of this body, or null
     * @param shown where it draws the body now
     * @param now the tick of that game that ended last
     * @return empty if it doesn't know the move
     */
    public static Optional<Onlooker> told(
            @Nullable Onlooker before,
            RunMessage message,
            Function<ResourceLocation, Optional<Plan>> plans,
            Vec3 shown,
            long now) {
        Run last = before == null ? null : before.run;
        if (last != null && message.action() < last.action()) {
            return Optional.of(before);
        }
        double start = RunClock.start(last, message, now);
        Optional<Run> run = message.run(plans, start + message.age());
        if (before == null) {
            return run.map(begun -> new Onlooker(begun, message, shown, now));
        }
        run.ifPresent(next -> before.follow(next, message));
        return run.map(next -> before);
    }

    private SnapshotMessage applied;

    /** Keep the current stand separate from the lock carried in a throw announcement. */
    public boolean restore(
            @Nullable SnapshotMessage state, Function<ResourceLocation, Optional<Plan>> plans) {
        if (state == null || applied == state) return true;
        if (state.active().isEmpty()) return false;
        var active = state.active().get();
        Run next =
                RunClock.restore(active, plans, now - (state.tick() - active.start())).orElse(null);
        if (next == null) return false;
        applied = state;
        run = next;
        last = null;
        yaw = state.at().yaw();
        pitch = state.at().pitch();
        yawOff = pitchOff = 0;
        place = state.at().feet();
        slip = Vec3.ZERO;
        seen.follow(next);
        seen.moved(state.at(), now);
        return true;
    }

    /** Between snapshots, follow the same target as the owner, including during a pass. */
    public static Stand player(Run run, Stand last, LivingEntity body, long tick) {
        return Travel.turned(
                run,
                last,
                Travel.stand(body),
                tick,
                Travel.faces(run, tick) ? Travel.mark(run, body, Crowd.of(body)) : null);
    }

    public Seen seen() {
        return seen;
    }

    private void follow(Run next, RunMessage message) {
        boolean same = next.action() == run.action() && next.node().equals(run.node());
        Vec3 shown = place.add(slip);
        if (same) {
            if (!message.locked()) {
                yawOff = Mth.wrapDegrees(message.at().yaw() - yaw);
                pitchOff = message.at().pitch() - pitch;
            }
        } else {
            last = message.joined() ? run : null;
            lastYaw = yaw;
            yaw = message.at().yaw();
            pitch = message.at().pitch();
            yawOff = 0;
            pitchOff = 0;
        }
        run = next;
        seen.follow(next);
        if (!same) {
            seen.faces(next.start(), new Stand(Vec3.ZERO, yaw, pitch));
        }
        place = place(message);
        slip = shown.subtract(place);
        snap();
    }

    private void snap() {
        if (slip.length() > ELSEWHERE) {
            slip = Vec3.ZERO;
            jumped = true;
        }
    }

    /** Where the body is at this game's {@link #now}, if the server has it where it says. */
    private Vec3 place(RunMessage message) {
        // In the tick in which a node begins, its step hasn't moved the body yet.
        double age = message.age();
        Vec3 done = age < 1 ? Vec3.ZERO : run.stepped(run.start() + age);
        if (now >= run.start()) {
            return message.feet().add(Travel.level(run.stepped(now).subtract(done), yaw));
        }
        // Here the last move still has to go what the server has it gone already.
        return last == null ? message.feet() : message.feet().subtract(rest(now));
    }

    /** What is left of the last move's step from a moment on, all of it. */
    private Vec3 rest(double from) {
        return Travel.level(last.stepped(last.end()).subtract(last.stepped(from)), lastYaw);
    }

    /**
     * A tick of this game.
     *
     * @param look which way the body looks here
     * @return where it stands now and which way its blows go
     */
    public Stand tick(long tick, Stand look) {
        boolean begun = tick > run.start();
        if (last != null) {
            place =
                    begun
                            ? place.add(rest(now))
                            : place.add(
                                    Travel.level(
                                            last.stepped(tick).subtract(last.stepped(now)),
                                            lastYaw));
        }
        if (begun) {
            last = null;
            Vec3 part = run.stepped(tick).subtract(run.stepped(Math.max(now, run.start())));
            place = place.add(Travel.level(part, yaw));
        }
        now = tick;
        slip = slip.scale(KEPT);
        Vec3 feet = place.add(slip);
        Stand stand;
        if (last != null) {
            stand = new Stand(feet, lastYaw, pitch);
        } else {
            Stand turned = Travel.turned(run, new Stand(feet, yaw, pitch), look.at(feet), tick);
            // The look comes late here. What the server said last mends that.
            yaw = turned.yaw() + yawOff * (1 - KEPT);
            pitch = turned.pitch() + pitchOff * (1 - KEPT);
            yawOff *= KEPT;
            pitchOff *= KEPT;
            stand = new Stand(feet, yaw, pitch);
        }
        if (jumped) {
            seen.leapt(stand, tick);
        } else {
            seen.moved(stand, tick);
        }
        return stand;
    }

    /** Whether the body was put elsewhere since this was asked last. */
    public boolean jumped() {
        boolean was = jumped;
        jumped = false;
        return was;
    }

    /** Which way the body is drawn: it is still turning while its blows already go the new way. */
    public double drawnYaw() {
        if (last != null) {
            return lastYaw;
        }
        return yaw - run.entry().turn() * (1 - run.entry().share(now - run.start()));
    }

    public Run run() {
        return run;
    }
}
