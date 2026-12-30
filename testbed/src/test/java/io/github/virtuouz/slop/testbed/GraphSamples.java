package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.virtuouz.slop.combat.api.Moves;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.clip.Playing;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Beat;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.engine.SampleDecisions;
import io.github.virtuouz.slop.combat.impl.move.travel.Leap;
import io.github.virtuouz.slop.combat.impl.pose.Gait;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.OwnView;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** One settled command stream. No key recognition, damage calculation or network prediction. */
final class GraphSamples extends SampleDecisions implements MoveSamples.Source, Course.Striker {
    private final JsonObject job;
    private final Moves moves;
    private int visit;
    private int number;

    private final Map<ResourceLocation, Clip> clips = new HashMap<>();
    private final List<JsonObject> events = new ArrayList<>();
    private final Playing playing = new Playing();
    private Course course;
    private Run last;
    private int action;
    private double rollAt = Double.POSITIVE_INFINITY;
    private Run shown;
    private double frame;
    private Clip clip;

    GraphSamples(JsonObject job) {
        super(job);
        this.job = job;
        moves = pack.moves;
    }

    @Override
    protected void report(JsonObject row) {
        events.add(row);
    }

    private JsonObject event(String kind, double time, Run run) {
        var line = new JsonObject();
        line.addProperty("event", kind);
        line.addProperty("t", time);
        if (run != null) {
            if (pack.bundle != null) line.addProperty("visit", visit);
            line.addProperty("action", run.action());
            line.addProperty("graph", run.plan().id().toString());
            line.addProperty("node", run.node());
            line.addProperty("clip", run.part().clip().toString());
        }
        return line;
    }

    @Override
    public boolean able(Run run) {
        return true;
    }

    @Override
    public boolean strike(Run run, Graph.Blow blow, Contact contact) {
        var line = event("CONTACT", contact.time(), run);
        line.addProperty("hurt", contact.victim());
        line.addProperty("blow", contact.blow());
        line.addProperty("side", contact.side().name());
        line.addProperty("edge", blow.edge());
        line.addProperty("track", blow.track());
        var p = contact.place();
        line.add("place", MoveSamples.array(p.x, p.y, p.z));
        events.add(line);
        return true;
    }

    @Override
    public void beat(Run run, Beat beat, String name) {
        double at =
                switch (beat) {
                    case NODE -> run.start();
                    case STRIKE ->
                            run.time(
                                    run.part().blows().stream()
                                            .filter(b -> b.id().equals(name))
                                            .findFirst()
                                            .orElseThrow()
                                            .at()
                                            .first());
                    case LEAVE -> run.time(run.part().thrown().orElseThrow().leave());
                    case BACK -> run.time(run.part().thrown().orElseThrow().back());
                };
        if (beat == Beat.NODE && pack.bundle != null) {
            entered(run, ++visit);
        }
        var line = event(beat.name(), at, run);
        line.addProperty("name", name);
        if (beat == Beat.NODE) {
            line.addProperty("end", run.end());
            line.addProperty("speed", run.ask().speed());
            line.addProperty("scale", run.ask().mainLength());
            if (pack.bundle != null) {
                line.addProperty(
                        "trim_limit",
                        run.plan()
                                .profile()
                                .rules()
                                .orElseThrow()
                                .nodes()
                                .get(run.node())
                                .motion()
                                .trim());
                if (pack.off != null)
                    line.addProperty("off_length", pack.off.base() * run.ask().offLength());
                line.addProperty("revision", pack.bundle.manifest().revision());
                line.addProperty("length", pack.main.base() * run.ask().mainLength());
            }
        }
        events.add(line);
        action = run.action();
    }

