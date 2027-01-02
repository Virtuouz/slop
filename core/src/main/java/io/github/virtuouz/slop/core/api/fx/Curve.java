package io.github.virtuouz.slop.core.api.fx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.virtuouz.slop.core.impl.fx.Noise;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/** A number of an effect: plain, or following an input along points. */
public final class Curve {
    private static final java.util.Map<String, Integer> COLORS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Shared names for a mod’s effect files and code. Register during initialization. */
    public static void registerColor(net.minecraft.resources.ResourceLocation id, int rgb) {
        COLORS.put(id.toString(), rgb);
    }

    private enum Ease {
        LINEAR,
        SMOOTH,
        STEP
    }

    private final String by;
    private final float[] xs;
    // One row for a number, three for a color.
    private final float[][] ys;
    private final Ease ease;
    private final float every;
    private final float wander;
    private final float wanderTicks;
    private final float seed;
    @Nullable private final Curve times;
    @Nullable private final Curve plus;

    private Curve(
            String by,
            float[] xs,
            float[][] ys,
            Ease ease,
            float every,
            float wander,
            float wanderTicks,
            float seed,
            @Nullable Curve times,
            @Nullable Curve plus) {
        this.by = by;
        this.xs = xs;
        this.ys = ys;
        this.ease = ease;
        this.every = every;
        this.wander = wander;
        this.wanderTicks = wanderTicks;
        this.seed = seed;
        this.times = times;
        this.plus = plus;
    }

    public static Curve of(float value) {
        return new Curve(
                "", new float[] {0}, new float[][] {{value}}, Ease.LINEAR, 0, 0, 1, 0, null, null);
    }

    static Curve ofColor(int rgb) {
        return new Curve(
                "", new float[] {0}, rows(new int[] {rgb}), Ease.LINEAR, 0, 0, 1, 0, null, null);
    }

    private static float[][] rows(int[] colors) {
        float[][] rows = new float[3][colors.length];
        for (int i = 0; i < colors.length; i++) {
            rows[0][i] = colors[i] >> 16 & 255;
            rows[1][i] = colors[i] >> 8 & 255;
            rows[2][i] = colors[i] & 255;
        }
        return rows;
    }

    /** Whether it is the same whatever happens. */
    public boolean isPlain() {
        return by.isEmpty() && wander == 0 && times == null && plus == null;
    }

    public float at(Inputs in) {
        return row(0, in);
    }

    /** As 0xRRGGBB, for a curve read as a color. */
    public int colorAt(Inputs in) {
        return clampByte(row(0, in)) << 16 | clampByte(row(1, in)) << 8 | clampByte(row(2, in));
    }

    private static int clampByte(float value) {
        return Math.clamp(Math.round(value), 0, 255);
    }

    private float row(int row, Inputs in) {
        float[] y = ys[row];
        float value = y[0];
        if (xs.length > 1 || !by.isEmpty()) {
            float x = in.get(by);
            if (every > 0) {
                x = x / every;
                x -= (float) Math.floor(x);
            }
            int last = xs.length - 1;
            if (x >= xs[last]) {
                value = y[last];
            } else if (x > xs[0]) {
                int i = 0;
                while (x > xs[i + 1]) {
                    i++;
                }
                float f = (x - xs[i]) / (xs[i + 1] - xs[i]);
                if (ease == Ease.SMOOTH) {
                    f = f * f * (3 - 2 * f);
                } else if (ease == Ease.STEP) {
                    f = 0;
                }
                value = y[i] + (y[i + 1] - y[i]) * f;
            }
        }
        if (wander != 0) {
            value += wander * (2 * Noise.at(in.get("time") / wanderTicks, seed + row * 7.3F) - 1);
        }
        if (times != null) {
            value *= times.at(in);
        }
        if (plus != null) {
            value += plus.at(in);
        }
        return value;
    }

