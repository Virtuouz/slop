package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * A move as its file says it: {@code data/<pack>/slop_combat/graph/<id>.json}. It names no weapon
 * and no creature; whoever wants it asks by ID. All ticks inside a node are on the node's own clock
 * and count from its start. docs/combat-engine.md describes every field.
 *
 * @param clock how the file's ticks become the game's. Without it they are the game's
 * @param ways where the move begins: the first whose condition holds
 * @param edges what cuts, as points from the grip with z along the blade
 * @param shoulders how high above the feet blades turn to follow the look up and down
 * @param keep how many of the game's ticks after a node's end its links still count
 */
public record Graph(
        Optional<Clock> clock,
        List<WayIn> ways,
        Map<String, List<Vec3>> edges,
        Map<String, Node> nodes,
        double shoulders,
        int keep,
        Optional<Double> buffer,
        Map<String, Charge> charges) {
    public Graph(
            Optional<Clock> clock,
            List<WayIn> ways,
            Map<String, List<Vec3>> edges,
            Map<String, Node> nodes,
            double shoulders,
            int keep,
            Optional<Double> buffer) {
        this(clock, ways, edges, nodes, shoulders, keep, buffer, Map.of());
    }

    public Graph(
            Optional<Clock> clock,
            List<WayIn> ways,
            Map<String, List<Vec3>> edges,
            Map<String, Node> nodes,
            double shoulders,
            int keep) {
        this(clock, ways, edges, nodes, shoulders, keep, Optional.empty());
    }

    public static final int KEEP = 10;

    /** Those of a player. */
    public static final double SHOULDERS = 1.23;

    static final int LONGEST = Track.LONGEST;
    // Opposite edges of the world, including a diagonal.
    public static final double FARTHEST =
            2.0 * net.minecraft.world.level.Level.MAX_LEVEL_SIZE * Math.sqrt(2);

    /** What somebody wants while a move runs or before it. */
    public enum Input {
        LIGHT,
        HEAVY;

        static final Codec<Input> CODEC = Codecs.named(values());
    }

    /** What is true of the body as a move begins. Several may be. */
    public enum From {
        /** Feet on the ground, sprinting or not. */
        GROUND,
        SPRINT,
        AIR,
        /** A roll ended a moment ago and nothing used it yet. */
        ROLL,
        /** The same for a perfect block. */
        PERFECT_BLOCK,
        /**
         * On firm ground, with air above all the way of the leap that this way leads to. The engine
         * finds that out itself.
         */
        LEAP,
        CROUCH,
        BACK,
        LEFT,
        RIGHT,
        BOSS,
        CROWD;

        static final Codec<From> CODEC = Codecs.named(values());
    }

    /** What must have happened for a link to count. */
    public enum If {
        HURT;

        static final Codec<If> CODEC = Codecs.named(values());
    }

    /**
     * Exactly one of the two.
     *
     * @param swing so many of the file's ticks are one swing at the weapon's attack speed
     * @param least the file's ticks are the game's, but the whole move takes at least so many
     *     swings
     */
    public record Clock(Optional<Double> swing, Optional<Double> least) {
        static final Codec<Clock> CODEC =
                Codecs.record(
                        clock ->
                                clock.group(
                                                Codecs.field("swing", 1, LONGEST)
                                                        .optionalFieldOf("swing")
                                                        .forGetter(Clock::swing),
                                                Codecs.field("least", 0.1, LONGEST)
                                                        .optionalFieldOf("least")
                                                        .forGetter(Clock::least))
                                        .apply(clock, Clock::new),
                        clock ->
                                clock.swing.isPresent() == clock.least.isPresent()
                                        ? "needs either swing or least"
                                        : null);
    }

    /**
     * @param from the condition, or empty for always
     * @param step instead of the first node's own step
     */
    public record WayIn(Optional<From> from, String to, List<Place> step) {
        static final Codec<WayIn> CODEC =
                Codecs.record(
                        way ->
                                way.group(
                                                DataCodecs.named("from", From.CODEC)
                                                        .optionalFieldOf("from")
                                                        .forGetter(WayIn::from),
                                                Codecs.NAME.fieldOf("to").forGetter(WayIn::to),
                                                Place.STEP.forGetter(WayIn::step))
                                        .apply(way, WayIn::new),
                        way -> null);
    }

    public interface Timed {
        double tick();
    }

    /** Dense tracks can span minutes. Find the first later key without replaying the path. */
    public static int after(List<? extends Timed> keys, double tick) {
        int low = 0;
        int high = keys.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (keys.get(mid).tick() <= tick) low = mid + 1;
            else high = mid;
        }
        return low;
    }

    /** Where a step has taken the body by a tick, from where it began: x left, y up, z forward. */
    public record Place(double tick, Vec3 at) implements Timed {
        static final Codec<Place> CODEC =
                Codecs.numbers("[tick, x, y, z]", 4)
                        .xmap(
                                row ->
                                        new Place(
                                                row.get(0),
                                                new Vec3(row.get(1), row.get(2), row.get(3))),
                                place -> List.of(place.tick, place.at.x, place.at.y, place.at.z));
        static final Codec<List<Place>> KEYS = CODEC.listOf();
        static final MapCodec<List<Place>> STEP =
                DataCodecs.named("step", KEYS).optionalFieldOf("step", List.of());
    }

    public record Height(double tick, double blocks) implements Timed {
        static final Codec<Height> CODEC =
                Codecs.numbers("[tick, height]", 2)
                        .xmap(
                                row -> new Height(row.getFirst(), row.getLast()),
                                key -> List.of(key.tick, key.blocks));
    }

    /** Linear bonus between two real fall heights, independent of the drawing. */
    public record Fall(double from, double full, double cap) {
        static final Codec<Fall> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                Codecs.field("from", 0, Double.MAX_VALUE)
                                                        .optionalFieldOf("from", 3.0)
                                                        .forGetter(Fall::from),
                                                Codecs.field("full", 0, Double.MAX_VALUE)
                                                        .optionalFieldOf("full", 24.0)
                                                        .forGetter(Fall::full),
                                                Codecs.field("cap", 1, 4)
                                                        .optionalFieldOf("cap", 4.0)
                                                        .forGetter(Fall::cap))
                                        .apply(b, Fall::new),
                        fall -> fall.full > fall.from ? null : "full must exceed from");

        public double multiplier(double blocks) {
            return 1 + (cap - 1) * Math.clamp((blocks - from) / (full - from), 0, 1);
        }
    }

    /** A node's own step. A selected replacement path replaces these options too. */
    public record Step(
            List<Place> path,
            List<Height> lift,
            boolean inheritSpeed,
            boolean easeLift,
            boolean crossEdges,
            Optional<Fall> fallBonus,
            double knockout,
            Optional<Ballistic> ballistic,
            Optional<AirPhase> airPhase) {
        public Step(
                List<Place> path,
                List<Height> lift,
                boolean inheritSpeed,
                boolean easeLift,
                boolean crossEdges,
                Optional<Fall> fallBonus,
                double knockout) {
            this(
                    path,
                    lift,
                    inheritSpeed,
                    easeLift,
                    crossEdges,
                    fallBonus,
                    knockout,
                    Optional.empty(),
                    Optional.empty());
        }

        public Step(
                List<Place> path,
                List<Height> lift,
                boolean inheritSpeed,
                boolean easeLift,
                boolean crossEdges) {
            this(path, lift, inheritSpeed, easeLift, crossEdges, Optional.empty(), 4);
        }

        public Step(List<Place> path, List<Height> lift, boolean inheritSpeed) {
            this(path, lift, inheritSpeed, false, false);
        }

        static final MapCodec<Step> CODEC =
                RecordCodecBuilder.mapCodec(b ->
                        b.group(
                                        Place.STEP.forGetter(Step::path),
                                        Height.CODEC
                                                .listOf(2, Integer.MAX_VALUE)
                                                .optionalFieldOf("lift", List.of())
                                                .forGetter(Step::lift),
                                        Codec.BOOL
                                                .optionalFieldOf("inherit_speed", false)
                                                .forGetter(Step::inheritSpeed),
                                        Codec.BOOL
                                                .optionalFieldOf("ease_lift", false)
                                                .forGetter(Step::easeLift),
                                        Codec.BOOL
                                                .optionalFieldOf("cross_edges", false)
                                                .forGetter(Step::crossEdges),
                                        Fall.CODEC
                                                .optionalFieldOf("fall_bonus")
                                                .forGetter(Step::fallBonus),
                                        Codecs.field("knockout", Double.MIN_VALUE, Double.MAX_VALUE)
                                                .optionalFieldOf("knockout", 4.0)
                                                .forGetter(Step::knockout),
                                        Ballistic.CODEC
                                                .optionalFieldOf("ballistic")
                                                .forGetter(Step::ballistic),
                                        AirPhase.CODEC
                                                .optionalFieldOf("air_phase")
                                                .forGetter(Step::airPhase))
                                .apply(b, Step::new));

        public double height(double tick) {
            if (lift.isEmpty()) return 0;
            if (tick <= lift.getFirst().tick) return lift.getFirst().blocks;
            int next = after(lift, tick);
            if (next == lift.size()) return lift.getLast().blocks;
            Height last = lift.get(next - 1);
            Height key = lift.get(next);
            double part = (tick - last.tick) / (key.tick - last.tick);
            if (easeLift) part = part * part * (3 - 2 * part);
            return last.blocks + part * (key.blocks - last.blocks);
        }

        private String problem(double ticks) {
            if (lift.isEmpty() && (easeLift || crossEdges))
                return "ease_lift and cross_edges need lift";
            String wrong = stepProblem(path, ticks);
            if (wrong != null || lift.isEmpty() && !inheritSpeed) return wrong;
            if (path.isEmpty()) return "lift and inherit_speed need a step";
            if (inheritSpeed && (path.getFirst().tick != 0 || path.getLast().at.z <= 0))
                return "inherit_speed needs a forward step from tick zero";
            if (lift.isEmpty()) return null;
            if (path.stream().anyMatch(p -> p.at.y != 0)) return "lift replaces step Y";
            double last = -1;
            if (lift.getFirst().blocks > 0 && lift.getFirst().tick != 0)
                return "an airborne start needs a height at tick zero";
            if (lift.stream().noneMatch(key -> key.blocks > 0)) return "lift needs a height";
            for (Height key : lift) {
                if (key.tick < path.getFirst().tick
                        || key.tick > path.getLast().tick
                        || key.tick <= last) return "lift ticks must rise within the step";
                if (!(key.blocks >= 0 && key.blocks <= FARTHEST))
                    return "lift must stay between zero and " + FARTHEST + " blocks";
                last = key.tick;
            }
            return null;
        }
    }

    /** From a tick on, until just before another. */
    public record Span(double first, double end) {
        static final Codec<Span> CODEC =
                Codecs.numbers("[first, end]", 2)
                        .xmap(
                                row -> new Span(row.get(0), row.get(1)),
                                s -> List.of(s.first, s.end));

        boolean fits(double ticks) {
            return first >= 0 && first < end && end <= ticks;
        }
    }

    /**
     * While this lasts, the body may turn toward the look by so many degrees each of the game's
     * ticks.
     */
    public record Turn(double first, double end, double degrees) {
        static final Codec<Turn> CODEC =
                Codecs.numbers("[first, end, degrees]", 3)
                        .xmap(
                                row -> new Turn(row.get(0), row.get(1), row.get(2)),
                                turn -> List.of(turn.first, turn.end, turn.degrees));
    }

    /**
     * Pass this far from the target centre at a clip tick. Lane adds acquisition width per side.
     */
    public record Beside(double offset, double tick, double lane) {
        static final Codec<Beside> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                Codecs.field("offset", .7, 1)
                                                        .fieldOf("offset")
                                                        .forGetter(Beside::offset),
                                                Codecs.field("tick", 0, LONGEST)
                                                        .fieldOf("tick")
                                                        .forGetter(Beside::tick),
                                                Codecs.field("lane", 0, 8)
                                                        .optionalFieldOf("lane", 0.0)
                                                        .forGetter(Beside::lane))
                                        .apply(b, Beside::new),
                        b -> null);
    }

    /**
     * The step goes past whoever stands ahead and ends behind them, see "Passing" in {@code
     * docs/combat-engine.md}.
     *
     * @param reach how far ahead their near edge may be, in blocks from the middle of the body
     * @param behind how far behind their far edge the middle of the body ends
     * @param wide nobody wider than this is passed
     * @param right whether it tries their right side first. A left-handed body the other one
     */
    public record Pass(
            double reach, double behind, double wide, boolean right, Optional<Beside> beside) {
        static final Codec<Pass> CODEC =
                Codecs.record(
                        pass ->
                                pass.group(
                                                Codecs.field("reach", 0.5, FARTHEST)
                                                        .fieldOf("reach")
                                                        .forGetter(Pass::reach),
                                                Codecs.field("behind", 0.5, FARTHEST)
                                                        .fieldOf("behind")
                                                        .forGetter(Pass::behind),
                                                Codecs.field("wide", 0.1, FARTHEST)
                                                        .fieldOf("wide")
                                                        .forGetter(Pass::wide),
                                                Codec.STRING
                                                        .validate(side ->
                                                                side.equals("left")
                                                                                || side.equals(
                                                                                        "right")
                                                                        ? DataResult.success(side)
                                                                        : DataResult.error(() ->
                                                                                "side: must be"
                                                                                        + " left or"
                                                                                        + " right"))
                                                        .optionalFieldOf("side", "left")
                                                        .forGetter(
                                                                it -> it.right ? "right" : "left"),
                                                Beside.CODEC
                                                        .optionalFieldOf("beside")
                                                        .forGetter(Pass::beside))
                                        .apply(
                                                pass,
                                                (reach, behind, wide, side, beside) ->
                                                        new Pass(
                                                                reach,
                                                                behind,
                                                                wide,
                                                                side.equals("right"),
                                                                beside)),
                        pass -> null);
    }

    /** What the next press leads to. The first that fits counts. */
    public record Link(Input on, Optional<If> when, String to, Optional<From> direction) {
        public Link(Input on, Optional<If> when, String to) {
            this(on, when, to, Optional.empty());
        }

        static final Codec<Link> CODEC =
                Codecs.record(
                        link ->
                                link.group(
                                                DataCodecs.named("on", Input.CODEC)
                                                        .fieldOf("on")
                                                        .forGetter(Link::on),
                                                DataCodecs.named("if", If.CODEC)
                                                        .optionalFieldOf("if")
                                                        .forGetter(Link::when),
                                                Codecs.NAME.fieldOf("to").forGetter(Link::to),
                                                From.CODEC
                                                        .optionalFieldOf("direction")
                                                        .forGetter(Link::direction))
                                        .apply(link, Link::new),
                        link -> null);
    }

    /**
     * The body leaves the ground. If it comes down in time, the same action goes on in another
     * node, at once. If not, the move is over.
     *
     * @param land the first and the last tick at which it may come down
     */
    public record Flight(double launch, Span land, String to) {
        static final Codec<Flight> CODEC =
                Codecs.record(
                        flight ->
                                flight.group(
                                                Codecs.tick("launch").forGetter(Flight::launch),
                                                DataCodecs.named("land", Span.CODEC)
                                                        .fieldOf("land")
                                                        .forGetter(Flight::land),
                                                Codecs.NAME.fieldOf("to").forGetter(Flight::to))
                                        .apply(flight, Flight::new),
                        flight -> null);
    }

    /**
     * A weapon leaves the hand and comes back.
     *
     * @param lock from when on its track no longer follows the body but stays where the body stood
     *     then, with the whole way shown as a warning. It stops at the first block. Without this it
     *     goes with the body, and if a wall is in its way as it leaves, it stays in the hand and
     *     follows the hand's track
     * @param hand whose weapon it is
     */
    public record Throw(String track, Side hand, Optional<Double> lock, double leave, double back) {
        static final Codec<Throw> CODEC =
                Codecs.record(
                        thrown ->
                                thrown.group(
                                                Codecs.NAME
                                                        .fieldOf("track")
                                                        .forGetter(Throw::track),
                                                DataCodecs.named("hand", Side.CODEC)
                                                        .fieldOf("hand")
                                                        .forGetter(Throw::hand),
                                                Codecs.field("lock", 0, LONGEST)
                                                        .optionalFieldOf("lock")
                                                        .forGetter(Throw::lock),
                                                Codecs.tick("leave").forGetter(Throw::leave),
                                                Codecs.tick("back").forGetter(Throw::back))
                                        .apply(thrown, Throw::new),
                        thrown ->
                                thrown.lock.orElse(0.0) <= thrown.leave
                                                && thrown.leave < thrown.back
                                        ? null
                                        : "must lock, leave and come back in this order");
    }

    /** One of the two hands. */
    public enum Side {
        MAIN,
        OFF;

        /** Its name in blade paths. */
        public String track() {
            return this == MAIN ? "main" : "off";
        }

        static final Codec<Side> CODEC = Codecs.named(values());
    }

    /**
     * Group the new fields with sound to keep the encoded order of existing blows.
     *
     * @param sound sound on confirmed damage
     * @param pushDirection local left, up and forward, relative to the move's facing
     * @param pushStrength fraction of the usual push credit
     * @param hitStop ticks to hold the attacker's pose on confirmed damage
     * @param knockPoints points for ordinary creatures and players, or -1 for the family default
     */
    public record Impact(
            Optional<ResourceLocation> sound,
            Optional<Vec3> pushDirection,
            double pushStrength,
            Optional<Double> hitStop,
            double staggerTicks,
            List<Response> response,
            double carryLimit,
            double lift,
            double ring,
            boolean committed,
            double knockPoints) {
        public Impact(
                Optional<ResourceLocation> sound,
                Optional<Vec3> direction,
                double strength,
                Optional<Double> stop,
                double ticks,
                List<Response> response,
                double carry,
                double lift,
                double ring,
                boolean committed) {
            this(
                    sound, direction, strength, stop, ticks, response, carry, lift, ring, committed,
                    -1);
        }

        public Impact(
                Optional<ResourceLocation> sound,
                Optional<Vec3> direction,
                double strength,
                Optional<Double> stop) {
            this(sound, direction, strength, stop, 0, List.of(), 0, 0, 0, false);
        }

        private static final Impact DEFAULT =
                new Impact(Optional.empty(), Optional.empty(), 1, Optional.empty());

        private static final Codec<Vec3> DIRECTION =
                Vec3.CODEC.validate(v ->
                        Double.isFinite(v.lengthSqr()) && v.lengthSqr() >= 1e-8
                                ? DataResult.success(v)
                                : DataResult.error(
                                        () -> "push_direction needs a finite, nonzero direction"));

        static final MapCodec<Impact> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        ResourceLocation.CODEC
                                                .optionalFieldOf("sound")
                                                .forGetter(Impact::sound),
                                        DIRECTION
                                                .optionalFieldOf("push_direction")
                                                .forGetter(Impact::pushDirection),
                                        Codecs.field("push_strength", 0, 1)
                                                .optionalFieldOf("push_strength", 1.0)
                                                .forGetter(Impact::pushStrength),
                                        Codecs.field("hit_stop", 0, 2)
                                                .optionalFieldOf("hit_stop")
                                                .forGetter(Impact::hitStop),
                                        Codecs.field("stagger_ticks", 0, 100)
                                                .optionalFieldOf("stagger_ticks", 0.0)
                                                .forGetter(Impact::staggerTicks),
                                        Response.CURVE
                                                .optionalFieldOf("speed_response", List.of())
                                                .forGetter(Impact::response),
                                        Codecs.field("carry_limit", 0, 3)
                                                .optionalFieldOf("carry_limit", 0.0)
                                                .forGetter(Impact::carryLimit),
                                        Codecs.field("impact_lift", 0, 1)
                                                .optionalFieldOf("impact_lift", 0.0)
                                                .forGetter(Impact::lift),
                                        Codecs.field("ring_radius", 0, 3)
                                                .optionalFieldOf("ring_radius", 0.0)
                                                .forGetter(Impact::ring),
                                        Codec.BOOL
                                                .optionalFieldOf("committed", false)
                                                .forGetter(Impact::committed),
                                        Codecs.field("knock_points", 0, 1000)
                                                .optionalFieldOf("knock_points", -1.0)
                                                .forGetter(Impact::knockPoints))
                                .apply(i, Impact::new));
    }

    /**
     * One pass of one edge. It strikes a victim once at most.
     *
     * @param id its name, once in the whole file
     * @param track what carries the edge: {@code main} and {@code off} are the hands
     * @param radius how thick the edge is, in blocks
     * @param damage a factor on the damage of whoever asked for the move
     * @param stagger points for the stagger bar
     * @param interrupts whether it breaks off what an ordinary creature does. Never a boss
     * @param cue effect at the contact point
     * @param contact intended contact in node ticks, independent of the actual sweep
     * @param impact sound, push and pose hold on confirmed damage
     * @param swing optional first-person motion through contact
     */
    public record Blow(
            String id,
            Span at,
            String track,
            String edge,
            double radius,
            double damage,
            double stagger,
            boolean interrupts,
            Optional<ResourceLocation> cue,
            Optional<Double> contact,
            Impact impact,
            Optional<EyeSwing> swing) {
        public Optional<ResourceLocation> sound() {
            return impact.sound();
        }

        public boolean secondary() {
            return impact.ring() > 0 || edge.equals("haft") && id.startsWith("haft_");
        }

        public Blow(
                String id,
                Span at,
                String track,
                String edge,
                double radius,
                double damage,
                double stagger,
                boolean interrupts,
                Optional<ResourceLocation> cue) {
            this(
                    id,
                    at,
                    track,
                    edge,
                    radius,
                    damage,
                    stagger,
                    interrupts,
                    cue,
                    Optional.empty(),
                    Impact.DEFAULT,
                    Optional.empty());
        }

        /**
         * What the blow counts for whatever a hit sets off: a whole swing is 1. A weapon with many
         * small blows must not set off more in the same time than one with few large ones.
         */
        public double share() {
            return damage;
        }

        static final Codec<Blow> CODEC =
                Codecs.record(
                        blow ->
                                blow.group(
                                                Codecs.NAME.fieldOf("id").forGetter(Blow::id),
                                                DataCodecs.named("at", Span.CODEC)
                                                        .fieldOf("at")
                                                        .forGetter(Blow::at),
                                                Codecs.NAME.fieldOf("track").forGetter(Blow::track),
                                                Codecs.NAME.fieldOf("edge").forGetter(Blow::edge),
                                                Codecs.field("radius", 0.01, 0.5)
                                                        .fieldOf("radius")
                                                        .forGetter(Blow::radius),
                                                Codecs.field("damage", 0, 10)
                                                        .fieldOf("damage")
                                                        .forGetter(Blow::damage),
                                                Codecs.field("stagger", 0, 1000)
                                                        .optionalFieldOf("stagger", 0.0)
                                                        .forGetter(Blow::stagger),
                                                Codec.BOOL
                                                        .optionalFieldOf("interrupts", false)
                                                        .forGetter(Blow::interrupts),
                                                ResourceLocation.CODEC
                                                        .optionalFieldOf("cue")
                                                        .forGetter(Blow::cue),
                                                Codecs.field("contact", 0, LONGEST)
                                                        .optionalFieldOf("contact")
                                                        .forGetter(Blow::contact),
                                                // Keep the original eleven codec groups. Changing
                                                // the group count reorders even unmodified blows.
                                                Codec.mapPair(
                                                                Impact.CODEC,
                                                                Codecs.named(EyeSwing.values())
                                                                        .optionalFieldOf("swing"))
                                                        .forGetter(b ->
                                                                Pair.of(b.impact(), b.swing())))
                                        .apply(
                                                blow,
                                                (id,
                                                        at,
                                                        track,
                                                        edge,
                                                        radius,
                                                        damage,
                                                        stagger,
                                                        interrupts,
                                                        cue,
                                                        contact,
                                                        effects) ->
                                                        new Blow(
                                                                id,
                                                                at,
                                                                track,
                                                                edge,
                                                                radius,
                                                                damage,
                                                                stagger,
                                                                interrupts,
                                                                cue,
                                                                contact,
                                                                effects.getFirst(),
                                                                effects.getSecond())),
                        blow ->
                                blow.contact
                                                .filter(t -> t < blow.at.first || t > blow.at.end)
                                                .isPresent()
                                        ? "contact must lie within the blow"
                                        : null);
    }

    /** Group the two pass fields to keep the node within the codec's sixteen arguments. */
    public record Passing(Optional<Pass> pass, Optional<Turn> face) {
        static final MapCodec<Passing> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        DataCodecs.named("pass", Pass.CODEC)
                                                .optionalFieldOf("pass")
                                                .forGetter(Passing::pass),
                                        DataCodecs.named("face", Turn.CODEC)
                                                .optionalFieldOf("face")
                                                .forGetter(Passing::face))
                                .apply(i, Passing::new));
    }

    /**
     * One part of a move.
     *
     * @param clip the drawn clip and the blade path, which share an ID
     * @param from the clip's tick at which this node begins, so that one clip can hold a whole
     *     combo
     * @param rest the part of the clip that is drawn afterwards if nothing follows. Only a picture:
     *     the player is free by then
     * @param tilt how many degrees the blade's path follows the look up and down at most
     * @param steer steps to choose from with the movement keys held at the press. Without a key, or
     *     with one that isn't in here, it is the usual step
     * @param rollUntil until when a roll may call it off. Without it, all the time
     * @param distance how near a player's step comes to the edge of whoever stands ahead, in blocks
     *     from the middle of the body. 0: right before them. Without it, by the blade's reach
     * @param passing the step goes past whoever is ahead, if it can
     * @param impact maximum ground effect, overriding the weapon
     */
    public record Node(
            double ticks,
            ResourceLocation clip,
            double from,
            Optional<Span> rest,
            List<Turn> turn,
            double tilt,
            Optional<Double> rollUntil,
            Step stride,
            Map<StepWay, List<Place>> steer,
            List<Link> links,
            Optional<Flight> flight,
            Optional<Throw> thrown,
            List<Blow> blows,
            Optional<Double> distance,
            Passing passing,
            Optional<Integer> impact) {
        public double departure() {
            int i = 0;
            while (i + 1 < step().size() && step().get(i + 1).at().equals(step().getFirst().at()))
                i++;
            return step().get(i).tick();
        }

        public double arrival() {
            int i = step().size() - 1;
            while (i > 0 && step().get(i - 1).at().equals(step().getLast().at())) i--;
            return step().get(i).tick();
        }

        public Optional<Pass> pass() {
            return passing.pass();
        }

        public Optional<Turn> face() {
            return passing.face();
        }

        public List<Place> step() {
            return stride.path;
        }

        public Node(
                double ticks,
                ResourceLocation clip,
                double from,
                Optional<Span> rest,
                List<Turn> turn,
                double tilt,
                Optional<Double> rollUntil,
                List<Place> step,
                Map<StepWay, List<Place>> steer,
                List<Link> links,
                Optional<Flight> flight,
                Optional<Throw> thrown,
                List<Blow> blows,
                Optional<Double> distance,
                Passing passing,
                Optional<Integer> impact) {
            this(
                    ticks,
                    clip,
                    from,
                    rest,
                    turn,
                    tilt,
                    rollUntil,
                    new Step(step, List.of(), false),
                    steer,
                    links,
                    flight,
                    thrown,
                    blows,
                    distance,
                    passing,
                    impact);
        }

        /** A node as it was before there were passes. */
        public Node(
                double ticks,
                ResourceLocation clip,
                double from,
                Optional<Span> rest,
                List<Turn> turn,
                double tilt,
                Optional<Double> rollUntil,
                List<Place> step,
                Map<StepWay, List<Place>> steer,
                List<Link> links,
                Optional<Flight> flight,
                Optional<Throw> thrown,
                List<Blow> blows,
                Optional<Double> distance) {
            this(
                    ticks,
                    clip,
                    from,
                    rest,
                    turn,
                    tilt,
                    rollUntil,
                    step,
                    steer,
                    links,
                    flight,
                    thrown,
                    blows,
                    distance,
                    new Passing(Optional.empty(), Optional.empty()),
                    Optional.empty());
        }

        static final Codec<Node> CODEC =
                Codecs.record(
                        node ->
                                node.group(
                                                Codecs.field("ticks", 1, LONGEST)
                                                        .fieldOf("ticks")
                                                        .forGetter(Node::ticks),
                                                DataCodecs.named("clip", ResourceLocation.CODEC)
                                                        .fieldOf("clip")
                                                        .forGetter(Node::clip),
                                                Codecs.field("from", 0, Track.LONGEST)
                                                        .optionalFieldOf("from", 0.0)
                                                        .forGetter(Node::from),
                                                DataCodecs.named("rest", Span.CODEC)
                                                        .optionalFieldOf("rest")
                                                        .forGetter(Node::rest),
                                                DataCodecs.named("turn", Turn.CODEC.listOf())
                                                        .optionalFieldOf("turn", List.of())
                                                        .forGetter(Node::turn),
                                                Codecs.field("tilt", 0, Double.MAX_VALUE)
                                                        .optionalFieldOf("tilt", 45.0)
                                                        .forGetter(Node::tilt),
                                                Codecs.field("roll_until", 0, LONGEST)
                                                        .optionalFieldOf("roll_until")
                                                        .forGetter(Node::rollUntil),
                                                Step.CODEC.forGetter(Node::stride),
                                                DataCodecs.named(
                                                                "steer",
                                                                Codec.unboundedMap(
                                                                        StepWay.CODEC, Place.KEYS))
                                                        .optionalFieldOf("steer", Map.of())
                                                        .forGetter(Node::steer),
                                                DataCodecs.named("links", Link.CODEC.listOf())
                                                        .optionalFieldOf("links", List.of())
                                                        .forGetter(Node::links),
                                                DataCodecs.named("flight", Flight.CODEC)
                                                        .optionalFieldOf("flight")
                                                        .forGetter(Node::flight),
                                                DataCodecs.named("throw", Throw.CODEC)
                                                        .optionalFieldOf("throw")
                                                        .forGetter(Node::thrown),
                                                DataCodecs.named("blows", Blow.CODEC.listOf())
                                                        .optionalFieldOf("blows", List.of())
                                                        .forGetter(Node::blows),
                                                Codecs.field("distance", 0, FARTHEST)
                                                        .optionalFieldOf("distance")
                                                        .forGetter(Node::distance),
                                                Passing.CODEC.forGetter(Node::passing),
                                                DataCodecs.impact(3)
                                                        .optionalFieldOf("impact")
                                                        .forGetter(Node::impact))
                                        .apply(node, Node::new),
                        Node::problem);

        private String problem() {
            double previous = -1;
            boolean swings = blows.stream().anyMatch(b -> b.swing.isPresent());
            for (Blow blow : blows) {
                if (swings && !blow.secondary()) {
                    if (blow.swing.isEmpty()
                            || blow.contact.orElse(-1.0) <= previous
                            || !(blow.track.equals("main")
                                    || blow.track.equals("off")
                                    || blow.track.equals("boot"))) {
                        return "swings need a swing and increasing contact marks on every primary"
                                + " blow";
                    }
                    previous = blow.contact.get();
                }
                if (!blow.at.fits(ticks)) {
                    return "blows: " + blow.id + " must lie within the node's " + ticks + " ticks";
                }
                if (thrown.isPresent()
                        && blow.track.equals(thrown.get().track)
                        && (blow.at.first < thrown.get().leave
                                || blow.at.end > thrown.get().back)) {
                    return "blows: " + blow.id + " must lie between leave and back";
                }
            }
            for (Turn part : turn) {
                if (!new Span(part.first, part.end).fits(ticks) || part.degrees < 0) {
                    return "turn: [first, end, degrees] must lie within the node, with nonnegative"
                            + " degrees";
                }
            }
            if (thrown.isPresent() && thrown.get().back > ticks) {
                return "throw: comes back after the node's end";
            }
            if (flight.isPresent()
                    && (!flight.get().land.fits(ticks)
                            || flight.get().launch >= flight.get().land.first)) {
                return "flight: must launch before it lands, and both within the node";
            }
            if (flight.isPresent()
                    && turn.stream().anyMatch(part -> part.end > flight.get().launch)) {
                return "turn: must end before the launch, the way is looked at then";
            }
            var pass = pass();
            var face = face();
            if (pass.isPresent() && (flight.isPresent() || step().size() < 2)) {
                return "pass: needs a step of the node's own, and no flight";
            }
            var beside = pass.flatMap(Pass::beside);
            if (beside.isPresent()) {
                var crossing = beside.get().tick();
                if (crossing <= departure() || crossing >= arrival())
                    return "pass.beside.tick must be inside the moving step";
            }
            if (face.isPresent()
                    && (pass.isEmpty()
                            || !new Span(face.get().first, face.get().end).fits(ticks)
                            || face.get().degrees <= 0)) {
                return "face: [first, end, degrees] must lie within a node with a pass, with"
                        + " positive degrees";
            }
            if (rollUntil.isPresent() && rollUntil.get() > ticks) {
                return "roll_until: is after the node's end";
            }
            for (List<Place> way : steer.values()) {
                String problem = way.isEmpty() ? "step: is empty" : stepProblem(way, ticks);
                if (problem != null) {
                    return "steer: " + problem;
                }
            }
            if ((flight.isPresent() || pass.isPresent())
                    && (!stride.lift.isEmpty() || stride.inheritSpeed))
                return "flight and pass cannot use lift or inherit_speed";
            if (stride.airPhase.isPresent()) {
                var air = stride.airPhase.get();
                if (!(air.fall() > 0 && air.fall() < air.landing() && air.landing() <= ticks)
                        || flight.isPresent()
                        || pass.isPresent()
                        || !steer.isEmpty()
                        || !stride.lift.isEmpty()
                        || stride.inheritSpeed
                        || (stride.ballistic.isEmpty() && !step().isEmpty())
                        || stride.ballistic
                                .filter(a ->
                                        a.landing() != air.landing()
                                                || a.launch().tick() >= air.fall())
                                .isPresent())
                    return "air_phase needs fall < landing and either free travel or a matching throw";
            }
            if (stride.ballistic.isPresent()) {
                var arc = stride.ballistic.get();
                if (arc.landing() > ticks
                        || flight.isPresent()
                        || pass.isPresent()
                        || !stride.lift.isEmpty()
                        || stride.inheritSpeed
                        || step().stream()
                                .anyMatch(p -> p.tick > arc.launch().tick() || p.at.y != 0))
                    return "ballistic needs its own air time and only a level approach step";
            }
            return stride.problem(ticks);
        }
    }

    // Registry files arrive before we know whether a companion opted in.
    static final Codec<Graph> STAGED =
            Codecs.record(
                    graph ->
                            graph.group(
                                            DataCodecs.named("clock", Clock.CODEC)
                                                    .optionalFieldOf("clock")
                                                    .forGetter(Graph::clock),
                                            DataCodecs.named("ways", WayIn.CODEC.listOf())
                                                    .fieldOf("ways")
                                                    .forGetter(Graph::ways),
                                            DataCodecs.named(
                                                            "edges",
                                                            Codec.unboundedMap(
                                                                    Codecs.NAME,
                                                                    Vec3.CODEC.listOf()))
                                                    .optionalFieldOf("edges", Map.of())
                                                    .forGetter(Graph::edges),
                                            DataCodecs.named(
                                                            "nodes",
                                                            Codec.unboundedMap(
                                                                    Codecs.NAME, Node.CODEC))
                                                    .fieldOf("nodes")
                                                    .forGetter(Graph::nodes),
                                            Codecs.field("shoulders", 0, FARTHEST)
                                                    .optionalFieldOf("shoulders", SHOULDERS)
                                                    .forGetter(Graph::shoulders),
                                            Codec.intRange(0, LONGEST)
                                                    .optionalFieldOf("keep", KEEP)
                                                    .forGetter(Graph::keep),
                                            Codecs.field("buffer", 0, LONGEST)
                                                    .optionalFieldOf("buffer")
                                                    .forGetter(Graph::buffer),
                                            Codec.unboundedMap(Codecs.NAME, Charge.CODEC)
                                                    .optionalFieldOf("charges", Map.of())
                                                    .forGetter(Graph::charges))
                                    .apply(graph, Graph::new),
                    Graph::problem);

    public static final Codec<Graph> CODEC = STAGED;

    /** What is wrong between the parts, or null. */
    private String problem() {
        if (ways.isEmpty() || ways.size() > 128) {
            return "ways: must be 1 to 128";
        }
        if (nodes.isEmpty()) {
            return "nodes: cannot be empty";
        }
        for (var edge : edges.entrySet()) {
            List<Vec3> points = edge.getValue();
            if (points.size() < 2) {
                return "edges: " + edge.getKey() + " must have at least 2 points";
            }
            if (points.stream().anyMatch(p -> !(p.length() <= FARTHEST))) {
                return "edges: " + edge.getKey() + " is longer than " + FARTHEST + " blocks";
            }
        }
        for (WayIn way : ways) {
            Node to = nodes.get(way.to);
            if (to == null) {
                return "ways: there is no node " + way.to;
            }
            if (way.from.equals(Optional.of(From.LEAP)) && to.flight.isEmpty()) {
                return "ways: leap leads to " + way.to + ", which has no flight";
            }
            String problem = stepProblem(way.step, to.ticks);
            if (problem != null) {
                return "ways: " + problem;
            }
        }
        Set<String> blows = new HashSet<>();
        for (var entry : nodes.entrySet()) {
            Node node = entry.getValue();
            String where = "nodes: " + entry.getKey() + ": ";
            for (String to : next(node)) {
                if (!nodes.containsKey(to)) {
                    return where + "there is no node " + to;
                }
            }
            if (node.flight.isPresent() && clock.flatMap(Clock::swing).isPresent()) {
                // A fall takes as long as it takes, whatever the weapon.
                return where + "flight: can't follow a weapon's speed, use least";
            }
            for (Blow blow : node.blows) {
                if (!blows.add(blow.id)) {
                    return where + "blows: there are two called " + blow.id;
                }
                if (!edges.containsKey(blow.edge)) {
                    return where + "blows: " + blow.id + ": there is no edge " + blow.edge;
                }
            }
        }
        Set<String> reached = new HashSet<>();
        Deque<String> open = new ArrayDeque<>(ways.stream().map(WayIn::to).toList());
        for (var entry : charges.entrySet()) {
            var load = nodes.get(entry.getKey());
            if (load == null || !load.blows().isEmpty()) return "charge needs a harmless load";
            for (var level : entry.getValue().levels())
                if (!nodes.containsKey(level.node()) || charges.containsKey(level.node()))
                    return "invalid release " + level.node();
        }
        while (!open.isEmpty()) {
            String name = open.pop();
            if (reached.add(name)) {
                open.addAll(next(nodes.get(name)));
                if (charges.containsKey(name))
                    charges.get(name).levels().forEach(level -> open.add(level.node()));
            }
        }
        for (String name : nodes.keySet()) {
            if (!reached.contains(name)) {
                return "nodes: nothing leads to " + name;
            }
        }
        return null;
    }

    /**
     * What a pack's author should hear about: a move that does more, or less, than its time pays.
     */
    public Optional<String> unbalanced() {
        double swing = clock.flatMap(Clock::swing).orElse(0.0);
        if (swing == 0) {
            return Optional.empty();
        }
        for (var entry : nodes.entrySet()) {
            // A quarter, so that a phrase may have weak and strong parts.
            double pays = damage(entry.getValue()) * swing / entry.getValue().ticks;
            if (pays < 0.74 || pays > 1.26) {
                return Optional.of(
                        "nodes: "
                                + entry.getKey()
                                + " isn't balanced: its blows do "
                                + Math.round(pays * 100)
                                + " % of what its time is worth, not 75 to 125");
            }
        }
        List<Node> phrase = phrase();
        double damage = phrase.stream().mapToDouble(Graph::damage).sum();
        double ticks = phrase.stream().mapToDouble(Node::ticks).sum();
        double pays = damage * swing / ticks;
        return phrase.size() < 2 || Math.abs(pays - 1) <= 0.02
                ? Optional.empty()
                : Optional.of(
                        "the whole phrase isn't balanced: it does "
                                + Math.round(pays * 100)
                                + " % of what its time is worth, not 98 to 102");
    }

    private static double damage(Node node) {
        return node.blows.stream().mapToDouble(Blow::damage).sum();
    }

    /** What light presses lead through from the usual way in, each node once. */
    private List<Node> phrase() {
        Set<String> names = new LinkedHashSet<>();
        String name =
                ways.stream()
                        .filter(way -> way.from.isEmpty())
                        .findFirst()
                        .orElse(ways.getLast())
                        .to;
        while (name != null && names.add(name)) {
            name =
                    nodes.get(name).links.stream()
                            .filter(link -> link.on == Input.LIGHT)
                            .findFirst()
                            .map(Link::to)
                            .orElse(null);
        }
        return names.stream().map(nodes::get).toList();
    }

    private static Collection<String> next(Node node) {
        Set<String> next = new HashSet<>();
        node.links.forEach(link -> next.add(link.to));
        node.flight.ifPresent(flight -> next.add(flight.to));
        return next;
    }

    private static String stepProblem(List<Place> step, double ticks) {
        double last = -1;
        for (Place place : step) {
            if (place.tick < 0 || place.tick <= last || place.tick > ticks) {
                return "step: ticks must rise from 0 to " + ticks;
            }
            if (!(place.at.length() <= FARTHEST)) {
                return "step: goes further than " + FARTHEST + " blocks";
            }
            last = place.tick;
        }
        return step.isEmpty() || (step.size() > 1 && step.getFirst().at.equals(Vec3.ZERO))
                ? null
                : "step: must begin at 0, 0, 0 and go somewhere";
    }
}