    private boolean press(Graph.Input input, int tick) {
        if (course != null) return course.press(input, Steering.NONE, tick);
        Optional<Run> next =
                last == null ? Optional.empty() : Rules.link(last, input, Steering.NONE, tick);
        if (next.isEmpty()) {
            var id = input == Graph.Input.LIGHT ? moves.light() : moves.heavy().orElse(null);
            if (id == null) return false;
            var ask =
                    new Ask(
                            id,
                            job.get("speed").getAsDouble(),
                            job.has("scale") ? job.get("scale").getAsDouble() : 1,
                            1,
                            false,
                            Set.of(Graph.From.GROUND),
                            Steering.NONE);
            next =
                    Run.begin(
                            action + 1,
                            pack.plan(id),
                            ask,
                            tick,
                            r -> Leap.room(r, field.stand(), field));
        }
        if (next.isEmpty()) return false;
        start(next.get());
        return true;
    }

    private void start(Run run) {
        rollAt = Double.POSITIVE_INFINITY;
        course = new Course(0, run);
        last = null;
        beat(course.run(), Beat.NODE, course.run().node());
    }

    private void input(JsonObject press, int tick) {
        String command = press.get("input").getAsString();
        var line = event("INPUT", tick, course == null ? null : course.run());
        line.addProperty("input", command);
        events.add(line);
        if (pack.bundle != null) {
            line.addProperty("press", ++number);
            if (!command.equals("roll") && !command.equals("stop")) {
                if (Double.isFinite(rollAt) && course != null) {
                    line.addProperty("reason", "rolling");
                    line.addProperty("accepted", false);
                    return;
                }
                var next =
                        attack(
                                course == null ? null : course.run(),
                                last,
                                action + 1,
                                Graph.Input.valueOf(command.toUpperCase(Locale.ROOT)),
                                tick,
                                press,
                                line);
                if (next != null) start(next);
                line.addProperty("accepted", next != null || retained(number));
                return;
            }
        }
        boolean accepted =
                switch (command) {
                    case "stop" -> {
                        if (course == null) yield false;
                        course.stop(End.STOPPED);
                        yield true;
                    }
                    case "roll" -> {
                        if (course == null) yield false;
                        var at = course.roll(tick);
                        if (at.isPresent()) rollAt = Math.min(rollAt, at.getAsDouble());
                        yield at.isPresent();
                    }
                    default -> press(Graph.Input.valueOf(command.toUpperCase(Locale.ROOT)), tick);
                };
        line.addProperty("accepted", accepted);
        if (pack.bundle != null) {
            line.addProperty(
                    "reason",
                    course == null
                            ? "idle"
                            : !accepted
                                    ? "no roll window"
                                    : command.equals("roll") ? "roll window" : "forced stop");
            if (accepted) {
                cancel(tick);
                if (command.equals("roll")) line.addProperty("due", rollAt);
            }
        }
    }

    private void finish(int tick) {
        var run = course.run();
        var end = course.end();
        double at =
                switch (end) {
                    case DONE -> run.end();
                    case ROLLED -> rollAt;
                    default -> tick;
                };
        if (pack.bundle != null) cancel(at);
        events.add(event(end.name(), at, run));
        last = end == End.DONE ? run : null;
        var retry = course.unspent();
        course = null;
        playing.tick(tick, null, last == null);
        if (retry != null) press(retry, tick);
    }

    private Footing motion(Run run, Stand before, double from, double to) {
        var segment = field.segment(run, before, from, to);
        var wanted = segment.requested();
        var actual = segment.to().feet().subtract(before.feet());
        if (wanted.lengthSqr() > 0) {
            var motion = event("MOTION", from, run);
            motion.addProperty("until", to);
            motion.add("requested", MoveSamples.array(wanted.x, wanted.y, wanted.z));
            motion.add("accepted", MoveSamples.array(actual.x, actual.y, actual.z));
            events.add(motion);
        }
        return segment;
    }

