package io.github.virtuouz.slop.bosses.attack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.bosses.reset.JsonFields;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import org.jetbrains.annotations.Nullable;

/**
 * Reads the merged file of a boss, and refuses whatever it doesn't understand: a mistyped setting
 * would otherwise just do nothing. Every mistake is a {@link JsonParseException} that says where it
 * is.
 */
final class FightReader implements FightLayers.Reader {
    private static final int MOST = 1000;
    private static final double LONGEST = 3600;
    private static final int FIRST_PAUSE = 40;
    private static final double LARGEST = 1_000_000;

    /** One that couldn't begin isn't asked again for so long. */
    private static final int RETRY_TICKS = 100;

    /** How likely the best attack is at most, if the file doesn't say. */
    private static final double BEST_SHARE = 0.75;

    private static final double MOST_FACTOR = 100;

    /**
     * What holds for all attacks that say nothing else.
     *
     * @param mustCome after so many others, or 0
     */
    private record Choosing(
            int mustCome,
            double growsTo,
            double bestShare,
            boolean neverTwice,
            int nobodyAlone,
            List<SortRule> rules) {}

    private static final List<Difficulty> CHANGED = List.of(Difficulty.EASY, Difficulty.HARD);

    private final ResourceLocation fight;
    private final int lastPhase;
    private final Function<ResourceLocation, AttackKind<?>> kinds;
    @Nullable private final Codec<?> numbers;

    /**
     * @param fight the id of its file, which is also the start of its kinds' ids
     * @param lastPhase how many phases it has by its {@code phase_health}, unless the file says
     *     when they start
     * @param numbers how to read those of the boss itself, or null if it has none
     */
    FightReader(
            ResourceLocation fight,
            int lastPhase,
            Function<ResourceLocation, AttackKind<?>> kinds,
            @Nullable Codec<?> numbers) {
        this.fight = fight;
        this.lastPhase = lastPhase;
        this.kinds = kinds;
        this.numbers = numbers;
    }

    @Override
    public FightRules read(JsonObject json, Map<String, FightLayers.Source> sources) {
        JsonObject usual = json.deepCopy();
        JsonElement changes = usual.remove("difficulty");
        Map<Difficulty, List<FightTable>> tables = new EnumMap<>(Difficulty.class);
        // First without them, so that a mistake in the file itself isn't blamed on a difficulty.
        List<FightTable> normal = phases(usual);
        tables.put(Difficulty.NORMAL, normal);
        CHANGED.forEach(difficulty -> tables.put(difficulty, normal));
        if (changes != null) {
            JsonFields fields = new JsonFields(changes, "difficulty");
            for (Difficulty difficulty : CHANGED) {
                String name = difficulty.getKey();
                if (!fields.has(name)) {
                    continue;
                }
                String where = fields.where(name);
                JsonObject change = object(fields.get(name), where);
                known(change, usual, "attacks", where);
                known(change, usual, "pairs", where);
                known(change, usual, "landmarks", where);
                JsonObject changed = usual.deepCopy();
                FightLayers.merge(changed, change);
                try {
                    tables.put(difficulty, phases(changed));
                } catch (JsonParseException mistake) {
                    throw new JsonParseException(where + ": " + mistake.getMessage());
                }
            }
            fields.done();
        }
        return new FightRules(tables, sources);
    }

