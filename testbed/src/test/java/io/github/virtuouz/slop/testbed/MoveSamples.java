package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.DualStyle;
import io.github.virtuouz.slop.combat.api.Hand;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.StepMotion;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet;
import io.github.virtuouz.slop.combat.impl.pose.BodyMotion;
import io.github.virtuouz.slop.combat.impl.pose.Gait;
import io.github.virtuouz.slop.combat.impl.pose.Holding;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.OwnView;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Plays graphs and legacy light combos without the game and writes the same frames as the film's
 * {@code Trace}: {@code ./gradlew :testbed:moveSamples -Pjobs=<file>}. {@code
 * testbed/film/combat.py --data} does that and measures them. Somebody stands there and aims level,
 * and nobody slows the weapon by being hit.
 */
public final class MoveSamples {
    static final double LEAD = 6;
    static final int PER_TICK = 10;
    private static final double PIXEL = 1 / Gait.PIXELS;

    /**
     * The only thing that has to be known of a format: the whole body and the own view at a time.
     * Another kind of file needs another one of these.
     */
    interface Source {
        Skeleton body(double time);

        /** From the grip to the tip in pixels, and in one's own view in blocks. */
        double length(boolean own);

        default double otherLength(boolean own) {
            return length(own);
        }

        /** Whether there is a weapon in each hand. */
        boolean pair();

        OwnView own(double time);
    }

    /** Files of keys, as {@code slop_combat/animation} has them. */
    private static final class Keys implements Source {
        private final BodyMotion motion = new BodyMotion();
        private final Gait.Step still = new Gait().at(0);
        private final Holding holding;
        private final JsonObject job;

        private Keys(JsonObject job, AnimationSet set, Holding holding) {
            this.job = job;
            this.holding = holding;
            motion.use(0, set);
        }

        void tick(int tick, BodyMotion.Blow begins, BodyMotion.Blow next) {
            motion.tick(tick, false);
            if (begins != null) {
                motion.swing(tick, begins, next);
            } else if (next != null) {
                motion.hold(tick, tick, next, null, 6);
            }
        }

        @Override
        public boolean pair() {
            return holding == Holding.PAIR;
        }

        @Override
        public double length(boolean own) {
            return job.get(own ? "own_length" : "length").getAsDouble();
        }

        @Override
        public Skeleton body(double time) {
            float length = (float) length(false);
            double[] pose = motion.at(time);
            return Skeleton.of(pose, still, 1, 0, 0, false, 1, holding, length, length);
        }

        @Override
        public OwnView own(double time) {
            float length = (float) length(true);
            return OwnView.of(motion.at(time), 1, length, holding, false);
        }
    }

    private MoveSamples() {}

    public static void main(String[] args) throws IOException {
        for (JsonElement job : json(Path.of(args[0])).getAsJsonArray("jobs")) {
            JsonObject one = job.getAsJsonObject();
            Path out = Path.of(one.get("out").getAsString());
            Files.createDirectories(out.toAbsolutePath().getParent());
            Files.write(out, play(one));
        }
    }