    List<String> play() {
        List<String> lines = new ArrayList<>();
        int ticks = job.get("ticks").getAsInt();
        var inputs = job.getAsJsonArray("inputs");
        int index = 0;
        for (int tick = 0; tick < ticks; tick++) {
            while (index < inputs.size()
                    && inputs.get(index).getAsJsonObject().get("tick").getAsDouble() == tick) {
                input(inputs.get(index++).getAsJsonObject(), tick);
                if (course != null && course.end() != null) finish(tick);
            }
            var footing = new Footing(tick + 1, field.stand(), field.stand(), true);
            if (course != null) {
                playing.tick(tick, course.run(), false);
                if (pack.bundle == null) {
                    footing = field.move(course, tick + 1);
                    course.tick(footing, field, this);
                } else {
                    footing = field.start(course, tick + 1);
                    course.tick(footing, field, this, this::motion);
                }
                playing.tick(tick + 1, course.run(), false);
                if (course.end() != null) finish(tick + 1);
            }
            // The sweep reports contacts inside this tick before we sample the frames.
            events.sort(java.util.Comparator.comparingDouble(l -> l.get("t").getAsDouble()));
            int eventIndex = 0;
            for (int part = 0; part < MoveSamples.PER_TICK; part++) {
                double time = tick + (double) part / MoveSamples.PER_TICK;
                while (eventIndex < events.size()
                        && events.get(eventIndex).get("t").getAsDouble() <= time)
                    lines.add(events.get(eventIndex++).toString());
                var now = playing.at(time);
                if (now != null) {
                    shown = now.run();
                    frame = now.tick();
                    var id = shown.part().clip();
                    clip = clips.computeIfAbsent(id, pack::clip);
                }
                if (shown != null) {
                    var at = pack.bundle == null ? footing.at(time) : field.at(time);
                    var line = MoveSamples.line(time, this, at.feet(), field.target(time));
                    if (pack.bundle != null && now != null) {
                        line.addProperty("node", shown.node());
                        line.addProperty("action", shown.action());
                        line.addProperty("clip_tick", frame);
                    }
                    line.addProperty("phase", now == null ? "IDLE" : now.kind().name());
                    if (now != null && now.kind() == Playing.Kind.RUNS) {
                        var edges = new JsonObject();
                        for (var blow : shown.part().blows()) {
                            var points = new JsonArray();
                            for (var point : shown.edge(blow, at, time))
                                points.add(MoveSamples.array(point.x, point.y, point.z));
                            edges.add(blow.id(), points);
                        }
                        line.add("edges", edges);
                    }
                    lines.add(line.toString());
                }
            }
            while (eventIndex < events.size()) lines.add(events.get(eventIndex++).toString());
            events.clear();
        }
        if (index != inputs.size() || shown == null)
            throw new IllegalArgumentException("Check input order, tick range and entry");
        return lines;
    }

    @Override
    public boolean pair() {
        return pack.off != null;
    }

    @Override
    public double length(boolean own) {
        if (pack.main != null)
            return pack.main.base() * shown.ask().mainLength() * (own ? 1 : Gait.PIXELS);
        double tip =
                shown.plan().graph().edges().values().stream()
                        .flatMap(List::stream)
                        .mapToDouble(p -> p.z)
                        .max()
                        .orElseThrow();
        return tip * shown.ask().mainLength() * (own ? 1 : Gait.PIXELS);
    }

    @Override
    public double otherLength(boolean own) {
        return pack.off == null
                ? length(own)
                : pack.off.base() * shown.ask().offLength() * (own ? 1 : Gait.PIXELS);
    }

    @Override
    public Skeleton body(double time) {
        var stance = Drawing.body(clip, shown.plan(), shown.node(), frame, false);
        var s = stance.solve(1, false, true);
        return new Skeleton(
                s.neck(),
                s.chest(),
                s.waist(),
                s.main(),
                s.other(),
                s.otherLeg(),
                s.mainLeg(),
                stance.main().blade(),
                stance.main().flat(),
                stance.other().blade(),
                stance.other().flat(),
                0);
    }

    @Override
    public OwnView own(double time) {
        OwnHold[] hands = Drawing.own(clip, frame, false);
        if (hands == null && pack.bundle != null) return null;
        if (hands == null) throw new IllegalArgumentException("No own view for " + shown.node());
        var hand = hands[0];
        return new OwnView(
                new OwnView.Held(hand.arm(1, false), hand.fist(), hand.blade(), hand.flat()),
                pair()
                        ? new OwnView.Held(
                                hands[1].arm(-1, false),
                                hands[1].fist(),
                                hands[1].blade(),
                                hands[1].flat())
                        : null);
    }
}
