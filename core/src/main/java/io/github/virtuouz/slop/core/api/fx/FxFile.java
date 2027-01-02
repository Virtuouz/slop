package io.github.virtuouz.slop.core.api.fx;

import com.google.gson.JsonElement;
import io.github.virtuouz.slop.core.impl.fx.BuiltInKinds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/**
 * One effect as its file describes it. The format is in {@code docs/effects.md}.
 *
 * @param detail the distances beyond which it is drawn at level 1 and at level 2
 */
public record FxFile(
        String id,
        Life life,
        float range,
        float[] detail,
        boolean warning,
        Map<String, Value> values,
        List<Layer> layers) {
    /** The plainest level of detail. */
    public static final int PLAIN = 2;

    /**
     * A number the server sets.
     *
     * @param from what it is before anything is set
     * @param rise ticks to reach a higher value
     * @param fall ticks to reach a lower one
     */
    public record Value(float from, float rise, float fall) {}

    /**
     * @param until the highest level of detail at which it is still drawn
     * @param far the far end, for a layer between two points, or null
     */
    public record Layer(
            String kind, int until, Attach at, @Nullable Attach far, FxKinds.Plan plan) {}

    public static FxFile read(String id, JsonElement json) throws FxMistake {
        BuiltInKinds.register();
        if (!json.isJsonObject()) {
            throw new FxMistake("", "an effect is a part in { }");
        }
        // The values are read first: curves may follow them.
        FxParams early = new FxParams(json.getAsJsonObject(), "", Set.of());
        Map<String, Value> values = new LinkedHashMap<>();
        FxParams named = early.part("values");
        if (named != null) {
            for (String name : named.keys()) {
                if (Inputs.BUILT_IN.contains(name)) {
                    throw named.mistake(name, "is an input every effect has; choose another name");
                }
                if (name.length() > 32 || !name.matches("[a-z0-9_]+")) {
                    throw named.mistake(name, "a name of a-z, 0-9 and _, 32 at most");
                }
                FxParams one = named.part(name);
                if (one == null) {
                    throw named.mistake(name, "a part in { }");
                }
                float rise = one.number("rise", 0, 0, 72000),
                        fall = one.number("fall", 0, 0, 72000);
                values.put(name, new Value(one.number("from", 0), rise, fall));
                one.done();
            }
            if (values.size() > 16) {
                throw early.mistake("values", "16 at most");
            }
        }
        Set<String> inputs = new HashSet<>(Inputs.BUILT_IN);
        inputs.addAll(values.keySet());
        FxParams p = new FxParams(json.getAsJsonObject(), "", inputs);
        p.part("values");
        FxParams lived = p.part("life");
        Life life = lived == null ? new Life(0, -1, 10) : Life.read(lived);
        float range = p.number("range", 64, 1, 512);
        float[] detail = p.numbers("detail", 32, 64);
        if (detail[0] > detail[1]) {
            throw p.mistake("detail", "the second distance is the farther one");
        }
        boolean warning = p.flag("warning", false);
        FxParams where = p.part("at");
        Attach at = where == null ? Attach.PLAIN : Attach.read(where);
        List<Layer> layers = new ArrayList<>();
        for (FxParams one : p.parts("layers")) {
            String kind = one.text("kind");
            FxKinds.Reader reader = FxKinds.reader(kind);
            if (reader == null) {
                throw one.mistake(
                        "kind", "\"" + kind + "\" is no kind; there are " + FxKinds.known());
            }
            int until = one.whole("until", PLAIN, 0, PLAIN);
            FxParams own = one.part("at");
            FxParams far = one.part("far");
            FxKinds.Plan plan = reader.read(one);
            if (kind.equals(BuiltInKinds.RUBBLE) && life.hold() < 0)
                throw one.mistake("kind", "rubble needs a finite life");
            one.done();
            layers.add(
                    new Layer(
                            kind,
                            until,
                            own == null ? at : Attach.read(own),
                            far == null ? null : Attach.read(far),
                            plan));
        }
        p.done();
        if (layers.isEmpty()) {
            throw p.mistake("layers", "at least one layer is needed");
        }
        if (layers.size() > 32) {
            throw p.mistake("layers", "32 at most");
        }
        if (warning && layers.stream().noneMatch(l -> l.until == PLAIN && l.plan.covers())) {
            throw p.mistake(
                    "warning",
                    "a warning needs a layer with \"until\": 2 that covers, to be seen on every"
                            + " setting and against a bright sky");
        }
        return new FxFile(
                id, life, range, detail, warning, Map.copyOf(values), List.copyOf(layers));
    }
}