    static Curve read(JsonElement json, String where, Set<String> inputs, boolean color)
            throws FxMistake {
        String wanted =
                color ? "a color like \"#ff8800\" or a curve of colors" : "a number or a curve";
        if (json.isJsonPrimitive()) {
            if (color && json.getAsJsonPrimitive().isString()) {
                return ofColor(color(json, where));
            }
            if (!color && json.getAsJsonPrimitive().isNumber()) {
                return of(json.getAsFloat());
            }
        }
        if (!json.isJsonObject()) {
            throw new FxMistake(where, wanted + ", not " + json);
        }
        JsonObject object = json.getAsJsonObject();
        for (String key : object.keySet()) {
            if (!Set.of("by", "points", "ease", "every", "wander", "times", "plus").contains(key)) {
                throw new FxMistake(where, "a curve has no \"" + key + "\"");
            }
        }
        String by = object.has("by") ? text(object.get("by"), where + ".by") : "";
        if (!by.isEmpty() && !inputs.contains(by)) {
            throw new FxMistake(
                    where + ".by",
                    "\""
                            + by
                            + "\" is no input; there are "
                            + String.join(", ", inputs.stream().sorted().toList()));
        }
        if (!object.has("points") || !object.get("points").isJsonArray()) {
            throw new FxMistake(where + ".points", "a list of pairs [input, result] is needed");
        }
        JsonArray points = object.getAsJsonArray("points");
        if (points.isEmpty()) {
            throw new FxMistake(where + ".points", "at least one pair is needed");
        }
        if (by.isEmpty() && points.size() > 1) {
            throw new FxMistake(where + ".by", "is needed to know what the points follow");
        }
        float[] xs = new float[points.size()];
        float[] plain = new float[points.size()];
        int[] colors = new int[points.size()];
        for (int i = 0; i < xs.length; i++) {
            String at = where + ".points[" + i + "]";
            JsonElement pair = points.get(i);
            if (!pair.isJsonArray() || pair.getAsJsonArray().size() != 2) {
                throw new FxMistake(at, "a pair [input, result], not " + pair);
            }
            xs[i] = number(pair.getAsJsonArray().get(0), at);
            if (i > 0 && xs[i] <= xs[i - 1]) {
                throw new FxMistake(at, "inputs must grow from pair to pair");
            }
            if (color) {
                colors[i] = color(pair.getAsJsonArray().get(1), at);
            } else {
                plain[i] = number(pair.getAsJsonArray().get(1), at);
            }
        }
        Ease ease = Ease.LINEAR;
        if (object.has("ease")) {
            String name = text(object.get("ease"), where + ".ease");
            ease =
                    switch (name) {
                        case "linear" -> Ease.LINEAR;
                        case "smooth" -> Ease.SMOOTH;
                        case "step" -> Ease.STEP;
                        default ->
                                throw new FxMistake(
                                        where + ".ease",
                                        "linear, smooth or step, not \"" + name + "\"");
                    };
        }
        float every = object.has("every") ? number(object.get("every"), where + ".every") : 0;
        if (every < 0) {
            throw new FxMistake(where + ".every", "ticks above 0");
        }
        float wander = 0, ticks = 1;
        if (object.has("wander")) {
            JsonElement pair = object.get("wander");
            if (!pair.isJsonArray() || pair.getAsJsonArray().size() != 2) {
                throw new FxMistake(where + ".wander", "[amount, ticks], not " + pair);
            }
            wander = number(pair.getAsJsonArray().get(0), where + ".wander");
            ticks = number(pair.getAsJsonArray().get(1), where + ".wander");
            if (ticks <= 0) {
                throw new FxMistake(where + ".wander", "ticks above 0");
            }
        }
        Curve times =
                object.has("times")
                        ? read(object.get("times"), where + ".times", inputs, false)
                        : null;
        Curve plus =
                object.has("plus")
                        ? read(object.get("plus"), where + ".plus", inputs, color)
                        : null;
        if (color && plus != null) {
            throw new FxMistake(where + ".plus", "colors can't be added");
        }
        // Each curve wanders by itself.
        float seed = (where.hashCode() & 0xffff) * 0.37F;
        return new Curve(
                by,
                xs,
                color ? rows(colors) : new float[][] {plain},
                ease,
                every,
                wander,
                ticks,
                seed,
                times,
                plus);
    }

    static float number(JsonElement json, String where) throws FxMistake {
        if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isNumber()) {
            throw new FxMistake(where, "a number, not " + json);
        }
        float value = json.getAsFloat();
        if (!Float.isFinite(value)) {
            throw new FxMistake(where, "a number that ends, not " + json);
        }
        return value;
    }

    static String text(JsonElement json, String where) throws FxMistake {
        if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isString()) {
            throw new FxMistake(where, "a text in quotes, not " + json);
        }
        return json.getAsString();
    }

    static int color(JsonElement json, String where) throws FxMistake {
        String text = json.isJsonPrimitive() ? json.getAsString() : "";
        Integer named = COLORS.get(text);
        if (named != null) return named;
        if (!text.matches("#[0-9a-fA-F]{6}")) {
            throw new FxMistake(where, "a color like \"#ff8800\", not " + json);
        }
        return Integer.parseInt(text.substring(1), 16);
    }
}
