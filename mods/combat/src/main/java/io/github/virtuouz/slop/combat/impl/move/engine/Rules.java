package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Profile.Condition;
import io.github.virtuouz.slop.combat.impl.move.Profile.Request;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.travel.Leap;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import io.github.virtuouz.slop.combat.impl.move.travel.WorldRoom;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * When a press, a roll and a landing count. Asked the same way by the server and players' games.
 */
public final class Rules {
    /** A press counts in the last ticks of a node, so many at most. */
    private static final double OPEN = 4;

    /** So shortly before a blade lands, a roll waits until it has. */
    private static final double COMMITTED = 2;

    private static final double EPSILON = 1.0E-6;

    private Rules() {}

    /** From when on a press counts. An earlier one does nothing, and in a leap none counts. */
    public static double open(Run run) {
        if (trial(run))
            return exits(run).stream()
                    .filter(e -> e.on() == Request.LIGHT || e.on() == Request.HEAVY)
                    .mapToDouble(e -> run.time(e.open()))
                    .min()
                    .orElse(Double.POSITIVE_INFINITY);
        if (run.part().flight().isPresent()) {
            // It would be kept until after the landing, and lead nowhere from there.
            return Double.POSITIVE_INFINITY;
        }
        double struck =
                run.part().blows().stream()
                        .mapToDouble(blow -> run.time(blow.at().end()))
                        .max()
                        .orElse(run.start());
        return run.end() - Math.min(OPEN, (run.end() - struck) / 2);
    }

    /**
     * What a press that counts leads to, or empty if the move has nothing for it.
     *
     * @param held the movement keys at the press
     */
    public static Optional<Run> link(Run run, Graph.Input input, Steering held, double pressed) {
        if (trial(run)) return Optional.empty();
        if (pressed < open(run) - EPSILON || pressed > run.end() + run.plan().graph().keep()) {
            return Optional.empty();
        }
        return run.part().links().stream()
                .filter(link -> link.on() == input && (link.when().isEmpty() || run.hurt()))
                .findFirst()
                .map(link -> run.linked(link.to(), held, Math.max(run.end(), pressed)));
    }

    /**
     * The node that an ability came out of, as if it had ended only when the ability did. A press
     * goes on from its links, so the combo goes on with the node that would have come next.
     *
     * @param left the run of that node, as it ended
     * @param ability the ability's run, as it ended
     */
    public static Run handedBack(Run left, Run ability) {
        return new Run(
                ability.action(),
                left.plan(),
                left.ask(),
                left.node(),
                left.way(),
                left.steered(),
                ability.end() - left.timing().length(),
                left.before(),
                left.behind(),
                left.timing(),
                left.lock(),
                left.held(),
                left.far(),
                left.hurt() || ability.hurt());
    }

    /** When a roll asked for now may begin, or empty if the move doesn't allow one any more. */
    public static OptionalDouble roll(Run run, double now) {
        if (trial(run)) {
            for (var window : node(run).roll()) {
                if (now < run.time(window.close())) {
                    return OptionalDouble.of(Math.max(now, run.time(window.open())));
                }
            }
            return OptionalDouble.empty();
        }
        double at = now;
        for (Graph.Blow blow :
                run.part().blows().stream()
                        .sorted(Comparator.comparingDouble(blow -> blow.at().first()))
                        .toList()) {
            double end = run.time(blow.at().end());
            if (end > at + EPSILON && run.time(blow.at().first()) - at < COMMITTED - EPSILON) {
                at = end;
            }
        }
        double until = run.part().rollUntil().map(run::time).orElse(run.end());
        return at <= until + EPSILON ? OptionalDouble.of(at) : OptionalDouble.empty();
    }

    public static boolean trial(Run run) {
        return run.plan().profile().rules().isPresent();
    }

    private static Profile.Node node(Run run) {
        return run.plan().profile().rules().orElseThrow().nodes().get(run.node());
    }

    private static List<Profile.Exit> exits(Run run) {
        return node(run).exits();
    }

