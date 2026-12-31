package io.github.virtuouz.slop.combat.impl.pose;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet.Hands;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Plays a weapon's drawn animation file with the game's own classes, as the client does while a
 * player presses, holds and swings, and writes down the body at every quarter tick. A clip baked
 * from these rows is the stock move itself, not a redrawing of it.
 *
 * <p>Arguments: the animation file, a script and where to write. The script is {@code {length,
 * back, scenes:[{name, ticks, from, events, moves, dash}]}}. {@code length} is the weapon from grip
 * to tip in model pixels, {@code back} the points of its back as [along, below] in parts of that
 * length, for the drag on a flat floor. An event is {@code {at, do, step, way, heavy, hit, length,
 * since, hold}} with do one of hold, swing or release, and after as a nested blow for a swing. A
 * move is [side, forward, up, ground] per tick, in blocks.
 */
public final class Legacy {
    private Legacy() {}

    private static BodyMotion.Blow blow(JsonObject o) {
        if (o == null) return null;
        StepWay way = StepWay.NONE;
        if (o.has("way"))
            way = StepWay.valueOf(o.get("way").getAsString().toUpperCase(Locale.ROOT));
        return new BodyMotion.Blow(
                Hands.MAIN,
                o.get("step").getAsInt(),
                way,
                o.has("heavy") && o.get("heavy").getAsBoolean(),
                o.get("hit").getAsDouble(),
                o.get("length").getAsDouble());
    }

    private static double[] list(Vector3f v) {
        return new double[] {v.x, v.y, v.z};
    }

    private static double[] list(Quaternionf q) {
        return new double[] {q.x, q.y, q.z, q.w};
    }

    /** The blade's elevation at which the first point of its back meets a flat floor. */
    static double rests(double[][] back, double length, double height) {
        double best = -Math.PI / 2;
        for (double[] point : back) {
            double radius = length * Math.hypot(point[0], point[1]);
            if (height < -radius) continue;
            double at = Math.asin(Math.min(1, height / radius));
            best = Math.max(best, at + Math.atan2(point[1], point[0]));
        }
        return best == -Math.PI / 2 ? -0.3 : Math.clamp(best, -1.2, 0.9);
    }

    /** Rows in a tick: a fast thrust turns too far in a quarter tick to fill in straight. */
    private static final int RATE = 4;

