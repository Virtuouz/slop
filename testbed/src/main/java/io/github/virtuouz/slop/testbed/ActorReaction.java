package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import io.github.virtuouz.slop.combat.impl.move.Ballistic;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/** One victim on a level stage. Times are absolute game ticks, directions in actor space. */
public final class ActorReaction {
    public enum Kind {
        FLINCH,
        STAGGER,
        SLIDE,
        DOWN,
        LAUNCH,
        JUGGLE,
        LAND,
        TERMINAL
    }

    private record Book(
            double stagger,
            double slide,
            double down,
            double gravity,
            Map<Kind, double[][]> clips) {}

    private static Book load() {
        try (var reader =
                new InputStreamReader(
                        ActorReaction.class.getResourceAsStream("/reactions.json"),
                        StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Book.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final Book BOOK = load();

    public record Sample(Kind kind, Vec3 offset, double[] pose) {}

    private Kind kind = Kind.FLINCH;
    private double start = -100;
    private Vec3 origin = Vec3.ZERO;
    private Vec3 direction = Vec3.ZERO;
    private Ballistic flight;
    private double landing;
    private boolean mirror;
    private double[] incoming;

    /** Positive side goes to the actor's left. Positive back pushes away from a frontal blow. */
    public void hit(
            double now, double impact, double side, double back, double lift, boolean fatal) {
        if (kind == Kind.TERMINAL || impact <= 0) return;
        Sample before = sample(now);
        boolean air = before.offset.y > 0;
        if (!fatal && kind == Kind.DOWN && now - start < end(Kind.DOWN)) return;
        Vec3 velocity = air ? flight.velocity(now - start) : Vec3.ZERO;
        incoming = before.pose;
        mirror = side < 0;
        origin = before.offset;
        start = now;
        direction = new Vec3(side, 0, -back).normalize();
        flight = null;
        if (air || (!fatal && lift > 0)) {
            kind = fatal ? Kind.TERMINAL : air ? Kind.JUGGLE : Kind.LAUNCH;
            Vec3 speed = velocity.add(direction.scale(impact * .012)).add(0, lift, 0);
            flight = new Ballistic(new Graph.Place(0, speed), BOOK.gravity, List.of(), 1, 2, 3);
            landing = flight.descent(-origin.y);
        } else if (fatal) kind = Kind.TERMINAL;
        else if (impact >= BOOK.down) kind = Kind.DOWN;
        else if (impact >= BOOK.slide) kind = Kind.SLIDE;
        else if (impact >= BOOK.stagger) kind = Kind.STAGGER;
        else kind = Kind.FLINCH;
    }

    private static void swap(double[] row, int a, int b, int length) {
        for (int i = 0; i < length; i++) {
            double v = row[a + i];
            row[a + i] = row[b + i];
            row[b + i] = v;
        }
    }

    private static double end(Kind clip) {
        double[][] keys = BOOK.clips.get(clip);
        return keys[keys.length - 1][0];
    }

    private double[] interpolate(Kind clip, double t, double[] from) {
        double[][] keys = BOOK.clips.get(clip);
        int i = 1;
        while (i < keys.length - 1 && keys[i][0] < t) i++;
        double[] prev = keys[i - 1];
        double[] next = keys[i];
        double u = Math.clamp((t - prev[0]) / (next[0] - prev[0]), 0, 1);
        double[] result = prev.clone();
        for (int j = 1; j < result.length; j++) {
            double weight = j == 1 ? u : u * u * (3 - 2 * u);
            result[j] += (next[j] - result[j]) * weight;
        }
        if (mirror) {
            result[4] *= -1;
            result[5] *= -1;
            swap(result, 7, 10, 3);
            swap(result, 13, 15, 2);
        }
        // A second hit starts at the actual interrupted pose, even across a change of side.
        if (i == 1 && from != null) {
            for (int j = 2; j < result.length; j++)
                result[j] += (from[j] - result[j]) * (1 - u * u * (3 - 2 * u));
        }
        return result;
    }

    public Sample sample(double now) {
        double t = Math.max(0, now - start);
        double[] key = interpolate(kind, t, incoming);
        Vec3 at = origin;
        Kind active = kind;
        if (flight == null) at = at.add(direction.scale(key[1]));
        else {
            at = at.add(flight.position(Math.min(t, landing)));
            if (t >= landing) {
                at = new Vec3(at.x, 0, at.z);
                if (kind != Kind.TERMINAL) {
                    active = Kind.LAND;
                    key = interpolate(active, t - landing, interpolate(kind, landing, incoming));
                    at = at.add(direction.scale(key[1]));
                }
            }
        }
        return new Sample(active, at, key);
    }
}