    static double attackDeadline(Run run, double down) {
        return exits(run).stream()
                .filter(e ->
                        (e.on() == Request.LIGHT || e.on() == Request.HEAVY)
                                && down >= run.time(e.open()))
                .mapToDouble(e -> run.time(e.yieldAt()) + e.late())
                .max()
                .orElse(Double.NEGATIVE_INFINITY);
    }

    public static double expires(Run run) {
        if (!trial(run)) return run.end() + run.plan().graph().keep();
        return exits(run).stream()
                .filter(e -> e.on() != Request.AUTO)
                .mapToDouble(e -> run.time(e.yieldAt()) + e.late())
                .max()
                .orElse(run.end());
    }

    /** Down and settlement are separate server observations. */
    public record Order(
            Request on,
            Steering keys,
            double down,
            double settled,
            @Nullable ResourceLocation ability) {
        public static Order attack(Graph.Input input, Steering keys, double down, double settled) {
            return new Order(
                    input == Graph.Input.HEAVY ? Request.HEAVY : Request.LIGHT,
                    keys,
                    down,
                    settled,
                    null);
        }

        public static Order automatic(Run run) {
            return new Order(Request.AUTO, run.ask().held(), run.start(), run.start(), null);
        }

        private boolean offers(Profile.Exit exit) {
            return exit.on() == on
                    && (on != Request.ABILITY
                            || exit.target().isEmpty()
                            || exit.target().get().graph().equals(ability));
        }

        public double due(Run run) {
            for (var exit : exits(run)) {
                if (!offers(exit)) continue;
                double yieldAt = run.time(exit.yieldAt());
                if (on == Request.AUTO) return yieldAt;
                if (down >= run.time(exit.open())
                        && Math.max(down, settled) <= yieldAt + exit.late())
                    return Math.max(yieldAt, settled);
            }
            return Double.POSITIVE_INFINITY;
        }
    }

    /** Events belong to one visit. Sample physical state again at the actual decision. */
    public static final class Facts {
        private final EnumSet<Condition> events = EnumSet.noneOf(Condition.class);
        private Vec3 feet;
        private double rise;
        private boolean ground;
        private boolean landed;
        private boolean moved;
        private boolean contact;

        public Facts(Player player) {
            feet = player.position();
            ground = player.onGround();
        }

        public void record(Condition event) {
            events.add(event);
        }

        public void contact() {
            contact = true;
        }

        public void observe(Player player) {
            rise = player.getY() - feet.y;
            landed = !ground && player.onGround();
            ground = player.onGround();
            moved = player.position().subtract(feet).horizontalDistanceSqr() > 1e-8;
            feet = player.position();
            if (player.horizontalCollision) record(Condition.WALL);
        }

        public Set<Condition> sample(Player player, Run run, Order order, double at) {
            var facts = events.clone();
            if (run.hurt()) facts.add(Condition.HURT);
            if (run.held() || player.horizontalCollision) facts.add(Condition.WALL);
            if (!contact
                    && !run.hurt()
                    && !facts.contains(Condition.BLOCKED)
                    && !facts.contains(Condition.WALL)
                    && run.part().blows().stream().allMatch(b -> run.time(b.at().end()) <= at))
                facts.add(Condition.WHIFF);
            if (landed || !ground && player.onGround()) facts.add(Condition.LANDED);
            if (player.onGround()) facts.add(Condition.SUPPORTED);
            if (player.isSwimming()) facts.add(Condition.SWIMMING);
            else if (player.isInWater() || player.isInLava()) facts.add(Condition.WADING);
            else if (!player.onGround()
                    && !player.onClimbable()
                    && !player.getAbilities().flying
                    && !player.isFallFlying()
                    && !player.isPassenger()) {
                facts.add(Condition.AIR);
                // Server velocity can still hold the launch speed long after the apex.
                double vertical = player.getY() - feet.y;
                if (vertical == 0) vertical = rise;
                if (vertical == 0) vertical = player.getDeltaMovement().y;
                if (vertical > 0) facts.add(Condition.RISING);
                if (vertical < 0) facts.add(Condition.FALLING);
            }
            if (player.isSprinting()) facts.add(Condition.SPRINT);
            if (Blocks.isShield(player.getOffhandItem())) facts.add(Condition.SHIELD);
            facts.add(
                    moved || player.position().subtract(feet).horizontalDistanceSqr() > 1e-8
                            ? Condition.MOVED
                            : Condition.STOPPED);
            if (order.on == Request.HEAVY) facts.add(Condition.HELD);
            switch (order.keys.along()) {
                case FORWARD -> facts.add(Condition.FORWARD);
                case BACK -> facts.add(Condition.BACK);
                default -> {}
            }
            switch (order.keys.across()) {
                case LEFT -> facts.add(Condition.LEFT);
                case RIGHT -> facts.add(Condition.RIGHT);
                default -> {}
            }
            return facts;
        }
    }

