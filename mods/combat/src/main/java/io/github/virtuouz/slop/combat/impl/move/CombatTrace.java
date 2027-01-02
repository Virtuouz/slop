package io.github.virtuouz.slop.combat.impl.move;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSerializer;
import io.github.virtuouz.slop.core.api.combat.CombatEvents;
import io.github.virtuouz.slop.core.api.combat.Observation;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Opt-in, process-local capture. Publish on either side, save after the take. */
public final class CombatTrace implements AutoCloseable {
    private final List<Observation> rows = new ArrayList<>();
    private final int limit;
    private final AutoCloseable subscription;
    private boolean closed;
    private boolean overflow;

    public CombatTrace(int limit) {
        this(limit, row -> true);
    }

    /** Filter before accounting for the bounded buffer. Other actors can share the server. */
    public CombatTrace(int limit, java.util.function.Predicate<Observation> include) {
        if (limit < 1) throw new IllegalArgumentException("Empty trace");
        this.limit = limit;
        subscription =
                CombatEvents.observe(row -> {
                    if (include.test(row)) accept(row);
                });
    }

    private synchronized void accept(Observation row) {
        if (closed || overflow) return;
        if (rows.size() < limit) {
            rows.add(row);
            return;
        }
        overflow = true;
        // The last slot now marks the first lost sample.
        Observation lost = rows.get(limit - 1);
        var id = lost.id();
        rows.set(
                limit - 1,
                new Observation(
                        new Observation.Id(id.visit(), id.blow(), id.victim(), id.part(), "gap", 0),
                        lost.sample(),
                        "overflow",
                        new Observation.Marker()));
    }

    public synchronized List<Observation> rows() {
        return List.copyOf(rows);
    }

    @Override
    public synchronized void close() {
        if (closed) return;
        closed = true;
        try {
            subscription.close();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public void write(Path file) throws IOException {
        Gson json =
                new GsonBuilder()
                        .registerTypeAdapter(
                                Observation.Point.class,
                                (JsonSerializer<Observation.Point>)
                                        (point, type, context) ->
                                                context.serialize(
                                                        new double[] {
                                                            point.x(), point.y(), point.z()
                                                        }))
                        .registerTypeHierarchyAdapter(
                                Optional.class,
                                (JsonSerializer<Optional<?>>)
                                        (value, type, context) ->
                                                context.serialize(value.orElse(null)))
                        .registerTypeAdapter(
                                OptionalDouble.class,
                                (JsonSerializer<OptionalDouble>)
                                        (value, type, context) ->
                                                context.serialize(
                                                        value.isPresent()
                                                                ? value.getAsDouble()
                                                                : null))
                        .create();
        try (var writer = Files.newBufferedWriter(file)) {
            for (Observation row : rows()) {
                writer.write(json.toJson(row));
                writer.newLine();
            }
        }
    }

    /** Build the entire event inside the supplier, including any samples of game state. */
    public static void emit(Supplier<TraceEvent> event) {
        CombatEvents.emit(() -> observation(event.get()));
    }

    private static Observation observation(TraceEvent event) {
        var id = event.id();
        var visit = id.visit();
        var sample = event.sample();
        return new Observation(
                new Observation.Id(
                        new Observation.Visit(
                                actor(visit.actor()),
                                visit.generation(),
                                visit.action(),
                                visit.visit()),
                        id.blow(),
                        id.victim().map(CombatTrace::actor),
                        id.part().map(CombatTrace::actor),
                        name(id.kind()),
                        id.occurrence()),
                new Observation.Sample(
                        sample.take(),
                        name(sample.view()),
                        sample.observer(),
                        sample.row(),
                        sample.frame(),
                        sample.sequence(),
                        sample.equipment(),
                        sample.revision(),
                        sample.tick(),
                        sample.nanos(),
                        sample.phase(),
                        sample.clip()),
                event.reason(),
                detail(event.detail()));
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private static Observation.Actor actor(TraceEvent.Actor actor) {
        return new Observation.Actor(actor.uuid(), actor.life());
    }

    private static Observation.Point point(Vec3 p) {
        return new Observation.Point(p.x, p.y, p.z);
    }

    private static List<Observation.Point> points(List<Vec3> points) {
        return points.stream().map(CombatTrace::point).toList();
    }

    private static Observation.Box box(AABB b) {
        return new Observation.Box(
                new Observation.Point(b.minX, b.minY, b.minZ),
                new Observation.Point(b.maxX, b.maxY, b.maxZ));
    }

    private static Observation.Detail detail(TraceEvent.Detail detail) {
        return switch (detail) {
            case TraceEvent.Marker d -> new Observation.Marker();
            case TraceEvent.Input d ->
                    new Observation.Input(
                            d.command(),
                            d.steering(),
                            d.slot(),
                            d.received(),
                            d.due(),
                            d.dispatched(),
                            d.acknowledged(),
                            d.rawJump(),
                            d.jump(),
                            d.number(),
                            d.result(),
                            d.context());
            case TraceEvent.Choice d ->
                    new Observation.Choice(
                            d.request(), d.steering(), d.context(), d.graph(), d.node(), d.entry());
            case TraceEvent.Dodge d -> new Observation.Dodge(d.roll(), d.attacker(), d.lastAge());
            case TraceEvent.Protection d ->
                    new Observation.Protection(d.start(), d.protectedUntil(), d.end());
            case TraceEvent.State d ->
                    new Observation.State(
                            d.graph().toString(),
                            d.node(),
                            d.entry(),
                            d.way(),
                            d.steering(),
                            d.start(),
                            d.speed(),
                            d.mirror(),
                            d.mainLength(),
                            d.offLength(),
                            points(d.corners()),
                            d.guard(),
                            d.flight(),
                            d.lock().map(CombatTrace::point));
            case TraceEvent.Motion d ->
                    new Observation.Motion(
                            d.from(),
                            d.to(),
                            point(d.start()),
                            point(d.wanted()),
                            point(d.accepted()),
                            d.wantedYaw(),
                            d.yaw(),
                            point(d.velocity()),
                            d.footing(),
                            d.support());
            case TraceEvent.Pose d ->
                    new Observation.Pose(d.name(), points(d.points()), d.weight());
            case TraceEvent.Sweep d ->
                    new Observation.Sweep(
                            name(d.hand()),
                            d.surface(),
                            points(d.edge()),
                            d.radius(),
                            d.box().map(CombatTrace::box),
                            d.history(),
                            d.gap(),
                            d.solid(),
                            d.contact(),
                            d.point().map(CombatTrace::point),
                            d.normal().map(CombatTrace::point));
            case TraceEvent.Result d ->
                    new Observation.Result(
                            d.defense(),
                            d.healthBefore(),
                            d.healthAfter(),
                            d.absorptionBefore(),
                            d.absorptionAfter(),
                            d.staggerBefore(),
                            d.staggerAfter(),
                            d.interrupt(),
                            point(d.impulse()),
                            d.speed(),
                            d.reaction(),
                            d.cue().map(Object::toString));
            case TraceEvent.Payment d ->
                    new Observation.Payment(
                            d.resource(), d.amount(), d.hand().map(CombatTrace::name));
            case TraceEvent.Correction d ->
                    new Observation.Correction(point(d.feet()), d.yaw(), d.phase(), d.base());
        };
    }
}
