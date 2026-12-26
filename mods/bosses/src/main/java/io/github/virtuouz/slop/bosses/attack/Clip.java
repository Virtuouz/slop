package io.github.virtuouz.slop.bosses.attack;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * An animation of a boss's model that belongs to an attack. Times are in ticks, at the speed it was
 * made for.
 *
 * @param moment when the blow falls in it, or the finger arrives
 * @param byMark the moment belongs to the mark that warns, and not to the hit
 * @param slowest the least and {@code fastest} the most of its own speed at which it still looks
 *     right
 */
public record Clip(
        String name, int ticks, int moment, boolean byMark, float slowest, float fastest) {
    /**
     * When to begin a clip, so that its moment is right.
     *
     * @param delay ticks until it begins
     */
    record Fit(int delay, float pace) {}

    public Clip(String name, int ticks, int moment) {
        this(name, ticks, moment, false, 0.8F, 1.25F);
    }

    /**
     * One of a model's clips. How long it is and where its moment is are written by the script that
     * makes the model, into {@code assets/slop_bosses/clips/<model>.json}, and nowhere else.
     */
    public static Clip of(String model, String name) {
        String file = "/assets/slop_bosses/clips/" + model + ".json";
        try (InputStream in = Clip.class.getResourceAsStream(file)) {
            if (in == null) {
                throw new IllegalArgumentException("There is no " + file);
            }
            JsonObject clips =
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject();
            JsonObject clip = clips.getAsJsonObject(name);
            if (clip == null) {
                throw new JsonParseException(file + " has no " + name);
            }
            int moment = clip.has("moment") ? clip.get("moment").getAsInt() : 0;
            return new Clip(name, clip.get("ticks").getAsInt(), moment);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The same, its moment being that of the mark, as for a finger that points. */
    public Clip onMark() {
        return new Clip(name, ticks, moment, true, slowest, fastest);
    }

    /** The same, made to be played slower or faster than others. */
    public Clip stretching(float least, float most) {
        return new Clip(name, ticks, moment, byMark, least, most);
    }

    /** The least ticks from its start to its moment. A kind refuses settings that give it less. */
    public int leastTicks() {
        return (int) Math.ceil(moment / fastest);
    }

    /**
     * @param window ticks from now to the moment
     */
    Fit fit(int window) {
        if (window <= 0 || moment <= 0) {
            return new Fit(Math.max(0, window), 1);
        }
        // Too little time for it is a mistake in the settings, but the moment is what counts.
        float pace = Math.max((float) moment / window, slowest);
        return new Fit(Math.max(0, window - Math.round(moment / pace)), pace);
    }

    int ticksAt(float pace) {
        return Math.max(1, Math.round(ticks / pace));
    }
}