    /** A matching refusal is final too. Never fall through to a graph link. */
    public static Optional<Profile.Target> choose(
            Run run, Order order, double at, Set<Condition> facts) {
        if (!Double.isFinite(at) || order.due(run) > at) return Optional.empty();
        for (var exit : exits(run)) {
            if (order.offers(exit)
                    && at <= run.time(exit.yieldAt()) + exit.late()
                    && facts.containsAll(exit.when())) return exit.target();
        }
        return Optional.empty();
    }

    public static Optional<Run> link(Player player, Run run, Order order, double at, Facts facts) {
        var conditions = facts.sample(player, run, order, at);
        var target = choose(run, order, at, conditions).orElse(null);
        if (target == null) return Optional.empty();
        var data = player.registryAccess();
        var bundle = MoveData.bundle(data, run.plan().id()).result().orElseThrow();
        var plan = bundle.plans().get(target.graph());
        var wish =
                Wish.of(
                                player,
                                target.graph(),
                                order.keys,
                                conditions.contains(Condition.ROLL),
                                conditions.contains(Condition.PERFECT))
                        .orElse(null);
        if (wish == null || plan == null) return Optional.empty();
        var support =
                plan.profile().rules().orElseThrow().nodes().get(target.node()).motion().support();
        double clip = bundle.supports().get(support).entries().get(target.entry());
        Run next = run.linked(plan, wish, target.node(), at, clip, order.on == Request.AUTO);
        if (!next.entersInTime()
                || next.part().flight().isPresent()
                        && !Leap.room(next, Travel.stand(player), new WorldRoom(player)))
            return Optional.empty();
        if (player instanceof ServerPlayer server) {
            if (Live.on())
                Sync.source(server, run)
                        .row(
                                Kind.YIELD,
                                "",
                                new TraceEvent.Choice(
                                        Live.name(order.on()),
                                        order.keys.code(),
                                        Live.names(conditions),
                                        target.graph().toString(),
                                        target.node(),
                                        target.entry()));
            // The timing map already starts at the catch, so keep the clip's base offset.
            Sync.pin(
                    server,
                    bundle.manifest().revision(),
                    target.entry(),
                    next.part().from(),
                    List.of());
        }
        return Optional.of(next);
    }

    /** Pause the predecessor's clock for the actual time spent in a weave. */
    public static Run resume(Run left, int action, double pause) {
        return new Run(
                action,
                left.plan(),
                left.ask(),
                left.node(),
                left.way(),
                left.steered(),
                left.start() + pause,
                left.before(),
                left.behind(),
                left.timing(),
                left.lock(),
                left.held(),
                left.far(),
                left.hurt(),
                left.passed());
    }

    /** What a leap comes to by the end of a tick. */
    public enum Landing {
        FLYING,
        LANDED,
        MISSED
    }

    public static Landing landing(Run run, Footing footing) {
        Graph.Flight flight = run.part().flight().orElseThrow();
        double at = footing.tick() - run.start();
        boolean down = footing.ground() && footing.to().feet().y <= footing.from().feet().y;
        if (at <= flight.launch() || (!down && at < flight.land().end())) {
            return Landing.FLYING;
        }
        return down && at >= flight.land().first() && at < flight.land().end() + 1
                ? Landing.LANDED
                : Landing.MISSED;
    }
}
