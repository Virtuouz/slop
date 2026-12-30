package io.github.virtuouz.slop.combat.impl.move.engine;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Calibration;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Profile.Condition;
import io.github.virtuouz.slop.combat.impl.move.Profile.Request;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.SamplePack;
import io.github.virtuouz.slop.combat.impl.move.travel.Leap;
import io.github.virtuouz.slop.combat.impl.move.travel.SampleField;
import java.util.EnumSet;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;

/** Settled inputs for MoveSamples. Course asks again at the boundary, after the sweep. */
public abstract class SampleDecisions implements Course.Decisions {
    protected final SamplePack pack;
    protected final SampleField field;
    private final JsonObject job;
    private Press saved;
    private boolean automatic;
    private String context = "still";

    protected SampleDecisions(JsonObject job) {
        this.job = job;
        pack = new SamplePack(job);
        field =
                new SampleField(
                        job.has("fixture") ? job.getAsJsonObject("fixture") : new JsonObject());
    }

    protected abstract void report(JsonObject row);

    private record Press(Rules.Order order, String context, int number) {}

    private static EnumSet<Condition> facts(String context) {
        var set = EnumSet.noneOf(Condition.class);
        for (String word : context.split(" ")) {
            switch (word) {
                case "still" -> {}
                case "side" -> set.add(Condition.LEFT);
                case "crouch" -> {
                    for (var c : Condition.values()) if (c.name().equals("CROUCH")) set.add(c);
                }
                case "forward",
                        "back",
                        "left",
                        "right",
                        "sprint",
                        "rising",
                        "falling",
                        "landed",
                        "roll",
                        "shield" ->
                        set.add(Condition.valueOf(word.toUpperCase(Locale.ROOT)));
                default -> throw new IllegalArgumentException("Unknown context " + word);
            }
        }
        if (set.contains(Condition.RISING) && set.contains(Condition.FALLING)
                || set.contains(Condition.LANDED)
                        && (set.contains(Condition.RISING) || set.contains(Condition.FALLING))
                || set.contains(Condition.LEFT) && set.contains(Condition.RIGHT)
                || set.contains(Condition.FORWARD) && set.contains(Condition.BACK))
            throw new IllegalArgumentException("Conflicting context " + context);
        set.add(
                set.contains(Condition.RISING) || set.contains(Condition.FALLING)
                        ? Condition.AIR
                        : Condition.SUPPORTED);
        return set;
    }

    private static Steering keys(EnumSet<Condition> set) {
        return Steering.of(
                set.contains(Condition.FORWARD) ? 1 : set.contains(Condition.BACK) ? -1 : 0,
                set.contains(Condition.LEFT) ? 1 : set.contains(Condition.RIGHT) ? -1 : 0);
    }

    private double scale(String key, Calibration c) {
        if (c == null) return 1;
        double factor = job.has(key) ? job.get(key).getAsDouble() : 1;
        return Math.clamp(c.base() * factor, c.min(), c.max()) / c.base();
    }

    private Ask ask(ResourceLocation id, EnumSet<Condition> set, Steering keys) {
        var from = EnumSet.of(set.contains(Condition.AIR) ? Graph.From.AIR : Graph.From.GROUND);
        if (set.contains(Condition.SPRINT) && from.contains(Graph.From.GROUND))
            from.add(Graph.From.SPRINT);
        if (set.contains(Condition.ROLL)) from.add(Graph.From.ROLL);
        return new Ask(
                id,
                job.get("speed").getAsDouble(),
                scale("scale", pack.main),
                scale("off_scale", pack.off),
                false,
                from,
                keys);
    }

    protected void entered(Run run, int visit) {
        automatic = true;
        saved = null;
        field.entered(run, visit);
    }

    protected void cancel(double at) {
        if (saved != null) {
            var row = decision(saved, at);
            row.addProperty("reason", "canceled");
            saved = null;
        }
    }

