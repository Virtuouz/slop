package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Momentum;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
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
import io.github.virtuouz.slop.core.api.combat.Immovable;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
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

    /** When the exit takes a buffered attack. A legacy leap has no opening. */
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
        var window = io.github.virtuouz.slop.combat.impl.weapon.WeaponRule.of(run).window(run);
        if (window != null
                && io.github.virtuouz.slop.combat.impl.weapon.WeaponRule.of(run).cancelsTail(run))
            return Math.max(run.start(), run.end() - window.lead());
        return run.end()
                - (window == null
                        ? Math.min(OPEN, (run.end() - struck) / 2)
                        : Math.min(window.lead(), run.end() - struck));
    }

    /**
     * What a press that counts leads to, or empty if the move has nothing for it.
     *
     * @param held the movement keys at the press
     */
    public static Optional<Run> link(Run run, Graph.Input input, Steering held, double pressed) {
        return link(run, input, held, pressed, java.util.Set.of());
    }

    static Optional<Run> link(
            Run run,
            Graph.Input input,
            Steering held,
            double pressed,
            java.util.Set<Graph.From> directions) {
        if (trial(run)) return Optional.empty();
        var window = io.github.virtuouz.slop.combat.impl.weapon.WeaponRule.of(run).window(run);
        double late = window == null ? run.plan().graph().keep() : window.late();
        if (pressed < open(run) - EPSILON || pressed > run.end() + late) {
            return Optional.empty();
        }
        return run.part().links().stream()
                .filter(link -> link.on() == input && (link.when().isEmpty() || run.hurt()))
                .filter(link ->
                        link.direction()
                                .map(d ->
                                        switch (d) {
                                            case LEFT -> held.across() == StepWay.LEFT;
                                            case RIGHT -> held.across() == StepWay.RIGHT;
                                            case BACK -> held.along() == StepWay.BACK;
                                            default -> directions.contains(d);
                                        })
                                .orElse(true))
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

    public static Profile.Motion motion(Run run) {
        return node(run).motion();
    }

    private static List<Profile.Exit> exits(Run run) {
        return node(run).exits();
    }

    static double attackDeadline(Run run, double down, double buffer) {
        return exits(run).stream()
                .filter(e ->
                        (e.on() == Request.LIGHT || e.on() == Request.HEAVY)
                                && down >= run.time(e.open()) - buffer)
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

    // A landing hold beyond the clip runs at game speed.
    private static double exitTime(Run run, double tick) {
        return run.time(tick) + Math.max(0, tick - run.part().ticks());
    }

    /** Down and settlement are separate server observations. */
    public record Order(
            Request on,
            Steering keys,
            double down,
            double settled,
            @Nullable ResourceLocation ability,
            Set<Condition> snapshot) {
        public Order(
                Request on,
                Steering keys,
                double down,
                double settled,
                @Nullable ResourceLocation ability) {
            this(on, keys, down, settled, ability, Set.of());
        }

        /** Opt-in profiles decide the branch at key down, before the yield. */
        public Order capture(Player player, Movement movement, Run run) {
            if (!trial(run)
                    || exits(run).stream().noneMatch(e -> e.when().contains(Condition.PRESS)))
                return this;
            var facts =
                    movement.visual(
                            player,
                            keys,
                            run.plan().profile().rules().orElseThrow().plungeHeight());
            if (!player.isSprinting()) facts.remove(Condition.SPRINT);
            facts.add(Condition.PRESS);
            // Holding forward across a handoff continues the phrase.
            if (run.plan().id().toString().equals("sketch:scythe")
                    && run.ask().held().along() == StepWay.FORWARD) facts.remove(Condition.FORWARD);
            // The wheel itself puts the player in the air. A continuation tap
            // during that leap is still neutral, including held-forward chains.
            if ((run.node().equals("wheel") && run.plan().id().toString().equals("sketch:scythe")
                            || run.plan().id().toString().equals("sketch:cut")
                                    && (run.node().equals("wheel_air")
                                            || run.node().equals("vault")))
                    && !facts.contains(Condition.FORWARD)
                    && keys.across() == StepWay.NONE
                    && keys.along() != StepWay.BACK
                    && !facts.contains(Condition.CROUCH)
                    && !facts.contains(Condition.SPRINT)) facts.remove(Condition.AIR);
            return new Order(on, keys, down, settled, ability, Set.copyOf(facts));
        }

        public static Order attack(Graph.Input input, Steering keys, double down, double settled) {
            return new Order(
                    input == Graph.Input.HEAVY ? Request.HEAVY : Request.LIGHT,
                    keys,
                    down,
                    settled,
                    null);
        }

        // A buffered down belongs to its own exit's opening. Settlement keeps its real time.
        public Order buffered(Run run, double buffer) {
            if (!trial(run)) return this;
            for (var exit : exits(run)) {
                if (!offers(exit) || !snapshot.isEmpty() && !snapshot.containsAll(exit.when()))
                    continue;
                double open = run.time(exit.open());
                if (down < open && down >= open - buffer)
                    return new Order(on, keys, open, settled, ability, snapshot);
            }
            return this;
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
                if (!offers(exit) || !snapshot.isEmpty() && !snapshot.containsAll(exit.when()))
                    continue;
                if (on == Request.AUTO) return exitTime(run, exit.yieldAt());
                double yieldAt = run.time(exit.yieldAt());
                if (exit.when().contains(Condition.PRESS)
                        && exit.target()
                                .map(t ->
                                        t.node().equals(run.node())
                                                && t.graph().toString().equals("sketch:cut"))
                                .orElse(false)) yieldAt = run.end();
                if (down >= run.time(exit.open())
                        && Math.max(down, settled) <= yieldAt + exit.late())
                    return Math.max(yieldAt, settled);
            }
            return Double.POSITIVE_INFINITY;
        }
    }

    /** Once per tick, including the approach before the first attack. */
    public static final class Movement {
        private Vec3 feet;
        private double rise;
        private boolean ground;
        private int landed;
        private double supportY;
        private boolean hopAir;
        private boolean sprintAir;
        private int sprint;
        private boolean sneaking;
        private boolean slide;
        private StepWay lastSide = StepWay.RIGHT;
        @Nullable private Steering keys;
        private boolean moved;
        private int hop;
        private long touchdowns;
        private int aerials;
        private int counted = -1;
        private boolean hung;

        // A guard cancels the catch and slide, but does not refund an aerial or a hit hang.
        public void guard(Player player) {
            landed = 0;
            slide = false;
            sprint = 0;
            sneaking = player.isShiftKeyDown();
            keys = null;
        }

        // Sync can publish the opener just before the first NODE callback.
        public int count(Player player, Run run) {
            if (supported(player)) return 0;
            return aerials + (counted == run.action() ? 0 : 1);
        }

        public boolean hung() {
            return hung;
        }

        public void restore(int action, int used, boolean spent) {
            if (ground) return;
            counted = action;
            aerials = used;
            hung = spent;
        }

        public void refused(int action) {
            if (counted == action) {
                counted = -1;
                aerials = Math.max(0, aerials - 1);
            }
        }

        StepWay lastSide() {
            return lastSide;
        }

        public void rememberSide(Run run) {
            var pass = run.part().pass().orElse(null);
            if (pass != null && pass.beside().isPresent() && run.perfectDodge())
                lastSide = pass.right() != run.ask().mirrored() ? StepWay.RIGHT : StepWay.LEFT;
        }

        public void enter(Player player, Run run) {
            rememberSide(run);
            if (counted == run.action()) return;
            counted = run.action();
            if (!supported(player)) aerials++;
        }

        public boolean hang(Player player, Run run) {
            if (hung
                    || run.airPhase() != null
                    || motion(run).hang() == 0
                    || supported(player)
                    || player.isInWater()
                    || player.isInLava()
                    || player.onClimbable()
                    || player.isPassenger()
                    || player.isFallFlying()
                    || player.getAbilities().flying) return false;
            hung = true;
            return true;
        }

        public boolean supported(Player player) {
            if (player.position().equals(feet)) return ground;
            return player instanceof ServerPlayer ? floor(player) : player.onGround();
        }

        public boolean ready(Profile.Companion rules) {
            return rules.airLimit() == 0 || aerials < rules.airLimit();
        }

        public Steering held() {
            return keys == null ? Steering.NONE : keys;
        }

        public void steer(Steering held) {
            keys = held;
        }

        private Order current(Order order) {
            return keys == null || !order.snapshot.isEmpty()
                    ? order
                    : new Order(order.on, keys, order.down, order.settled, order.ability);
        }

        public Movement(Player player) {
            feet = player.position();
            ground = player instanceof ServerPlayer ? floor(player) : player.onGround();
            supportY = ground ? feet.y : Double.NaN;
            sprint = player.isSprinting() ? 5 : 0;
            sneaking = player.isShiftKeyDown();
        }

        public static boolean floor(Player player) {
            return !player.level()
                    .noBlockCollision(player, player.getBoundingBox().move(0, -1e-4, 0));
        }

        private boolean takeoff(Player player, Vec3 travel) {
            return ground
                    && !player.onGround()
                    && travel.y > .2
                    && travel.dot(StepWay.FORWARD.in(player.getYRot())) >= .08;
        }

        public void observe(Player player) {
            Vec3 travel = player.position().subtract(feet);
            rise = travel.y;
            // A queued position can leave the ground flag one sample ahead of the feet.
            boolean supported = player instanceof ServerPlayer ? floor(player) : player.onGround();
            hop = supported ? 0 : takeoff(player, travel) ? 10 : Math.max(0, hop - 1);
            if (ground && !supported) {
                hopAir = hop > 0;
                sprintAir = player.isSprinting();
            } else if (!supported) sprintAir &= player.isSprinting();
            if (supported) {
                supportY = player.getY();
                aerials = 0;
                hung = false;
            }
            if (!ground && supported) touchdowns++;
            landed = !supported ? 0 : !ground ? 4 : Math.max(0, landed - 1);
            sprint = player.isSprinting() ? 5 : Math.max(0, sprint - 1);
            if (!supported || !player.isShiftKeyDown()) slide = false;
            else if (!sneaking) slide = supported && sprint > 0;
            sneaking = player.isShiftKeyDown();
            ground = supported;
            moved = travel.horizontalDistanceSqr() > 1e-8;
            feet = player.position();
        }

        private void add(
                Player player, Order order, EnumSet<Condition> facts, Profile.Companion rules) {
            facts.addAll(visual(player, order.keys, rules.plungeHeight()));
            if (facts.contains(Condition.AIR) && ready(rules)) facts.add(Condition.AIR_READY);
            if (order.on == Request.HEAVY) facts.add(Condition.HELD);
        }

        /** Read without advancing the observer. Other players' keys are unknown. */
        public EnumSet<Condition> visual(
                Player player, @Nullable Steering steering, double plungeHeight) {
            var facts = EnumSet.noneOf(Condition.class);
            boolean supported = supported(player);
            if ((landed > 0 || !ground) && supported) {
                facts.add(Condition.LANDED);
                if (hopAir) facts.add(Condition.LANDED_HOP);
                if (sprintAir) facts.add(Condition.LANDED_SPRINT);
            }
            if (supported) facts.add(Condition.SUPPORTED);
            if (player.isSwimming()) facts.add(Condition.SWIMMING);
            else if (player.isInWater() || player.isInLava()) facts.add(Condition.WADING);
            else if (!supported
                    && !player.onClimbable()
                    && !player.getAbilities().flying
                    && !player.isFallFlying()
                    && !player.isPassenger()) {
                facts.add(Condition.AIR);
                if (hop > 0 || takeoff(player, player.position().subtract(feet)))
                    facts.add(Condition.HOP);
                // Server velocity can still hold the launch speed long after the apex.
                double vertical = player.getY() - feet.y;
                if (vertical == 0) vertical = rise;
                if (vertical == 0) vertical = player.getDeltaMovement().y;
                if (Math.abs(vertical) <= .1) facts.add(Condition.APEX);
                if (vertical > 0) facts.add(Condition.RISING);
                if (vertical < 0) {
                    facts.add(Condition.FALLING);
                    if (supportY - player.getY() >= plungeHeight) facts.add(Condition.PLUNGE);
                }
            }
            if (player.isShiftKeyDown()) facts.add(Condition.CROUCH);
            if (player.isSprinting() || sprint > 0) facts.add(Condition.SPRINT);
            if (supported
                    && player.isShiftKeyDown()
                    && (slide || !sneaking && facts.contains(Condition.SPRINT)))
                facts.add(Condition.SLIDE);
            if (Blocks.isShield(player.getOffhandItem())) facts.add(Condition.SHIELD);
            facts.add(
                    moved || player.position().subtract(feet).horizontalDistanceSqr() > 1e-8
                            ? Condition.MOVED
                            : Condition.STOPPED);
            if (steering == null) return facts;
            if (steering.equals(Steering.NONE)) facts.add(Condition.IDLE);
            switch (steering.along()) {
                case FORWARD -> facts.add(Condition.FORWARD);
                case BACK -> facts.add(Condition.BACK);
                default -> {}
            }
            switch (steering.across()) {
                case LEFT -> facts.add(Condition.LEFT);
                case RIGHT -> facts.add(Condition.RIGHT);
                default -> {}
            }
            return facts;
        }
    }

    /** Events belong to one visit. Movement survives a change of node. */
    public static final class Facts {
        private final EnumSet<Condition> events = EnumSet.noneOf(Condition.class);
        private final Movement movement;
        private boolean contact;
        private final long entered;

        public Facts(Player player) {
            this(new Movement(player));
        }

        public Facts(Movement movement) {
            this.movement = movement;
            entered = movement.touchdowns;
        }

        // A brush lasts for this visit. A landing is an edge, never an old touchdown.
        public double automatic(Player player, Run run, double now) {
            var order = Order.automatic(run);
            double due = order.due(run);
            boolean landed = movement.touchdowns > entered && movement.landed == 4;
            boolean stopped = events.contains(Condition.WEAPON_STOP);
            if ((landed || stopped) && now < due) {
                for (var exit : exits(run))
                    if (exit.on() == Request.AUTO
                            && (exit.when().contains(Condition.LANDED)
                                    ? landed
                                    : stopped && exit.when().contains(Condition.WEAPON_STOP))
                            && now >= exitTime(run, exit.open())
                            && sample(player, run, order, now).containsAll(exit.when())) return now;
            }
            return due;
        }

        void weaponStop(Run run) {
            for (var exit : exits(run)) {
                if (exit.when().contains(Condition.WEAPON_STOP)) {
                    record(Condition.WEAPON_STOP);
                    return;
                }
            }
        }

        public void record(Condition event) {
            events.add(event);
        }

        public void contact() {
            contact = true;
        }

        public void observe(Player player) {
            movement.observe(player);
            if (player.horizontalCollision) record(Condition.WALL);
        }

        public Set<Condition> sample(Player player, Run run, Order order, double at) {
            var facts = events.clone();
            var profile = node(run);
            if (!profile.body().isEmpty()) facts.add(profile.posture(run.tick(at)).condition);
            if (run.hurt()) facts.add(Condition.HURT);
            if (run.held() || player.horizontalCollision) facts.add(Condition.WALL);
            if (!contact
                    && !run.hurt()
                    && !facts.contains(Condition.BLOCKED)
                    && !facts.contains(Condition.WALL)
                    && run.part().blows().stream().allMatch(b -> run.time(b.at().end()) <= at))
                facts.add(Condition.WHIFF);
            movement.add(
                    player,
                    movement.current(order),
                    facts,
                    run.plan().profile().rules().orElseThrow());
            return withMomentum(run, at, facts);
        }
    }

    public static Optional<Run> begin(
            Player player,
            Movement movement,
            Graph.Input input,
            int action,
            Plan plan,
            Ask ask,
            double at,
            Predicate<Run> room) {
        if (plan.profile().rules().isEmpty()) return Run.begin(action, plan, ask, at, room);
        var rules = plan.profile().rules().orElseThrow();
        if (!movement.supported(player) && !movement.ready(rules)) return Optional.empty();
        var openers = rules.openers();
        if (openers.isEmpty()) return Run.begin(action, plan, ask, at, room);

        var facts = EnumSet.noneOf(Condition.class);
        movement.add(player, Order.attack(input, ask.held(), at, at), facts, rules);
        if (!player.isSprinting()
                && openers.stream().anyMatch(o -> o.when().contains(Condition.AIR)))
            facts.remove(Condition.SPRINT);
        if (ask.from().contains(Graph.From.ROLL)) facts.add(Condition.ROLL);
        if (ask.from().contains(Graph.From.PERFECT_BLOCK)) facts.add(Condition.PERFECT);
        if (player.horizontalCollision) facts.add(Condition.WALL);
        for (var opener : openers) {
            if (!facts.containsAll(opener.when()) || !clear(player, ask, opener)) continue;
            if (opener.target().isEmpty()) return Optional.empty();
            var target = grip(player, plan, opener.target().get());
            var bundle = MoveData.bundle(player.registryAccess(), plan.id()).result().orElseThrow();
            Run next =
                    Run.opening(action, plan, ask, target.node(), at, marker(bundle, plan, target));
            if (next.charge() != null && input != Graph.Input.HEAVY) return Optional.empty();
            if (!next.entersInTime() || next.part().flight().isPresent() && !room.test(next))
                return Optional.empty();
            if (Live.on() && player instanceof ServerPlayer server)
                Sync.source(server, next)
                        .row(
                                Kind.CHOICE,
                                "",
                                new TraceEvent.Choice(
                                        Live.name(input),
                                        ask.held().code(),
                                        Momentum.settings(plan, next.node()).isPresent()
                                                ? Momentum.REST.context(Live.names(facts))
                                                : Live.names(facts),
                                        target.graph().toString(),
                                        target.node(),
                                        target.entry()));
            pin(player, bundle, target, next);
            return Optional.of(next);
        }
        return Optional.empty();
    }

    // A sketch of the space the drawing needs. Actual travel still collides on every step.
    private static boolean clear(Player player, Ask ask, Profile.Opener opener) {
        for (var point : opener.clearance()) {
            Vec3 offset =
                    new Vec3(
                                    ask.mirrored() ? -point.getFirst() : point.getFirst(),
                                    point.get(1),
                                    point.getLast())
                            .yRot((float) Math.toRadians(-player.getYRot()));
            Vec3 at = player.position().add(offset);
            if (!player.level().noBlockCollision(player, new AABB(at, at).inflate(.5)))
                return false;
        }
        return true;
    }

    /** A matching refusal is final too. Never fall through to a graph link. */
    public static Optional<Profile.Target> choose(
            Run run, Order order, double at, Set<Condition> facts) {
        return match(
                run,
                order,
                at,
                order.snapshot.isEmpty() ? withMomentum(run, at, facts) : order.snapshot);
    }

    private static Set<Condition> withMomentum(Run run, double at, Set<Condition> facts) {
        if (!Double.isFinite(at)) return facts;
        var settings = node(run).momentum().orElse(null);
        if (settings != null) {
            double speed = settings.speed(Momentum.at(run, at), run.ask().mirrored());
            var sampled = EnumSet.noneOf(Condition.class);
            sampled.addAll(facts);
            sampled.remove(Condition.MOMENTUM);
            if (speed > 0 && speed >= settings.minimum()) sampled.add(Condition.MOMENTUM);
            facts = sampled;
        }
        return facts;
    }

    private static Optional<Profile.Target> match(
            Run run, Order order, double at, Set<Condition> facts) {
        if (!Double.isFinite(at)) return Optional.empty();
        boolean early = order.due(run) > at;
        if (order.on == Request.AUTO ? at > order.due(run) : early) return Optional.empty();
        for (var exit : exits(run)) {
            if (order.offers(exit)
                    && (!early
                            || (exit.when().contains(Condition.LANDED)
                                            || exit.when().contains(Condition.WEAPON_STOP))
                                    && at >= exitTime(run, exit.open()))
                    && (order.on == Request.AUTO || at <= run.time(exit.yieldAt()) + exit.late())
                    && facts.containsAll(exit.when())) return exit.target();
        }
        return Optional.empty();
    }

    public static Optional<Run> link(Player player, Run run, Order order, double at, Facts facts) {
        order = facts.movement.current(order);
        var conditions =
                order.snapshot.isEmpty() ? facts.sample(player, run, order, at) : order.snapshot;
        if (order.on == Request.AUTO
                && (facts.entered == facts.movement.touchdowns || facts.movement.landed != 4))
            conditions.remove(Condition.LANDED);
        var target = match(run, order, at, conditions).orElse(null);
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
        if (order.on != Request.AUTO
                && !facts.movement.supported(player)
                && !facts.movement.ready(plan.profile().rules().orElseThrow()))
            return Optional.empty();
        if (order.on != Request.AUTO) target = grip(player, plan, target);
        double clip = marker(bundle, plan, target);
        Run next = run.linked(plan, wish, target.node(), at, clip, order.on == Request.AUTO);
        if (next.charge() != null && order.on != Request.HEAVY) return Optional.empty();
        if (!next.entersInTime()
                || next.part().flight().isPresent()
                        && !Leap.room(next, Travel.stand(player), new WorldRoom(player)))
            return Optional.empty();
        if (Live.on() && player instanceof ServerPlayer server)
            Sync.source(server, run)
                    .row(
                            Kind.YIELD,
                            "",
                            new TraceEvent.Choice(
                                    Live.name(order.on()),
                                    order.keys.code(),
                                    node(run).momentum().isPresent()
                                            ? Momentum.at(run, at).context(Live.names(conditions))
                                            : Live.names(conditions),
                                    target.graph().toString(),
                                    target.node(),
                                    target.entry()));
        pin(player, bundle, target, next);
        return Optional.of(next);
    }

    /** The server and local prediction must pick the same approach on a standalone press. */
    public static Optional<Run> beginAbility(
            Player player, int action, Plan plan, Ask ask, double at, Predicate<Run> room) {
        String id = plan.id().toString();
        if (id.equals("sketch:scythe_harvest") || id.equals("sketch:scythe_halo")) {
            var opener =
                    plan.profile()
                            .rules()
                            .orElseThrow()
                            .openers()
                            .getFirst()
                            .target()
                            .orElseThrow();
            var selected = grip(player, plan, opener);
            return Optional.of(Run.opening(action, plan, ask, selected.node(), at, 0));
        }
        return Run.begin(action, plan, ask, at, room);
    }

    private static Profile.Target grip(Player player, Plan plan, Profile.Target target) {
        String id = plan.id().toString();
        if (id.equals("sketch:scythe_harvest") || id.equals("sketch:scythe_halo")) {
            Vec3 face = StepWay.FORWARD.in(player.getYRot());
            var foe =
                    player
                            .level()
                            .getEntitiesOfClass(
                                    LivingEntity.class,
                                    player.getBoundingBox().inflate(6, 3, 6),
                                    e ->
                                            e != player
                                                    && e.isAlive()
                                                    && !e.isSpectator()
                                                    && !player.isAlliedTo(e)
                                                    && e.position()
                                                                    .subtract(player.position())
                                                                    .dot(face)
                                                            > player.distanceTo(e) * .25)
                            .stream()
                            .min(
                                    Comparator.comparingDouble(e ->
                                            player.distanceTo(e) * 3
                                                    - 2
                                                            * e.position()
                                                                    .subtract(player.position())
                                                                    .dot(face)));
            if (foe.isPresent()) {
                var mob = foe.get();
                if (mob.getBbWidth() >= 1.25
                        || mob.getBbHeight() >= 3
                        || player instanceof ServerPlayer && Immovable.is(mob))
                    return new Profile.Target(
                            target.graph(),
                            id.endsWith("harvest") ? "scythe_large" : "scythe_ring",
                            "catch");
            }
            return target;
        }
        if (!id.equals("sketch:scythe") && !id.equals("sketch:scythe_special")) return target;
        var data =
                player.getMainHandItem()
                        .get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data == null || !data.copyTag().getBoolean("sketch:wide")) return target;
        String name =
                switch (target.node()) {
                    case "wheel", "plant" -> "reap";
                    case "falling", "apex" -> "rising";
                    default -> target.node();
                };
        String wide = "wide_" + name;
        return plan.graph().nodes().containsKey(wide)
                ? new Profile.Target(target.graph(), wide, "catch")
                : target;
    }

    private static double marker(Plan.Bundle bundle, Plan plan, Profile.Target target) {
        var support =
                plan.profile().rules().orElseThrow().nodes().get(target.node()).motion().support();
        return target.tick(
                bundle.supports().get(support).entries(), plan.node(target.node()).from());
    }

    private static void pin(Player player, Plan.Bundle bundle, Profile.Target target, Run next) {
        if (player instanceof ServerPlayer server) {
            // The timing map already starts at the catch, so keep the clip's base offset.
            Sync.pin(
                    server,
                    bundle.manifest().revision(),
                    target.entry(),
                    next.part().from(),
                    List.of());
        }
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
