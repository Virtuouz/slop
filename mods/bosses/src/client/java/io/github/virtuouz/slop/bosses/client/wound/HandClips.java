package io.github.virtuouz.slop.bosses.client.wound;

import com.google.gson.Gson;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/** The ground hand's keys in the fist model, one per tick. */
final class HandClips {
    @Nullable private static HandClips loaded;

    private Map<String, double[]> tips;
    private double[][] open;
    private double[][] cast;
    private double[][] alone;
    private double[][] fall;

    static HandClips get() {
        if (loaded == null) {
            try (Reader in =
                    Minecraft.getInstance()
                            .getResourceManager()
                            .openAsReader(SlopBosses.id("mesh/celophane_cast.json"))) {
                loaded = new Gson().fromJson(in, HandClips.class);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return loaded;
    }

    @Nullable
    double[] tip(String bone) {
        return tips.get(bone);
    }

    record Pose(double reach, double raise, double bend, double[] keys) {
        double curl(int finger) {
            return keys[3 + finger];
        }

        void tighten(double worn) {
            for (int i = 3; i < keys.length; i++) {
                keys[i] += (1.2 - keys[i]) * worn * 0.32;
            }
        }
    }

    /** A hit can break the chord at any moment, even before the hand is quite open. */
    Pose at(double since, double strain, double falling, double backTicks, boolean left) {
        double time = since + (left ? 0 : 17);
        double[] held = sample(cast, time % (cast.length - 1));
        if (since < open.length - 1) {
            double[] opening = sample(open, since);
            mix(opening, held, Paint.ease(since, 12, open.length - 1));
            held = opening;
        }
        if (strain > 0) {
            mix(held, sample(alone, time % (alone.length - 1)), Paint.ease(strain, 0, 14));
        }
        if (falling > 0) {
            double[] dropping = sample(fall, falling / backTicks * (fall.length - 1));
            // The wrist drops first. The fingers follow it under.
            mix(held, dropping, Paint.ease(falling, 0, 0.48 * backTicks));
        }
        return new Pose(held[0], held[1], held[2], held);
    }

    private static double[] sample(double[][] keys, double tick) {
        int first = Math.clamp((int) tick, 0, keys.length - 2);
        double[] result = keys[first].clone();
        mix(result, keys[first + 1], Math.clamp(tick - first, 0, 1));
        return result;
    }

    private static void mix(double[] from, double[] to, double amount) {
        for (int i = 0; i < from.length; i++) {
            from[i] = Mth.lerp(amount, from[i], to[i]);
        }
    }
}