    private List<FightTable> phases(JsonObject json) {
        JsonFields root = new JsonFields(json, "the file");
        int firstPause =
                root.has("first_pause_seconds") ? ticks(root, "first_pause_seconds") : FIRST_PAUSE;
        boolean steady = root.has("steady_pauses") && root.bool("steady_pauses");
        boolean fromReady = root.has("first_pause_from") && fromReady(root);
        if (steady && fromReady) {
            throw new JsonParseException("first_pause_from has no use with steady_pauses");
        }
        JsonObject attacks = object(root.get("attacks"), "attacks");
        List<PairEntry> pairs =
                root.has("pairs") ? pairs(object(root.get("pairs"), "pairs")) : List.of();
        List<Landmark> landmarks =
                root.has("landmarks")
                        ? landmarks(object(root.get("landmarks"), "landmarks"))
                        : List.of();
        Choosing choosing = choosing(root);
        boolean kneelsAfterMove = root.has("kneels") && kneelsAfterMove(root);
        JsonObject phases = object(root.get("phases"), "phases");
        // Without numbers of its own, "boss" is an unknown setting like any other.
        Object boss =
                numbers == null
                        ? null
                        : decode(
                                numbers,
                                root.has("boss")
                                        ? object(root.get("boss"), "boss")
                                        : new JsonObject(),
                                "boss");
        root.done();
        int known = 0;
        for (String number : phases.keySet()) {
            known = Math.max(known, phaseNumber(number));
        }
        if (!phases.has("1")) {
            throw new JsonParseException("phases.1 is missing");
        }
        List<Double> starts = starts(phases, known);
        int last = starts.isEmpty() ? lastPhase : known;
        List<FightTable> tables = new ArrayList<>();
        int pause = 0;
        int atOnce = 1;
        for (int phase = 1; phase <= Math.max(known, last); phase++) {
            String number = Integer.toString(phase);
            if (phases.has(number)) {
                String where = "phases." + number;
                JsonFields fields = new JsonFields(phases.get(number), where);
                if (!starts.isEmpty() && phase > 1) {
                    // Read by starts().
                    fields.get("starts_at");
                }
                if (phase == 1 || fields.has("pause_seconds")) {
                    pause = ticks(fields, "pause_seconds");
                }
                if (fields.has("at_once")) {
                    atOnce = fields.integer("at_once", 1, 8);
                }
                if (fields.has("attacks")) {
                    // What changed in one phase stays so in the next.
                    JsonObject change = object(fields.get("attacks"), where + ".attacks");
                    known(phases.getAsJsonObject(number), json, "attacks", where);
                    attacks = attacks.deepCopy();
                    FightLayers.merge(attacks, change);
                }
                fields.done();
            }
            FightTable table =
                    new FightTable(
                            firstPause,
                            steady,
                            fromReady,
                            pause,
                            atOnce,
                            attacks(attacks, choosing),
                            pairs,
                            choosing.bestShare(),
                            landmarks,
                            starts,
                            rulesIn(choosing.rules(), phase, last),
                            choosing.nobodyAlone(),
                            kneelsAfterMove,
                            boss);
            check(table);
            roomForAll(table, phase, last);
            tables.add(table);
        }
        somethingToDo(tables, last);
        return List.copyOf(tables);
    }

    private static Choosing choosing(JsonFields root) {
        if (!root.has("choice")) {
            return new Choosing(0, 1, BEST_SHARE, false, 0, List.of());
        }
        JsonFields fields = new JsonFields(root.get("choice"), "choice");
        int mustCome =
                fields.has("must_come_after") ? fields.integer("must_come_after", 0, MOST) : 0;
        double growsTo = fields.has("grows_to") ? fields.number("grows_to", 1, MOST_FACTOR) : 1;
        if (growsTo > 1 && mustCome == 0) {
            throw new JsonParseException("choice.grows_to needs must_come_after");
        }
        double best = fields.has("best_share") ? fields.number("best_share", 0.3, 1) : BEST_SHARE;
        boolean neverTwice = fields.has("never_twice") && fields.bool("never_twice");
        int alone = fields.has("nobody_alone_seconds") ? ticks(fields, "nobody_alone_seconds") : 0;
        List<SortRule> rules =
                fields.has("rules")
                        ? rules(object(fields.get("rules"), "choice.rules"))
                        : List.of();
        fields.done();
        return new Choosing(mustCome, growsTo, best, neverTwice, alone, rules);
    }

