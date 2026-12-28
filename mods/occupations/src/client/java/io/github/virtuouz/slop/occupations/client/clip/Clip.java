package io.github.virtuouz.slop.occupations.client.clip;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * A movement from a file in {@code assets/<namespace>/occupied/clip}. Each part of the body goes
 * smoothly through the keys that name it and never beyond them. Parts that no key names are left to
 * whatever else the body does.
 */
public final class Clip {
    private record Track(int first, int size, float[] times, float[][] values, float[][] slopes) {}

    private final float length;
    private final boolean loops;
    private final List<Track> tracks;

    private Clip(float length, boolean loops, List<Track> tracks) {
        this.length = length;
        this.loops = loops;
        this.tracks = tracks;
    }

    /** In ticks, or 1 for one that something else drives, such as steps or a drawn string. */
    public float length() {
        return length;
    }

    public static Clip read(JsonObject file) {
        float length = file.get("length").getAsFloat();
        boolean loops = file.has("loop") && file.get("loop").getAsBoolean();
        JsonArray keys = file.getAsJsonArray("keys");
        if (length <= 0 || keys.isEmpty()) {
            throw new JsonParseException("A clip needs a length above 0 and keys");
        }
        List<Track> tracks = new ArrayList<>();
        for (int i = 0; i < Stance.CHANNELS.length; i++) {
            Stance.Channel channel = Stance.CHANNELS[i];
            List<float[]> found = new ArrayList<>();
            List<Float> times = new ArrayList<>();
            for (JsonElement entry : keys) {
                JsonObject key = entry.getAsJsonObject();
                if (!key.has(channel.name)) {
                    continue;
                }
                float at = key.get("at").getAsFloat();
                if (at < 0 || at > length || !times.isEmpty() && at <= times.getLast()) {
                    throw new JsonParseException("Keys go up in time, within the length: " + at);
                }
                times.add(at);
                found.add(angles(key.get(channel.name), channel));
            }
            if (!found.isEmpty()) {
                tracks.add(track(Stance.FIRST[i], channel.size, times, found, loops, length));
            }
        }
        return new Clip(length, loops, List.copyOf(tracks));
    }

    private static float[] angles(JsonElement value, Stance.Channel channel) {
        float[] angles = new float[channel.size];
        if (channel.size == 1) {
            angles[0] = value.getAsFloat();
            return angles;
        }
        JsonArray list = value.getAsJsonArray();
        if (list.size() != channel.size) {
            throw new JsonParseException(channel.name + " needs " + channel.size + " angles");
        }
        for (int i = 0; i < angles.length; i++) {
            angles[i] = list.get(i).getAsFloat();
        }
        return angles;
    }

    private static Track track(
            int first, int size, List<Float> at, List<float[]> found, boolean loops, float length) {
        List<Float> when = new ArrayList<>(at);
        List<float[]> values = new ArrayList<>(found);
        if (loops && when.getLast() < length) {
            when.add(length + when.getFirst());
            values.add(values.getFirst());
        }
        int count = when.size();
        float[] times = new float[count];
        for (int i = 0; i < count; i++) {
            times[i] = when.get(i);
        }
        boolean round = loops && count > 1;
        float[][] slopes = new float[count][size];
        for (int axis = 0; axis < size; axis++) {
            for (int i = 0; i < count; i++) {
                boolean end = i == 0 || i == count - 1;
                if (end && !round) {
                    continue;
                }
                int before = i == 0 ? count - 2 : i - 1;
                int after = i == count - 1 ? 0 : i;
                float in = slope(times, values, before, axis);
                float out = slope(times, values, after, axis);
                // Flat at a turning point, else between both: that never overshoots a key.
                slopes[i][axis] = in * out <= 0 ? 0 : 2 * in * out / (in + out);
            }
        }
        return new Track(first, size, times, values.toArray(float[][]::new), slopes);
    }

    private static float slope(float[] times, List<float[]> values, int from, int axis) {
        return (values.get(from + 1)[axis] - values.get(from)[axis])
                / (times[from + 1] - times[from]);
    }

    /**
     * Moves a body from where it is towards this clip.
     *
     * @param time in the clip's own ticks. Before the start and after the end it holds still
     * @param weight from 0, not at all, to 1, all the way
     */
    public void onto(Stance stance, float time, float weight) {
        onto(stance, time, weight, weight);
    }

    /**
     * @param arms the weight for arms and elbows, which may be busy
     */
    void onto(Stance stance, float time, float weight, float arms) {
        float at = loops ? time - length * (float) Math.floor(time / length) : time;
        int from = Stance.FIRST[Stance.Channel.RIGHT_ARM.ordinal()];
        int to = Stance.FIRST[Stance.Channel.RIGHT_LEG.ordinal()];
        for (Track track : tracks) {
            float how = track.first >= from && track.first < to ? arms : weight;
            if (how <= 0) {
                continue;
            }
            for (int axis = 0; axis < track.size; axis++) {
                int place = track.first + axis;
                float now = stance.angles[place];
                stance.angles[place] = now + (value(track, axis, at) - now) * how;
            }
        }
    }

    private float value(Track track, int axis, float time) {
        float[] times = track.times;
        int last = times.length - 1;
        float at = loops && last > 0 && time < times[0] ? time + length : time;
        if (at <= times[0]) {
            return track.values[0][axis];
        }
        if (at >= times[last]) {
            return track.values[last][axis];
        }
        int next = 1;
        while (times[next] < at) {
            next++;
        }
        float span = times[next] - times[next - 1];
        float t = (at - times[next - 1]) / span;
        float a = track.values[next - 1][axis];
        float b = track.values[next][axis];
        float in = track.slopes[next - 1][axis] * span;
        float out = track.slopes[next][axis] * span;
        float t2 = t * t;
        float t3 = t2 * t;
        return a * (2 * t3 - 3 * t2 + 1)
                + in * (t3 - 2 * t2 + t)
                + b * (3 * t2 - 2 * t3)
                + out * (t3 - t2);
    }
}
