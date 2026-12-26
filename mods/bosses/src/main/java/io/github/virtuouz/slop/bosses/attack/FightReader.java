package io.github.virtuouz.slop.bosses.attack;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.bosses.reset.JsonFields;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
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

    /** One that couldn't begin isn't asked again for so long. */
    private static final int RETRY_TICKS = 100;

    private static final List<Difficulty> CHANGED = List.of(Difficulty.EASY, Difficulty.HARD);

    private final ResourceLocation fight;
    private final int lastPhase;
    private final Function<ResourceLocation, AttackKind<?>> kinds;
    @Nullable private final Codec<?> numbers;

    /**
     * @param fight the id of its file, which is also the start of its kinds' ids
     * @param lastPhase how many phases it has, by its {@code phase_health}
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
        JsonObject attacks = object(root.get("attacks"), "attacks");
        List<PairEntry> pairs =
                root.has("pairs") ? pairs(object(root.get("pairs"), "pairs")) : List.of();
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
        List<FightTable> tables = new ArrayList<>();
        int pause = 0;
        int atOnce = 1;
        for (int phase = 1; phase <= Math.max(known, lastPhase); phase++) {
            String number = Integer.toString(phase);
            if (phases.has(number)) {
                String where = "phases." + number;
                JsonFields fields = new JsonFields(phases.get(number), where);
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
                            firstPause, steady, pause, atOnce, attacks(attacks), pairs, boss);
            check(table);
            tables.add(table);
        }
        somethingToDo(tables);
        return List.copyOf(tables);
    }

    private static int phaseNumber(String name) {
        if (name.matches("[1-9]|1[0-9]|20")) {
            return Integer.parseInt(name);
        }
        throw new JsonParseException("phases." + name + " is not a phase: they count from 1 to 20");
    }

    private List<AttackEntry> attacks(JsonObject json) {
        List<AttackEntry> attacks = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            attacks.add(attack(entry.getKey(), entry.getValue()));
        }
        return List.copyOf(attacks);
    }

    private AttackEntry attack(String name, JsonElement json) {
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
                        // One that goes before all others isn't drawn.
                        first && !fields.has("weight") ? 0 : fields.integer("weight", 0, MOST),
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
                        fields.has("pause_seconds") ? ticks(fields, "pause_seconds") : -1);
        fields.done();
        return entry;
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
     * In every phase and for any number of players there has to be something that can be drawn.
     * Pauses, cooldowns and exclusions pass, but these two don't.
     */
    private void somethingToDo(List<FightTable> tables) {
        for (int phase = 1; phase <= lastPhase; phase++) {
            FightTable table = tables.get(phase - 1);
            for (int players = 1; players <= MOST; players++) {
                if (!canDraw(table, phase, players)) {
                    throw new JsonParseException(
                            "in phase "
                                    + phase
                                    + " with "
                                    + players
                                    + (players == 1 ? " player" : " players")
                                    + " no attack is ever possible");
                }
            }
        }
    }

    private boolean canDraw(FightTable table, int phase, int players) {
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
