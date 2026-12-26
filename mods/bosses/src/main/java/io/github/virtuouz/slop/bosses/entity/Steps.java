package io.github.virtuouz.slop.bosses.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.Nullable;

/**
 * For a boss that moves as at a very low frame rate: it holds a pose and then has the next one at
 * once, for uneven times. The file {@code assets/slop_bosses/steps/<animations>.json} says so, and
 * its animations stay as they are. {@link Stance} says which pose is shown.
 *
 * <p>{@code holds} are the ticks for which poses are held, one after the other, over and over by
 * the world's clock, so that everyone sees the same. {@code place} is whether the boss is also
 * drawn only where it was when the pose changed. Each of the {@code clips} has the {@code ticks} it
 * takes, whether it is a {@code loop}, and may have {@code frames}: from which tick on it shows
 * which second of the animation. Without them it shows each pose at its own time.
 *
 * @param holds in ticks
 */
public record Steps(boolean place, List<Integer> holds, Map<String, Clip> clips) {
    private static final Map<String, Optional<Steps>> KNOWN = new ConcurrentHashMap<>();

    /** One pose. */
    public record Frame(int tick, double second) {}

    public record Clip(int ticks, boolean loop, List<Frame> frames) {
        /** Which of its frames shows, or -1 if it has none. */
        int frame(long tick) {
            int shown = frames.isEmpty() ? -1 : 0;
            while (shown + 1 < frames.size() && frames.get(shown + 1).tick <= tick) {
                shown++;
            }
            return shown;
        }
    }

    /** Those of a look's animations, or null if they run evenly as they are. */
    @Nullable
    public static Steps of(String animations) {
        return KNOWN.computeIfAbsent(animations, Steps::read).orElse(null);
    }

    private static Optional<Steps> read(String animations) {
        String file = "/assets/slop_bosses/steps/" + animations + ".json";
        try (InputStream in = Steps.class.getResourceAsStream(file)) {
            return in == null
                    ? Optional.empty()
                    : Optional.of(
                            parse(
                                    JsonParser.parseReader(
                                                    new InputStreamReader(
                                                            in, StandardCharsets.UTF_8))
                                            .getAsJsonObject()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Steps parse(JsonObject json) {
        List<Integer> holds = new ArrayList<>();
        json.getAsJsonArray("holds").forEach(hold -> holds.add(Math.max(1, hold.getAsInt())));
        Map<String, Clip> clips = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("clips").entrySet()) {
            JsonObject clip = entry.getValue().getAsJsonObject();
            List<Frame> frames = new ArrayList<>();
            if (clip.has("frames")) {
                for (JsonElement frame : clip.getAsJsonArray("frames")) {
                    JsonArray pair = frame.getAsJsonArray();
                    frames.add(new Frame(pair.get(0).getAsInt(), pair.get(1).getAsDouble()));
                }
            }
            clips.put(
                    entry.getKey(),
                    new Clip(
                            clip.get("ticks").getAsInt(),
                            clip.has("loop") && clip.get("loop").getAsBoolean(),
                            List.copyOf(frames)));
        }
        return new Steps(
                json.has("place") && json.get("place").getAsBoolean(),
                List.copyOf(holds),
                Map.copyOf(clips));
    }

    /**
     * The second of a clip that shows.
     *
     * @param tick since it began, or for one that repeats the world's clock
     */
    public double second(String name, long tick) {
        Clip clip = clips.get(name);
        if (clip == null) {
            return cut(tick) / 20.0;
        }
        int frame = clip.frame(clip.loop ? Math.floorMod(tick, (long) clip.ticks) : tick);
        if (frame >= 0) {
            return clip.frames.get(frame).second;
        }
        return (clip.loop
                        ? Math.floorMod(cut(tick), (long) clip.ticks)
                        : Math.min(cut(tick), clip.ticks))
                / 20.0;
    }

    /** The tick at which the hold began that lasts at this one. */
    public long cut(long tick) {
        int round = holds.stream().mapToInt(Integer::intValue).sum();
        long begin = tick - Math.floorMod(tick, (long) round);
        for (int hold : holds) {
            if (begin + hold > tick) {
                break;
            }
            begin += hold;
        }
        return begin;
    }
}
