package io.github.virtuouz.slop.poi.planner.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** A condition as a file writes it, such as {@code "dead_end": true}, and what it means. */
public final class Rule {
    private final String name;
    private final JsonElement value;
    private final Check check;

    Rule(String name, JsonElement value, Check check) {
        this.name = name;
        this.value = value;
        this.check = check;
    }

    public String name() {
        return name;
    }

    public JsonElement value() {
        return value.deepCopy();
    }

    public Check check() {
        return check;
    }

    @Override
    public String toString() {
        return name + " " + value;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Rule rule && name.equals(rule.name) && value.equals(rule.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, value);
    }

    /** Conditions that are all needed, and how much it counts when they hold. */
    public record Preference(List<Rule> rules, double weight) {}

    private static final Codec<JsonObject> OBJECT =
            Codec.PASSTHROUGH.comapFlatMap(
                    dynamic -> {
                        JsonElement json = dynamic.convert(JsonOps.INSTANCE).getValue();
                        return json.isJsonObject()
                                ? DataResult.success(json.getAsJsonObject())
                                : DataResult.error(() -> "not an object: " + json);
                    },
                    json -> new Dynamic<>(JsonOps.INSTANCE, json));

    private static DataResult<List<Rule>> read(JsonObject json) {
        DataResult<List<Rule>> rules = DataResult.success(new ArrayList<>());
        if (json.isEmpty()) {
            return DataResult.error(() -> "a rule without a condition");
        }
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            rules =
                    rules.apply2(
                            (list, rule) -> {
                                list.add(rule);
                                return list;
                            },
                            Conditions.read(entry.getKey(), entry.getValue()));
        }
        return rules;
    }

    private static JsonObject write(List<Rule> rules) {
        JsonObject json = new JsonObject();
        rules.forEach(rule -> json.add(rule.name, rule.value()));
        return json;
    }

    private static final Codec<List<Rule>> GROUP = OBJECT.comapFlatMap(Rule::read, Rule::write);

    /** A {@code requires} list. */
    static final Codec<List<Rule>> REQUIRES =
            GROUP.listOf()
                    .xmap(
                            groups -> groups.stream().flatMap(List::stream).toList(),
                            rules -> rules.stream().map(List::of).toList());

    /** A {@code prefers} list. */
    static final Codec<List<Preference>> PREFERS =
            OBJECT.comapFlatMap(
                            Rule::preference,
                            preference -> {
                                JsonObject json = write(preference.rules());
                                json.addProperty("weight", preference.weight());
                                return json;
                            })
                    .listOf();

    private static DataResult<Preference> preference(JsonObject json) {
        JsonElement weight = json.get("weight");
        if (weight == null
                || !weight.isJsonPrimitive()
                || !weight.getAsJsonPrimitive().isNumber()
                || !(weight.getAsDouble() > 0)) {
            return DataResult.error(() -> "weight: a preference needs a number above 0");
        }
        JsonObject conditions = json.deepCopy();
        conditions.remove("weight");
        return read(conditions)
                .map(rules -> new Preference(List.copyOf(rules), weight.getAsDouble()));
    }
}