    public static void main(String[] args) throws IOException {
        var set =
                AnimationSet.read(
                        JsonParser.parseString(Files.readString(Path.of(args[0])))
                                .getAsJsonObject());
        JsonObject script =
                JsonParser.parseString(Files.readString(Path.of(args[1]))).getAsJsonObject();
        float length = script.get("length").getAsFloat();
        double[][] back = new Gson().fromJson(script.get("back"), double[][].class);
        var out = new JsonObject();
        for (var element : script.getAsJsonArray("scenes")) {
            JsonObject scene = element.getAsJsonObject();
            int ticks = scene.get("ticks").getAsInt();
            double from = scene.get("from").getAsDouble();
            JsonArray events = scene.getAsJsonArray("events");
            double[][] moves = new Gson().fromJson(scene.get("moves"), double[][].class);
            double dashFrom = 0, dashTo = -1.0E9;
            if (scene.has("dash")) {
                dashFrom = scene.getAsJsonArray("dash").get(0).getAsDouble();
                dashTo = scene.getAsJsonArray("dash").get(1).getAsDouble();
            }
            var body = new BodyMotion();
            body.eyes(false);
            body.use(0, set);
            var gait = new Gait();
            List<double[]> rows = new ArrayList<>();
            for (int tick = 0; tick <= ticks; tick++) {
                double[] move = tick < moves.length ? moves[tick] : new double[] {0, 0, 0, 1};
                gait.tick(move[0], move[1], move[2], 0, move[3] > 0, false, false);
                body.tick(tick, false);
                for (var e : events) {
                    JsonObject event = e.getAsJsonObject();
                    if (event.get("at").getAsInt() != tick) continue;
                    switch (event.get("do").getAsString()) {
                        case "hold" ->
                                body.hold(
                                        tick,
                                        event.get("since").getAsDouble(),
                                        blow(event),
                                        blow(event.getAsJsonObject("then")),
                                        event.get("hold").getAsDouble());
                        case "swing" ->
                                body.swing(tick, blow(event), blow(event.getAsJsonObject("after")));
                        case "release" -> body.release(tick);
                        default -> throw new IllegalArgumentException("unknown event");
                    }
                }
                for (int part = 0; part < RATE; part++) {
                    double now = tick + part / (double) RATE;
                    if (now < from || now > ticks) continue;
                    double[] pose = body.at(now);
                    double walk = Math.clamp(pose[Channel.WALK.at()], 0.0, 1.0);
                    double before = (dashFrom - now) / 3;
                    double after = (now - dashTo - 5) / 3;
                    double walks = Math.clamp(Math.max(before, after), 0.0, 1.0);
                    walks = walks * walks * (3 - 2 * walks);
                    Gait.Step step = gait.at(part / (double) RATE).walking(walk * walks);
                    Skeleton all =
                            Skeleton.of(pose, step, 1, 0, 0, false, 1, Holding.BOTH, length, 0);
                    Vector3f fist = Skeleton.fist(all.hand(), -1);
                    double drag = Math.clamp(pose[Channel.DRAG.at()], 0, 1) * (1 - step.air());
                    Vector3f blade = all.blade();
                    Vector3f flat = all.flat();
                    Vector3f along = new Vector3f(blade.x, 0, blade.z);
                    if (drag > 0 && along.lengthSquared() > 1E-6F) {
                        along.normalize();
                        double pixel = 0.9375 / 16;
                        double up = (24.016 - fist.y) * pixel;
                        double angle = rests(back, length * pixel, -up);
                        flat.lerp(new Vector3f(-along.z, 0, along.x), (float) drag).normalize();
                        blade.lerp(
                                        along.mul((float) Math.cos(angle))
                                                .add(0, -(float) Math.sin(angle), 0),
                                        (float) drag)
                                .normalize();
                    }
                    Vector3f edge = Edge.of(blade, flat);
                    float spin = (float) Math.toRadians(pose[Channel.SPIN.at()]);
                    // The pelvis is not kept. Its turn is the chest's and the waist's twist.
                    Vector3f ahead = all.chest().transform(new Vector3f(0, 0, -1));
                    float chestYaw = (float) Math.atan2(-ahead.x, -ahead.z);
                    Quaternionf pelvis =
                            new Quaternionf().rotationY(chestYaw + all.waist().twist());
                    // Where the clip's rig must have the hips for the same neck.
                    Vector3f hips =
                            new Vector3f(all.neck())
                                    .add(
                                            all.chest()
                                                    .transform(
                                                            Stance.waist(pelvis, all.chest())
                                                                    .move(new Vector3f(0, 12, 0))));
                    Vector3f middle =
                            new Vector3f(all.neck())
                                    .add(
                                            all.chest()
                                                    .transform(
                                                            all.waist()
                                                                    .move(new Vector3f(0, 12, 0))));
                    Vector3f grip = new Vector3f(fist).fma(-all.held(), blade);
                    Vector3f other = Skeleton.fist(all.other(), 1);
                    List<Double> row = new ArrayList<>();
                    row.add(now - from);
                    for (double[] part2 :
                            new double[][] {
                                list(hips),
                                list(pelvis),
                                list(all.chest()),
                                list(
                                        new Quaternionf()
                                                .rotationY(
                                                        (float)
                                                                Math.IEEEremainder(
                                                                        spin, 2 * Math.PI))),
                                list(all.hand().turn()),
                                {all.hand().bend().angle()},
                                list(all.other().turn()),
                                {all.other().bend().angle()},
                                list(all.rear().turn()),
                                {all.rear().bend().angle()},
                                list(all.front().turn()),
                                {all.front().bend().angle()},
                                list(blade),
                                list(edge),
                                list(grip),
                                list(fist),
                                list(other),
                                {all.held()},
                                list(middle),
                                list(all.rear().point(new Vector3f(0, 12, 0))),
                                list(all.front().point(new Vector3f(0, 12, 0))),
                                list(all.neck())
                            }) {
                        for (double v : part2) row.add(v);
                    }
                    // Run the eye solver too. Raw view channels omit the slide along
                    // the shaft and the second hand closing around it.
                    float size = Math.min(1.6F, 1.18F * length / 16);
                    OwnView view = OwnView.of(pose, 1, size, Holding.BOTH, false);
                    var main = view.main();
                    var otherArm = view.other().arm();
                    for (Vector3f v :
                            List.of(
                                    main.grip(),
                                    main.blade(),
                                    main.arm().forearm(),
                                    otherArm.fist(),
                                    otherArm.forearm(),
                                    main.flat())) {
                        row.add((double) -v.x);
                        row.add((double) v.y);
                        row.add((double) -v.z);
                    }
                    rows.add(row.stream().mapToDouble(Double::doubleValue).toArray());
                }
            }
            out.add(scene.get("name").getAsString(), new Gson().toJsonTree(rows));
        }
        Files.writeString(Path.of(args[2]), new Gson().toJson(out));
    }
}
