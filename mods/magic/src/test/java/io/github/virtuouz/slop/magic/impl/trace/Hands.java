package io.github.virtuouz.slop.magic.impl.trace;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Sigils, the mod's own among them, and hands that trace them more or less well. */
final class Hands {
    /** The three of the prototype, one of them with corners and one with loops. */
    private static final Set<String> OLD = Set.of("crest", "coil", "tide");

    static final List<String> SIGILS =
            List.of(
                    "crest",
                    "coil",
                    "tide",
                    "long_nail",
                    "shed_skin",
                    "forked_tongue",
                    "bone_fence",
                    "many_hands",
                    "second_mouth",
                    "corpse_candle",
                    "rain_of_teeth",
                    "long_look");

    private Hands() {}

    static Sigil sigil(String name) {
        var file =
                Hands.class.getResourceAsStream(
                        (OLD.contains(name) ? "/sigil/" : "/data/slop_magic/slop_magic/sigil/")
                                + name
                                + ".json");
        try (var reader = new InputStreamReader(file, StandardCharsets.UTF_8)) {
            return Sigil.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** At an even pace of three seconds for the sigil's width. */
    static List<TracePoint> perfect(Sigil sigil) {
        return sigil.course().traced((int) (sigil.course().length() * 500));
    }

    /**
     * A hand that drifts to and fro around the line.
     *
     * @param off how far, as the width of a normal distribution
     * @param wave the length of its swaying
     */
    static List<TracePoint> shaky(Sigil sigil, double off, double wave, long seed) {
        Random random = new Random(seed);
        double[][] waves = new double[8][];
        for (int i = 0; i < waves.length; i++) {
            waves[i] =
                    new double[] {
                        random.nextGaussian(),
                        random.nextDouble() * Math.PI * 2,
                        0.6 + random.nextDouble() * 0.8
                    };
        }
        List<TracePoint> points = new ArrayList<>();
        double along = 0;
        List<TracePoint> perfect = sigil.course(0.03).traced((int) (sigil.course().length() * 500));
        for (TracePoint point : perfect) {
            // The pen starts right on the line.
            double much = off * Math.min(1, along / 0.3) / Math.sqrt(2);
            points.add(
                    new TracePoint(
                            (float) (point.x() + much * sway(waves, 0, along / wave)),
                            (float) (point.y() + much * sway(waves, 4, along / wave)),
                            point.time()));
            along += 0.03;
        }
        return points;
    }

    private static double sway(double[][] waves, int first, double at) {
        double sum = 0;
        for (int i = first; i < first + 4; i++) {
            sum += waves[i][0] * Math.sin(at * waves[i][2] * Math.PI * 2 + waves[i][1]);
        }
        return sum;
    }

    /** Straight lines through these places, in this many milliseconds. */
    static List<TracePoint> through(int milliseconds, double[]... places) {
        double[] x = new double[places.length];
        double[] y = new double[places.length];
        for (int i = 0; i < places.length; i++) {
            x[i] = places[i][0];
            y[i] = places[i][1];
        }
        Course line = Course.straight(x, y, 0.05);
        return Course.straight(x, y, Math.max(0.05, line.length() / 350)).traced(milliseconds);
    }

    static double[] at(TracePoint point) {
        return new double[] {point.x(), point.y()};
    }
}