    private static List<SortRule> rules(JsonObject json) {
        List<SortRule> rules = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String where = "choice.rules." + entry.getKey();
            JsonFields fields = new JsonFields(entry.getValue(), where);
            int of = fields.integer("of", 2, AttackMemory.REMEMBERED);
            int least = fields.integer("at_least", 1, AttackMemory.REMEMBERED);
            if (least >= of) {
                throw new JsonParseException(where + ".at_least must be less than of");
            }
            double[] players = span(fields, "players", MOST);
            int from = fields.has("from_phase") ? phase(fields, "from_phase") : 1;
            int to = fields.has("to_phase") ? phase(fields, "to_phase") : AttackEntry.LAST;
            if (from > to) {
                throw new JsonParseException(where + ": from_phase is after to_phase");
            }
            rules.add(
                    new SortRule(
                            entry.getKey(),
                            fields.string("sort"),
                            least,
                            of,
                            (int) players[0],
                            (int) players[1],
                            from,
                            to));
            fields.done();
        }
        return List.copyOf(rules);
    }

    private static List<SortRule> rulesIn(List<SortRule> rules, int phase, int last) {
        return rules.stream().filter(rule -> rule.inPhase(phase, last)).toList();
    }

    private static boolean kneelsAfterMove(JsonFields root) {
        String when = root.string("kneels");
        if (!when.equals("at_once") && !when.equals("after_attack")) {
            throw new JsonParseException("kneels must be at_once or after_attack: " + when);
        }
        return when.equals("after_attack");
    }

    /** The shares of health at which the phases from the second on begin, if the file says so. */
    private static List<Double> starts(JsonObject phases, int known) {
        List<Double> starts = new ArrayList<>();
        boolean any = false;
        for (Map.Entry<String, JsonElement> entry : phases.entrySet()) {
            boolean says =
                    new JsonFields(entry.getValue(), "phases." + entry.getKey()).has("starts_at");
            if (says && entry.getKey().equals("1")) {
                throw new JsonParseException("phases.1.starts_at: the first begins with the fight");
            }
            any |= says;
        }
        for (int phase = 2; any && phase <= known; phase++) {
            String number = Integer.toString(phase);
            String where = "phases." + number;
            if (!phases.has(number) || !phases.getAsJsonObject(number).has("starts_at")) {
                throw new JsonParseException(
                        where + ".starts_at is missing: either all phases have it or none");
            }
            double start =
                    new JsonFields(phases.get(number), where).number("starts_at", 0.001, 0.999);
            if (!starts.isEmpty() && start >= starts.getLast()) {
                throw new JsonParseException(
                        where + ".starts_at must be less than that of the phase before: " + start);
            }
            starts.add(start);
        }
        return List.copyOf(starts);
    }

    private static int phaseNumber(String name) {
        if (name.matches("[1-9]|1[0-9]|20")) {
            return Integer.parseInt(name);
        }
        throw new JsonParseException("phases." + name + " is not a phase: they count from 1 to 20");
    }

    private List<AttackEntry> attacks(JsonObject json, Choosing choosing) {
        List<AttackEntry> attacks = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            attacks.add(attack(entry.getKey(), entry.getValue(), choosing));
        }
        return List.copyOf(attacks);
    }

    private AttackEntry attack(String name, JsonElement json, Choosing choosing) {
        String where = "attacks." + name;
        if (!name.matches("[a-z0-9_]+")) {
            throw new JsonParseException(where + ": a name has only a-z, 0-9 and _");
        }
        JsonFields fields = new JsonFields(json, where);
        ResourceLocation id = fields.has("kind") ? fields.id("kind") : fight.withSuffix("/" + name);
        AttackKind<?> kind = kinds.apply(id);
        if (kind == null) {
            throw new JsonParseException(where + ": there is no kind of attack " + id);
        }
        boolean first = fields.has("first") && fields.bool("first");
        // One that goes before all others isn't drawn.
        int weight = first && !fields.has("weight") ? 0 : fields.integer("weight", 0, MOST);
        boolean own = fields.has("at_latest_after");
        int mustCome = own || first || weight == 0 ? 0 : choosing.mustCome();
        double growsTo = mustCome > 0 ? choosing.growsTo() : 1;
        if (fields.has("grows_to")) {
            growsTo = fields.number("grows_to", 1, MOST_FACTOR);
            if (growsTo > 1
                    && mustCome == 0
                    && !(own && fields.integer("at_latest_after", 0, MOST) > 0)) {
                throw new JsonParseException(
                        where + ".grows_to needs at_latest_after, or must_come_after for all");
            }
        }
        double[] range = span(fields, "range", Integer.MAX_VALUE);
        double[] players = span(fields, "players", MOST);
        AttackEntry entry =
                new AttackEntry(
                        name,
                        kind,
                        settings(
                                kind,
                                fields.has("settings") ? fields.get("settings") : new JsonObject(),
                                where + ".settings"),
                        weight,
                        fields.has("from_phase") ? phase(fields, "from_phase") : 1,
                        fields.has("to_phase") ? phase(fields, "to_phase") : AttackEntry.LAST,
                        range[0],
                        range[1],
                        (int) players[0],
                        (int) players[1],
                        fields.has("aim") ? pick(fields) : Fight.Pick.MAIN,
                        count(fields, "others_between", first ? 0 : 1),
                        count(fields, "at_latest_after", 0),
                        fields.has("cooldown_seconds") ? ticks(fields, "cooldown_seconds") : 0,
                        fields.has("cooldown_from") && fromStart(fields),
                        fields.has("cooldown_with") ? fields.string("cooldown_with") : name,
                        // It is asked again in the next tick at the earliest.
                        fields.has("retry_seconds")
                                ? Math.max(1, ticks(fields, "retry_seconds"))
                                : RETRY_TICKS,
                        fields.has("first_after_seconds")
                                ? ticks(fields, "first_after_seconds")
                                : 0,
                        first,
                        fields.has("alone") && fields.bool("alone"),
                        fields.has("never_with")
                                ? Set.copyOf(fields.strings("never_with"))
                                : Set.of(),
                        fields.has("pause_seconds") ? ticks(fields, "pause_seconds") : -1,
                        mustCome,
                        growsTo,
                        fields.has("considers")
                                ? considers(
                                        object(fields.get("considers"), where + ".considers"),
                                        where + ".considers")
                                : List.of(),
                        fields.has("off") && fields.bool("off"),
                        fields.has("during") ? fields.string("during") : "",
                        fields.has("sorts") ? Set.copyOf(fields.strings("sorts")) : Set.of(),
                        neverAfter(fields, name, choosing));
        fields.done();
        return entry;
    }

    private static Set<String> neverAfter(JsonFields fields, String name, Choosing choosing) {
        Set<String> names = new HashSet<>();
        if (fields.has("never_after")) {
            names.addAll(fields.strings("never_after"));
        }
        if (choosing.neverTwice()) {
            names.add(name);
        }
        return Set.copyOf(names);
    }

    private static List<Consideration> considers(JsonObject json, String within) {
        List<Consideration> considers = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String where = within + "." + entry.getKey();
            JsonFields fields = new JsonFields(entry.getValue(), where);
            ResourceLocation id =
                    ourId(
                            fields.has("measure") ? fields.string("measure") : entry.getKey(),
                            fields.where("measure"));
            Measure<?> measure = Measures.get(id);
            if (measure == null) {
                throw new JsonParseException(where + ": there is no measure " + id);
            }
            double from = fields.number("from", -LARGEST, LARGEST);
            double to = fields.number("to", -LARGEST, LARGEST);
            if (from > to) {
                throw new JsonParseException(
                        where + ": from is more than to. To turn it around, swap the weights");
            }
            double[] weight = factors(fields);
            JsonObject own = entry.getValue().getAsJsonObject().deepCopy();
            List.of("measure", "from", "to", "weight").forEach(own::remove);
            considers.add(
                    new Consideration(
                            entry.getKey(),
                            measure,
                            decode(measure.settings(), own, where),
                            from,
                            to,
                            weight[0],
                            weight[1]));
        }
        return List.copyOf(considers);
    }

    /** {@code [at from, at to]}. */
    private static double[] factors(JsonFields fields) {
        JsonArray weight = fields.array("weight");
        double[] factors = new double[2];
        for (int i = 0; i < 2; i++) {
            JsonElement one = weight.size() == 2 ? weight.get(i) : JsonNull.INSTANCE;
            factors[i] =
                    one.isJsonPrimitive() && one.getAsJsonPrimitive().isNumber()
                            ? one.getAsDouble()
                            : -1;
            if (!(factors[i] >= 0 && factors[i] <= MOST_FACTOR)) {
                throw new JsonParseException(
                        fields.where("weight")
                                + " must be [at from, at to], each from 0 to 100: "
                                + weight);
            }
        }
        return factors;
    }

    private static List<Landmark> landmarks(JsonObject json) {
        List<Landmark> landmarks = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String where = "landmarks." + entry.getKey();
            JsonFields fields = new JsonFields(entry.getValue(), where);
            double at = fields.number("at", 0.001, 1);
            int every =
                    fields.has("every_seconds")
                            ? (int) Math.round(fields.number("every_seconds", 1, LONGEST) * 20)
                            : 0;
            double until = fields.has("until") ? fields.number("until", 0.001, 1) : 0;
            if (until > 0 && (every == 0 || until >= at)) {
                throw new JsonParseException(
                        where + ".until needs every_seconds, and must be less than at");
            }
            if (fields.has("attack") == fields.has("calls")) {
                throw new JsonParseException(where + " must have either attack or calls");
            }
            if (fields.has("attack")) {
                landmarks.add(
                        new Landmark(
                                entry.getKey(),
                                at,
                                every,
                                until,
                                fields.string("attack"),
                                null,
                                null));
            } else {
                ResourceLocation id = ourId(fields.string("calls"), fields.where("calls"));
                LandmarkCall<?> call = LandmarkCalls.get(id);
                if (call == null) {
                    throw new JsonParseException(where + ".calls: there is no " + id);
                }
                Object settings =
                        decode(
                                call.settings(),
                                fields.has("settings")
                                        ? object(fields.get("settings"), where + ".settings")
                                        : new JsonObject(),
                                where + ".settings");
                landmarks.add(new Landmark(entry.getKey(), at, every, until, null, call, settings));
            }
            fields.done();
        }
        return List.copyOf(landmarks);
    }

    /** One of ours needs no namespace. */
    private static ResourceLocation ourId(String text, String where) {
        ResourceLocation id =
                ResourceLocation.tryParse(
                        text.contains(":") ? text : SlopBosses.MOD_ID + ":" + text);
        if (id == null) {
            throw new JsonParseException(where + ": " + text + " is not an id");
        }
        return id;
    }

    private static List<PairEntry> pairs(JsonObject json) {
        List<PairEntry> pairs = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            JsonFields fields = new JsonFields(entry.getValue(), "pairs." + entry.getKey());
            pairs.add(
                    new PairEntry(
                            entry.getKey(),
                            fields.string("first"),
                            fields.string("then"),
                            fields.has("gap_seconds") ? ticks(fields, "gap_seconds") : 0,
                            fields.integer("weight", 0, MOST),
                            fields.has("from_phase") ? phase(fields, "from_phase") : 1,
                            fields.has("to_phase") ? phase(fields, "to_phase") : AttackEntry.LAST));
            fields.done();
        }
        return List.copyOf(pairs);
    }

    // Single settings

    private static int ticks(JsonFields fields, String name) {
        return (int) Math.round(fields.number(name, 0, LONGEST) * 20);
    }

    private static int count(JsonFields fields, String name, int usual) {
        return fields.has(name) ? fields.integer(name, 0, MOST) : usual;
    }

    private static boolean fromStart(JsonFields fields) {
        String from = fields.string("cooldown_from");
        if (!from.equals("start") && !from.equals("end")) {
            throw new JsonParseException(
                    fields.where("cooldown_from") + " must be start or end: " + from);
        }
        return from.equals("start");
    }

    private static boolean fromReady(JsonFields root) {
        String from = root.string("first_pause_from");
        if (!from.equals("target") && !from.equals("ready")) {
            throw new JsonParseException("first_pause_from must be target or ready: " + from);
        }
        return from.equals("ready");
    }

    private static int phase(JsonFields fields, String name) {
        JsonElement value = fields.get(name);
        if (value.isJsonPrimitive() && value.getAsString().equals("last")) {
            return AttackEntry.LAST;
        }
        try {
            return fields.integer(name, 1, 20);
        } catch (JsonParseException mistake) {
            throw new JsonParseException(
                    fields.where(name) + " must be a phase from 1 to 20 or \"last\": " + value,
                    mistake);
        }
    }

    /** {@code [least, most]}, or anything if it isn't there. */
    private static double[] span(JsonFields fields, String name, double most) {
        if (!fields.has(name)) {
            return new double[] {0, most};
        }
        List<Double> values = new ArrayList<>();
        fields.array(name)
                .forEach(value -> {
                    if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                        values.add(value.getAsDouble());
                    }
                });
        if (values.size() != 2
                || fields.array(name).size() != 2
                || values.get(0) < 0
                || values.get(0) > values.get(1)) {
            throw new JsonParseException(
                    fields.where(name) + " must be [least, most]: " + fields.array(name));
        }
        return new double[] {values.get(0), values.get(1)};
    }

    private static Fight.Pick pick(JsonFields fields) {
        String name = fields.string("aim");
        for (Fight.Pick pick : Fight.Pick.values()) {
            if (pick.name().toLowerCase(Locale.ROOT).equals(name)) {
                return pick;
            }
        }
        throw new JsonParseException(
                fields.where("aim") + " must be main, farthest, other or all: " + name);
    }

    private static <S> S settings(AttackKind<S> kind, JsonElement json, String where) {
        S numbers = decode(kind.settings(), object(json, where), where);
        String problem = kind.problem(numbers);
        if (problem != null) {
            throw new JsonParseException(where + ": " + problem);
        }
        return numbers;
    }

    private static <S> S decode(Codec<S> codec, JsonObject json, String where) {
        DataResult<S> read = codec.parse(JsonOps.INSTANCE, json);
        if (read.isError()) {
            // Codecs don't say which setting it was. By itself, the wrong one is still wrong.
            for (String name : json.keySet()) {
                JsonObject single = new JsonObject();
                single.add(name, json.get(name));
                DataResult<S> alone = codec.parse(JsonOps.INSTANCE, single);
                if (alone.isError()) {
                    throw new JsonParseException(where + "." + name + ": " + message(alone));
                }
            }
            throw new JsonParseException(where + ": " + message(read));
        }
        S numbers = read.getOrThrow();
        // Nor do they say what they didn't use. Whatever was read is written again.
        JsonElement written =
                codec.encodeStart(JsonOps.INSTANCE, numbers).getOrThrow(JsonParseException::new);
        used(json, written, where);
        return numbers;
    }

    private static String message(DataResult<?> failed) {
        return failed.error().map(DataResult.Error::message).orElse("can't be read");
    }

    private static void used(JsonObject given, JsonElement written, String where) {
        for (Map.Entry<String, JsonElement> entry : given.entrySet()) {
            String at = where + "." + entry.getKey();
            if (!written.isJsonObject() || !written.getAsJsonObject().has(entry.getKey())) {
                throw new JsonParseException(at + " is not a setting");
            }
            if (entry.getValue().isJsonObject()) {
                used(
                        entry.getValue().getAsJsonObject(),
                        written.getAsJsonObject().get(entry.getKey()),
                        at);
            }
        }
    }

    private static JsonObject object(@Nullable JsonElement json, String where) {
        if (json == null || !json.isJsonObject()) {
            throw new JsonParseException(where + " must be an object");
        }
        return json.getAsJsonObject();
    }

    // What belongs together

    /** A change for a phase or a difficulty may only be to an attack or a pair that is there. */
    private static void known(JsonObject change, JsonObject usual, String what, String where) {
        if (!change.has(what)) {
            return;
        }
        JsonElement there = usual.get(what);
        for (String name : object(change.get(what), where + "." + what).keySet()) {
            if (there == null || !there.isJsonObject() || !there.getAsJsonObject().has(name)) {
                throw new JsonParseException(
                        where + "." + what + "." + name + ": there is no " + name + " to change");
            }
        }
    }

    private static void check(FightTable table) {
        for (AttackEntry attack : table.attacks()) {
            String where = "attacks." + attack.name();
            if (attack.fromPhase() > attack.toPhase()) {
                throw new JsonParseException(where + ": from_phase is after to_phase");
            }
            if (attack.first() && (attack.weight() > 0 || attack.atLatest() > 0)) {
                throw new JsonParseException(
                        where + ": one with first can't have weight or at_latest_after");
            }
            exists(table, attack.restsWith(), where + ".cooldown_with");
            for (String other : attack.neverWith()) {
                exists(table, other, where + ".never_with");
            }
            if (attack.isGuest()) {
                AttackEntry host = exists(table, attack.during(), where + ".during");
                if (!attack.first() || host.isGuest() || attack.excludes(host)) {
                    throw new JsonParseException(
                            where
                                    + ": one with during needs first, and can't be during another"
                                    + " such attack or one it excludes");
                }
                if (table.atOnce() < 2) {
                    throw new JsonParseException(where + ".during needs at_once of 2 or more");
                }
            }
        }
        for (Landmark landmark : table.landmarks()) {
            if (landmark.attack() != null) {
                exists(table, landmark.attack(), "landmarks." + landmark.name() + ".attack");
            }
        }
        for (AttackEntry attack : table.attacks()) {
            for (String other : attack.neverAfter()) {
                exists(table, other, "attacks." + attack.name() + ".never_after");
            }
        }
        for (SortRule rule : table.rules()) {
            if (table.attacks().stream().noneMatch(one -> one.sorts().contains(rule.sort()))) {
                throw new JsonParseException(
                        "choice.rules."
                                + rule.name()
                                + ".sort: no attack is of the sort "
                                + rule.sort());
            }
        }
        for (PairEntry pair : table.pairs()) {
            String where = "pairs." + pair.name();
            AttackEntry first = exists(table, pair.first(), where + ".first");
            AttackEntry then = exists(table, pair.then(), where + ".then");
            if (pair.fromPhase() > pair.toPhase()) {
                throw new JsonParseException(where + ": from_phase is after to_phase");
            }
            if (first == then) {
                throw new JsonParseException(where + " is the same attack twice");
            }
            if (first.excludes(then)) {
                throw new JsonParseException(
                        where
                                + ": "
                                + first.name()
                                + " and "
                                + then.name()
                                + " exclude each other");
            }
        }
    }

    private static AttackEntry exists(FightTable table, String name, String where) {
        AttackEntry attack = table.attack(name);
        if (attack == null) {
            throw new JsonParseException(where + ": there is no attack " + name);
        }
        return attack;
    }

    /**
     * If all were due all the time, they would come one after the other, always in the same order.
     */
    private static void roomForAll(FightTable table, int phase, int last) {
        long forced =
                table.attacks().stream()
                        .filter(attack -> attack.mustCome() > 0 && attack.inPhase(phase, last))
                        .count();
        for (AttackEntry attack : table.attacks()) {
            if (attack.mustCome() > 0 && attack.mustCome() <= forced) {
                throw new JsonParseException(
                        "choice.must_come_after must be more than "
                                + forced
                                + ", the number of attacks in phase "
                                + phase
                                + ", or they would always come in the same order");
            }
        }
    }

    /**
     * In every phase and for any number of players there has to be something that can be drawn.
     * Pauses, cooldowns and exclusions pass, but these two don't.
     */
    private static void somethingToDo(List<FightTable> tables, int lastPhase) {
        FightTable any = tables.getFirst();
        if (any.attacks().isEmpty() && !any.landmarks().isEmpty()) {
            // Meant to have none, as a boss that only changes its form.
            return;
        }
        for (int phase = 1; phase <= lastPhase; phase++) {
            FightTable table = tables.get(phase - 1);
            for (int players = 1; players <= MOST; players++) {
                if (!canDraw(table, phase, lastPhase, players)) {
                    throw new JsonParseException(
                            "in phase "
                                    + phase
                                    + " with "
                                    + players
                                    + (players == 1 ? " player" : " players")
                                    + " no attack is ever possible");
                }
                String after = deadEnd(table, phase, lastPhase, players);
                if (after != null) {
                    throw new JsonParseException(
                            "in phase "
                                    + phase
                                    + " with "
                                    + players
                                    + (players == 1 ? " player" : " players")
                                    + " nothing may follow "
                                    + after);
                }
            }
        }
    }

    /**
     * An attack after which {@code never_after} leaves nothing to draw, though its target stands
     * where it was, or null if there is none. The boss would stand about.
     */
    @Nullable
    private static String deadEnd(FightTable table, int phase, int lastPhase, int players) {
        List<AttackEntry> drawn =
                table.attacks().stream()
                        .filter(attack ->
                                attack.weight() > 0
                                        && !attack.off()
                                        && attack.inPhase(phase, lastPhase)
                                        && attack.forPlayers(players))
                        .toList();
        for (AttackEntry last : drawn) {
            if (drawn.stream().noneMatch(next -> next.neverAfter().contains(last.name()))) {
                continue;
            }
            for (double distance : distances(drawn)) {
                if (reaches(last, distance)
                        && drawn.stream()
                                .noneMatch(next ->
                                        reaches(next, distance)
                                                && !next.neverAfter().contains(last.name()))) {
                    return last.name() + " at " + distance + " blocks";
                }
            }
        }
        return null;
    }

    /** Where the range of one of them begins or ends, and a place between each two of these. */
    private static List<Double> distances(List<AttackEntry> attacks) {
        List<Double> edges =
                attacks.stream()
                        .flatMap(one -> Stream.of(one.nearest(), one.farthest()))
                        .distinct()
                        .sorted()
                        .toList();
        List<Double> all = new ArrayList<>(edges);
        for (int i = 1; i < edges.size(); i++) {
            all.add((edges.get(i - 1) + edges.get(i)) / 2);
        }
        Collections.sort(all);
        return all;
    }

    private static boolean reaches(AttackEntry attack, double distance) {
        return distance >= attack.nearest() && distance <= attack.farthest();
    }

    private static boolean canDraw(FightTable table, int phase, int lastPhase, int players) {
        for (AttackEntry attack : table.attacks()) {
            if (attack.weight() > 0
                    && attack.inPhase(phase, lastPhase)
                    && attack.forPlayers(players)) {
                return true;
            }
        }
        for (PairEntry pair : table.pairs()) {
            AttackEntry first = table.attack(pair.first());
            AttackEntry then = table.attack(pair.then());
            if (pair.weight() > 0
                    && table.atOnce() > 1
                    && pair.inPhase(phase, lastPhase)
                    && first.inPhase(phase, lastPhase)
                    && then.inPhase(phase, lastPhase)
                    && first.forPlayers(players)
                    && then.forPlayers(players)) {
                return true;
            }
        }
        return false;
    }
}