    private static JsonObject json(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    static List<String> play(JsonObject job) throws IOException {
        boolean graph = job.has("profile");
        var info = Recording.start(graph ? "graph" : "legacy keys", "body + own", 20, PER_TICK);
        info.addProperty("network", "offline");
        info.addProperty(
                "profile",
                graph
                        ? job.get("profile").getAsString()
                        : Path.of(job.get("moveset").getAsString()).getFileName().toString());
        var attributes = new JsonObject();
        attributes.add("speed", job.get("speed"));
        attributes.addProperty("scale", job.has("scale") ? job.get("scale").getAsDouble() : 1);
        info.add("attributes", attributes);
        if (job.has("main")) info.add("main", job.get("main"));
        List<String> lines;
        if (graph) {
            info.add("inputs", job.get("inputs"));
            if (job.has("fixture")) info.add("fixture", job.get("fixture"));
            lines = new GraphSamples(job).play();
        } else {
            var inputs = new JsonArray();
            info.add("inputs", inputs);
            info.add("pair", job.get("pair"));
            lines = legacy(job, inputs);
        }
        var first = JsonParser.parseString(lines.getFirst()).getAsJsonObject();
        first.add("recording", info);
        lines.set(0, first.toString());
        return lines;
    }

    private static List<String> legacy(JsonObject job, JsonArray inputs) throws IOException {
        Moveset moves =
                Moveset.CODEC
                        .parse(JsonOps.INSTANCE, json(Path.of(job.get("moveset").getAsString())))
                        .getOrThrow();
        AnimationSet set = AnimationSet.read(json(Path.of(job.get("animation").getAsString())));
        boolean pair = job.get("pair").getAsBoolean();
        List<DualStyle.Strike> strikes =
                pair
                        ? DualStyle.guess(moves, moves).light()
                        : moves.light().stream()
                                .map(attack -> new DualStyle.Strike(Hand.MAIN, attack))
                                .toList();
        Holding holding = pair ? Holding.PAIR : moves.twoHanded() ? Holding.BOTH : Holding.ONE;
        Keys source = new Keys(job, pair ? set.pair() : set, holding);
        return samples(source, strikes, 20 / job.get("speed").getAsDouble(), inputs);
    }

    private static List<String> samples(
            Keys source, List<DualStyle.Strike> strikes, double swing, JsonArray inputs) {
        List<BodyMotion.Blow> blows = new ArrayList<>();
        List<Attack> attacks = new ArrayList<>();
        int[] steps = new int[Hand.values().length];
        for (DualStyle.Strike strike : strikes) {
            Attack attack = strike.attack();
            StepWay way = attack.choices().map(choices -> choices.usual()).orElse(StepWay.NONE);
            attack = attack.toward(way);
            double length = attack.duration() * swing;
            AnimationSet.Hands hands =
                    switch (strike.hand()) {
                        case MAIN -> AnimationSet.Hands.MAIN;
                        case OFF -> AnimationSet.Hands.OTHER;
                        case BOTH -> AnimationSet.Hands.BOTH;
                    };
            int step = steps[strike.hand().ordinal()]++;
            attacks.add(attack);
            blows.add(new BodyMotion.Blow(hands, step, way, false, attack.hitTick(length), length));
        }
        List<String> lines = new ArrayList<>();
        double next = LEAD;
        int done = 0;
        int began = 0;
        StepMotion walk = null;
        int from = 0;
        double before = 0;
        double at = 0;
        for (int tick = 1; done < blows.size() || tick < next + 14; tick++) {
            BodyMotion.Blow begins = null;
            if (done < blows.size() && tick >= next - 1E-6) {
                begins = blows.get(done);
                var step = attacks.get(done).step();
                walk = null;
                if (step.isPresent()) {
                    var window =
                            StepMotion.Window.of(step.get(), (int) begins.hit(), begins.length());
                    from = tick + window.first();
                    Vec3 way = new Vec3(0, 0, 1);
                    double far = step.get().distance();
                    walk = new StepMotion(way, far, window.ticks(), Vec3.ZERO, Vec3.ZERO);
                }
                inputs.add(tick);
                began = tick;
                next += begins.length();
                done++;
                JsonObject hurt = new JsonObject();
                hurt.addProperty("hurt", 1);
                hurt.addProperty("t", began + begins.hit());
                lines.add(hurt.toString());
            }
            BodyMotion.Blow after =
                    done < blows.size() && (begins != null || done > 0 && tick >= next - 3)
                            ? blows.get(done)
                            : null;
            source.tick(tick, begins, after);
            before = at;
            if (walk != null && tick >= from && tick < from + walk.ticks()) {
                at += walk.at(tick - from, Vec3.ZERO).z;
            }
            for (int part = 0; part < PER_TICK; part++) {
                double share = (double) part / PER_TICK;
                double time = tick + share;
                double z = before + (at - before) * share;
                lines.add(line(time, source, new Vec3(0, 0, z), new Vec3(0, 0, 2)).toString());
            }
        }
        return lines;
    }

    static JsonObject line(double time, Source source, Vec3 feet, Vec3 mark) {
        Skeleton body = source.body(time);
        OwnView view = source.own(time);
        float length = (float) source.length(false);
        float ownLength = (float) source.length(true);
        JsonObject line = new JsonObject();
        line.addProperty("t", time);
        line.add("at", array(feet.x, feet.y, feet.z));
        JsonObject places = new JsonObject();
        places.add("neck", world(body.neck(), feet));
        places.add("crown", world(new Vector3f(body.neck()).add(0, -8, 0), feet));
        limb(places, "right", body.hand(), body.rear(), -1, feet);
        limb(places, "left", body.other(), body.front(), 1, feet);
        Vector3f grip = Skeleton.fist(body.hand(), -1).fma(-body.held(), body.blade());
        weapon(places, "right", grip, body.blade(), length, feet);
        JsonObject own = new JsonObject();
        if (view != null) own(own, "right", view.main(), ownLength);
        if (view != null && view.other() != null) {
            own(own, "left", view.other(), (float) source.otherLength(true));
        }
        if (source.pair()) {
            Vector3f other = Skeleton.fist(body.other(), 1);
            weapon(
                    places,
                    "left",
                    other,
                    body.otherBlade(),
                    (float) source.otherLength(false),
                    feet);
        }
        line.add("body", places);
        line.add("own", own);
        JsonObject target = new JsonObject();
        target.addProperty("id", 1);
        target.add("at", array(mark.x, mark.y, mark.z));
        target.addProperty("height", 1.95);
        target.addProperty("red", 0);
        JsonArray targets = new JsonArray();
        targets.add(target);
        line.add("targets", targets);
        return line;
    }

    private static void own(JsonObject to, String side, OwnView.Held held, float length) {
        Vector3f tip = new Vector3f(held.grip()).fma(length, held.blade());
        to.add(side + "_grip", array(held.grip().x, held.grip().y, held.grip().z));
        to.add(side + "_tip", array(tip.x, tip.y, tip.z));
        Vector3f fist = held.arm().fist();
        Vector3f arm = held.arm().forearm();
        to.add(side + "_fist", array(fist.x, fist.y, fist.z));
        to.add(side + "_forearm", array(arm.x, arm.y, arm.z));
    }

    private static void limb(JsonObject to, String side, Limb arm, Limb leg, int out, Vec3 feet) {
        to.add(side + "_shoulder", world(arm.at(), feet));
        to.add(side + "_elbow", world(arm.point(new Vector3f(out, 4, 0)), feet));
        to.add(side + "_fist", world(arm.point(new Vector3f(out, 9, 0)), feet));
        to.add(side + "_hip", world(leg.at(), feet));
        to.add(side + "_knee", world(leg.point(new Vector3f(0, 6, 0)), feet));
        for (int i = 0; i < 4; i++) {
            Vector3f corner = new Vector3f(i % 2 == 0 ? -2 : 2, 12, i < 2 ? -2 : 2);
            to.add(side + "_sole" + i, world(leg.point(corner), feet));
        }
    }

    private static void weapon(
            JsonObject to, String side, Vector3f grip, Vector3f blade, float length, Vec3 feet) {
        to.add(side + "_grip", world(grip, feet));
        to.add(side + "_tip", world(new Vector3f(grip).fma(length, blade), feet));
    }

    /** From the model, whose y goes down from the neck, to somebody who looks along z. */
    private static JsonArray world(Vector3f at, Vec3 feet) {
        return array(at.x * PIXEL + feet.x, (24 - at.y) * PIXEL + feet.y, -at.z * PIXEL + feet.z);
    }

    static JsonArray array(double... numbers) {
        JsonArray array = new JsonArray();
        for (double number : numbers) {
            array.add(Math.round(number * 1E5) / 1E5);
        }
        return array;
    }
}
