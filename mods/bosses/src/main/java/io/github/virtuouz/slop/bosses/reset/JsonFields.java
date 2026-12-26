package io.github.virtuouz.slop.bosses.reset;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * Reads an object of an area's or a fight's file and refuses whatever it doesn't understand: a
 * misread area would delete the wrong blocks. Call {@link #done} at the end.
 */
public final class JsonFields {
    private final JsonObject object;
    private final String where;
    private final Set<String> read = new HashSet<>();

    public JsonFields(JsonElement json, String where) {
        if (json == null || !json.isJsonObject()) {
            throw new JsonParseException(where + " must be an object");
        }
        this.object = json.getAsJsonObject();
        this.where = where;
    }

    public boolean has(String name) {
        return object.has(name);
    }

    public String where(String name) {
        return where + "." + name;
    }

    public JsonElement get(String name) {
        read.add(name);
        JsonElement value = object.get(name);
        if (value == null) {
            throw new JsonParseException(where(name) + " is missing");
        }
        return value;
    }

    public String string(String name) {
        return string(get(name), where(name));
    }

    static String string(JsonElement value, String where) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new JsonParseException(where + " must be a text");
        }
        return value.getAsString();
    }

    public ResourceLocation id(String name) {
        return id(string(name), where(name));
    }

    public static ResourceLocation id(String text, String where) {
        ResourceLocation id = ResourceLocation.tryParse(text);
        if (id == null) {
            throw new JsonParseException(where + ": " + text + " is not an id");
        }
        return id;
    }

    public int integer(String name, int min, int max) {
        return integer(get(name), min, max, where(name));
    }

    private static int integer(JsonElement value, int min, int max, String where) {
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            double number = value.getAsDouble();
            if (number == Math.rint(number) && number >= min && number <= max) {
                return (int) number;
            }
        }
        throw new JsonParseException(
                where + " must be a whole number from " + min + " to " + max + ": " + value);
    }

    public double number(String name, double min, double max) {
        JsonElement value = get(name);
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            double number = value.getAsDouble();
            if (number >= min && number <= max) {
                return number;
            }
        }
        throw new JsonParseException(
                where(name) + " must be a number from " + min + " to " + max + ": " + value);
    }

    public boolean bool(String name) {
        JsonElement value = get(name);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new JsonParseException(where(name) + " must be true or false: " + value);
        }
        return value.getAsBoolean();
    }

    /** A list of exactly this many whole numbers. */
    public int[] integers(String name, int count) {
        JsonArray list = array(name);
        if (list.size() != count) {
            throw new JsonParseException(where(name) + " must have " + count + " numbers");
        }
        int[] values = new int[count];
        for (int i = 0; i < count; i++) {
            values[i] = integer(list.get(i), -30_000_000, 30_000_000, where(name));
        }
        return values;
    }

    public JsonArray array(String name) {
        JsonElement value = get(name);
        if (!value.isJsonArray()) {
            throw new JsonParseException(where(name) + " must be a list");
        }
        return value.getAsJsonArray();
    }

    public List<String> strings(String name) {
        List<String> values = new ArrayList<>();
        array(name).forEach(value -> values.add(string(value, where(name))));
        return values;
    }

    public void done() {
        for (String name : object.keySet()) {
            if (!read.contains(name)) {
                throw new JsonParseException(where(name) + " is not a setting");
            }
        }
    }
}
