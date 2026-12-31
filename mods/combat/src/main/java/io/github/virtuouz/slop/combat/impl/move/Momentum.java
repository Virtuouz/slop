package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/** Drawn velocities in blocks per game tick, in the fighter's local frame. */
public record Momentum(Vec3 weapon, Vec3 body) {
    public static final Momentum REST = new Momentum(Vec3.ZERO, Vec3.ZERO);

    public static Optional<Settings> settings(Plan plan, String name) {
        return plan.profile().rules().flatMap(r -> r.nodes().get(name).momentum());
    }

    /** Measure the arriving tangent, including the actual playback rate and entry cut. */
    public static Momentum at(Run run, double time) {
        var charge = run.charge();
        if (charge != null) return charge.stored(run, time);
        var settings = settings(run.plan(), run.node()).orElse(null);
        if (settings == null || time <= run.start()) return REST;
        double end = Math.min(time, run.start() + run.timing().length());
        double start = Math.max(run.start(), end - .5);
        if (end <= start) return REST;
        double scale = 1 / (end - start);
        Vec3 step = run.stepped(end).subtract(run.stepped(start));
        Vec3 body = step;
        if (run.track("body") != null)
            body =
                    body.add(
                            point(run, "body", Vec3.ZERO, end)
                                    .subtract(point(run, "body", Vec3.ZERO, start)));
        String track = Graph.Side.MAIN.track();
        Vec3 head = Vec3.ZERO;
        if (!run.part().blows().isEmpty()) {
            var blow = run.part().blows().getFirst();
            track = blow.track();
            var edge = run.edge(blow);
            head = edge.getFirst().lerp(edge.getLast(), .5);
        }
        Vec3 travel = point(run, track, head, end).subtract(point(run, track, head, start));
        return new Momentum(travel.add(step).scale(scale), body.scale(scale))
                .waited(time - end, settings.decay);
    }

    private static Vec3 point(Run run, String track, Vec3 fixed, double time) {
        var p = run.pose(track, time).point(fixed);
        return new Vec3(run.ask().mirrored() ? -p.x : p.x, p.y, p.z);
    }

    Momentum waited(double ticks, double decay) {
        if (ticks <= 0) return this;
        if (ticks >= decay) return REST;
        double remaining = 1 - ticks / decay;
        return new Momentum(weapon.scale(remaining), body.scale(remaining));
    }

    public List<String> context(List<String> facts) {
        var result = new ArrayList<>(facts);
        result.add("momentum.weapon=" + weapon);
        result.add("momentum.body=" + body);
        return List.copyOf(result);
    }

    /** A direction is in the right-handed drawing. Without it use speed in any direction. */
    public record Settings(
            double decay,
            boolean body,
            Optional<Vec3> direction,
            double minimum,
            double full,
            List<List<Double>> curve) {
        static final Codec<Vec3> VECTOR =
                Codecs.numbers("[left, up, forward]", 3)
                        .xmap(
                                v -> new Vec3(v.get(0), v.get(1), v.get(2)),
                                v -> List.of(v.x, v.y, v.z));
        private static final Codec<Double> SPEED = Codecs.field("speed", 0, Double.MAX_VALUE);
        static final Codec<Settings> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                Codecs.field("decay", 0, Double.MAX_VALUE)
                                                        .fieldOf("decay")
                                                        .forGetter(Settings::decay),
                                                Codec.BOOL
                                                        .optionalFieldOf("body", false)
                                                        .forGetter(Settings::body),
                                                VECTOR.optionalFieldOf("direction")
                                                        .forGetter(Settings::direction),
                                                SPEED.optionalFieldOf("minimum", 0.0)
                                                        .forGetter(Settings::minimum),
                                                SPEED.optionalFieldOf("full", 1.0)
                                                        .forGetter(Settings::full),
                                                Codecs.numbers(
                                                                "[node tick, rest time, carried time]",
                                                                3)
                                                        .listOf()
                                                        .optionalFieldOf("curve", List.of())
                                                        .forGetter(Settings::curve))
                                        .apply(b, Settings::new),
                        Settings::problem);

        private String problem() {
            if (full <= 0) return "momentum.full must be positive";
            if (direction.isPresent()
                    && (direction.get().normalize().lengthSqr() == 0
                            || !Double.isFinite(direction.get().length())))
                return "momentum.direction needs a nonzero vector";
            if (curve.isEmpty()) return null;
            if (curve.size() < 2 || curve.getFirst().stream().anyMatch(v -> v != 0))
                return "momentum.curve must begin at zero and include an end";
            for (int i = 1; i < curve.size(); i++)
                for (int j = 0; j < 3; j++)
                    if (curve.get(i).get(j) <= curve.get(i - 1).get(j))
                        return "momentum.curve times must increase";
            return null;
        }

        public double speed(Momentum state, boolean mirrored) {
            Vec3 v = body ? state.body : state.weapon;
            if (direction.isEmpty()) return v.length();
            if (mirrored) v = new Vec3(-v.x, v.y, v.z);
            return Math.max(0, v.dot(direction.get().normalize()));
        }

        Timing clock(Momentum incoming, boolean mirrored) {
            double share = Math.min(1, speed(incoming, mirrored) / full);
            return new Timing(
                    curve.stream().map(k -> k.get(0)).toList(),
                    curve.stream().map(k -> (1 - share) * k.get(1) + share * k.get(2)).toList());
        }
    }
}