    protected Run attack(
            Run active,
            Run last,
            int action,
            Graph.Input input,
            int tick,
            JsonObject press,
            JsonObject row) {
        String wish = press.has("context") ? press.get("context").getAsString() : "still";
        row.addProperty("context", wish);
        var set = facts(wish);
        if (wish.contains("crouch") && set.stream().noneMatch(c -> c.name().equals("CROUCH")))
            row.addProperty("unsupported", "crouch");
        var id = input == Graph.Input.LIGHT ? pack.moves.light() : pack.moves.heavy().orElse(null);
        if (id == null) {
            row.addProperty("reason", "no heavy");
            return null;
        }
        if (saved != null) {
            row.addProperty("reason", "already saved");
            return null;
        }
        var source =
                active != null ? active : last != null && tick <= Rules.expires(last) ? last : null;
        if (source == null) {
            var next =
                    Run.begin(
                                    action,
                                    pack.plan(id),
                                    ask(id, set, keys(set)),
                                    tick,
                                    r -> Leap.room(r, field.stand(), field))
                            .orElse(null);
            if (next != null) {
                context = wish;
                row.addProperty("target", id + "/" + next.node());
            }
            row.addProperty("reason", next == null ? "no way in" : "graph way");
            return next;
        }
        var order = Rules.Order.attack(input, keys(set), tick, tick);
        double due = order.due(source);
        if (!Presses.accepts(source.plan().profile(), source, tick, pack.moves.heavy().isPresent())
                || !Double.isFinite(due)) {
            row.addProperty("reason", "outside exit window");
            return null;
        }
        var command = new Press(order, wish, row.get("press").getAsInt());
        row.addProperty("due", due);
        if (active == null) {
            row.addProperty("reason", "late exit");
            return link(last, command, tick);
        }
        saved = command;
        row.addProperty("reason", "saved");
        return null;
    }

    protected boolean retained(int number) {
        return saved != null && saved.number() == number;
    }

    @Override
    public double due(Run run) {
        double auto = automatic ? Rules.Order.automatic(run).due(run) : Double.POSITIVE_INFINITY;
        return saved == null ? auto : Math.min(auto, saved.order().due(run));
    }

    @Override
    public Run decide(Run run, double at) {
        if (saved != null && saved.order().due(run) <= at) {
            var command = saved;
            saved = null;
            return link(run, command, at);
        }
        automatic = false;
        var next = link(run, new Press(Rules.Order.automatic(run), context, 0), at);
        if (next != null) cancel(at);
        return next;
    }

    private JsonObject decision(Press command, double at) {
        var row = new JsonObject();
        row.addProperty("event", "DECISION");
        row.addProperty("t", at);
        row.addProperty("press", command.number());
        row.addProperty("input", command.order().on().name());
        row.addProperty("context", command.context());
        report(row);
        return row;
    }

    private Run link(Run run, Press command, double at) {
        var row = decision(command, at);
        row.addProperty("source", run.plan().id() + "/" + run.node());
        var order = command.order();
        var set = facts(command.context());
        if (run.hurt()) set.add(Condition.HURT);
        if (run.held() || field.wallHit()) set.add(Condition.WALL);
        if (!run.hurt()
                && !set.contains(Condition.WALL)
                && run.part().blows().stream().allMatch(b -> run.time(b.at().end()) <= at))
            set.add(Condition.WHIFF);
        if (order.on() == Request.HEAVY) set.add(Condition.HELD);
        set.add(field.moved() ? Condition.MOVED : Condition.STOPPED);
        var conditions = new JsonArray();
        set.forEach(c -> conditions.add(c.name()));
        row.add("facts", conditions);
        var target = Rules.choose(run, order, at, set).orElse(null);
        if (target == null) {
            row.addProperty("reason", "exit refused");
            return null;
        }
        var plan = pack.bundle.plans().get(target.graph());
        var support =
                plan.profile().rules().orElseThrow().nodes().get(target.node()).motion().support();
        double clip = pack.bundle.supports().get(support).entries().get(target.entry());
        var next =
                run.linked(
                        plan,
                        ask(target.graph(), set, order.keys()),
                        target.node(),
                        at,
                        clip,
                        command.number() == 0);
        row.addProperty("target", target.graph() + "/" + target.node());
        row.addProperty("entry", target.entry());
        if (!next.entersInTime()
                || next.part().flight().isPresent() && !Leap.room(next, field.stand(), field)) {
            row.addProperty("reason", "no room or late entry");
            return null;
        }
        context = command.context();
        row.addProperty("reason", "matched exit");
        return next;
    }
}
