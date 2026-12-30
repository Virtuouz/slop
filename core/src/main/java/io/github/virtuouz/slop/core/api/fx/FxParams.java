package io.github.virtuouz.slop.core.api.fx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashSet;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/**
 * The keys of one part of an effect's file, for whoever reads it. Every key must be asked for:
 * {@link #done} names the first that nobody wanted, so a misspelt key is found.
 */
public final class FxParams {
    private final JsonObject json;
    private final String where;
    private final Set<String> inputs;
    private final Set<String> asked = new HashSet<>();

    FxParams(JsonObject json, String where, Set<String> inputs) {
        this.json = json;
        this.where = where;
        this.inputs = inputs;
    }

    /** The place of a key, for a mistake of one's own. */
    public String where(String key) {
        return where.isEmpty() ? key : where + "." + key;
    }

    public FxMistake mistake(String key, String what) {
        return new FxMistake(where(key), what);
    }

    public boolean has(String key) {
        return json.has(key);
    }

    @Nullable
    private JsonElement get(String key) {
        asked.add(key);
        return json.get(key);
    }

    private JsonElement need(String key) throws FxMistake {
        JsonElement value = get(key);
        if (value == null) {
            throw new FxMistake(where(key), "is needed");
        }
        return value;
    }

    /** A number that may change. */
    public Curve curve(String key) throws FxMistake {
        return Curve.read(need(key), where(key), inputs, false);
    }

    public Curve curve(String key, float fallback) throws FxMistake {
        return json.has(key) ? curve(key) : Curve.of(fallback);
    }

    /** A color that may change. */
    public Curve color(String key, int fallback) throws FxMistake {
        JsonElement value = get(key);
        return value == null
                ? Curve.ofColor(fallback)
                : Curve.read(value, where(key), inputs, true);
    }

    /** A number that stays. */
    public float number(String key, float fallback) throws FxMistake {
        JsonElement value = get(key);
        return value == null ? fallback : Curve.number(value, where(key));
    }

    public float number(String key, float fallback, float least, float most) throws FxMistake {
        float value = number(key, fallback);
        if (value < least || value > most) {
            throw new FxMistake(where(key), "from " + least + " to " + most + ", not " + value);
        }
        return value;
    }

    public int whole(String key, int fallback, int least, int most) throws FxMistake {
        float value = number(key, fallback, least, most);
        if (value != Math.rint(value)) {
            throw new FxMistake(where(key), "a whole number, not " + value);
        }
        return (int) value;
    }

    /** So many numbers in a list. */
    public float[] numbers(String key, float... fallback) throws FxMistake {
        JsonElement value = get(key);
        if (value == null) {
            return fallback.clone();
        }
        if (!value.isJsonArray() || value.getAsJsonArray().size() != fallback.length) {
            throw new FxMistake(
                    where(key), "a list of " + fallback.length + " numbers, not " + value);
        }
        JsonArray array = value.getAsJsonArray();
        float[] numbers = new float[fallback.length];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = Curve.number(array.get(i), where(key) + "[" + i + "]");
        }
        return numbers;
    }

    public String text(String key, String fallback) throws FxMistake {
        JsonElement value = get(key);
        return value == null ? fallback : Curve.text(value, where(key));
    }

    public String text(String key) throws FxMistake {
        return Curve.text(need(key), where(key));
    }

    /** One of a few words. */
    public String word(String key, String fallback, String... words) throws FxMistake {
        String word = text(key, fallback);
        for (String one : words) {
            if (one.equals(word)) {
                return word;
            }
        }
        throw new FxMistake(where(key), String.join(" or ", words) + ", not \"" + word + "\"");
    }

    public boolean flag(String key, boolean fallback) throws FxMistake {
        JsonElement value = get(key);
        if (value == null) {
            return fallback;
        }
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new FxMistake(where(key), "true or false, not " + value);
        }
        return value.getAsBoolean();
    }

    /** A part with keys of its own, or null. */
    @Nullable
    public FxParams part(String key) throws FxMistake {
        JsonElement value = get(key);
        if (value == null) {
            return null;
        }
        if (!value.isJsonObject()) {
            throw new FxMistake(where(key), "a part in { }, not " + value);
        }
        return new FxParams(value.getAsJsonObject(), where(key), inputs);
    }

    /** The parts of a list. */
    public FxParams[] parts(String key) throws FxMistake {
        JsonElement value = need(key);
        if (!value.isJsonArray()) {
            throw new FxMistake(where(key), "a list in [ ], not " + value);
        }
        JsonArray array = value.getAsJsonArray();
        FxParams[] parts = new FxParams[array.size()];
        for (int i = 0; i < parts.length; i++) {
            String at = where(key) + "[" + i + "]";
            if (!array.get(i).isJsonObject()) {
                throw new FxMistake(at, "a part in { }, not " + array.get(i));
            }
            parts[i] = new FxParams(array.get(i).getAsJsonObject(), at, inputs);
        }
        return parts;
    }

    Set<String> keys() {
        return json.keySet();
    }

    /** Call when all keys are read. */
    public void done() throws FxMistake {
        for (String key : json.keySet()) {
            if (!asked.contains(key)) {
                throw new FxMistake(where(key), "is not known here");
            }
        }
    }
}
